package com.example.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class MessageType(val wire: String) {
  TEXT("text"),
  IMAGE("image"),
  VIDEO("video"),
  AUDIO("audio"),
  FILE("file"),
  LOCATION("location");

  companion object {
    fun fromWire(value: String): MessageType =
      entries.firstOrNull { it.wire.equals(value, ignoreCase = true) } ?: TEXT
  }
}

@Serializable
data class LocationPayload(
  val latitude: Double,
  val longitude: Double,
  val address: String = "",
  val accuracyMeters: Float? = null,
  val isLive: Boolean = false,
  val liveExpiresAtMillis: Long? = null,
  val updatedAtMillis: Long = 0L,
  val isStopped: Boolean = false,
)

@Serializable
data class MediaMetadata(
  val fileName: String,
  val mimeType: String,
  val sizeBytes: Long,
  val totalChunks: Int,
  val mediaKeyB64: String,
  val durationSec: Int? = null,
  val isViewOnce: Boolean = false,
)

@Serializable
data class SupabaseUserRow(
  @SerialName("user_code") val userCode: String,
  @SerialName("public_key_b64") val publicKeyB64: String,
  @SerialName("is_online") val isOnline: Boolean = false,
  @SerialName("last_seen_at") val lastSeenAt: String? = null,
  @SerialName("typing_to") val typingTo: String? = null,
  @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class SupabaseMessageRow(
  val id: String,
  @SerialName("sender_code") val senderCode: String,
  @SerialName("recipient_code") val recipientCode: String,
  @SerialName("message_type") val messageType: String,
  @SerialName("ciphertext_b64") val ciphertextB64: String,
  @SerialName("iv_b64") val ivB64: String,
  @SerialName("hkdf_salt_b64") val hkdfSaltB64: String,
  @SerialName("reply_to_id") val replyToId: String? = null,
  @SerialName("edited_at") val editedAt: String? = null,
  @SerialName("is_deleted") val isDeleted: Boolean = false,
  val reactions: Map<String, String> = emptyMap(),
  @SerialName("media_meta_enc_b64") val mediaMetaEncB64: String? = null,
  @SerialName("media_meta_iv_b64") val mediaMetaIvB64: String? = null,
  @SerialName("chunk_count") val chunkCount: Int = 0,
  @SerialName("created_at") val createdAt: String? = null,
  @SerialName("expires_at") val expiresAt: String? = null,
)

@Serializable
data class SupabaseMediaChunkRow(
  val id: String? = null,
  @SerialName("message_id") val messageId: String,
  @SerialName("chunk_index") val chunkIndex: Int,
  @SerialName("ciphertext_b64") val ciphertextB64: String,
  @SerialName("iv_b64") val ivB64: String,
  @SerialName("expires_at") val expiresAt: String? = null,
)

@Serializable
data class SupabaseCallSignalRow(
  val id: String? = null,
  @SerialName("call_id") val callId: String,
  @SerialName("sender_code") val senderCode: String,
  @SerialName("recipient_code") val recipientCode: String,
  @SerialName("signal_type") val signalType: String,
  @SerialName("is_video") val isVideo: Boolean = false,
  @SerialName("payload_enc_b64") val payloadEncB64: String,
  @SerialName("iv_b64") val ivB64: String,
  @SerialName("hkdf_salt_b64") val hkdfSaltB64: String,
  @SerialName("created_at") val createdAt: String? = null,
  @SerialName("expires_at") val expiresAt: String? = null,
)

@Serializable
data class SignalPayload(
  val sdp: String? = null,
  val sdpType: String? = null,
  val candidate: String? = null,
  val sdpMid: String? = null,
  val sdpMLineIndex: Int? = null,
  val note: String? = null,
)

data class ChatMessage(
  val id: String,
  val senderCode: String,
  val recipientCode: String,
  val type: MessageType,
  val text: String,
  val replyToId: String? = null,
  val editedAtMillis: Long? = null,
  val isDeleted: Boolean = false,
  val isViewOnceOpened: Boolean = false,
  val reactions: Map<String, String> = emptyMap(),
  val mediaMeta: MediaMetadata? = null,
  val locationPayload: LocationPayload? = null,
  val deliveredAtMillis: Long? = null,
  val readAtMillis: Long? = null,
  val createdAtMillis: Long,
  val expiresAtMillis: Long,
  val isLocalPending: Boolean = false,
) {
  val isViewOnce: Boolean
    get() = mediaMeta?.isViewOnce == true || isViewOnceOpened
}

object MessageReceiptCodec {
  const val KEY_DELIVERED_AT = "__shan_delivered_at"
  const val KEY_READ_AT = "__shan_read_at"

  fun extractReadAtMillis(rawReactions: Map<String, String>): Long? =
    rawReactions[KEY_READ_AT]?.toLongOrNull()

  fun extractDeliveredAtMillis(rawReactions: Map<String, String>): Long? {
    val delivered = rawReactions[KEY_DELIVERED_AT]?.toLongOrNull()
    val read = extractReadAtMillis(rawReactions)
    return delivered ?: read
  }

  fun extractUserReactions(rawReactions: Map<String, String>): Map<String, String> =
    rawReactions.filterKeys { !it.startsWith("__shan_") }

  fun encodeWireReactions(
    userReactions: Map<String, String>,
    deliveredAtMillis: Long?,
    readAtMillis: Long?,
  ): Map<String, String> = buildMap {
    userReactions.forEach { (k, v) ->
      if (!k.startsWith("__shan_")) {
        put(k, v)
      }
    }
    val effectiveDelivered = deliveredAtMillis ?: readAtMillis
    if (effectiveDelivered != null) {
      put(KEY_DELIVERED_AT, effectiveDelivered.toString())
    }
    if (readAtMillis != null) {
      put(KEY_READ_AT, readAtMillis.toString())
    }
  }

  fun mergeReceipts(
    existingWire: Map<String, String>,
    deliveredAtMillis: Long?,
    readAtMillis: Long?,
  ): Map<String, String> {
    val merged = existingWire.toMutableMap()
    val existingDelivered = merged[KEY_DELIVERED_AT]?.toLongOrNull()
    val existingRead = merged[KEY_READ_AT]?.toLongOrNull()
    val nextDelivered = existingDelivered ?: deliveredAtMillis ?: readAtMillis
    val nextRead = existingRead ?: readAtMillis
    if (nextDelivered != null) {
      merged[KEY_DELIVERED_AT] = nextDelivered.toString()
    }
    if (nextRead != null) {
      merged[KEY_READ_AT] = nextRead.toString()
    }
    return merged
  }
}

data class PeerPresence(
  val peerCode: String,
  val isOnline: Boolean = false,
  val lastSeenAtMillis: Long? = null,
  val isTypingToMe: Boolean = false,
)

enum class CallPhase {
  IDLE,
  OUTGOING_RINGING,
  INCOMING_RINGING,
  CONNECTING,
  ACTIVE,
}

data class CallUiState(
  val phase: CallPhase = CallPhase.IDLE,
  val callId: String? = null,
  val peerCode: String = "",
  val isVideo: Boolean = false,
  val isMicMuted: Boolean = false,
  val isSpeakerOn: Boolean = false,
  val isCameraEnabled: Boolean = true,
  val startedAtMillis: Long? = null,
) {
  val isOngoing: Boolean
    get() = phase != CallPhase.IDLE
}

enum class MediaLoadState {
  NOT_LOADED,
  LOADING,
  READY,
  ERROR,
}
