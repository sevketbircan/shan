package com.example

import com.example.auth.AuthRegistry
import com.example.crypto.Base64Codec
import com.example.crypto.P256Ec
import com.example.crypto.ShanCrypto
import com.example.data.InMemoryMediaVault
import com.example.data.LocationPayload
import com.example.data.MediaMetadata
import com.example.data.MessageReceiptCodec
import com.example.data.MessageType
import com.example.location.ShanLocationManager
import com.example.ui.theme.ChatThemePreset
import com.example.ui.theme.ChatWallpaperStyle
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.security.SecureRandom

class ExampleUnitTest {
  @Test
  fun `p256 ecdh shared secrets match and encrypt decrypt roundtrip works`() {
    val kpA = P256Ec.generateEphemeralKeyPair()
    val kpB = P256Ec.generateEphemeralKeyPair()

    val secretAB = P256Ec.computeSharedSecret(kpA.privateScalar, kpB.publicKeyBytes)
    val secretBA = P256Ec.computeSharedSecret(kpB.privateScalar, kpA.publicKeyBytes)

    assertEquals(32, secretAB.size)
    assertArrayEquals(secretAB, secretBA)

    val messageId = "msg-uuid-1234"
    val aad = "20ss504|20bs230|$messageId"
    val plaintext = "Merhaba Shan gizli kanal!".toByteArray(StandardCharsets.UTF_8)

    val envelope = ShanCrypto.encryptWithSharedSecret(secretAB, messageId, aad, plaintext)
    val decrypted = ShanCrypto.decryptWithSharedSecret(
      secretBA,
      messageId,
      aad,
      envelope.ciphertextB64,
      envelope.ivB64,
      envelope.hkdfSaltB64,
    )

    assertArrayEquals(plaintext, decrypted)
  }

  @Test
  fun `chunked media encryption and vault wipe zero memory`() {
    val mediaKey = ByteArray(32).also { SecureRandom().nextBytes(it) }
    val messageId = "media-uuid-99"
    val chunkData = "Encrypted-chunk-payload-in-RAM".toByteArray(StandardCharsets.UTF_8)

    val encrypted = ShanCrypto.encryptMediaChunk(mediaKey, messageId, 0, chunkData)
    val decrypted = ShanCrypto.decryptMediaChunk(
      mediaKey,
      messageId,
      0,
      encrypted.ciphertextB64,
      encrypted.ivB64,
    )
    assertArrayEquals(chunkData, decrypted)

    val vault = InMemoryMediaVault()
    vault.put(messageId, decrypted)
    assertArrayEquals(chunkData, vault.get(messageId))
    vault.wipeAll()
    assertNull(vault.get(messageId))
    assertTrue(decrypted.all { it == 0.toByte() })
  }

  @Test
  fun `pbkdf2 and base64 codec produce deterministic results`() {
    val dk = ShanCrypto.pbkdf2HmacSha256(
      password = "test-password".toByteArray(StandardCharsets.UTF_8),
      salt = "salt-bytes".toByteArray(StandardCharsets.UTF_8),
      iterations = 1000,
      keyLengthBytes = 32,
    )
    assertEquals(32, dk.size)
    val b64 = Base64Codec.encode(dk)
    assertArrayEquals(dk, Base64Codec.decode(b64))
  }

  @Test
  fun `stealth prefix suggestions require at least two characters`() {
    assertTrue(AuthRegistry.prefixSuggestions("").isEmpty())
    assertTrue(AuthRegistry.prefixSuggestions("2").isEmpty())
    assertEquals(listOf("20ss504", "20bs230"), AuthRegistry.prefixSuggestions("20"))
    assertEquals(listOf("20ss504"), AuthRegistry.prefixSuggestions("20s"))
    assertEquals(listOf("20bs230"), AuthRegistry.prefixSuggestions("20b"))
    assertTrue(AuthRegistry.prefixSuggestions("20ss504").isEmpty())
  }

  @Test
  fun `invalid credentials are rejected`() {
    assertNull(AuthRegistry.authenticate("unknown", "wrong".toCharArray()))
    assertNull(AuthRegistry.authenticate("20ss504", "wrongpass".toCharArray()))
  }

  @Test
  fun `chat theme presets and wallpaper styles resolve by key with safe defaults`() {
    ChatThemePreset.entries.forEach { preset ->
      assertEquals(preset, ChatThemePreset.fromKey(preset.key))
    }
    assertEquals(ChatThemePreset.EMERALD, ChatThemePreset.fromKey(null))
    assertEquals(ChatThemePreset.EMERALD, ChatThemePreset.fromKey("unknown"))

    ChatWallpaperStyle.entries.forEach { style ->
      assertEquals(style, ChatWallpaperStyle.fromKey(style.key))
    }
    assertEquals(ChatWallpaperStyle.CLEAN, ChatWallpaperStyle.fromKey(null))
    assertEquals(ChatWallpaperStyle.CLEAN, ChatWallpaperStyle.fromKey("unknown"))
  }

  @Test
  fun `audio message type and media metadata duration serialize cleanly`() {
    assertEquals(MessageType.AUDIO, MessageType.fromWire("audio"))
    val meta = MediaMetadata(
      fileName = "sesli_mesaj.m4a",
      mimeType = "audio/mp4",
      sizeBytes = 24576L,
      totalChunks = 1,
      mediaKeyB64 = "abc123==",
      durationSec = 14,
    )
    val encoded = Json.encodeToString(meta)
    val decoded = Json.decodeFromString<MediaMetadata>(encoded)
    assertEquals(14, decoded.durationSec)
    assertEquals("audio/mp4", decoded.mimeType)
    assertEquals(false, decoded.isViewOnce)
  }

  @Test
  fun `view once photo and video metadata flag roundtrips via json`() {
    val meta = MediaMetadata(
      fileName = "gizli_foto.jpg",
      mimeType = "image/jpeg",
      sizeBytes = 102400L,
      totalChunks = 1,
      mediaKeyB64 = "xyz789==",
      isViewOnce = true,
    )
    val encoded = Json.encodeToString(meta)
    val decoded = Json.decodeFromString<MediaMetadata>(encoded)
    assertTrue(decoded.isViewOnce)
    assertEquals("gizli_foto.jpg", decoded.fileName)
  }

  @Test
  fun `location payload serialization and slippy tile bounds work accurately`() {
    val payload = LocationPayload(
      latitude = 41.0082,
      longitude = 28.9784,
      address = "Sultanahmet, Fatih, İstanbul",
      accuracyMeters = 12.5f,
      isLive = true,
      liveExpiresAtMillis = 1_800_000_000_000L,
      updatedAtMillis = 1_799_999_100_000L,
      isStopped = false,
    )
    val encoded = Json.encodeToString(payload)
    val decoded = Json.decodeFromString<LocationPayload>(encoded)
    assertEquals(41.0082, decoded.latitude, 1e-6)
    assertEquals(28.9784, decoded.longitude, 1e-6)
    assertEquals("Sultanahmet, Fatih, İstanbul", decoded.address)
    assertTrue(decoded.isLive)

    val (tileX, tileY, frac) = ShanLocationManager.computeSlippyTile(41.0082, 28.9784, zoom = 16)
    val maxTile = (1 shl 16) - 1
    assertTrue(tileX in 0..maxTile)
    assertTrue(tileY in 0..maxTile)
    assertTrue(frac.first in 0.05f..0.95f)
    assertTrue(frac.second in 0.05f..0.95f)
  }

  @Test
  fun `message receipt codec separates user reactions from delivery and read timestamps`() {
    val wire = MessageReceiptCodec.encodeWireReactions(
      userReactions = mapOf("20ss504" to "❤️"),
      deliveredAtMillis = 1_700_000_001_000L,
      readAtMillis = null,
    )
    assertEquals(mapOf("20ss504" to "❤️"), MessageReceiptCodec.extractUserReactions(wire))
    assertEquals(1_700_000_001_000L, MessageReceiptCodec.extractDeliveredAtMillis(wire))
    assertNull(MessageReceiptCodec.extractReadAtMillis(wire))

    val mergedWithReactionAndRead = MessageReceiptCodec.mergeReceipts(
      existingWire = wire + ("20bs230" to "👍"),
      deliveredAtMillis = 1_700_000_002_000L,
      readAtMillis = 1_700_000_005_000L,
    )
    assertEquals(
      mapOf("20ss504" to "❤️", "20bs230" to "👍"),
      MessageReceiptCodec.extractUserReactions(mergedWithReactionAndRead),
    )
    // Original earlier delivered timestamp is preserved, read timestamp is added
    assertEquals(1_700_000_001_000L, MessageReceiptCodec.extractDeliveredAtMillis(mergedWithReactionAndRead))
    assertEquals(1_700_000_005_000L, MessageReceiptCodec.extractReadAtMillis(mergedWithReactionAndRead))
  }
}
