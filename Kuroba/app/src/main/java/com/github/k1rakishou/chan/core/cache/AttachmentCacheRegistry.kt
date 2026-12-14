package com.github.k1rakishou.chan.core.cache

import com.github.k1rakishou.chan.core.manager.ThreadDownloadManager
import com.github.k1rakishou.fsaf.file.RawFile
import com.github.k1rakishou.model.data.descriptor.ChanDescriptor
import com.github.k1rakishou.model.data.post.ChanPostImage
import com.github.k1rakishou.model.data.post.ChanPostImageType
import dagger.Lazy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Reactive attachment cache bus & optimistic local file resolver (ported from Chance's
 * `lib/services/attachment_cache.dart`).
 *
 * Allows thumbnails, MediaViewer, MediaPeekOverlay, and ThreadAttachmentPrefetchManager to react
 * immediately when any attachment is cached on disk.
 */
class AttachmentCacheRegistry(
  private val cacheHandlerLazy: Lazy<CacheHandler>,
  private val threadDownloadManagerLazy: Lazy<ThreadDownloadManager>
) {
  enum class AttachmentCacheStatus {
    Uncached,
    Caching,
    Cached,
    WillNotAutoCache,
    Uncacheable
  }

  data class CacheEvent(
    val url: HttpUrl,
    val status: AttachmentCacheStatus,
    val progress: Float = 0f,
    val file: File? = null
  )

  private val cacheHandler: CacheHandler
    get() = cacheHandlerLazy.get()
  private val threadDownloadManager: ThreadDownloadManager
    get() = threadDownloadManagerLazy.get()

  private val statusCache = ConcurrentHashMap<String, AttachmentCacheStatus>()

  private val _cacheEvents = MutableSharedFlow<CacheEvent>(
    extraBufferCapacity = 512,
    onBufferOverflow = BufferOverflow.DROP_OLDEST
  )
  val cacheEvents: SharedFlow<CacheEvent>
    get() = _cacheEvents.asSharedFlow()

  fun notifyCaching(url: HttpUrl, progress: Float = 0f) {
    statusCache[url.toString()] = AttachmentCacheStatus.Caching
    _cacheEvents.tryEmit(
      CacheEvent(
        url = url,
        status = AttachmentCacheStatus.Caching,
        progress = progress.coerceIn(0f, 1f)
      )
    )
  }

  fun notifyCached(url: HttpUrl, file: File?) {
    statusCache[url.toString()] = AttachmentCacheStatus.Cached
    _cacheEvents.tryEmit(
      CacheEvent(
        url = url,
        status = AttachmentCacheStatus.Cached,
        progress = 1f,
        file = file
      )
    )
  }

  fun notifyUncached(url: HttpUrl) {
    statusCache[url.toString()] = AttachmentCacheStatus.Uncached
    _cacheEvents.tryEmit(
      CacheEvent(
        url = url,
        status = AttachmentCacheStatus.Uncached,
        progress = 0f
      )
    )
  }

  fun isKnownCachedFast(url: HttpUrl): Boolean {
    return statusCache[url.toString()] == AttachmentCacheStatus.Cached
  }

  suspend fun optimisticallyFindFile(
    postImage: ChanPostImage,
    threadDescriptor: ChanDescriptor.ThreadDescriptor? = postImage.ownerPostDescriptor.threadDescriptor()
  ): File? {
    if (!isCacheable(postImage)) {
      return null
    }
    val imageUrl = postImage.imageUrl ?: return null
    return optimisticallyFindFileByUrl(imageUrl, threadDescriptor)
  }

  suspend fun optimisticallyFindFileByUrl(
    imageUrl: HttpUrl,
    threadDescriptor: ChanDescriptor.ThreadDescriptor? = null
  ): File? = withContext(Dispatchers.IO) {
    if (threadDescriptor != null && threadDownloadManager.canUseThreadDownloaderCache(threadDescriptor)) {
      val downloaded = threadDownloadManager.findDownloadedFile(imageUrl, threadDescriptor)
      if (downloaded is RawFile) {
        val rawFile = File(downloaded.getFullPath())
        if (rawFile.exists() && rawFile.length() > 0L) {
          statusCache[imageUrl.toString()] = AttachmentCacheStatus.Cached
          return@withContext rawFile
        }
      }
    }

    val urlString = imageUrl.toString()
    if (cacheHandler.isAlreadyDownloaded(CacheFileType.PostMediaFull, urlString)) {
      val cached = cacheHandler.getCacheFileOrNull(CacheFileType.PostMediaFull, urlString)
      if (cached != null && cached.exists() && cached.length() > 0L) {
        statusCache[urlString] = AttachmentCacheStatus.Cached
        return@withContext cached
      }
    }

    return@withContext null
  }

  fun isCacheable(postImage: ChanPostImage): Boolean {
    if (postImage.imageUrl == null) {
      return false
    }
    return when (postImage.type) {
      ChanPostImageType.STATIC,
      ChanPostImageType.GIF,
      ChanPostImageType.MOVIE -> true
      ChanPostImageType.PDF,
      ChanPostImageType.SWF,
      null -> false
    }
  }
}
