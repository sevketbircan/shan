package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

sealed interface RealtimeEvent {
  data class UserUpdated(val user: SupabaseUserRow) : RealtimeEvent
  data class MessageUpserted(val message: SupabaseMessageRow) : RealtimeEvent
  data class MessageDeleted(val messageId: String) : RealtimeEvent
  data class CallSignalReceived(val signal: SupabaseCallSignalRow) : RealtimeEvent
  data class TypingBroadcast(val senderCode: String, val isTyping: Boolean) : RealtimeEvent
  data class ChatCleared(val senderCode: String) : RealtimeEvent
  data class LoveHeartsBroadcast(val senderCode: String, val nonce: String) : RealtimeEvent
  data class MessageReceiptBroadcast(
    val senderCode: String,
    val messageIds: List<String>,
    val receiptType: String,
    val timestampMillis: Long,
  ) : RealtimeEvent
}

@Serializable
private data class MessageReactionsSnapshot(
  val id: String,
  val reactions: Map<String, String> = emptyMap(),
)

class SupabaseClient {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
  }

  private val httpClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(25, TimeUnit.SECONDS)
    .writeTimeout(30, TimeUnit.SECONDS)
    .pingInterval(25, TimeUnit.SECONDS)
    .build()

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val refCounter = AtomicInteger(1)

  private val _events = MutableSharedFlow<RealtimeEvent>(extraBufferCapacity = 64)
  val events: SharedFlow<RealtimeEvent> = _events.asSharedFlow()

  private val _isRealtimeConnected = MutableStateFlow(false)
  val isRealtimeConnected: StateFlow<Boolean> = _isRealtimeConnected.asStateFlow()

  @Volatile
  private var webSocket: WebSocket? = null
  private var heartbeatJob: Job? = null
  private var reconnectJob: Job? = null
  @Volatile
  private var activeUserCode: String? = null

  val baseUrl: String
    get() = BuildConfig.SUPABASE_URL.trim().removeSuffix("/")

  val anonKey: String
    get() = BuildConfig.SUPABASE_ANON_KEY.trim()

  val isConfigured: Boolean
    get() = baseUrl.startsWith("https://") &&
      !baseUrl.contains("YOUR_SUPABASE_URL") &&
      anonKey.isNotEmpty() &&
      !anonKey.contains("YOUR_SUPABASE_ANON_KEY")

  fun connectRealtime(userCode: String) {
    activeUserCode = userCode
    if (!isConfigured) return
    openWebSocket(userCode)
  }

  fun disconnectRealtime() {
    activeUserCode = null
    heartbeatJob?.cancel()
    heartbeatJob = null
    reconnectJob?.cancel()
    reconnectJob = null
    webSocket?.close(1000, "Session locked")
    webSocket = null
    _isRealtimeConnected.value = false
  }

  private fun openWebSocket(userCode: String) {
    webSocket?.cancel()
    heartbeatJob?.cancel()

    val wsBase = baseUrl.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://")
    val wsUrl = "$wsBase/realtime/v1/websocket?apikey=$anonKey&vsn=1.0.0"
    val request = Request.Builder().url(wsUrl).build()

    webSocket = httpClient.newWebSocket(
      request,
      object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
          val joinMsg = buildJsonObject {
            put("topic", "realtime:shan-sync")
            put("event", "phx_join")
            put("ref", refCounter.getAndIncrement().toString())
            putJsonObject("payload") {
              put("access_token", anonKey)
              putJsonObject("config") {
                putJsonObject("broadcast") {
                  put("self", false)
                }
                putJsonObject("presence") {
                  put("key", userCode)
                }
                put(
                  "postgres_changes",
                  JsonArray(
                    listOf(
                      buildJsonObject {
                        put("event", "*")
                        put("schema", "public")
                        put("table", "shan_messages")
                      },
                      buildJsonObject {
                        put("event", "*")
                        put("schema", "public")
                        put("table", "shan_users")
                      },
                      buildJsonObject {
                        put("event", "INSERT")
                        put("schema", "public")
                        put("table", "shan_call_signals")
                      },
                    ),
                  ),
                )
              }
            }
          }
          webSocket.send(json.encodeToString(joinMsg))
          _isRealtimeConnected.value = true
          startHeartbeat(webSocket)
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
          handleRealtimeMessage(text)
        }

        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
          _isRealtimeConnected.value = false
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
          _isRealtimeConnected.value = false
          scheduleReconnect()
        }
      },
    )
  }

  private fun startHeartbeat(ws: WebSocket) {
    heartbeatJob?.cancel()
    heartbeatJob = scope.launch {
      while (isActive) {
        delay(25_000)
        val hb = buildJsonObject {
          put("topic", "phoenix")
          put("event", "heartbeat")
          put("ref", refCounter.getAndIncrement().toString())
          putJsonObject("payload") {}
        }
        ws.send(json.encodeToString(hb))
      }
    }
  }

  private fun scheduleReconnect() {
    val userCode = activeUserCode ?: return
    if (reconnectJob?.isActive == true) return
    reconnectJob = scope.launch {
      delay(3_000)
      if (activeUserCode == userCode) {
        openWebSocket(userCode)
      }
    }
  }

  private fun handleRealtimeMessage(raw: String) {
    runCatching {
      val root = json.parseToJsonElement(raw).jsonObject
      val eventName = root["event"]?.jsonPrimitive?.content ?: return
      val payload = root["payload"]?.jsonObject ?: return

      when (eventName) {
        "postgres_changes" -> {
          val data = payload["data"]?.jsonObject ?: return
          val table = data["table"]?.jsonPrimitive?.content ?: return
          val type = data["type"]?.jsonPrimitive?.content ?: return
          val record = data["record"]
          val oldRecord = data["old_record"]

          when (table) {
            "shan_users" -> if (record != null && record !is JsonNull) {
              val row = json.decodeFromJsonElement<SupabaseUserRow>(record)
              _events.tryEmit(RealtimeEvent.UserUpdated(row))
            }
            "shan_messages" -> {
              if (type == "DELETE") {
                val id = oldRecord?.jsonObject?.get("id")?.jsonPrimitive?.content
                if (id != null) _events.tryEmit(RealtimeEvent.MessageDeleted(id))
              } else if (record != null && record !is JsonNull) {
                val row = json.decodeFromJsonElement<SupabaseMessageRow>(record)
                _events.tryEmit(RealtimeEvent.MessageUpserted(row))
              }
            }
            "shan_call_signals" -> if (record != null && record !is JsonNull) {
              val row = json.decodeFromJsonElement<SupabaseCallSignalRow>(record)
              _events.tryEmit(RealtimeEvent.CallSignalReceived(row))
            }
          }
        }

        "broadcast" -> {
          val bEvent = payload["event"]?.jsonPrimitive?.content ?: return
          val bPayload = payload["payload"]?.jsonObject ?: return
          when (bEvent) {
            "typing" -> {
              val sender = bPayload["sender_code"]?.jsonPrimitive?.content ?: return
              val isTyping = bPayload["is_typing"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false
              _events.tryEmit(RealtimeEvent.TypingBroadcast(sender, isTyping))
            }
            "call_signal" -> {
              val signal = json.decodeFromJsonElement<SupabaseCallSignalRow>(bPayload)
              _events.tryEmit(RealtimeEvent.CallSignalReceived(signal))
            }
            "clear_all" -> {
              val sender = bPayload["sender_code"]?.jsonPrimitive?.content ?: return
              _events.tryEmit(RealtimeEvent.ChatCleared(sender))
            }
            "love_hearts" -> {
              val sender = bPayload["sender_code"]?.jsonPrimitive?.content ?: return
              val nonce = bPayload["nonce"]?.jsonPrimitive?.content ?: ""
              _events.tryEmit(RealtimeEvent.LoveHeartsBroadcast(sender, nonce))
            }
            "message_receipt" -> {
              val sender = bPayload["sender_code"]?.jsonPrimitive?.content ?: return
              val receiptType = bPayload["receipt_type"]?.jsonPrimitive?.content ?: return
              val ts = bPayload["timestamp_millis"]?.jsonPrimitive?.content?.toLongOrNull()
                ?: System.currentTimeMillis()
              val ids = bPayload["message_ids"]?.jsonArray?.mapNotNull { el ->
                el.jsonPrimitive.content.takeIf { it.isNotBlank() }
              }.orEmpty()
              if (ids.isNotEmpty()) {
                _events.tryEmit(
                  RealtimeEvent.MessageReceiptBroadcast(
                    senderCode = sender,
                    messageIds = ids,
                    receiptType = receiptType,
                    timestampMillis = ts,
                  ),
                )
              }
            }
          }
        }
      }
    }
  }

  fun broadcastTyping(senderCode: String, isTyping: Boolean) {
    val ws = webSocket ?: return
    val msg = buildJsonObject {
      put("topic", "realtime:shan-sync")
      put("event", "broadcast")
      put("ref", refCounter.getAndIncrement().toString())
      putJsonObject("payload") {
        put("type", "broadcast")
        put("event", "typing")
        putJsonObject("payload") {
          put("sender_code", senderCode)
          put("is_typing", isTyping)
        }
      }
    }
    ws.send(json.encodeToString(msg))
  }

  fun broadcastClearAll(senderCode: String) {
    val ws = webSocket ?: return
    val msg = buildJsonObject {
      put("topic", "realtime:shan-sync")
      put("event", "broadcast")
      put("ref", refCounter.getAndIncrement().toString())
      putJsonObject("payload") {
        put("type", "broadcast")
        put("event", "clear_all")
        putJsonObject("payload") {
          put("sender_code", senderCode)
        }
      }
    }
    ws.send(json.encodeToString(msg))
  }

  fun broadcastLoveHearts(senderCode: String, nonce: String) {
    val ws = webSocket ?: return
    val msg = buildJsonObject {
      put("topic", "realtime:shan-sync")
      put("event", "broadcast")
      put("ref", refCounter.getAndIncrement().toString())
      putJsonObject("payload") {
        put("type", "broadcast")
        put("event", "love_hearts")
        putJsonObject("payload") {
          put("sender_code", senderCode)
          put("nonce", nonce)
        }
      }
    }
    ws.send(json.encodeToString(msg))
  }

  fun broadcastMessageReceipts(
    senderCode: String,
    messageIds: List<String>,
    receiptType: String,
    timestampMillis: Long,
  ) {
    if (messageIds.isEmpty()) return
    val ws = webSocket ?: return
    val msg = buildJsonObject {
      put("topic", "realtime:shan-sync")
      put("event", "broadcast")
      put("ref", refCounter.getAndIncrement().toString())
      putJsonObject("payload") {
        put("type", "broadcast")
        put("event", "message_receipt")
        putJsonObject("payload") {
          put("sender_code", senderCode)
          put("receipt_type", receiptType)
          put("timestamp_millis", timestampMillis)
          put(
            "message_ids",
            JsonArray(messageIds.map { JsonPrimitive(it) }),
          )
        }
      }
    }
    ws.send(json.encodeToString(msg))
  }

  fun broadcastCallSignal(signal: SupabaseCallSignalRow) {
    val ws = webSocket ?: return
    val msg = buildJsonObject {
      put("topic", "realtime:shan-sync")
      put("event", "broadcast")
      put("ref", refCounter.getAndIncrement().toString())
      putJsonObject("payload") {
        put("type", "broadcast")
        put("event", "call_signal")
        put("payload", json.encodeToJsonElement(SupabaseCallSignalRow.serializer(), signal))
      }
    }
    ws.send(json.encodeToString(msg))
  }

  suspend fun upsertUserPresence(
    userCode: String,
    publicKeyB64: String,
    isOnline: Boolean,
    typingTo: String? = null,
  ): Result<Unit> = withContext(Dispatchers.IO) {
    if (!isConfigured) return@withContext Result.failure(IllegalStateException("Supabase yapılandırılmadı"))
    runCatching {
      val nowIso = formatIsoUtc(System.currentTimeMillis())
      val body = buildJsonObject {
        put("user_code", userCode)
        put("public_key_b64", publicKeyB64)
        put("is_online", isOnline)
        put("last_seen_at", nowIso)
        if (typingTo != null) put("typing_to", typingTo) else put("typing_to", JsonNull)
        put("updated_at", nowIso)
      }
      executeRest(
        method = "POST",
        path = "/rest/v1/shan_users?on_conflict=user_code",
        jsonBody = json.encodeToString(body),
        prefer = "resolution=merge-duplicates,return=minimal",
      )
      Unit
    }
  }

  suspend fun updateTypingStatus(userCode: String, typingTo: String?): Result<Unit> =
    withContext(Dispatchers.IO) {
      if (!isConfigured) return@withContext Result.success(Unit)
      runCatching {
        val nowIso = formatIsoUtc(System.currentTimeMillis())
        val body = buildJsonObject {
          if (typingTo != null) put("typing_to", typingTo) else put("typing_to", JsonNull)
          put("last_seen_at", nowIso)
          put("updated_at", nowIso)
        }
        executeRest(
          method = "PATCH",
          path = "/rest/v1/shan_users?user_code=eq.$userCode",
          jsonBody = json.encodeToString(body),
          prefer = "return=minimal",
        )
        Unit
      }
    }

  suspend fun fetchPeerPresence(peerCode: String): Result<SupabaseUserRow?> =
    withContext(Dispatchers.IO) {
      if (!isConfigured) return@withContext Result.failure(IllegalStateException("Supabase yapılandırılmadı"))
      runCatching {
        val raw = executeRest(
          method = "GET",
          path = "/rest/v1/shan_users?user_code=eq.$peerCode&select=*",
        )
        json.decodeFromString<List<SupabaseUserRow>>(raw).firstOrNull()
      }
    }

  suspend fun fetchActiveMessages(nowMillis: Long = System.currentTimeMillis()): Result<List<SupabaseMessageRow>> =
    withContext(Dispatchers.IO) {
      if (!isConfigured) return@withContext Result.failure(IllegalStateException("Supabase yapılandırılmadı"))
      runCatching {
        val nowIso = formatIsoUtc(nowMillis)
        val raw = executeRest(
          method = "GET",
          path = "/rest/v1/shan_messages?expires_at=gt.$nowIso&order=created_at.asc&select=*",
        )
        json.decodeFromString<List<SupabaseMessageRow>>(raw)
      }
    }

  suspend fun insertMessage(row: SupabaseMessageRow): Result<Unit> =
    withContext(Dispatchers.IO) {
      if (!isConfigured) return@withContext Result.failure(IllegalStateException("Supabase yapılandırılmadı"))
      runCatching {
        executeRest(
          method = "POST",
          path = "/rest/v1/shan_messages",
          jsonBody = json.encodeToString(row),
          prefer = "return=minimal",
        )
        Unit
      }
    }

  suspend fun editMessage(
    messageId: String,
    ciphertextB64: String,
    ivB64: String,
    hkdfSaltB64: String,
    editedAtIso: String,
  ): Result<Unit> = withContext(Dispatchers.IO) {
    if (!isConfigured) return@withContext Result.failure(IllegalStateException("Supabase yapılandırılmadı"))
    runCatching {
      val body = buildJsonObject {
        put("ciphertext_b64", ciphertextB64)
        put("iv_b64", ivB64)
        put("hkdf_salt_b64", hkdfSaltB64)
        put("edited_at", editedAtIso)
      }
      executeRest(
        method = "PATCH",
        path = "/rest/v1/shan_messages?id=eq.$messageId",
        jsonBody = json.encodeToString(body),
        prefer = "return=minimal",
      )
      Unit
    }
  }

  suspend fun updateReactions(messageId: String, reactions: Map<String, String>): Result<Unit> =
    withContext(Dispatchers.IO) {
      if (!isConfigured) return@withContext Result.failure(IllegalStateException("Supabase yapılandırılmadı"))
      runCatching {
        val body = buildJsonObject {
          putJsonObject("reactions") {
            reactions.forEach { (k, v) -> put(k, v) }
          }
        }
        executeRest(
          method = "PATCH",
          path = "/rest/v1/shan_messages?id=eq.$messageId",
          jsonBody = json.encodeToString(body),
          prefer = "return=minimal",
        )
        Unit
      }
    }

  suspend fun persistMessageReceipts(
    messageIds: List<String>,
    deliveredAtMillis: Long?,
    readAtMillis: Long?,
  ): Result<Unit> = withContext(Dispatchers.IO) {
    if (!isConfigured || messageIds.isEmpty()) return@withContext Result.success(Unit)
    runCatching {
      messageIds.distinct().chunked(25).forEach { batch ->
        val raw = executeRest(
          method = "GET",
          path = "/rest/v1/shan_messages?id=in.(${batch.joinToString(",")})&select=id,reactions",
        )
        val snapshots = json.decodeFromString<List<MessageReactionsSnapshot>>(raw)
        snapshots.forEach { snap ->
          val merged = MessageReceiptCodec.mergeReceipts(
            existingWire = snap.reactions,
            deliveredAtMillis = deliveredAtMillis,
            readAtMillis = readAtMillis,
          )
          if (merged != snap.reactions) {
            val body = buildJsonObject {
              putJsonObject("reactions") {
                merged.forEach { (k, v) -> put(k, v) }
              }
            }
            executeRest(
              method = "PATCH",
              path = "/rest/v1/shan_messages?id=eq.${snap.id}",
              jsonBody = json.encodeToString(body),
              prefer = "return=minimal",
            )
          }
        }
      }
    }
  }

  suspend fun softDeleteMessage(messageId: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      if (!isConfigured) return@withContext Result.failure(IllegalStateException("Supabase yapılandırılmadı"))
      runCatching {
        val body = buildJsonObject {
          put("is_deleted", true)
          put("ciphertext_b64", "")
          put("iv_b64", "")
          put("media_meta_enc_b64", JsonNull)
          put("media_meta_iv_b64", JsonNull)
          put("chunk_count", 0)
        }
        executeRest(
          method = "PATCH",
          path = "/rest/v1/shan_messages?id=eq.$messageId",
          jsonBody = json.encodeToString(body),
          prefer = "return=minimal",
        )
        executeRest(
          method = "DELETE",
          path = "/rest/v1/shan_media_chunks?message_id=eq.$messageId",
        )
        Unit
      }
    }

  suspend fun markViewOnceOpened(messageId: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      if (!isConfigured) return@withContext Result.failure(IllegalStateException("Supabase yapılandırılmadı"))
      runCatching {
        val body = buildJsonObject {
          put("is_deleted", true)
          put("ciphertext_b64", VIEW_ONCE_OPENED_MARKER)
          put("iv_b64", "")
          put("media_meta_enc_b64", JsonNull)
          put("media_meta_iv_b64", JsonNull)
          put("chunk_count", 0)
        }
        executeRest(
          method = "PATCH",
          path = "/rest/v1/shan_messages?id=eq.$messageId",
          jsonBody = json.encodeToString(body),
          prefer = "return=minimal",
        )
        executeRest(
          method = "DELETE",
          path = "/rest/v1/shan_media_chunks?message_id=eq.$messageId",
        )
        Unit
      }
    }

  suspend fun deleteAllMessages(): Result<Unit> =
    withContext(Dispatchers.IO) {
      if (!isConfigured) return@withContext Result.failure(IllegalStateException("Supabase yapılandırılmadı"))
      runCatching {
        executeRest(
          method = "DELETE",
          path = "/rest/v1/shan_messages?sender_code=in.(20ss504,20bs230)",
        )
        Unit
      }
    }

  suspend fun insertMediaChunks(chunks: List<SupabaseMediaChunkRow>): Result<Unit> =
    withContext(Dispatchers.IO) {
      if (!isConfigured) return@withContext Result.failure(IllegalStateException("Supabase yapılandırılmadı"))
      runCatching {
        chunks.chunked(6).forEach { batch ->
          executeRest(
            method = "POST",
            path = "/rest/v1/shan_media_chunks",
            jsonBody = json.encodeToString(batch),
            prefer = "return=minimal",
          )
        }
        Unit
      }
    }

  suspend fun fetchMediaChunks(messageId: String): Result<List<SupabaseMediaChunkRow>> =
    withContext(Dispatchers.IO) {
      if (!isConfigured) return@withContext Result.failure(IllegalStateException("Supabase yapılandırılmadı"))
      runCatching {
        val raw = executeRest(
          method = "GET",
          path = "/rest/v1/shan_media_chunks?message_id=eq.$messageId&order=chunk_index.asc&select=*",
        )
        json.decodeFromString<List<SupabaseMediaChunkRow>>(raw)
      }
    }

  suspend fun purgeExpiredMessages(nowMillis: Long = System.currentTimeMillis()): Result<Unit> =
    withContext(Dispatchers.IO) {
      if (!isConfigured) return@withContext Result.success(Unit)
      runCatching {
        val nowIso = formatIsoUtc(nowMillis)
        executeRest(
          method = "DELETE",
          path = "/rest/v1/shan_messages?expires_at=lte.$nowIso",
        )
        Unit
      }
    }

  suspend fun sendCallSignal(row: SupabaseCallSignalRow): Result<Unit> =
    withContext(Dispatchers.IO) {
      broadcastCallSignal(row)
      if (!isConfigured) return@withContext Result.failure(IllegalStateException("Supabase yapılandırılmadı"))
      runCatching {
        executeRest(
          method = "POST",
          path = "/rest/v1/shan_call_signals",
          jsonBody = json.encodeToString(row),
          prefer = "return=minimal",
        )
        Unit
      }
    }

  suspend fun fetchRecentCallSignals(
    recipientCode: String,
    sinceMillis: Long,
  ): Result<List<SupabaseCallSignalRow>> = withContext(Dispatchers.IO) {
    if (!isConfigured) return@withContext Result.success(emptyList())
    runCatching {
      val sinceIso = formatIsoUtc(sinceMillis)
      val raw = executeRest(
        method = "GET",
        path = "/rest/v1/shan_call_signals?recipient_code=eq.$recipientCode&created_at=gt.$sinceIso&order=created_at.asc&select=*",
      )
      json.decodeFromString<List<SupabaseCallSignalRow>>(raw)
    }
  }

  private fun executeRest(
    method: String,
    path: String,
    jsonBody: String? = null,
    prefer: String? = null,
  ): String {
    val builder = Request.Builder()
      .url("$baseUrl$path")
      .header("apikey", anonKey)
      .header("Authorization", "Bearer $anonKey")
      .header("Accept", "application/json")

    if (prefer != null) {
      builder.header("Prefer", prefer)
    }

    val mediaType = "application/json; charset=utf-8".toMediaType()
    when (method) {
      "GET" -> builder.get()
      "DELETE" -> builder.delete()
      "POST" -> builder.post((jsonBody ?: "{}").toRequestBody(mediaType))
      "PATCH" -> builder.patch((jsonBody ?: "{}").toRequestBody(mediaType))
      else -> error("Desteklenmeyen HTTP metodu: $method")
    }

    httpClient.newCall(builder.build()).execute().use { resp ->
      val bodyText = resp.body?.string().orEmpty()
      if (!resp.isSuccessful) {
        throw IllegalStateException("Supabase HTTP ${resp.code}: $bodyText")
      }
      return bodyText
    }
  }

  companion object {
    const val VIEW_ONCE_OPENED_MARKER = "VIEW_ONCE_OPENED"

    private val utcFormat = ThreadLocal.withInitial {
      SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
      }
    }

    private val fallbackIsoFormats = listOf(
      "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
      "yyyy-MM-dd'T'HH:mm:ssXXX",
      "yyyy-MM-dd'T'HH:mm:ss.SSSSSSXXX",
      "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
      "yyyy-MM-dd'T'HH:mm:ss'Z'",
    )

    fun formatIsoUtc(millis: Long): String = utcFormat.get()!!.format(Date(millis))

    fun parseIsoMillis(iso: String?): Long {
      if (iso.isNullOrBlank()) return System.currentTimeMillis()
      val normalized = iso.replace(Regex("\\.(\\d{3})\\d+"), ".$1")
      for (pattern in fallbackIsoFormats) {
        runCatching {
          val sdf = SimpleDateFormat(pattern, Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
          }
          sdf.parse(normalized)?.time?.let { return it }
        }
      }
      return System.currentTimeMillis()
    }
  }
}
