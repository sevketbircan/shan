package com.example.data

import java.util.LinkedHashMap

/**
 * Strictly RAM-only media cache. Decrypted photos, videos, and documents are
 * held exclusively in memory and explicitly zeroed out when evicted or when the
 * session locks (ON_STOP / manual lock). Zero files are ever written to disk.
 */
class InMemoryMediaVault(
  private val maxTotalBytes: Long = 64L * 1024L * 1024L,
) {
  private val lock = Any()
  private val cache = LinkedHashMap<String, ByteArray>(16, 0.75f, true)
  private var currentBytes: Long = 0L

  fun get(messageId: String): ByteArray? = synchronized(lock) {
    cache[messageId]
  }

  fun put(messageId: String, data: ByteArray) = synchronized(lock) {
    val existing = cache.remove(messageId)
    if (existing != null) {
      currentBytes -= existing.size.toLong()
      existing.fill(0)
    }
    cache[messageId] = data
    currentBytes += data.size.toLong()
    trimToBudget()
  }

  fun remove(messageId: String) = synchronized(lock) {
    val removed = cache.remove(messageId)
    if (removed != null) {
      currentBytes -= removed.size.toLong()
      removed.fill(0)
    }
  }

  fun wipeAll() = synchronized(lock) {
    cache.values.forEach { it.fill(0) }
    cache.clear()
    currentBytes = 0L
  }

  private fun trimToBudget() {
    val iterator = cache.entries.iterator()
    while (currentBytes > maxTotalBytes && iterator.hasNext()) {
      val eldest = iterator.next()
      currentBytes -= eldest.value.size.toLong()
      eldest.value.fill(0)
      iterator.remove()
    }
  }
}
