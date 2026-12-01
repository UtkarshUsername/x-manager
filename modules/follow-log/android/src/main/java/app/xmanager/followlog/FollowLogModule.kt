package app.xmanager.followlog

import android.content.Context
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition

private const val POST_SHARED_EVENT = "onPostShared"

class FollowLogModule : Module() {
  private val context: Context
    get() = requireNotNull(appContext.reactContext).applicationContext
  private val postShared: () -> Unit = { sendEvent(POST_SHARED_EVENT) }

  override fun definition() = ModuleDefinition {
    Name("XManagerFollowLog")
    Events(POST_SHARED_EVENT)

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

    OnStartObserving(POST_SHARED_EVENT) { FollowLogStore.addShareListener(postShared) }
    OnStopObserving(POST_SHARED_EVENT) { FollowLogStore.removeShareListener(postShared) }
    OnDestroy { FollowLogStore.removeShareListener(postShared) }
  }
}
