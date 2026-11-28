package com.example.crypto

import java.math.BigInteger
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.min

object Base64Codec {
  private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
  private val DECODE_TABLE = IntArray(256) { -1 }.apply {
    for (i in ALPHABET.indices) {
      this[ALPHABET[i].code] = i
    }
  }

  fun encode(data: ByteArray): String {
    if (data.isEmpty()) return ""
    val out = StringBuilder(((data.size + 2) / 3) * 4)
    var i = 0
    while (i < data.size) {
      val b0 = data[i].toInt() and 0xFF
      val hasB1 = i + 1 < data.size
      val hasB2 = i + 2 < data.size
      val b1 = if (hasB1) data[i + 1].toInt() and 0xFF else 0
      val b2 = if (hasB2) data[i + 2].toInt() and 0xFF else 0

      out.append(ALPHABET[b0 ushr 2])
      out.append(ALPHABET[((b0 and 0x03) shl 4) or (b1 ushr 4)])
      out.append(if (hasB1) ALPHABET[((b1 and 0x0F) shl 2) or (b2 ushr 6)] else '=')
      out.append(if (hasB2) ALPHABET[b2 and 0x3F] else '=')
      i += 3
    }
    return out.toString()
  }

  fun decode(input: String): ByteArray {
    val clean = input.trim()
    if (clean.isEmpty()) return ByteArray(0)
    require(clean.length % 4 == 0) { "Geçersiz Base64 uzunluğu" }
    val padCount = when {
      clean.endsWith("==") -> 2
      clean.endsWith("=") -> 1
      else -> 0
    }
    val outLen = (clean.length / 4) * 3 - padCount
    val out = ByteArray(outLen)
    var outIdx = 0
    var i = 0
    while (i < clean.length) {
      val c0 = DECODE_TABLE[clean[i].code]
      val c1 = DECODE_TABLE[clean[i + 1].code]
      val c2 = if (clean[i + 2] == '=') 0 else DECODE_TABLE[clean[i + 2].code]
      val c3 = if (clean[i + 3] == '=') 0 else DECODE_TABLE[clean[i + 3].code]
      require(c0 >= 0 && c1 >= 0 && c2 >= 0 && c3 >= 0) { "Geçersiz Base64 karakteri" }
      val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
      if (outIdx < outLen) out[outIdx++] = ((triple ushr 16) and 0xFF).toByte()
      if (outIdx < outLen) out[outIdx++] = ((triple ushr 8) and 0xFF).toByte()
      if (outIdx < outLen) out[outIdx++] = (triple and 0xFF).toByte()
      i += 4
    }
    return out
  }
}

data class AesGcmEnvelope(
  val ciphertextB64: String,
  val ivB64: String,
  val hkdfSaltB64: String,
)

data class AesGcmChunk(
  val ciphertextB64: String,
  val ivB64: String,
)

object ShanCrypto {
  private const val GCM_TAG_BITS = 128
  private const val GCM_IV_BYTES = 12
  private const val HKDF_SALT_BYTES = 32
  private val secureRandom = SecureRandom()

  fun sha256(bytes: ByteArray): ByteArray =
    MessageDigest.getInstance("SHA-256").digest(bytes)

  fun hexToBytes(hex: String): ByteArray {
    require(hex.length % 2 == 0) { "Hex uzunluğu çift olmalı" }
    return ByteArray(hex.length / 2) { idx ->
      hex.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
    }
  }

  fun bytesToHex(bytes: ByteArray): String =
    bytes.joinToString("") { "%02x".format(it) }

  /**
   * Pure RFC 2898 PBKDF2-HMAC-SHA256 using javax.crypto.Mac("HmacSHA256")
   * so it executes identically on minSdk 24+ (avoiding SecretKeyFactory API 26 restriction).
   */
  fun pbkdf2HmacSha256(
    password: ByteArray,
    salt: ByteArray,
    iterations: Int,
    keyLengthBytes: Int,
  ): ByteArray {
    require(iterations > 0 && keyLengthBytes > 0)
    val hashLen = 32
    val blockCount = (keyLengthBytes + hashLen - 1) / hashLen
    val dk = ByteArray(keyLengthBytes)
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(password, "HmacSHA256"))

    val intBuf = ByteArray(4)
    var offset = 0
    for (blockIndex in 1..blockCount) {
      intBuf[0] = (blockIndex ushr 24).toByte()
      intBuf[1] = (blockIndex ushr 16).toByte()
      intBuf[2] = (blockIndex ushr 8).toByte()
      intBuf[3] = blockIndex.toByte()

      mac.reset()
      mac.update(salt)
      mac.update(intBuf)
      var u = mac.doFinal()
      val t = u.copyOf()

      for (iter in 2..iterations) {
        mac.reset()
        u = mac.doFinal(u)
        for (j in t.indices) {
          t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
        }
      }
      val copyLen = min(hashLen, keyLengthBytes - offset)
      System.arraycopy(t, 0, dk, offset, copyLen)
      offset += copyLen
    }
    return dk
  }

  /**
   * Pure RFC 5869 HKDF-SHA256 (Extract + Expand).
   */
  fun hkdfSha256(
    ikm: ByteArray,
    salt: ByteArray,
    info: ByteArray,
    length: Int = 32,
  ): ByteArray {
    val actualSalt = if (salt.isEmpty()) ByteArray(32) else salt
    val extractMac = Mac.getInstance("HmacSHA256")
    extractMac.init(SecretKeySpec(actualSalt, "HmacSHA256"))
    val prk = extractMac.doFinal(ikm)

    val expandMac = Mac.getInstance("HmacSHA256")
    expandMac.init(SecretKeySpec(prk, "HmacSHA256"))

    val out = ByteArray(length)
    var t = ByteArray(0)
    var offset = 0
    var counter = 1
    while (offset < length) {
      expandMac.reset()
      expandMac.update(t)
      expandMac.update(info)
      expandMac.update(counter.toByte())
      t = expandMac.doFinal()
      val copyLen = min(t.size, length - offset)
      System.arraycopy(t, 0, out, offset, copyLen)
      offset += copyLen
      counter++
    }
    prk.fill(0)
    return out
  }

  fun deriveIdentityKeyPair(passwordChars: CharArray, keySaltHex: String): P256Ec.KeyPair {
    val byteBuffer: ByteBuffer = StandardCharsets.UTF_8.encode(CharBuffer.wrap(passwordChars))
    val passwordBytes = ByteArray(byteBuffer.remaining())
    byteBuffer.get(passwordBytes)
    val saltBytes = hexToBytes(keySaltHex)
    val dk = pbkdf2HmacSha256(
      password = passwordBytes,
      salt = saltBytes,
      iterations = 65_536,
      keyLengthBytes = 32,
    )
    return try {
      val scalar = BigInteger(1, dk)
        .mod(P256Ec.N.subtract(BigInteger.ONE))
        .add(BigInteger.ONE)
      P256Ec.keyPairFromScalar(scalar)
    } finally {
      passwordBytes.fill(0)
      dk.fill(0)
    }
  }

  fun deriveMessageKey(
    ecdhSharedSecret: ByteArray,
    hkdfSalt: ByteArray,
    contextId: String,
  ): ByteArray =
    hkdfSha256(
      ikm = ecdhSharedSecret,
      salt = hkdfSalt,
      info = "Shan-E2EE-v1|$contextId".toByteArray(StandardCharsets.UTF_8),
      length = 32,
    )

  fun encryptWithSharedSecret(
    ecdhSharedSecret: ByteArray,
    contextId: String,
    aad: String,
    plaintext: ByteArray,
  ): AesGcmEnvelope {
    val hkdfSalt = ByteArray(HKDF_SALT_BYTES).also { secureRandom.nextBytes(it) }
    val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
    val key = deriveMessageKey(ecdhSharedSecret, hkdfSalt, contextId)
    return try {
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
      cipher.updateAAD(aad.toByteArray(StandardCharsets.UTF_8))
      val ciphertext = cipher.doFinal(plaintext)
      AesGcmEnvelope(
        ciphertextB64 = Base64Codec.encode(ciphertext),
        ivB64 = Base64Codec.encode(iv),
        hkdfSaltB64 = Base64Codec.encode(hkdfSalt),
      )
    } finally {
      key.fill(0)
    }
  }

  fun decryptWithSharedSecret(
    ecdhSharedSecret: ByteArray,
    contextId: String,
    aad: String,
    ciphertextB64: String,
    ivB64: String,
    hkdfSaltB64: String,
  ): ByteArray {
    val ciphertext = Base64Codec.decode(ciphertextB64)
    val iv = Base64Codec.decode(ivB64)
    val hkdfSalt = Base64Codec.decode(hkdfSaltB64)
    val key = deriveMessageKey(ecdhSharedSecret, hkdfSalt, contextId)
    return try {
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
      cipher.updateAAD(aad.toByteArray(StandardCharsets.UTF_8))
      cipher.doFinal(ciphertext)
    } finally {
      key.fill(0)
    }
  }

  fun encryptMediaChunk(
    messageRootKey: ByteArray,
    messageId: String,
    chunkIndex: Int,
    chunkBytes: ByteArray,
  ): AesGcmChunk {
    val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
    val chunkKey = hkdfSha256(
      ikm = messageRootKey,
      salt = iv,
      info = "Shan-Chunk|$messageId|$chunkIndex".toByteArray(StandardCharsets.UTF_8),
      length = 32,
    )
    return try {
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(chunkKey, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
      cipher.updateAAD("$messageId|$chunkIndex".toByteArray(StandardCharsets.UTF_8))
      val encrypted = cipher.doFinal(chunkBytes)
      AesGcmChunk(
        ciphertextB64 = Base64Codec.encode(encrypted),
        ivB64 = Base64Codec.encode(iv),
      )
    } finally {
      chunkKey.fill(0)
    }
  }

  fun decryptMediaChunk(
    messageRootKey: ByteArray,
    messageId: String,
    chunkIndex: Int,
    ciphertextB64: String,
    ivB64: String,
  ): ByteArray {
    val encrypted = Base64Codec.decode(ciphertextB64)
    val iv = Base64Codec.decode(ivB64)
    val chunkKey = hkdfSha256(
      ikm = messageRootKey,
      salt = iv,
      info = "Shan-Chunk|$messageId|$chunkIndex".toByteArray(StandardCharsets.UTF_8),
      length = 32,
    )
    return try {
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(chunkKey, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
      cipher.updateAAD("$messageId|$chunkIndex".toByteArray(StandardCharsets.UTF_8))
      cipher.doFinal(encrypted)
    } finally {
      chunkKey.fill(0)
    }
  }

  fun encryptRawWithKey(
    key32: ByteArray,
    aad: String,
    plaintext: ByteArray,
  ): AesGcmChunk {
    val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key32, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
    cipher.updateAAD(aad.toByteArray(StandardCharsets.UTF_8))
    return AesGcmChunk(
      ciphertextB64 = Base64Codec.encode(cipher.doFinal(plaintext)),
      ivB64 = Base64Codec.encode(iv),
    )
  }

  fun decryptRawWithKey(
    key32: ByteArray,
    aad: String,
    ciphertextB64: String,
    ivB64: String,
  ): ByteArray {
    val iv = Base64Codec.decode(ivB64)
    val ciphertext = Base64Codec.decode(ciphertextB64)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key32, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
    cipher.updateAAD(aad.toByteArray(StandardCharsets.UTF_8))
    return cipher.doFinal(ciphertext)
  }

  fun computeSafetyFingerprint(pubKeyA: ByteArray, pubKeyB: ByteArray): String {
    val hexA = bytesToHex(pubKeyA)
    val hexB = bytesToHex(pubKeyB)
    val ordered = if (hexA <= hexB) pubKeyA + pubKeyB else pubKeyB + pubKeyA
    val digest = sha256(ordered)
    return (0 until 12).joinToString(" ") { idx ->
      val num = ((digest[idx * 2].toInt() and 0xFF) shl 8) or (digest[idx * 2 + 1].toInt() and 0xFF)
      num.toString().padStart(5, '0')
    }
  }
}
