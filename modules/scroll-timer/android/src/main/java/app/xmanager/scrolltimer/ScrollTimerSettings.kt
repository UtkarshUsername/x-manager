package app.xmanager.scrolltimer

import android.content.Context
import android.graphics.Point

internal class ScrollTimerSettings(context: Context) {
  private val prefs = context.getSharedPreferences("scroll_timer", Context.MODE_PRIVATE)
  var enabled: Boolean
    get() = prefs.getBoolean("enabled", false)
    set(value) = prefs.edit().putBoolean("enabled", value).apply()

  var foregroundMode: Boolean
    get() = prefs.getBoolean("foreground_mode", false)
    set(value) = prefs.edit().putBoolean("foreground_mode", value).apply()

  var locked: Boolean
    get() = prefs.getBoolean("locked", false)
    set(value) = prefs.edit().putBoolean("locked", value).apply()

  var overlayOffset: Point
    get() = Point(prefs.getInt("overlay_offset_x", 0), prefs.getInt("overlay_offset_y", 0))
    set(value) = prefs.edit()
      .putInt("overlay_offset_x", value.x)
      .putInt("overlay_offset_y", value.y)
      .apply()

  fun lastSession() = SessionTotals(
    prefs.getLong("last_session_scroll_ms", 0),
    prefs.getLong("last_session_foreground_ms", 0),
  )

  fun storeSession(totals: SessionTotals) {
    prefs.edit()
      .putLong("last_session_scroll_ms", totals.scrollMs)
      .putLong("last_session_foreground_ms", totals.foregroundMs)
      .apply()
  }
}
