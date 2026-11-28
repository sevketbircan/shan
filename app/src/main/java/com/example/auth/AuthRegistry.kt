package com.example.auth

import com.example.crypto.Base64Codec
import com.example.crypto.P256Ec
import com.example.crypto.ShanCrypto
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

data class AccountProfile(
  val userCode: String,
  val secretAlias: String,
  val peerCode: String,
  val loginSaltHex: String,
  val loginHashHex: String,
  val keySaltHex: String,
  val fallbackPublicKeyB64: String,
)

class ActiveSession(
  val userCode: String,
  val selfAlias: String,
  val peerCode: String,
  val identityKeyPair: P256Ec.KeyPair,
  val fallbackPeerPublicKeyBytes: ByteArray,
) {
  @Volatile
  var sharedSecret: ByteArray = P256Ec.computeSharedSecret(
    identityKeyPair.privateScalar,
    fallbackPeerPublicKeyBytes,
  )
    private set

  @Volatile
  var peerPublicKeyBytes: ByteArray = fallbackPeerPublicKeyBytes
    private set

  fun updatePeerPublicKey(newPubB64: String) {
    val decoded = Base64Codec.decode(newPubB64)
    val recomputed = P256Ec.computeSharedSecret(identityKeyPair.privateScalar, decoded)
    peerPublicKeyBytes = decoded
    sharedSecret.fill(0)
    sharedSecret = recomputed
  }

  fun safetyFingerprint(): String =
    ShanCrypto.computeSafetyFingerprint(identityKeyPair.publicKeyBytes, peerPublicKeyBytes)

  fun wipe() {
    sharedSecret.fill(0)
  }
}

object AuthRegistry {
  private val accounts: Map<String, AccountProfile> = mapOf(
    "20ss504" to AccountProfile(
      userCode = "20ss504",
      secretAlias = "Aslı",
      peerCode = "20bs230",
      loginSaltHex = "6450582bb2ea143e575ca7ed29997228",
      loginHashHex = "2ebd58fbbb304d1f5ab34e2a9983c50a54007db7963660ece4cebeb7e6d7b7f7",
      keySaltHex = "a7d1e84b92c03f5184d6e2a190bc37f4",
      fallbackPublicKeyB64 = "BPQ7iHnGF/bCv/bBUcvGARBHfsEu1XeKYZoaS3eYV5ci3aS+LJTt3jlHjnmPSWonqJJ+add1q1YXKogHtmzWLpY=",
    ),
    "20bs230" to AccountProfile(
      userCode = "20bs230",
      secretAlias = "Şevket",
      peerCode = "20ss504",
      loginSaltHex = "8138bfeff731434c141043c043f6a263",
      loginHashHex = "78fdfcdc6b7364d83711a9096a391d0badc57a2ff4e5ee495a647c4633a5b30a",
      keySaltHex = "3e8c5b19d4720a6f91e3c5b782da4901",
      fallbackPublicKeyB64 = "BLe7ujs1JgG5O9G3+3QApfm/OOP5lkMunGtHOYv4emTjvGpnVL/W0yBvroR+dkdjPEUpoux4KYhbGDu8pm3+1qU=",
    ),
  )

  fun prefixSuggestions(input: String): List<String> {
    val trimmed = input.trim().lowercase()
    if (trimmed.length < 2) return emptyList()
    return accounts.keys.filter { it.startsWith(trimmed) && it != trimmed }
  }

  fun authenticate(userCodeInput: String, passwordChars: CharArray): ActiveSession? {
    val code = userCodeInput.trim().lowercase()
    val profile = accounts[code] ?: return null
    val peerProfile = accounts[profile.peerCode] ?: return null

    val passwordString = String(passwordChars)
    val payload = "${profile.loginSaltHex}:$code:$passwordString"
      .toByteArray(StandardCharsets.UTF_8)
    val computedHash = ShanCrypto.sha256(payload)
    payload.fill(0)
    val expectedHash = ShanCrypto.hexToBytes(profile.loginHashHex)

    if (!MessageDigest.isEqual(computedHash, expectedHash)) {
      return null
    }

    val keyPair = ShanCrypto.deriveIdentityKeyPair(passwordChars, profile.keySaltHex)
    val fallbackPeerPub = Base64Codec.decode(peerProfile.fallbackPublicKeyB64)
    return ActiveSession(
      userCode = profile.userCode,
      selfAlias = profile.secretAlias,
      peerCode = profile.peerCode,
      identityKeyPair = keyPair,
      fallbackPeerPublicKeyBytes = fallbackPeerPub,
    )
  }
}
