package app.xmanager.scrolltimer

import java.util.Locale

private const val SCROLL_IDLE_MS = 1_200L

internal data class SessionTotals(val scrollMs: Long, val foregroundMs: Long) {
  fun forMode(foreground: Boolean) = if (foreground) foregroundMs else scrollMs
}

internal class ScrollClock {
  private var totals = SessionTotals(0, 0)
  private var eligibleSince: Long? = null
  private var scrollUntil = 0L

  fun setEligible(now: Long, eligible: Boolean) {
    if (eligible == (eligibleSince != null)) return
    totals = totalsAt(now)
    eligibleSince = if (eligible) now else null
    scrollUntil = 0
  }

  fun recordScroll(now: Long) {
    if (eligibleSince == null) return
    totals = totalsAt(now)
    eligibleSince = now
    scrollUntil = now + SCROLL_IDLE_MS
  }

  fun totalsAt(now: Long): SessionTotals {
    val since = eligibleSince ?: return totals
    return SessionTotals(
      scrollMs = totals.scrollMs + (minOf(now, scrollUntil) - since).coerceAtLeast(0),
      foregroundMs = totals.foregroundMs + now - since,
    )
  }

  fun scrollingFor(now: Long) = (scrollUntil - now).coerceAtLeast(0)
}

internal fun formatTime(milliseconds: Long): String {
  val seconds = milliseconds / 1_000
  val hours = seconds / 3_600
  val minutes = seconds / 60 % 60
  val remainder = seconds % 60
  return if (hours == 0L) {
    String.format(Locale.ROOT, "%d:%02d", minutes, remainder)
  } else {
    String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, remainder)
  }
}
