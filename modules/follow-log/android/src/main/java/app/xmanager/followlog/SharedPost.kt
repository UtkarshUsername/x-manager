package app.xmanager.followlog

internal sealed interface ShareResult {
  enum class Rejected : ShareResult { MISSING_HANDLE, UNSUPPORTED, AMBIGUOUS }
}

internal data class SharedPost(val id: String, val handle: String) : ShareResult {
  val url: String get() = "https://x.com/$handle/status/$id"
}

private val urlPattern = Regex("""(?i)\bhttps?://[^\s\p{Z}\uFEFF<>"'…]+""")
private val postPattern = Regex(
  """(?i)https?://(?:www\.|mobile\.|m\.)?(?:x\.com|twitter\.com)/(?:i/(?:web/)?|([a-z0-9_]{1,15})/)status/([1-9]\d{0,19})(?:/(?:photo|video)/\d+)?/?(?:[?#].*)?""",
)

internal fun parseShare(text: String): ShareResult {
  var post: SharedPost? = null
  var statusId: String? = null

  for (url in urlPattern.findAll(text)) {
    val link = url.value.trimEnd { it in ")]}.,;:!?" }
    val match = postPattern.matchEntire(link) ?: continue
    val id = match.groupValues[2]
    if (statusId != null && statusId != id) return ShareResult.Rejected.AMBIGUOUS
    statusId = id
    val handle = match.groups[1]?.value?.takeUnless { it.equals("i", ignoreCase = true) } ?: continue

    if (post == null) {
      post = SharedPost(id, handle)
    } else if (!post.handle.equals(handle, ignoreCase = true)) {
      return ShareResult.Rejected.AMBIGUOUS
    }
  }

  return post ?: if (statusId == null) ShareResult.Rejected.UNSUPPORTED else ShareResult.Rejected.MISSING_HANDLE
}
