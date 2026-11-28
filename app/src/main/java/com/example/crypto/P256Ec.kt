package com.example.crypto

import java.math.BigInteger
import java.security.SecureRandom

/**
 * Pure Kotlin NIST P-256 (secp256r1) elliptic curve implementation using BigInteger
 * and Jacobian projective coordinates. Uses pure BigInteger math without JCA EC parameter APIs
 * for deterministic behavior across Android API 24+ and JVM test environments.
 */
object P256Ec {

  val P: BigInteger =
    BigInteger("ffffffff00000001000000000000000000000000ffffffffffffffffffffffff", 16)
  val A: BigInteger = P.subtract(BigInteger.valueOf(3))
  val B: BigInteger =
    BigInteger("5ac635d8aa3a93e7b3ebbd55769886bc651d06b0cc53b0f63bce3c3e27d2604b", 16)
  val N: BigInteger =
    BigInteger("ffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632551", 16)
  val GX: BigInteger =
    BigInteger("6b17d1f2e12c4247f8bce6e563a440f277037d812deb33a0f4a13945d898c296", 16)
  val GY: BigInteger =
    BigInteger("4fe342e2fe1a7f9b8ee7eb4a7c0f9e162bce33576b315ececbb6406837bf51f5", 16)

  private val TWO = BigInteger.valueOf(2)
  private val THREE = BigInteger.valueOf(3)
  private val FOUR = BigInteger.valueOf(4)
  private val EIGHT = BigInteger.valueOf(8)

  val G = AffinePoint(GX, GY)

  data class AffinePoint(val x: BigInteger, val y: BigInteger) {
    fun toUncompressedBytes(): ByteArray {
      val out = ByteArray(65)
      out[0] = 0x04
      val xBytes = toFixed32(x)
      val yBytes = toFixed32(y)
      System.arraycopy(xBytes, 0, out, 1, 32)
      System.arraycopy(yBytes, 0, out, 33, 32)
      return out
    }
  }

  private data class JacobianPoint(
    val x: BigInteger,
    val y: BigInteger,
    val z: BigInteger,
  ) {
    val isInfinity: Boolean
      get() = z.signum() == 0
  }

  class KeyPair(
    val privateScalar: BigInteger,
    val publicPoint: AffinePoint,
  ) {
    val publicKeyBytes: ByteArray
      get() = publicPoint.toUncompressedBytes()

    fun wipe(): ByteArray = ByteArray(0)
  }

  private val INFINITY = JacobianPoint(BigInteger.ZERO, BigInteger.ONE, BigInteger.ZERO)

  fun generateEphemeralKeyPair(random: SecureRandom = SecureRandom()): KeyPair {
    val nMinusOne = N.subtract(BigInteger.ONE)
    var d: BigInteger
    do {
      val raw = ByteArray(32)
      random.nextBytes(raw)
      d = BigInteger(1, raw).mod(nMinusOne).add(BigInteger.ONE)
    } while (d.signum() <= 0 || d >= N)
    val pub = scalarMultiply(d, G)
    return KeyPair(d, pub)
  }

  fun keyPairFromScalar(scalar: BigInteger): KeyPair {
    require(scalar > BigInteger.ZERO && scalar < N) { "Scalar out of P-256 range" }
    return KeyPair(scalar, scalarMultiply(scalar, G))
  }

  fun decodeAndValidatePublicKey(bytes: ByteArray): AffinePoint {
    require(bytes.size == 65 && bytes[0] == 0x04.toByte()) {
      "Geçersiz P-256 açık anahtar formatı"
    }
    val x = BigInteger(1, bytes.copyOfRange(1, 33))
    val y = BigInteger(1, bytes.copyOfRange(33, 65))
    require(x >= BigInteger.ZERO && x < P && y >= BigInteger.ZERO && y < P) {
      "Açık anahtar koordinatları alan dışında"
    }
    // Verify y^2 == x^3 + ax + b (mod p)
    val lhs = y.multiply(y).mod(P)
    val rhs = x.modPow(THREE, P).add(A.multiply(x)).add(B).mod(P)
    require(lhs == rhs) { "Açık anahtar P-256 eğrisi üzerinde değil" }
    return AffinePoint(x, y)
  }

  fun computeSharedSecret(privateScalar: BigInteger, peerPublicKeyBytes: ByteArray): ByteArray {
    require(privateScalar > BigInteger.ZERO && privateScalar < N) { "Geçersiz özel anahtar" }
    val peerPoint = decodeAndValidatePublicKey(peerPublicKeyBytes)
    val sharedPoint = scalarMultiply(privateScalar, peerPoint)
    return toFixed32(sharedPoint.x)
  }

  fun scalarMultiply(k: BigInteger, point: AffinePoint): AffinePoint {
    require(k.signum() > 0) { "Skaler pozitif olmalı" }
    var result = INFINITY
    var addend = JacobianPoint(point.x, point.y, BigInteger.ONE)
    var scalar = k
    while (scalar.signum() > 0) {
      if (scalar.testBit(0)) {
        result = addJacobian(result, addend)
      }
      addend = doubleJacobian(addend)
      scalar = scalar.shiftRight(1)
    }
    return toAffine(result)
  }

  private fun doubleJacobian(pt: JacobianPoint): JacobianPoint {
    if (pt.isInfinity || pt.y.signum() == 0) return INFINITY
    val x1 = pt.x
    val y1 = pt.y
    val z1 = pt.z

    val y1Sq = y1.multiply(y1).mod(P)
    val s = FOUR.multiply(x1).multiply(y1Sq).mod(P)
    // Because a = -3 mod p: m = 3*(x1 - z1^2)*(x1 + z1^2)
    val z1Sq = z1.multiply(z1).mod(P)
    val m = THREE.multiply(x1.subtract(z1Sq)).multiply(x1.add(z1Sq)).mod(P)

    val x3 = m.multiply(m).subtract(TWO.multiply(s)).mod(P)
    val y1Fourth = y1Sq.multiply(y1Sq).mod(P)
    val y3 = m.multiply(s.subtract(x3)).subtract(EIGHT.multiply(y1Fourth)).mod(P)
    val z3 = TWO.multiply(y1).multiply(z1).mod(P)
    return JacobianPoint(x3, y3, z3)
  }

  private fun addJacobian(p1: JacobianPoint, p2: JacobianPoint): JacobianPoint {
    if (p1.isInfinity) return p2
    if (p2.isInfinity) return p1

    val z1Sq = p1.z.multiply(p1.z).mod(P)
    val z2Sq = p2.z.multiply(p2.z).mod(P)
    val u1 = p1.x.multiply(z2Sq).mod(P)
    val u2 = p2.x.multiply(z1Sq).mod(P)
    val s1 = p1.y.multiply(p2.z).multiply(z2Sq).mod(P)
    val s2 = p2.y.multiply(p1.z).multiply(z1Sq).mod(P)

    if (u1 == u2) {
      return if (s1 != s2) INFINITY else doubleJacobian(p1)
    }

    val h = u2.subtract(u1).mod(P)
    val r = s2.subtract(s1).mod(P)
    val hSq = h.multiply(h).mod(P)
    val hCu = hSq.multiply(h).mod(P)
    val v = u1.multiply(hSq).mod(P)

    val x3 = r.multiply(r).subtract(hCu).subtract(TWO.multiply(v)).mod(P)
    val y3 = r.multiply(v.subtract(x3)).subtract(s1.multiply(hCu)).mod(P)
    val z3 = h.multiply(p1.z).multiply(p2.z).mod(P)
    return JacobianPoint(x3, y3, z3)
  }

  private fun toAffine(pt: JacobianPoint): AffinePoint {
    require(!pt.isInfinity) { "Sonsuzluk noktası elde edildi" }
    val zInv = pt.z.modInverse(P)
    val zInv2 = zInv.multiply(zInv).mod(P)
    val zInv3 = zInv2.multiply(zInv).mod(P)
    val x = pt.x.multiply(zInv2).mod(P)
    val y = pt.y.multiply(zInv3).mod(P)
    return AffinePoint(x, y)
  }

  fun toFixed32(value: BigInteger): ByteArray {
    val raw = value.toByteArray()
    val out = ByteArray(32)
    if (raw.size >= 32) {
      System.arraycopy(raw, raw.size - 32, out, 0, 32)
    } else {
      System.arraycopy(raw, 0, out, 32 - raw.size, raw.size)
    }
    return out
  }
}
