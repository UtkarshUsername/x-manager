package app.xmanager.scrolltimer

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityWindowInfo

internal const val X_PACKAGE = "com.twitter.android"

internal sealed interface Focus {
  data class XWindow(val id: Int, val bounds: Rect) : Focus
  data object Transient : Focus
  data object OtherApp : Focus
}

internal class XWindowFocus(private val service: AccessibilityService) {
  private val shareSheetPackages by lazy {
    val resolved = service.packageManager.resolveActivity(Intent(Intent.ACTION_CHOOSER), PackageManager.MATCH_DEFAULT_ONLY)
    setOf("android", "com.android.intentresolver", "com.google.android.intentresolver", resolved?.activityInfo?.packageName)
  }

  @Suppress("DEPRECATION")
  fun current(): Focus {
    val visible = service.windows
    try {
      val focused = visible.firstOrNull { it.isFocused && it.type != AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY }
        ?: return Focus.Transient
      if (focused.type != AccessibilityWindowInfo.TYPE_APPLICATION) return Focus.Transient
      if (Build.VERSION.SDK_INT >= 26 && focused.isInPictureInPictureMode) return Focus.OtherApp
      val root = (if (Build.VERSION.SDK_INT >= 33) focused.getRoot(0) else focused.root) ?: return Focus.Transient
      // Read the window owner only. Feed nodes, text and scroll contents are never traversed.
      val owner = try {
        root.packageName?.toString()
      } finally {
        if (Build.VERSION.SDK_INT < 33) root.recycle()
      }
      if (owner == null || owner in shareSheetPackages) return Focus.Transient
      if (owner != X_PACKAGE) return Focus.OtherApp
      val bounds = Rect().also(focused::getBoundsInScreen)
      if (bounds.isEmpty) return Focus.Transient
      // On older Android the overlay uses the system's full app frame.
      if (Build.VERSION.SDK_INT < 30 && visible.any {
          it.type == AccessibilityWindowInfo.TYPE_APPLICATION &&
            it.id != focused.id &&
            !bounds.contains(Rect().also(it::getBoundsInScreen))
        }) return Focus.Transient
      return Focus.XWindow(focused.id, bounds)
    } finally {
      if (Build.VERSION.SDK_INT < 33) visible.forEach { it.recycle() }
    }
  }
}
