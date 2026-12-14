package com.github.k1rakishou.chan.ui.captcha.chan4

import com.github.k1rakishou.model.data.descriptor.ChanDescriptor
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

/**
 * Reusable 4chan captcha challenge pool (TTL > 15s) with work-in-progress answer retention and
 * pre-fetched headless fallback handoff (ported from Chance's `_reusableChallenges`).
 */
class Chan4CaptchaReuseCache {

  data class ReusableEntry(
    val captchaInfo: Chan4CaptchaLayoutViewModel.CaptchaInfo,
    val rawTwisterJson: String?,
    val initialCloudGuess: Chan4CloudCaptchaSolver.CloudCaptchaGuess?,
    val collapsedTaskIndices: Set<Int> = emptySet(),
    val wipTextAnswer: String = "",
    val slideOffset: Int = 0
  ) {
    fun isReusable(minRemainingTtlMs: Long = MIN_REUSABLE_TTL_MS): Boolean {
      return captchaInfo.ttlMillis() > minRemainingTtlMs
    }
  }

  private val entries = ConcurrentHashMap<ChanDescriptor, ReusableEntry>()

  fun put(chanDescriptor: ChanDescriptor, entry: ReusableEntry) {
    if (!entry.isReusable()) {
      entries.remove(chanDescriptor)
      return
    }
    entries[chanDescriptor] = entry
  }

  fun peek(chanDescriptor: ChanDescriptor, minRemainingTtlMs: Long = MIN_REUSABLE_TTL_MS): ReusableEntry? {
    val entry = entries[chanDescriptor] ?: return null
    if (!entry.isReusable(minRemainingTtlMs)) {
      entries.remove(chanDescriptor)
      return null
    }
    return entry
  }

  fun take(chanDescriptor: ChanDescriptor, minRemainingTtlMs: Long = MIN_REUSABLE_TTL_MS): ReusableEntry? {
    val entry = entries.remove(chanDescriptor) ?: return null
    if (!entry.isReusable(minRemainingTtlMs)) {
      return null
    }
    return entry
  }

  fun remove(chanDescriptor: ChanDescriptor) {
    entries.remove(chanDescriptor)
  }

  fun clearExpired() {
    val iterator = entries.entries.iterator()
    while (iterator.hasNext()) {
      val entry = iterator.next()
      if (!entry.value.isReusable()) {
        iterator.remove()
      }
    }
  }

  companion object {
    const val MIN_REUSABLE_TTL_MS = 15_000L
  }
}

/**
 * Tracks recent 4chan spam-filter hits and computes the minimum timestamp at which a newly acquired
 * captcha should be submitted (ported from Chance's `Site4Chan.getCaptchaUsableTime`).
 */
class Chan4SpamFilterDelayTracker {
  @Volatile
  private var lastSpamFilterHitMs: Long = 0L

  fun onSpamFilterTriggered(nowMs: Long = System.currentTimeMillis()) {
    lastSpamFilterHitMs = nowMs
  }

  fun calculateSubmitDelayMs(
    captchaAcquiredAtMs: Long,
    isNoop: Boolean,
    workaroundsEnabled: Boolean,
    nowMs: Long = System.currentTimeMillis(),
    random: Random = Random.Default
  ): Long {
    if (!workaroundsEnabled || isNoop) {
      return 0L
    }

    val recentlySpamFiltered = (nowMs - lastSpamFilterHitMs) < RECENT_SPAM_FILTER_WINDOW_MS
    val targetMinAgeMs = if (recentlySpamFiltered) {
      SPAM_FILTER_MIN_DELAY_MS + random.nextLong(SPAM_FILTER_JITTER_MS)
    } else {
      BASE_MIN_DELAY_MS + random.nextLong(BASE_JITTER_MS)
    }

    val elapsedMs = (nowMs - captchaAcquiredAtMs).coerceAtLeast(0L)
    return (targetMinAgeMs - elapsedMs).coerceAtLeast(0L)
  }

  companion object {
    private const val RECENT_SPAM_FILTER_WINDOW_MS = 30L * 60L * 1000L // 30 min
    private const val BASE_MIN_DELAY_MS = 2_000L
    private const val BASE_JITTER_MS = 1_500L
    private const val SPAM_FILTER_MIN_DELAY_MS = 6_000L
    private const val SPAM_FILTER_JITTER_MS = 3_000L
  }
}
