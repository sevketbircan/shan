package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.auth.ActiveSession
import com.example.auth.AuthRegistry
import com.example.crypto.Base64Codec
import com.example.crypto.ShanCrypto
import com.example.data.CallPhase
import com.example.data.CallUiState
import com.example.data.ChatMessage
import com.example.data.InMemoryMediaVault
import com.example.data.LocationPayload
import com.example.data.MediaLoadState
import com.example.data.MediaMetadata
import com.example.data.MessageReceiptCodec
import com.example.data.MessageType
import com.example.data.PeerPresence
import com.example.data.RealtimeEvent
import com.example.data.SignalPayload
import com.example.data.SupabaseCallSignalRow
import com.example.data.SupabaseClient
import com.example.data.SupabaseMediaChunkRow
import com.example.data.SupabaseMessageRow
import com.example.data.SupabaseUserRow
import com.example.location.ShanLocationManager
import com.example.notifications.ShanNotificationHelper
import com.example.rtc.CallSignalTransport
import com.example.rtc.WebRtcCallManager
import com.example.ui.theme.ChatThemePreset
import com.example.ui.theme.ChatWallpaperStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.UUID

private val Context.shanUiPrefs by preferencesDataStore(name = "shan_ui_prefs")

enum class AppStage {
  SPLASH,
  LOGIN,
  MATRIX_BOOT,
  CHAT,
}

data class PendingMediaDraft(
  val bytes: ByteArray,
  val fileName: String,
  val mimeType: String,
  val type: MessageType,
  val initialViewOnce: Boolean = false,
)

class ShanViewModel(application: Application) : AndroidViewModel(application) {
  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }
  private val darkThemePrefKey = booleanPreferencesKey("dark_theme")
  private val chatThemePrefKey = stringPreferencesKey("chat_theme_preset")
  private val wallpaperStylePrefKey = stringPreferencesKey("chat_wallpaper_style")
  private val supabase = SupabaseClient()
  val mediaVault = InMemoryMediaVault()

  private val _stage = MutableStateFlow(AppStage.SPLASH)
  val stage: StateFlow<AppStage> = _stage.asStateFlow()

  private val _isDarkTheme = MutableStateFlow(true)
  val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

  private val _chatTheme = MutableStateFlow(ChatThemePreset.EMERALD)
  val chatTheme: StateFlow<ChatThemePreset> = _chatTheme.asStateFlow()

  private val _wallpaperStyle = MutableStateFlow(ChatWallpaperStyle.CLEAN)
  val wallpaperStyle: StateFlow<ChatWallpaperStyle> = _wallpaperStyle.asStateFlow()

  private val _peerNickname = MutableStateFlow("")
  val peerNickname: StateFlow<String> = _peerNickname.asStateFlow()

  private fun peerNicknamePrefKey(userCode: String) =
    stringPreferencesKey("peer_nickname_$userCode")

  private val _loginCode = MutableStateFlow("")
  val loginCode: StateFlow<String> = _loginCode.asStateFlow()

  private val _prefixSuggestions = MutableStateFlow<List<String>>(emptyList())
  val prefixSuggestions: StateFlow<List<String>> = _prefixSuggestions.asStateFlow()

  private val _loginError = MutableStateFlow<String?>(null)
  val loginError: StateFlow<String?> = _loginError.asStateFlow()

  private val _isAuthenticating = MutableStateFlow(false)
  val isAuthenticating: StateFlow<Boolean> = _isAuthenticating.asStateFlow()

  private val _activeSession = MutableStateFlow<ActiveSession?>(null)
  val activeSession: StateFlow<ActiveSession?> = _activeSession.asStateFlow()

  private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
  val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

  private val _peerPresence = MutableStateFlow(PeerPresence(peerCode = ""))
  val peerPresence: StateFlow<PeerPresence> = _peerPresence.asStateFlow()

  private val _composerText = MutableStateFlow("")
  val composerText: StateFlow<String> = _composerText.asStateFlow()

  private val _replyTarget = MutableStateFlow<ChatMessage?>(null)
  val replyTarget: StateFlow<ChatMessage?> = _replyTarget.asStateFlow()

  private val _editTarget = MutableStateFlow<ChatMessage?>(null)
  val editTarget: StateFlow<ChatMessage?> = _editTarget.asStateFlow()

  private val _mediaStates = MutableStateFlow<Map<String, MediaLoadState>>(emptyMap())
  val mediaStates: StateFlow<Map<String, MediaLoadState>> = _mediaStates.asStateFlow()

  private val _mediaUploadProgress = MutableStateFlow<String?>(null)
  val mediaUploadProgress: StateFlow<String?> = _mediaUploadProgress.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  private val _callState = MutableStateFlow(CallUiState())
  val callState: StateFlow<CallUiState> = _callState.asStateFlow()

  private val _loveHeartsTrigger = MutableStateFlow(0L)
  val loveHeartsTrigger: StateFlow<Long> = _loveHeartsTrigger.asStateFlow()

  private val _pendingMediaDraft = MutableStateFlow<PendingMediaDraft?>(null)
  val pendingMediaDraft: StateFlow<PendingMediaDraft?> = _pendingMediaDraft.asStateFlow()

  private val _readReceiptBanner = MutableStateFlow<String?>(null)
  val readReceiptBanner: StateFlow<String?> = _readReceiptBanner.asStateFlow()

  val isRealtimeConnected: StateFlow<Boolean> = supabase.isRealtimeConnected
  val isSupabaseConfigured: Boolean
    get() = supabase.isConfigured

  @Volatile
  var isSystemPickerActive: Boolean = false

  private var syncLoopJob: Job? = null
  private var expiryJob: Job? = null
  private var typingDebounceJob: Job? = null
  private var peerTypingTimeoutJob: Job? = null
  private var liveLocationJob: Job? = null
  private var readBannerClearJob: Job? = null
  private var activeLiveMessageId: String? = null
  private var initialSyncCompleted = false
  private var lastSentTyping = false
  private var lastLocalTypingPulseMs = 0L
  private var lastPeerTypingBroadcastMs = 0L
  private var seenSignalIds = mutableSetOf<String>()
  private val notifiedReadMessageIds = mutableSetOf<String>()
  private val sentDeliveredAckIds = mutableSetOf<String>()
  private val sentReadAckIds = mutableSetOf<String>()

  private val callTransport = object : CallSignalTransport {
    override fun sendOffer(callId: String, isVideo: Boolean, sdp: String, sdpType: String) {
      sendEncryptedSignal(
        callId = callId,
        signalType = "offer",
        isVideo = isVideo,
        payload = SignalPayload(sdp = sdp, sdpType = sdpType),
      )
    }

    override fun sendAnswer(callId: String, isVideo: Boolean, sdp: String, sdpType: String) {
      sendEncryptedSignal(
        callId = callId,
        signalType = "answer",
        isVideo = isVideo,
        payload = SignalPayload(sdp = sdp, sdpType = sdpType),
      )
    }

    override fun sendIceCandidate(
      callId: String,
      isVideo: Boolean,
      candidate: String,
      sdpMid: String?,
      sdpMLineIndex: Int,
    ) {
      sendEncryptedSignal(
        callId = callId,
        signalType = "ice",
        isVideo = isVideo,
        payload = SignalPayload(candidate = candidate, sdpMid = sdpMid, sdpMLineIndex = sdpMLineIndex),
      )
    }

    override fun onPeerConnected() {
      _callState.update { state ->
        if (state.phase != CallPhase.IDLE) {
          state.copy(
            phase = CallPhase.ACTIVE,
            startedAtMillis = state.startedAtMillis ?: System.currentTimeMillis(),
          )
        } else {
          state
        }
      }
    }

    override fun onCallTerminatedByTransport() {
      endCallLocally()
    }
  }

  val webRtcManager = WebRtcCallManager(application.applicationContext, callTransport)

  init {
    ShanNotificationHelper.ensureChannels(application.applicationContext)
    viewModelScope.launch {
      val prefs = getApplication<Application>().shanUiPrefs.data.first()
      _isDarkTheme.value = prefs[darkThemePrefKey] ?: true
      _chatTheme.value = ChatThemePreset.fromKey(prefs[chatThemePrefKey])
      _wallpaperStyle.value = ChatWallpaperStyle.fromKey(prefs[wallpaperStylePrefKey])
    }

    observeRealtimeEvents()
  }

  fun skipSplash() {
    if (_stage.value == AppStage.SPLASH) {
      _stage.value = AppStage.LOGIN
    }
  }

  fun toggleTheme() {
    val next = !_isDarkTheme.value
    _isDarkTheme.value = next
    viewModelScope.launch {
      getApplication<Application>().shanUiPrefs.edit { prefs ->
        prefs[darkThemePrefKey] = next
      }
    }
  }

  fun setChatTheme(preset: ChatThemePreset) {
    _chatTheme.value = preset
    viewModelScope.launch {
      getApplication<Application>().shanUiPrefs.edit { prefs ->
        prefs[chatThemePrefKey] = preset.key
      }
    }
  }

  fun setWallpaperStyle(style: ChatWallpaperStyle) {
    _wallpaperStyle.value = style
    viewModelScope.launch {
      getApplication<Application>().shanUiPrefs.edit { prefs ->
        prefs[wallpaperStylePrefKey] = style.key
      }
    }
  }

  fun setPeerNickname(nickname: String) {
    val session = _activeSession.value ?: return
    val cleaned = nickname.trim().take(28)
    _peerNickname.value = cleaned
    viewModelScope.launch {
      getApplication<Application>().shanUiPrefs.edit { prefs ->
        val key = peerNicknamePrefKey(session.userCode)
        if (cleaned.isEmpty()) {
          prefs.remove(key)
        } else {
          prefs[key] = cleaned
        }
      }
    }
  }

  fun onLoginCodeChanged(value: String) {
    _loginCode.value = value
    _loginError.value = null
    _prefixSuggestions.value = AuthRegistry.prefixSuggestions(value)
  }

  fun applyPrefixSuggestion(code: String) {
    _loginCode.value = code
    _prefixSuggestions.value = emptyList()
    _loginError.value = null
  }

  fun submitLogin(passwordChars: CharArray) {
    if (_isAuthenticating.value) return
    val codeSnapshot = _loginCode.value
    _isAuthenticating.value = true
    _loginError.value = null

    viewModelScope.launch {
      val session = withContext(Dispatchers.Default) {
        try {
          AuthRegistry.authenticate(codeSnapshot, passwordChars)
        } finally {
          passwordChars.fill('\u0000')
        }
      }

      _isAuthenticating.value = false
      if (session == null) {
        _loginError.value = "Geçersiz User veya Password."
      } else {
        val prefs = getApplication<Application>().shanUiPrefs.data.first()
        _peerNickname.value = prefs[peerNicknamePrefKey(session.userCode)].orEmpty()
        _activeSession.value = session
        _peerPresence.value = PeerPresence(peerCode = session.peerCode)
        _loginCode.value = ""
        _prefixSuggestions.value = emptyList()
        _stage.value = AppStage.MATRIX_BOOT
        startSessionServices(session)
      }
    }
  }

  fun finishMatrixBootEarly() {
    val session = _activeSession.value ?: return
    if (_stage.value == AppStage.MATRIX_BOOT) {
      _stage.value = AppStage.CHAT
      markVisibleIncomingMessagesAsRead(session)
    }
  }

  fun lockIfBackgrounded() {
    val currentStage = _stage.value
    if (currentStage != AppStage.CHAT && currentStage != AppStage.MATRIX_BOOT) return
    if (isSystemPickerActive) return
    if (_callState.value.isOngoing) return
    lockSession()
  }

  fun lockSession() {
    val session = _activeSession.value
    syncLoopJob?.cancel()
    syncLoopJob = null
    expiryJob?.cancel()
    expiryJob = null
    typingDebounceJob?.cancel()
    typingDebounceJob = null
    peerTypingTimeoutJob?.cancel()
    peerTypingTimeoutJob = null
    liveLocationJob?.cancel()
    liveLocationJob = null
    readBannerClearJob?.cancel()
    readBannerClearJob = null
    activeLiveMessageId = null
    initialSyncCompleted = false
    lastSentTyping = false
    lastLocalTypingPulseMs = 0L
    lastPeerTypingBroadcastMs = 0L

    if (_callState.value.isOngoing) {
      rejectOrHangupCall()
    }
    webRtcManager.endCall()

    supabase.disconnectRealtime()
    if (session != null && supabase.isConfigured) {
      val pubB64 = Base64Codec.encode(session.identityKeyPair.publicKeyBytes)
      val code = session.userCode
      viewModelScope.launch(Dispatchers.IO) {
        supabase.upsertUserPresence(
          userCode = code,
          publicKeyB64 = pubB64,
          isOnline = false,
          typingTo = null,
        )
      }
      session.wipe()
    }

    mediaVault.wipeAll()
    ShanLocationManager.clearMapTileCache()
    _mediaStates.value = emptyMap()
    _messages.value = emptyList()
    _composerText.value = ""
    _replyTarget.value = null
    _editTarget.value = null
    _loginCode.value = ""
    _prefixSuggestions.value = emptyList()
    _loginError.value = null
    _statusBanner.value = null
    _readReceiptBanner.value = null
    _activeSession.value = null
    _peerNickname.value = ""
    _pendingMediaDraft.value?.bytes?.fill(0)
    _pendingMediaDraft.value = null
    _loveHeartsTrigger.value = 0L
    seenSignalIds.clear()
    notifiedReadMessageIds.clear()
    sentDeliveredAckIds.clear()
    sentReadAckIds.clear()
    _stage.value = AppStage.LOGIN
  }

  private fun startSessionServices(session: ActiveSession) {
    if (!supabase.isConfigured) {
      _statusBanner.value = "Supabase yapılandırılmadı: Secrets panelinden SUPABASE_URL ve SUPABASE_ANON_KEY ekleyin."
      return
    }
    _statusBanner.value = null
    supabase.connectRealtime(session.userCode)

    viewModelScope.launch {
      val myPubB64 = Base64Codec.encode(session.identityKeyPair.publicKeyBytes)
      supabase.upsertUserPresence(
        userCode = session.userCode,
        publicKeyB64 = myPubB64,
        isOnline = true,
        typingTo = null,
      )
      supabase.purgeExpiredMessages()
      refreshChatState(session)
    }

    expiryJob?.cancel()
    expiryJob = viewModelScope.launch {
      while (isActive) {
        delay(30_000)
        val now = System.currentTimeMillis()
        _messages.update { list ->
          val expired = list.filter { it.expiresAtMillis <= now }
          expired.forEach { mediaVault.remove(it.id) }
          list.filter { it.expiresAtMillis > now }
        }
      }
    }

    syncLoopJob?.cancel()
    syncLoopJob = viewModelScope.launch {
      while (isActive) {
        delay(8_000)
        val active = _activeSession.value ?: break
        refreshChatState(active)
      }
    }
  }

  private suspend fun refreshChatState(session: ActiveSession) {
    supabase.fetchPeerPresence(session.peerCode).onSuccess { peerRow ->
      if (peerRow != null) {
        applyPeerUserRow(session, peerRow)
      }
    }

    supabase.fetchActiveMessages().onSuccess { rows ->
      _statusBanner.value = null
      val now = System.currentTimeMillis()
      val existingById = _messages.value.associateBy { it.id }
      val decrypted = rows.mapNotNull { row ->
        decryptSupabaseMessage(session, row)?.let { decoded ->
          val prev = existingById[decoded.id]
          if (prev != null) {
            val readAt = decoded.readAtMillis ?: prev.readAtMillis
            val deliveredAt = decoded.deliveredAtMillis ?: prev.deliveredAtMillis ?: readAt
            decoded.copy(deliveredAtMillis = deliveredAt, readAtMillis = readAt)
          } else {
            decoded
          }
        }
      }.filter { it.expiresAtMillis > now }

      _messages.value = decrypted

      val myReadMsgs = decrypted.filter { msg ->
        msg.senderCode == session.userCode &&
          (!msg.isDeleted || msg.isViewOnceOpened) &&
          (msg.readAtMillis != null || msg.isViewOnceOpened)
      }
      if (!initialSyncCompleted) {
        initialSyncCompleted = true
        myReadMsgs.forEach { notifiedReadMessageIds.add(it.id) }
      } else {
        val newlyRead = myReadMsgs.filter { notifiedReadMessageIds.add(it.id) }
        if (newlyRead.isNotEmpty()) {
          notifyPeerReadMessages(session, newlyRead)
        }
      }

      acknowledgeDeliveredIncomingMessages(session, decrypted)
      if (_stage.value == AppStage.CHAT) {
        markVisibleIncomingMessagesAsRead(session)
      }
    }.onFailure { err ->
      _statusBanner.value = "Senkronizasyon uyarısı: ${err.message}"
    }

    val since = System.currentTimeMillis() - 90_000L
    supabase.fetchRecentCallSignals(session.userCode, since).onSuccess { signals ->
      signals.forEach { handleIncomingCallSignal(session, it) }
    }
  }

  private fun observeRealtimeEvents() {
    viewModelScope.launch {
      supabase.events.collect { event ->
        val session = _activeSession.value ?: return@collect
        when (event) {
          is RealtimeEvent.UserUpdated -> {
            if (event.user.userCode == session.peerCode) {
              applyPeerUserRow(session, event.user)
            }
          }

          is RealtimeEvent.TypingBroadcast -> {
            if (event.senderCode == session.peerCode) {
              setPeerTypingState(event.isTyping)
            }
          }

          is RealtimeEvent.MessageUpserted -> {
            val decoded = decryptSupabaseMessage(session, event.message) ?: return@collect
            if (decoded.expiresAtMillis <= System.currentTimeMillis()) return@collect
            if (decoded.isDeleted) {
              mediaVault.remove(decoded.id)
              _mediaStates.update { it - decoded.id }
            }
            val existing = _messages.value.firstOrNull { it.id == decoded.id }
            val mergedReadAt = decoded.readAtMillis ?: existing?.readAtMillis ?: if (decoded.isViewOnceOpened) System.currentTimeMillis() else null
            val mergedDeliveredAt = decoded.deliveredAtMillis ?: existing?.deliveredAtMillis ?: mergedReadAt
            val msg = decoded.copy(
              deliveredAtMillis = mergedDeliveredAt,
              readAtMillis = mergedReadAt,
            )

            _messages.update { current ->
              val idx = current.indexOfFirst { it.id == msg.id }
              if (idx >= 0) {
                current.toMutableList().apply { set(idx, msg) }
              } else {
                (current + msg).sortedBy { it.createdAtMillis }
              }
            }

            if (msg.senderCode == session.userCode &&
              (!msg.isDeleted || msg.isViewOnceOpened) &&
              (msg.readAtMillis != null || msg.isViewOnceOpened)
            ) {
              if (notifiedReadMessageIds.add(msg.id)) {
                notifyPeerReadMessages(session, listOf(msg))
              }
            } else if (msg.senderCode == session.peerCode && !msg.isDeleted) {
              acknowledgeDeliveredIncomingMessages(session, listOf(msg))
              if (_stage.value == AppStage.CHAT) {
                markVisibleIncomingMessagesAsRead(session)
              }
            }
          }

          is RealtimeEvent.MessageReceiptBroadcast -> {
            if (event.senderCode == session.peerCode) {
              applyPeerReceiptBroadcast(session, event)
            }
          }

          is RealtimeEvent.MessageDeleted -> {
            mediaVault.remove(event.messageId)
            _messages.update { current -> current.filterNot { it.id == event.messageId } }
          }

          is RealtimeEvent.CallSignalReceived -> {
            if (event.signal.recipientCode == session.userCode) {
              handleIncomingCallSignal(session, event.signal)
            }
          }

          is RealtimeEvent.ChatCleared -> {
            mediaVault.wipeAll()
            _mediaStates.value = emptyMap()
            _messages.value = emptyList()
            _replyTarget.value = null
            _editTarget.value = null
            _readReceiptBanner.value = null
            notifiedReadMessageIds.clear()
            sentDeliveredAckIds.clear()
            sentReadAckIds.clear()
          }

          is RealtimeEvent.LoveHeartsBroadcast -> {
            if (event.senderCode == session.peerCode) {
              _loveHeartsTrigger.update { it + 1L }
            }
          }
        }
      }
    }
  }

  private fun acknowledgeDeliveredIncomingMessages(
    session: ActiveSession,
    candidates: List<ChatMessage>,
  ) {
    val idsToDeliver = candidates
      .filter { msg ->
        msg.senderCode == session.peerCode &&
          !msg.isDeleted &&
          msg.deliveredAtMillis == null &&
          !sentDeliveredAckIds.contains(msg.id)
      }
      .map { it.id }

    if (idsToDeliver.isEmpty()) return
    sentDeliveredAckIds.addAll(idsToDeliver)
    val now = System.currentTimeMillis()
    val idSet = idsToDeliver.toSet()

    _messages.update { list ->
      list.map {
        if (it.id in idSet && it.deliveredAtMillis == null) {
          it.copy(deliveredAtMillis = now)
        } else {
          it
        }
      }
    }

    supabase.broadcastMessageReceipts(
      senderCode = session.userCode,
      messageIds = idsToDeliver,
      receiptType = "delivered",
      timestampMillis = now,
    )
    viewModelScope.launch(Dispatchers.IO) {
      supabase.persistMessageReceipts(
        messageIds = idsToDeliver,
        deliveredAtMillis = now,
        readAtMillis = null,
      )
    }
  }

  fun markVisibleIncomingMessagesAsRead(session: ActiveSession? = _activeSession.value) {
    val active = session ?: return
    if (_stage.value != AppStage.CHAT) return

    val unread = _messages.value.filter { msg ->
      msg.senderCode == active.peerCode &&
        !msg.isDeleted &&
        msg.readAtMillis == null &&
        !sentReadAckIds.contains(msg.id)
    }
    if (unread.isEmpty()) return

    val idsToRead = unread.map { it.id }
    sentDeliveredAckIds.addAll(idsToRead)
    sentReadAckIds.addAll(idsToRead)
    val now = System.currentTimeMillis()
    val idSet = idsToRead.toSet()

    _messages.update { list ->
      list.map {
        if (it.id in idSet) {
          it.copy(
            deliveredAtMillis = it.deliveredAtMillis ?: now,
            readAtMillis = it.readAtMillis ?: now,
          )
        } else {
          it
        }
      }
    }

    supabase.broadcastMessageReceipts(
      senderCode = active.userCode,
      messageIds = idsToRead,
      receiptType = "read",
      timestampMillis = now,
    )
    viewModelScope.launch(Dispatchers.IO) {
      supabase.persistMessageReceipts(
        messageIds = idsToRead,
        deliveredAtMillis = now,
        readAtMillis = now,
      )
    }
  }

  private fun applyPeerReceiptBroadcast(
    session: ActiveSession,
    event: RealtimeEvent.MessageReceiptBroadcast,
  ) {
    val idSet = event.messageIds.toSet()
    val isReadEvent = event.receiptType == "read"
    val newlyRead = mutableListOf<ChatMessage>()

    _messages.update { list ->
      list.map { msg ->
        if (msg.id in idSet && msg.senderCode == session.userCode) {
          val nextDelivered = msg.deliveredAtMillis ?: event.timestampMillis
          val nextRead = if (isReadEvent) (msg.readAtMillis ?: event.timestampMillis) else msg.readAtMillis
          val updated = msg.copy(
            deliveredAtMillis = nextDelivered,
            readAtMillis = nextRead,
          )
          if (isReadEvent && notifiedReadMessageIds.add(msg.id)) {
            newlyRead.add(updated)
          }
          updated
        } else {
          msg
        }
      }
    }

    if (newlyRead.isNotEmpty()) {
      notifyPeerReadMessages(session, newlyRead)
    }
  }

  private fun notifyPeerReadMessages(
    session: ActiveSession,
    newlyRead: List<ChatMessage>,
  ) {
    if (newlyRead.isEmpty()) return
    val ctx = getApplication<Application>()
    val peerLabel = _peerNickname.value.trim().ifEmpty { session.peerCode }
    val singleViewOnce = newlyRead.size == 1 && newlyRead.first().isViewOnceOpened

    ShanNotificationHelper.showReadReceiptNotification(
      context = ctx,
      peerDisplayName = peerLabel,
      openedCount = newlyRead.size,
      isViewOnceOpened = singleViewOnce,
    )

    val bannerText = when {
      singleViewOnce -> ctx.getString(R.string.receipt_notification_view_once, peerLabel)
      newlyRead.size == 1 -> ctx.getString(R.string.receipt_notification_single, peerLabel)
      else -> ctx.getString(R.string.receipt_notification_multiple, peerLabel, newlyRead.size)
    }
    _readReceiptBanner.value = bannerText
    readBannerClearJob?.cancel()
    readBannerClearJob = viewModelScope.launch {
      delay(3_200L)
      if (_readReceiptBanner.value == bannerText) {
        _readReceiptBanner.value = null
      }
    }
  }

  private fun applyPeerUserRow(session: ActiveSession, row: SupabaseUserRow) {
    runCatching { session.updatePeerPublicKey(row.publicKeyB64) }
    val dbTypingToMe = row.typingTo == session.userCode
    val recentWsTyping = (System.currentTimeMillis() - lastPeerTypingBroadcastMs) < 3_500L
    val typingToMe = dbTypingToMe || recentWsTyping
    val lastSeen = row.lastSeenAt?.let { SupabaseClient.parseIsoMillis(it) }
    _peerPresence.update {
      it.copy(
        peerCode = session.peerCode,
        isOnline = row.isOnline,
        lastSeenAtMillis = lastSeen ?: it.lastSeenAtMillis,
        isTypingToMe = typingToMe,
      )
    }
    if (dbTypingToMe) {
      schedulePeerTypingTimeout()
    }
  }

  private fun setPeerTypingState(isTyping: Boolean) {
    if (isTyping) {
      lastPeerTypingBroadcastMs = System.currentTimeMillis()
      _peerPresence.update { it.copy(isTypingToMe = true) }
      schedulePeerTypingTimeout()
    } else {
      lastPeerTypingBroadcastMs = 0L
      peerTypingTimeoutJob?.cancel()
      _peerPresence.update { it.copy(isTypingToMe = false) }
    }
  }

  private fun schedulePeerTypingTimeout() {
    peerTypingTimeoutJob?.cancel()
    peerTypingTimeoutJob = viewModelScope.launch {
      delay(4_500)
      lastPeerTypingBroadcastMs = 0L
      _peerPresence.update { it.copy(isTypingToMe = false) }
    }
  }

  fun onComposerTextChanged(text: String) {
    _composerText.value = text
    val session = _activeSession.value ?: return
    val isTyping = text.isNotBlank()
    val now = System.currentTimeMillis()

    if (isTyping) {
      if (!lastSentTyping) {
        lastSentTyping = true
        lastLocalTypingPulseMs = now
        supabase.broadcastTyping(session.userCode, true)
        viewModelScope.launch {
          supabase.updateTypingStatus(session.userCode, session.peerCode)
        }
      } else if (now - lastLocalTypingPulseMs >= 1_800L) {
        // Re-broadcast live typing heartbeat so peer's timeout never expires while typing continues
        lastLocalTypingPulseMs = now
        supabase.broadcastTyping(session.userCode, true)
      }
    } else if (lastSentTyping) {
      stopLocalTyping(session)
    }

    typingDebounceJob?.cancel()
    if (isTyping) {
      typingDebounceJob = viewModelScope.launch {
        delay(3_000)
        stopLocalTyping(session)
      }
    }
  }

  private fun stopLocalTyping(session: ActiveSession) {
    if (!lastSentTyping) return
    lastSentTyping = false
    lastLocalTypingPulseMs = 0L
    supabase.broadcastTyping(session.userCode, false)
    viewModelScope.launch {
      supabase.updateTypingStatus(session.userCode, null)
    }
  }

  fun startReply(message: ChatMessage) {
    _editTarget.value = null
    _replyTarget.value = message
  }

  fun cancelReply() {
    _replyTarget.value = null
  }

  fun startEdit(message: ChatMessage) {
    val session = _activeSession.value ?: return
    if (message.senderCode != session.userCode || message.type != MessageType.TEXT || message.isDeleted) return
    _replyTarget.value = null
    _editTarget.value = message
    _composerText.value = message.text
  }

  fun cancelEdit() {
    _editTarget.value = null
    _composerText.value = ""
  }

  fun sendOrEditTextMessage() {
    val session = _activeSession.value ?: return
    val text = _composerText.value.trim()
    if (text.isEmpty()) return

    stopLocalTyping(session)
    val editing = _editTarget.value
    if (editing == null && text.equals("lovelove", ignoreCase = true)) {
      _composerText.value = ""
      _replyTarget.value = null
      _loveHeartsTrigger.update { it + 1L }
      supabase.broadcastLoveHearts(session.userCode, UUID.randomUUID().toString())
      return
    }

    if (editing != null) {
      _editTarget.value = null
      _composerText.value = ""
      performEditMessage(session, editing, text)
      return
    }

    val replyId = _replyTarget.value?.id
    _replyTarget.value = null
    _composerText.value = ""

    val messageId = UUID.randomUUID().toString()
    val now = System.currentTimeMillis()
    val expires = now + TWENTY_FOUR_HOURS_MS

    val localMsg = ChatMessage(
      id = messageId,
      senderCode = session.userCode,
      recipientCode = session.peerCode,
      type = MessageType.TEXT,
      text = text,
      replyToId = replyId,
      createdAtMillis = now,
      expiresAtMillis = expires,
      isLocalPending = true,
    )
    _messages.update { it + localMsg }

    viewModelScope.launch(Dispatchers.IO) {
      val aad = "${session.userCode}|${session.peerCode}|$messageId"
      val envelope = ShanCrypto.encryptWithSharedSecret(
        ecdhSharedSecret = session.sharedSecret,
        contextId = messageId,
        aad = aad,
        plaintext = text.toByteArray(StandardCharsets.UTF_8),
      )
      val row = SupabaseMessageRow(
        id = messageId,
        senderCode = session.userCode,
        recipientCode = session.peerCode,
        messageType = MessageType.TEXT.wire,
        ciphertextB64 = envelope.ciphertextB64,
        ivB64 = envelope.ivB64,
        hkdfSaltB64 = envelope.hkdfSaltB64,
        replyToId = replyId,
        createdAt = SupabaseClient.formatIsoUtc(now),
        expiresAt = SupabaseClient.formatIsoUtc(expires),
      )
      supabase.insertMessage(row).onSuccess {
        _messages.update { list ->
          list.map { if (it.id == messageId) it.copy(isLocalPending = false) else it }
        }
      }.onFailure { err ->
        _statusBanner.value = "Gönderilemedi: ${err.message}"
      }
    }
  }

  fun sendStaticLocation(
    latitude: Double,
    longitude: Double,
    address: String,
    accuracyMeters: Float?,
  ) {
    val session = _activeSession.value ?: return
    val replyId = _replyTarget.value?.id
    _replyTarget.value = null

    val now = System.currentTimeMillis()
    val payload = LocationPayload(
      latitude = latitude,
      longitude = longitude,
      address = address,
      accuracyMeters = accuracyMeters,
      isLive = false,
      updatedAtMillis = now,
    )
    insertEncryptedLocationMessage(session, payload, replyId)
  }

  fun startLiveLocationSharing(
    latitude: Double,
    longitude: Double,
    address: String,
    accuracyMeters: Float?,
    durationMinutes: Int,
  ) {
    val session = _activeSession.value ?: return
    val replyId = _replyTarget.value?.id
    _replyTarget.value = null

    liveLocationJob?.cancel()
    val now = System.currentTimeMillis()
    val liveExpiresAt = now + durationMinutes * 60_000L
    val payload = LocationPayload(
      latitude = latitude,
      longitude = longitude,
      address = address,
      accuracyMeters = accuracyMeters,
      isLive = true,
      liveExpiresAtMillis = liveExpiresAt,
      updatedAtMillis = now,
      isStopped = false,
    )
    val messageId = insertEncryptedLocationMessage(session, payload, replyId)
    activeLiveMessageId = messageId

    liveLocationJob = viewModelScope.launch {
      val expiryWatcher = launch {
        val waitMs = (liveExpiresAt - System.currentTimeMillis()).coerceAtLeast(1_000L)
        delay(waitMs)
        stopLiveLocationSharing(messageId)
      }
      try {
        ShanLocationManager.observeLocationUpdates(getApplication(), intervalMillis = 6_000L)
          .collect { fix ->
            if (System.currentTimeMillis() >= liveExpiresAt || _activeSession.value != session) {
              return@collect
            }
            val newAddr = ShanLocationManager.reverseGeocodeAddress(
              getApplication(),
              fix.latitude,
              fix.longitude,
            )
            val updatedPayload = LocationPayload(
              latitude = fix.latitude,
              longitude = fix.longitude,
              address = newAddr,
              accuracyMeters = fix.accuracyMeters,
              isLive = true,
              liveExpiresAtMillis = liveExpiresAt,
              updatedAtMillis = System.currentTimeMillis(),
              isStopped = false,
            )
            updateEncryptedLocationMessage(session, messageId, updatedPayload)
          }
      } finally {
        expiryWatcher.cancel()
      }
    }
  }

  fun stopLiveLocationSharing(messageId: String) {
    val session = _activeSession.value ?: return
    if (activeLiveMessageId == messageId) {
      liveLocationJob?.cancel()
      liveLocationJob = null
      activeLiveMessageId = null
    }
    val currentMsg = _messages.value.firstOrNull { it.id == messageId } ?: return
    val currentLoc = currentMsg.locationPayload ?: return
    if (currentLoc.isStopped) return

    val stoppedPayload = currentLoc.copy(
      isStopped = true,
      updatedAtMillis = System.currentTimeMillis(),
    )
    updateEncryptedLocationMessage(session, messageId, stoppedPayload)
  }

  private fun insertEncryptedLocationMessage(
    session: ActiveSession,
    payload: LocationPayload,
    replyId: String?,
  ): String {
    val messageId = UUID.randomUUID().toString()
    val now = payload.updatedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
    val expires = now + TWENTY_FOUR_HOURS_MS
    val displayLabel = payload.address.ifBlank {
      ShanLocationManager.formatCoords(payload.latitude, payload.longitude)
    }

    val localMsg = ChatMessage(
      id = messageId,
      senderCode = session.userCode,
      recipientCode = session.peerCode,
      type = MessageType.LOCATION,
      text = displayLabel,
      replyToId = replyId,
      locationPayload = payload,
      createdAtMillis = now,
      expiresAtMillis = expires,
      isLocalPending = true,
    )
    _messages.update { it + localMsg }

    viewModelScope.launch(Dispatchers.IO) {
      val wirePlain = "$LOCATION_WIRE_PREFIX${json.encodeToString(payload)}"
      val aad = "${session.userCode}|${session.peerCode}|$messageId"
      val envelope = ShanCrypto.encryptWithSharedSecret(
        ecdhSharedSecret = session.sharedSecret,
        contextId = messageId,
        aad = aad,
        plaintext = wirePlain.toByteArray(StandardCharsets.UTF_8),
      )
      val row = SupabaseMessageRow(
        id = messageId,
        senderCode = session.userCode,
        recipientCode = session.peerCode,
        messageType = MessageType.TEXT.wire,
        ciphertextB64 = envelope.ciphertextB64,
        ivB64 = envelope.ivB64,
        hkdfSaltB64 = envelope.hkdfSaltB64,
        replyToId = replyId,
        createdAt = SupabaseClient.formatIsoUtc(now),
        expiresAt = SupabaseClient.formatIsoUtc(expires),
      )
      supabase.insertMessage(row).onSuccess {
        _messages.update { list ->
          list.map { if (it.id == messageId) it.copy(isLocalPending = false) else it }
        }
      }.onFailure { err ->
        _statusBanner.value = "Konum gönderilemedi: ${err.message}"
      }
    }
    return messageId
  }

  private fun updateEncryptedLocationMessage(
    session: ActiveSession,
    messageId: String,
    updatedPayload: LocationPayload,
  ) {
    val now = System.currentTimeMillis()
    val displayLabel = updatedPayload.address.ifBlank {
      ShanLocationManager.formatCoords(updatedPayload.latitude, updatedPayload.longitude)
    }
    _messages.update { list ->
      list.map {
        if (it.id == messageId) {
          it.copy(
            text = displayLabel,
            locationPayload = updatedPayload,
            editedAtMillis = now,
          )
        } else {
          it
        }
      }
    }

    viewModelScope.launch(Dispatchers.IO) {
      val wirePlain = "$LOCATION_WIRE_PREFIX${json.encodeToString(updatedPayload)}"
      val aad = "${session.userCode}|${session.peerCode}|$messageId"
      val envelope = ShanCrypto.encryptWithSharedSecret(
        ecdhSharedSecret = session.sharedSecret,
        contextId = messageId,
        aad = aad,
        plaintext = wirePlain.toByteArray(StandardCharsets.UTF_8),
      )
      supabase.editMessage(
        messageId = messageId,
        ciphertextB64 = envelope.ciphertextB64,
        ivB64 = envelope.ivB64,
        hkdfSaltB64 = envelope.hkdfSaltB64,
        editedAtIso = SupabaseClient.formatIsoUtc(now),
      )
    }
  }

  private fun performEditMessage(session: ActiveSession, target: ChatMessage, newText: String) {
    val now = System.currentTimeMillis()
    _messages.update { list ->
      list.map { if (it.id == target.id) it.copy(text = newText, editedAtMillis = now) else it }
    }
    viewModelScope.launch(Dispatchers.IO) {
      val aad = "${target.senderCode}|${target.recipientCode}|${target.id}"
      val envelope = ShanCrypto.encryptWithSharedSecret(
        ecdhSharedSecret = session.sharedSecret,
        contextId = target.id,
        aad = aad,
        plaintext = newText.toByteArray(StandardCharsets.UTF_8),
      )
      supabase.editMessage(
        messageId = target.id,
        ciphertextB64 = envelope.ciphertextB64,
        ivB64 = envelope.ivB64,
        hkdfSaltB64 = envelope.hkdfSaltB64,
        editedAtIso = SupabaseClient.formatIsoUtc(now),
      )
    }
  }

  fun deleteMessage(message: ChatMessage) {
    val session = _activeSession.value ?: return
    mediaVault.remove(message.id)
    if (message.senderCode == session.userCode) {
      _messages.update { list ->
        list.map {
          if (it.id == message.id) it.copy(isDeleted = true, text = "", mediaMeta = null) else it
        }
      }
      viewModelScope.launch(Dispatchers.IO) {
        supabase.softDeleteMessage(message.id)
      }
    } else {
      // Remove received message from current session RAM view
      _messages.update { list -> list.filterNot { it.id == message.id } }
    }
  }

  fun clearAllMessages() {
    val session = _activeSession.value ?: return
    mediaVault.wipeAll()
    _mediaStates.value = emptyMap()
    _messages.value = emptyList()
    _replyTarget.value = null
    _editTarget.value = null
    supabase.broadcastClearAll(session.userCode)
    viewModelScope.launch(Dispatchers.IO) {
      supabase.deleteAllMessages().onFailure { err ->
        _statusBanner.value = "Konuşmalar silinemedi: ${err.message}"
      }
    }
  }

  fun toggleReaction(message: ChatMessage, emoji: String) {
    val session = _activeSession.value ?: return
    val updated = message.reactions.toMutableMap()
    if (updated[session.userCode] == emoji) {
      updated.remove(session.userCode)
    } else {
      updated[session.userCode] = emoji
    }
    _messages.update { list ->
      list.map { if (it.id == message.id) it.copy(reactions = updated) else it }
    }
    val wireReactions = MessageReceiptCodec.encodeWireReactions(
      userReactions = updated,
      deliveredAtMillis = message.deliveredAtMillis,
      readAtMillis = message.readAtMillis,
    )
    viewModelScope.launch(Dispatchers.IO) {
      supabase.updateReactions(message.id, wireReactions)
    }
  }

  fun handlePickedMediaUri(uri: Uri, preferViewOnce: Boolean = false) {
    val session = _activeSession.value ?: return
    viewModelScope.launch(Dispatchers.IO) {
      val resolver = getApplication<Application>().contentResolver
      val mimeType = resolver.getType(uri) ?: "application/octet-stream"
      val fileName = queryDisplayName(uri) ?: "dosya"
      val rawBytes = runCatching {
        resolver.openInputStream(uri)?.use { it.readBytes() }
      }.getOrNull()

      if (rawBytes == null || rawBytes.isEmpty()) {
        _statusBanner.value = "Dosya okunamadı."
        return@launch
      }
      if (rawBytes.size > MAX_MEDIA_BYTES) {
        rawBytes.fill(0)
        _statusBanner.value = "Dosya boyutu 25 MB sınırını aşıyor."
        return@launch
      }

      val msgType = when {
        mimeType.startsWith("image/") -> MessageType.IMAGE
        mimeType.startsWith("video/") -> MessageType.VIDEO
        mimeType.startsWith("audio/") -> MessageType.AUDIO
        else -> MessageType.FILE
      }

      if (msgType == MessageType.IMAGE || msgType == MessageType.VIDEO) {
        _pendingMediaDraft.value?.bytes?.fill(0)
        _pendingMediaDraft.value = PendingMediaDraft(
          bytes = rawBytes,
          fileName = fileName,
          mimeType = mimeType,
          type = msgType,
          initialViewOnce = preferViewOnce,
        )
      } else {
        val replyId = _replyTarget.value?.id
        _replyTarget.value = null
        encryptAndUploadMediaBytes(
          session = session,
          rawBytes = rawBytes,
          fileName = fileName,
          mimeType = mimeType,
          msgType = msgType,
          replyId = replyId,
          durationSec = null,
          isViewOnce = false,
        )
      }
    }
  }

  fun confirmPendingMediaDraft(isViewOnce: Boolean) {
    val draft = _pendingMediaDraft.value ?: return
    _pendingMediaDraft.value = null
    sendCapturedMediaBytes(
      rawBytes = draft.bytes,
      fileName = draft.fileName,
      mimeType = draft.mimeType,
      msgType = draft.type,
      durationSec = null,
      isViewOnce = isViewOnce,
    )
  }

  fun discardPendingMediaDraft() {
    _pendingMediaDraft.value?.bytes?.fill(0)
    _pendingMediaDraft.value = null
  }

  fun sendCapturedMediaBytes(
    rawBytes: ByteArray,
    fileName: String,
    mimeType: String,
    msgType: MessageType,
    durationSec: Int? = null,
    isViewOnce: Boolean = false,
  ) {
    val session = _activeSession.value ?: return
    val replyId = _replyTarget.value?.id
    _replyTarget.value = null

    viewModelScope.launch(Dispatchers.IO) {
      encryptAndUploadMediaBytes(
        session = session,
        rawBytes = rawBytes,
        fileName = fileName,
        mimeType = mimeType,
        msgType = msgType,
        replyId = replyId,
        durationSec = durationSec,
        isViewOnce = isViewOnce,
      )
    }
  }

  fun consumeViewOnceMedia(message: ChatMessage) {
    val session = _activeSession.value ?: return
    if (!message.isViewOnce || message.isDeleted) return
    if (message.senderCode == session.userCode) return

    val now = System.currentTimeMillis()
    sentDeliveredAckIds.add(message.id)
    sentReadAckIds.add(message.id)

    mediaVault.remove(message.id)
    _mediaStates.update { it - message.id }
    _messages.update { list ->
      list.map {
        if (it.id == message.id) {
          it.copy(
            isDeleted = true,
            isViewOnceOpened = true,
            text = "",
            mediaMeta = null,
            deliveredAtMillis = it.deliveredAtMillis ?: now,
            readAtMillis = it.readAtMillis ?: now,
          )
        } else {
          it
        }
      }
    }
    supabase.broadcastMessageReceipts(
      senderCode = session.userCode,
      messageIds = listOf(message.id),
      receiptType = "read",
      timestampMillis = now,
    )
    viewModelScope.launch(Dispatchers.IO) {
      supabase.markViewOnceOpened(message.id)
      supabase.persistMessageReceipts(
        messageIds = listOf(message.id),
        deliveredAtMillis = now,
        readAtMillis = now,
      )
    }
  }

  fun showTemporaryBanner(message: String) {
    _statusBanner.value = message
    viewModelScope.launch {
      delay(3_000)
      if (_statusBanner.value == message) {
        _statusBanner.value = null
      }
    }
  }

  private suspend fun encryptAndUploadMediaBytes(
    session: ActiveSession,
    rawBytes: ByteArray,
    fileName: String,
    mimeType: String,
    msgType: MessageType,
    replyId: String?,
    durationSec: Int?,
    isViewOnce: Boolean = false,
  ) {
    if (rawBytes.isEmpty()) {
      _statusBanner.value = "Medya verisi boş."
      return
    }
    if (rawBytes.size > MAX_MEDIA_BYTES) {
      rawBytes.fill(0)
      _statusBanner.value = "Dosya boyutu 25 MB sınırını aşıyor."
      return
    }

    val effectiveViewOnce = isViewOnce && (msgType == MessageType.IMAGE || msgType == MessageType.VIDEO)
    val messageId = UUID.randomUUID().toString()
    val now = System.currentTimeMillis()
    val expires = now + TWENTY_FOUR_HOURS_MS
    val expiresIso = SupabaseClient.formatIsoUtc(expires)

    val mediaKey = ByteArray(32).also { SecureRandom().nextBytes(it) }
    val totalChunks = ((rawBytes.size + CHUNK_SIZE_BYTES - 1) / CHUNK_SIZE_BYTES).coerceAtLeast(1)
    val meta = MediaMetadata(
      fileName = fileName,
      mimeType = mimeType,
      sizeBytes = rawBytes.size.toLong(),
      totalChunks = totalChunks,
      mediaKeyB64 = Base64Codec.encode(mediaKey),
      durationSec = durationSec,
      isViewOnce = effectiveViewOnce,
    )

    if (!effectiveViewOnce) {
      // Store exclusively in RAM vault for immediate sender display
      mediaVault.put(messageId, rawBytes)
      _mediaStates.update { it + (messageId to MediaLoadState.READY) }
    }

    val localMsg = ChatMessage(
      id = messageId,
      senderCode = session.userCode,
      recipientCode = session.peerCode,
      type = msgType,
      text = fileName,
      replyToId = replyId,
      mediaMeta = meta,
      createdAtMillis = now,
      expiresAtMillis = expires,
      isLocalPending = true,
    )
    _messages.update { it + localMsg }

    _mediaUploadProgress.value = "Şifreleniyor (%0)..."
    val encryptedChunks = mutableListOf<SupabaseMediaChunkRow>()
    for (idx in 0 until totalChunks) {
      val start = idx * CHUNK_SIZE_BYTES
      val end = minOf(start + CHUNK_SIZE_BYTES, rawBytes.size)
      val slice = rawBytes.copyOfRange(start, end)
      val enc = ShanCrypto.encryptMediaChunk(mediaKey, messageId, idx, slice)
      slice.fill(0)
      encryptedChunks.add(
        SupabaseMediaChunkRow(
          messageId = messageId,
          chunkIndex = idx,
          ciphertextB64 = enc.ciphertextB64,
          ivB64 = enc.ivB64,
          expiresAt = expiresIso,
        ),
      )
    }
    mediaKey.fill(0)
    if (effectiveViewOnce) {
      rawBytes.fill(0)
    }

    val aad = "${session.userCode}|${session.peerCode}|$messageId"
    val captionEnvelope = ShanCrypto.encryptWithSharedSecret(
      ecdhSharedSecret = session.sharedSecret,
      contextId = messageId,
      aad = aad,
      plaintext = fileName.toByteArray(StandardCharsets.UTF_8),
    )
    val metaDerivedKey = ShanCrypto.deriveMessageKey(
      ecdhSharedSecret = session.sharedSecret,
      hkdfSalt = Base64Codec.decode(captionEnvelope.hkdfSaltB64),
      contextId = "$messageId|meta",
    )
    val metaEnc = ShanCrypto.encryptRawWithKey(
      key32 = metaDerivedKey,
      aad = "$aad|meta",
      plaintext = json.encodeToString(meta).toByteArray(StandardCharsets.UTF_8),
    )
    metaDerivedKey.fill(0)

    // Keep wire compatibility with existing deployed DB CHECK constraint ('text','image','video','file')
    val wireType = if (msgType == MessageType.AUDIO) MessageType.FILE.wire else msgType.wire

    val msgRow = SupabaseMessageRow(
      id = messageId,
      senderCode = session.userCode,
      recipientCode = session.peerCode,
      messageType = wireType,
      ciphertextB64 = captionEnvelope.ciphertextB64,
      ivB64 = captionEnvelope.ivB64,
      hkdfSaltB64 = captionEnvelope.hkdfSaltB64,
      replyToId = replyId,
      mediaMetaEncB64 = metaEnc.ciphertextB64,
      mediaMetaIvB64 = metaEnc.ivB64,
      chunkCount = totalChunks,
      createdAt = SupabaseClient.formatIsoUtc(now),
      expiresAt = expiresIso,
    )

    _mediaUploadProgress.value = "Şifreli parçalar yükleniyor..."
    val msgRes = supabase.insertMessage(msgRow)
    if (msgRes.isFailure) {
      _mediaUploadProgress.value = null
      _statusBanner.value = "Medya gönderilemedi: ${msgRes.exceptionOrNull()?.message}"
      return
    }

    supabase.insertMediaChunks(encryptedChunks).onSuccess {
      _mediaUploadProgress.value = null
      _messages.update { list ->
        list.map { if (it.id == messageId) it.copy(isLocalPending = false) else it }
      }
    }.onFailure { err ->
      _mediaUploadProgress.value = null
      _statusBanner.value = "Medya parçaları yüklenemedi: ${err.message}"
    }
  }

  fun loadMediaIntoRam(message: ChatMessage) {
    val session = _activeSession.value ?: return
    val meta = message.mediaMeta ?: return
    if (mediaVault.get(message.id) != null) {
      _mediaStates.update { it + (message.id to MediaLoadState.READY) }
      return
    }
    if (_mediaStates.value[message.id] == MediaLoadState.LOADING) return

    _mediaStates.update { it + (message.id to MediaLoadState.LOADING) }
    viewModelScope.launch(Dispatchers.IO) {
      val chunksRes = supabase.fetchMediaChunks(message.id)
      val chunks = chunksRes.getOrNull()
      if (chunks == null || chunks.isEmpty()) {
        _mediaStates.update { it + (message.id to MediaLoadState.ERROR) }
        return@launch
      }

      val mediaKey = Base64Codec.decode(meta.mediaKeyB64)
      val out = ByteArrayOutputStream(meta.sizeBytes.toInt().coerceAtLeast(1024))
      val ok = runCatching {
        chunks.sortedBy { it.chunkIndex }.forEach { chunk ->
          val dec = ShanCrypto.decryptMediaChunk(
            messageRootKey = mediaKey,
            messageId = message.id,
            chunkIndex = chunk.chunkIndex,
            ciphertextB64 = chunk.ciphertextB64,
            ivB64 = chunk.ivB64,
          )
          out.write(dec)
          dec.fill(0)
        }
      }.isSuccess
      mediaKey.fill(0)

      if (ok && _activeSession.value == session) {
        mediaVault.put(message.id, out.toByteArray())
        _mediaStates.update { it + (message.id to MediaLoadState.READY) }
      } else {
        _mediaStates.update { it + (message.id to MediaLoadState.ERROR) }
      }
    }
  }

  // --- WebRTC Audio/Video Calls ---

  fun startOutgoingCall(isVideo: Boolean) {
    val session = _activeSession.value ?: return
    if (_callState.value.isOngoing) return
    val callId = UUID.randomUUID().toString()
    _callState.value = CallUiState(
      phase = CallPhase.OUTGOING_RINGING,
      callId = callId,
      peerCode = session.peerCode,
      isVideo = isVideo,
      isSpeakerOn = isVideo,
      isCameraEnabled = isVideo,
    )
    webRtcManager.startOutgoingCall(callId, isVideo)
  }

  fun acceptIncomingCall() {
    val current = _callState.value
    if (current.phase != CallPhase.INCOMING_RINGING) return
    _callState.update { it.copy(phase = CallPhase.CONNECTING) }
    webRtcManager.acceptIncomingCall()
  }

  fun rejectOrHangupCall() {
    val current = _callState.value
    val callId = current.callId
    val signalType = if (current.phase == CallPhase.INCOMING_RINGING) "reject" else "hangup"
    if (callId != null) {
      sendEncryptedSignal(
        callId = callId,
        signalType = signalType,
        isVideo = current.isVideo,
        payload = SignalPayload(note = "user_action"),
      )
    }
    endCallLocally()
  }

  fun toggleMicMute() {
    val next = !_callState.value.isMicMuted
    _callState.update { it.copy(isMicMuted = next) }
    webRtcManager.setMicMuted(next)
  }

  fun toggleSpeaker() {
    val next = !_callState.value.isSpeakerOn
    _callState.update { it.copy(isSpeakerOn = next) }
    webRtcManager.setSpeakerEnabled(next)
  }

  fun toggleCamera() {
    val next = !_callState.value.isCameraEnabled
    _callState.update { it.copy(isCameraEnabled = next) }
    webRtcManager.setCameraEnabled(next)
  }

  fun switchCamera() {
    webRtcManager.switchCamera()
  }

  private fun endCallLocally() {
    webRtcManager.endCall()
    _callState.value = CallUiState()
  }

  private fun sendEncryptedSignal(
    callId: String,
    signalType: String,
    isVideo: Boolean,
    payload: SignalPayload,
  ) {
    val session = _activeSession.value ?: return
    viewModelScope.launch(Dispatchers.IO) {
      val aad = "${session.userCode}|${session.peerCode}|$callId|$signalType"
      val envelope = ShanCrypto.encryptWithSharedSecret(
        ecdhSharedSecret = session.sharedSecret,
        contextId = "call|$callId|$signalType",
        aad = aad,
        plaintext = json.encodeToString(payload).toByteArray(StandardCharsets.UTF_8),
      )
      val row = SupabaseCallSignalRow(
        id = UUID.randomUUID().toString(),
        callId = callId,
        senderCode = session.userCode,
        recipientCode = session.peerCode,
        signalType = signalType,
        isVideo = isVideo,
        payloadEncB64 = envelope.ciphertextB64,
        ivB64 = envelope.ivB64,
        hkdfSaltB64 = envelope.hkdfSaltB64,
      )
      supabase.sendCallSignal(row)
    }
  }

  private fun handleIncomingCallSignal(session: ActiveSession, row: SupabaseCallSignalRow) {
    val key = row.id ?: "${row.callId}:${row.signalType}:${row.ivB64}"
    if (!seenSignalIds.add(key)) return

    val payload = runCatching {
      val aad = "${row.senderCode}|${row.recipientCode}|${row.callId}|${row.signalType}"
      val plain = ShanCrypto.decryptWithSharedSecret(
        ecdhSharedSecret = session.sharedSecret,
        contextId = "call|${row.callId}|${row.signalType}",
        aad = aad,
        ciphertextB64 = row.payloadEncB64,
        ivB64 = row.ivB64,
        hkdfSaltB64 = row.hkdfSaltB64,
      )
      json.decodeFromString<SignalPayload>(String(plain, StandardCharsets.UTF_8))
    }.getOrNull() ?: return

    viewModelScope.launch(Dispatchers.Main.immediate) {
      when (row.signalType) {
        "offer" -> {
          val sdp = payload.sdp ?: return@launch
          val sdpType = payload.sdpType ?: "offer"
          if (_callState.value.isOngoing) return@launch
          webRtcManager.storeIncomingOffer(row.callId, row.isVideo, sdp, sdpType)
          _callState.value = CallUiState(
            phase = CallPhase.INCOMING_RINGING,
            callId = row.callId,
            peerCode = row.senderCode,
            isVideo = row.isVideo,
            isSpeakerOn = row.isVideo,
            isCameraEnabled = row.isVideo,
          )
        }

        "answer" -> {
          if (_callState.value.callId != row.callId) return@launch
          val sdp = payload.sdp ?: return@launch
          val sdpType = payload.sdpType ?: "answer"
          _callState.update { it.copy(phase = CallPhase.CONNECTING) }
          webRtcManager.onRemoteAnswer(sdp, sdpType)
        }

        "ice" -> {
          if (_callState.value.callId != row.callId) return@launch
          val candidate = payload.candidate ?: return@launch
          webRtcManager.onRemoteIceCandidate(
            candidate = candidate,
            sdpMid = payload.sdpMid,
            sdpMLineIndex = payload.sdpMLineIndex ?: 0,
          )
        }

        "hangup", "reject" -> {
          if (_callState.value.callId == row.callId) {
            endCallLocally()
          }
        }
      }
    }
  }

  private fun decryptSupabaseMessage(session: ActiveSession, row: SupabaseMessageRow): ChatMessage? {
    val created = SupabaseClient.parseIsoMillis(row.createdAt)
    val expires = row.expiresAt?.let { SupabaseClient.parseIsoMillis(it) } ?: (created + TWENTY_FOUR_HOURS_MS)
    val edited = row.editedAt?.let { SupabaseClient.parseIsoMillis(it) }
    val type = MessageType.fromWire(row.messageType)
    val userReactions = MessageReceiptCodec.extractUserReactions(row.reactions)
    val wireReadAt = MessageReceiptCodec.extractReadAtMillis(row.reactions)
    val wireDeliveredAt = MessageReceiptCodec.extractDeliveredAtMillis(row.reactions)

    if (row.isDeleted) {
      val wasViewOnceOpened = row.ciphertextB64 == SupabaseClient.VIEW_ONCE_OPENED_MARKER
      val effectiveReadAt = wireReadAt ?: if (wasViewOnceOpened) edited else null
      val effectiveDeliveredAt = wireDeliveredAt ?: effectiveReadAt
      return ChatMessage(
        id = row.id,
        senderCode = row.senderCode,
        recipientCode = row.recipientCode,
        type = type,
        text = "",
        replyToId = row.replyToId,
        editedAtMillis = edited,
        isDeleted = true,
        isViewOnceOpened = wasViewOnceOpened,
        reactions = userReactions,
        deliveredAtMillis = effectiveDeliveredAt,
        readAtMillis = effectiveReadAt,
        createdAtMillis = created,
        expiresAtMillis = expires,
      )
    }

    val aad = "${row.senderCode}|${row.recipientCode}|${row.id}"
    val decryptedText = runCatching {
      val plain = ShanCrypto.decryptWithSharedSecret(
        ecdhSharedSecret = session.sharedSecret,
        contextId = row.id,
        aad = aad,
        ciphertextB64 = row.ciphertextB64,
        ivB64 = row.ivB64,
        hkdfSaltB64 = row.hkdfSaltB64,
      )
      String(plain, StandardCharsets.UTF_8)
    }.getOrElse { return null }

    if (type == MessageType.TEXT && decryptedText.startsWith(LOCATION_WIRE_PREFIX)) {
      val locPayload = runCatching {
        json.decodeFromString<LocationPayload>(
          decryptedText.removePrefix(LOCATION_WIRE_PREFIX),
        )
      }.getOrNull()
      if (locPayload != null) {
        return ChatMessage(
          id = row.id,
          senderCode = row.senderCode,
          recipientCode = row.recipientCode,
          type = MessageType.LOCATION,
          text = locPayload.address.ifBlank {
            ShanLocationManager.formatCoords(locPayload.latitude, locPayload.longitude)
          },
          replyToId = row.replyToId,
          editedAtMillis = edited,
          isDeleted = false,
          reactions = userReactions,
          locationPayload = locPayload,
          deliveredAtMillis = wireDeliveredAt,
          readAtMillis = wireReadAt,
          createdAtMillis = created,
          expiresAtMillis = expires,
        )
      }
    }

    val mediaMeta = if (
      type != MessageType.TEXT &&
      !row.mediaMetaEncB64.isNullOrBlank() &&
      !row.mediaMetaIvB64.isNullOrBlank()
    ) {
      runCatching {
        val metaKey = ShanCrypto.deriveMessageKey(
          ecdhSharedSecret = session.sharedSecret,
          hkdfSalt = Base64Codec.decode(row.hkdfSaltB64),
          contextId = "${row.id}|meta",
        )
        try {
          val plainMeta = ShanCrypto.decryptRawWithKey(
            key32 = metaKey,
            aad = "$aad|meta",
            ciphertextB64 = row.mediaMetaEncB64,
            ivB64 = row.mediaMetaIvB64,
          )
          json.decodeFromString<MediaMetadata>(String(plainMeta, StandardCharsets.UTF_8))
        } finally {
          metaKey.fill(0)
        }
      }.getOrNull()
    } else {
      null
    }

    val resolvedType = if (type == MessageType.FILE &&
      mediaMeta?.mimeType?.startsWith("audio/") == true
    ) {
      MessageType.AUDIO
    } else {
      type
    }

    return ChatMessage(
      id = row.id,
      senderCode = row.senderCode,
      recipientCode = row.recipientCode,
      type = resolvedType,
      text = decryptedText,
      replyToId = row.replyToId,
      editedAtMillis = edited,
      isDeleted = false,
      reactions = userReactions,
      mediaMeta = mediaMeta,
      deliveredAtMillis = wireDeliveredAt,
      readAtMillis = wireReadAt,
      createdAtMillis = created,
      expiresAtMillis = expires,
    )
  }

  private fun queryDisplayName(uri: Uri): String? {
    val cursor = getApplication<Application>().contentResolver.query(uri, null, null, null, null)
    cursor?.use {
      val idx = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
      if (idx >= 0 && it.moveToFirst()) {
        return it.getString(idx)
      }
    }
    return uri.lastPathSegment
  }

  override fun onCleared() {
    super.onCleared()
    lockSession()
    webRtcManager.release()
  }

  companion object {
    const val CHUNK_SIZE_BYTES = 262_144 // 256 KB encrypted chunks
    const val MAX_MEDIA_BYTES = 25 * 1024 * 1024 // 25 MB RAM safety cap
    const val TWENTY_FOUR_HOURS_MS = 24L * 60L * 60L * 1000L
    const val LOCATION_WIRE_PREFIX = "__SHAN_LOC_V1__:"
  }
}
