package app.xmanager.scrolltimer

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent

private const val SECOND_MS = 1_000L

class ScrollTimerService : AccessibilityService() {
  companion object {
    internal var running: ScrollTimerService? = null
      private set
  }

  private val settings by lazy { ScrollTimerSettings(this) }
  private val overlay by lazy {
    TimerOverlay(
      this,
      readOffset = { settings.overlayOffset },
      saveOffset = { settings.overlayOffset = it },
      lock = { setLocked(true) },
      unlock = { setLocked(false) },
    )
  }
  private val power by lazy { getSystemService(PowerManager::class.java)!! }
  private val keyguard by lazy { getSystemService(KeyguardManager::class.java)!! }
  private val focus by lazy { XWindowFocus(this) }
  private val handler = Handler(Looper.getMainLooper())
  private val tick = Runnable { refreshWindow() }
  private var receiverRegistered = false
  private var window: Focus.XWindow? = null
  private var session: ScrollClock? = null

  internal var sawScrollEvents = false
    private set
  internal var overlayFailed = false
    private set

  private val screenReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
      if (intent.action == Intent.ACTION_SCREEN_OFF) endSession() else refreshWindow()
    }
  }

  override fun onServiceConnected() {
    super.onServiceConnected()
    if (!settings.enabled) {
      disableSelf()
      return
    }
    running = this
    if (!receiverRegistered) {
      registerReceiver(screenReceiver, IntentFilter().apply {
        addAction(Intent.ACTION_SCREEN_OFF)
        addAction(Intent.ACTION_SCREEN_ON)
        addAction(Intent.ACTION_USER_PRESENT)
      })
      receiverRegistered = true
    }
    refreshWindow()
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent) {
    if (running !== this) return
    when (event.eventType) {
      AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
      AccessibilityEvent.TYPE_WINDOWS_CHANGED -> refreshWindow()
      AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
        if (event.packageName?.toString() != X_PACKAGE) return
        if (window?.id != event.windowId) refreshWindow()
        if (window?.id != event.windowId || !screenAvailable()) return

        if (settings.locked) return
        val clock = session ?: return
        val now = SystemClock.uptimeMillis()
        sawScrollEvents = true
        val wasScrolling = clock.scrollingFor(now) > 0
        clock.recordScroll(now)
        if (!settings.foregroundMode && !wasScrolling) render(now)
      }
    }
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    if (running === this) {
      overlay.hide()
      refreshWindow()
    }
  }

  override fun onInterrupt() = refreshWindow()

  override fun onUnbind(intent: Intent?): Boolean {
    stop()
    return super.onUnbind(intent)
  }

  override fun onDestroy() {
    stop()
    super.onDestroy()
  }

  internal fun turnOff() {
    stop()
    disableSelf()
  }

  internal fun sessionTotals(now: Long): SessionTotals? = session?.totalsAt(now)

  private fun screenAvailable() = power.isInteractive && !keyguard.isKeyguardLocked

  internal fun refreshWindow() {
    if (running !== this) return
    if (!settings.enabled || !screenAvailable()) {
      endSession()
      return
    }
    val focused = focus.current()
    val now = SystemClock.uptimeMillis()
    if (focused == Focus.OtherApp) {
      endSession(now)
      return
    }
    val next = focused as? Focus.XWindow
    if (next?.id != window?.id) {
      overlay.hide()
      session?.setEligible(now, false)
    }
    window = next
    if (next != null && session == null) session = ScrollClock()
    updateClock(now)
    render(now)
  }

  private fun updateClock(now: Long) {
    session?.setEligible(now, window != null && !settings.locked)
  }

  private fun setLocked(locked: Boolean) {
    val current = window ?: return
    if (running !== this || settings.locked == locked || !screenAvailable() || focus.current() != current) return

    val now = SystemClock.uptimeMillis()
    settings.locked = locked
    updateClock(now)
    render(now)
    if (locked && overlayFailed) {
      settings.locked = false
      updateClock(now)
      render(now)
      overlayFailed = true
    }
  }

  private fun render(now: Long) {
    handler.removeCallbacks(tick)
    val target = window
    val locked = settings.locked
    val clock = session
    if (target == null || clock == null) {
      overlay.hide()
      return
    }

    val foreground = settings.foregroundMode
    val scrollingFor = clock.scrollingFor(now)
    val message = if (locked) {
      "X is locked"
    } else {
      val elapsed = formatTime(clock.totalsAt(now).forMode(foreground) / SECOND_MS)
      when {
        foreground -> "Time in X\n$elapsed"
        scrollingFor > 0 -> "Scrolling\n$elapsed"
        !sawScrollEvents -> "Waiting for scroll\n$elapsed"
        else -> "Scroll paused\n$elapsed"
      }
    }
    overlayFailed = !overlay.show(target.bounds, locked, message)
    val delay = when {
      locked || foreground -> SECOND_MS
      scrollingFor > 0 -> minOf(scrollingFor, SECOND_MS)
      else -> return
    }
    handler.postDelayed(tick, delay)
  }

  private fun endSession(now: Long = SystemClock.uptimeMillis()) {
    session?.let {
      settings.storeSession(it.totalsAt(now))
    }
    session = null
    window = null
    handler.removeCallbacks(tick)
    overlay.hide()
  }

  private fun stop() {
    if (running !== this) return
    endSession()
    running = null
    if (receiverRegistered) {
      unregisterReceiver(screenReceiver)
      receiverRegistered = false
    }
  }
}
