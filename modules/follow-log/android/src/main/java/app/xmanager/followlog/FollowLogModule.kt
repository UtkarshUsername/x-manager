package app.xmanager.followlog

import android.content.Context
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

class FollowLogModule : Module() {
  private val context: Context
    get() = requireNotNull(appContext.reactContext).applicationContext
  private val postsChanged: () -> Unit = { sendEvent("onPostsChanged") }

  override fun definition() = ModuleDefinition {
    Name("XManagerFollowLog")
    Events("onPostsChanged")

    AsyncFunction("listPosts") {
      FollowLogStore.list(context).map { post ->
        mapOf(
          "id" to post.id,
          "handle" to post.handle,
          "url" to post.url,
          "savedAt" to post.savedAt.toDouble(),
        )
      }
    }

    AsyncFunction("removePost") { id: String ->
      FollowLogStore.remove(context, id)
    }

    OnStartObserving("onPostsChanged") { FollowLogStore.addListener(postsChanged) }
    OnStopObserving("onPostsChanged") { FollowLogStore.removeListener(postsChanged) }
    OnDestroy { FollowLogStore.removeListener(postsChanged) }
  }
}
