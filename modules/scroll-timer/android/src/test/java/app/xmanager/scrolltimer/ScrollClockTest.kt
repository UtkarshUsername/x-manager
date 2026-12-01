package app.xmanager.scrolltimer

import org.junit.Assert.assertEquals
import org.junit.Test

class ScrollClockTest {
  @Test
  fun readingStopsScrollTimeWithinTheSession() {
    val session = ScrollClock()
    session.setEligible(2_000, true)
    session.recordScroll(2_000)
    session.recordScroll(2_700)

    assertEquals(SessionTotals(1_900, 5_000), session.totalsAt(7_000))
    assertEquals(0L, session.scrollingFor(7_000))
  }

  @Test
  fun transientPauseKeepsTimeAndStopsCountingUntilXReturns() {
    val session = ScrollClock()
    session.setEligible(2_000, true)
    session.recordScroll(2_000)
    session.setEligible(2_800, false)
    session.setEligible(8_000, true)

    assertEquals(SessionTotals(800, 800), session.totalsAt(8_000))
    assertEquals(0L, session.scrollingFor(8_000))

    session.recordScroll(8_500)
    session.setEligible(9_000, false)
    assertEquals(SessionTotals(1_300, 1_800), session.totalsAt(12_000))
  }

  @Test
  fun readingBothTotalsDuringASessionDoesNotInterruptScrolling() {
    val session = ScrollClock()
    session.setEligible(2_000, true)
    session.recordScroll(2_100)
    assertEquals(SessionTotals(400, 500), session.totalsAt(2_500))
    assertEquals(800L, session.scrollingFor(2_500))

    session.recordScroll(4_000)
    assertEquals(SessionTotals(1_500, 2_300), session.totalsAt(4_300))
    session.setEligible(4_400, false)

    assertEquals(SessionTotals(1_600, 2_400), session.totalsAt(9_000))
  }
}
