package com.github.k1rakishou.chan.core.manager

import com.github.k1rakishou.chan.core.cache.AttachmentCacheRegistry
import com.github.k1rakishou.chan.core.cache.CacheFileType
import com.github.k1rakishou.chan.core.cache.downloader.ChunkedMediaDownloader
import com.github.k1rakishou.chan.core.cache.downloader.DownloadRequestExtraInfo
import com.github.k1rakishou.chan.core.cache.downloader.FileCacheListener
import com.github.k1rakishou.chan.utils.AppModuleAndroidUtils
import com.github.k1rakishou.common.errorMessageOrClassName
import com.github.k1rakishou.core_logger.Logger
import com.github.k1rakishou.model.data.descriptor.ChanDescriptor
import com.github.k1rakishou.model.data.post.ChanPost
import com.github.k1rakishou.model.data.post.ChanPostImage
import com.github.k1rakishou.v2.KurobaSettings
import dagger.Lazy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/**
 * Thread-wide attachment preloader (ported from Chance's `ThreadPage._cacheAttachments`).
 *
 * Supports automatic preloading on thread load/refresh (`Never` / `Unmetered` / `All`), manual
 * "Preload N (X MB)" trigger, Wi-Fi drop auto-stop, and live progress/cancellation state.
 */
class ThreadAttachmentPrefetchManager(
  private val appScope: CoroutineScope,
  private val kurobaSettings: KurobaSettings,
  private val archivesManagerLazy: Lazy<ArchivesManager>,
  private val chunkedMediaDownloaderLazy: Lazy<ChunkedMediaDownloader>,
  private val attachmentCacheRegistryLazy: Lazy<AttachmentCacheRegistry>,
  private val prefetchStateManagerLazy: Lazy<PrefetchStateManager>
) {
  data class ThreadPrefetchUiState(
    val threadDescriptor: ChanDescriptor.ThreadDescriptor,
    val totalCount: Int = 0,
    val cachedCount: Int = 0,
    val uncachedCount: Int = 0,
    val uncachedBytes: Long = 0L,
    val hasUncertainSize: Boolean = false,
    val isPreloading: Boolean = false
  ) {
    val uncachedMbCeil: Int
      get() = ((uncachedBytes + BYTES_PER_MB - 1L) / BYTES_PER_MB).toInt().coerceAtLeast(0)

    fun formatRemainingLabel(): String {
      if (uncachedBytes <= 0L) {
        return "$uncachedCount"
      }
      val prefix = if (hasUncertainSize) ">" else ""
      return "${prefix}${uncachedMbCeil} MB"
    }
  }

  private val archivesManager: ArchivesManager
    get() = archivesManagerLazy.get()
  private val chunkedMediaDownloader: ChunkedMediaDownloader
    get() = chunkedMediaDownloaderLazy.get()
  private val attachmentCacheRegistry: AttachmentCacheRegistry
    get() = attachmentCacheRegistryLazy.get()
  private val prefetchStateManager: PrefetchStateManager
    get() = prefetchStateManagerLazy.get()

  private val stateFlows = ConcurrentHashMap<ChanDescriptor.ThreadDescriptor, MutableStateFlow<ThreadPrefetchUiState>>()
  private val activeJobs = ConcurrentHashMap<ChanDescriptor.ThreadDescriptor, Job>()

  private val _toastEvents = MutableSharedFlow<String>(
    extraBufferCapacity = 16,
    onBufferOverflow = BufferOverflow.DROP_OLDEST
  )
  val toastEvents: SharedFlow<String>
    get() = _toastEvents.asSharedFlow()

  fun observeState(threadDescriptor: ChanDescriptor.ThreadDescriptor): StateFlow<ThreadPrefetchUiState> {
    return stateFlows.getOrPut(threadDescriptor) {
      MutableStateFlow(ThreadPrefetchUiState(threadDescriptor = threadDescriptor))
    }.asStateFlow()
  }

  fun onThreadPostsUpdated(
    threadDescriptor: ChanDescriptor.ThreadDescriptor,
    posts: List<ChanPost>
  ) {
    appScope.launch(Dispatchers.IO) {
      val candidates = extractCacheableImages(threadDescriptor, posts)
      val snapshot = computeSnapshot(threadDescriptor, candidates, isPreloading = activeJobs[threadDescriptor]?.isActive == true)
      updateState(threadDescriptor, snapshot)

      if (snapshot.uncachedCount > 0 && !snapshot.isPreloading && shouldAutoCacheNow()) {
        startPrefetchInternal(
          threadDescriptor = threadDescriptor,
          posts = posts,
          automatic = true
        )
      }
    }
  }

  fun startManualPrefetch(
    threadDescriptor: ChanDescriptor.ThreadDescriptor,
    posts: List<ChanPost>
  ) {
    startPrefetchInternal(
      threadDescriptor = threadDescriptor,
      posts = posts,
      automatic = false
    )
  }

  fun cancelPrefetch(threadDescriptor: ChanDescriptor.ThreadDescriptor) {
    activeJobs.remove(threadDescriptor)?.cancel()
    stateFlows[threadDescriptor]?.let { flow ->
      flow.value = flow.value.copy(isPreloading = false)
    }
  }

  private fun startPrefetchInternal(
    threadDescriptor: ChanDescriptor.ThreadDescriptor,
    posts: List<ChanPost>,
    automatic: Boolean
  ) {
    if (archivesManager.isSiteArchive(threadDescriptor.siteDescriptor())) {
      return
    }

    if (activeJobs[threadDescriptor]?.isActive == true) {
      return
    }

    val job = appScope.launch(Dispatchers.IO) {
      val candidates = extractCacheableImages(threadDescriptor, posts)
      val maxBytes = kurobaSettings.application.prefetchMaxFileSizeMb.read().toLong() * BYTES_PER_MB

      val uncached = mutableListOf<ChanPostImage>()
      var cachedCount = 0
      for (img in candidates) {
        if (attachmentCacheRegistry.optimisticallyFindFile(img, threadDescriptor) != null) {
          cachedCount++
        } else if (!automatic || img.size <= 0L || img.size <= maxBytes) {
          uncached.add(img)
        }
      }

      if (uncached.isEmpty()) {
        updateState(
          threadDescriptor,
          ThreadPrefetchUiState(
            threadDescriptor = threadDescriptor,
            totalCount = candidates.size,
            cachedCount = cachedCount,
            uncachedCount = 0,
            uncachedBytes = 0L,
            hasUncertainSize = false,
            isPreloading = false
          )
        )
        return@launch
      }

      var remainingUncached = uncached.size
      var remainingBytes = uncached.sumOf { it.size.coerceAtLeast(0L) }
      val hasUncertain = uncached.any { it.size <= 0L }

      updateState(
        threadDescriptor,
        ThreadPrefetchUiState(
          threadDescriptor = threadDescriptor,
          totalCount = candidates.size,
          cachedCount = cachedCount,
          uncachedCount = remainingUncached,
          uncachedBytes = remainingBytes,
          hasUncertainSize = hasUncertain,
          isPreloading = true
        )
      )

      val imageSemaphore = Semaphore(IMAGE_CONCURRENCY)
      val videoSemaphore = Semaphore(VIDEO_CONCURRENCY)

      try {
        for (postImage in uncached) {
          if (!isActive) {
            break
          }

          if (automatic && !shouldAutoCacheNow()) {
            Logger.d(TAG, "Stopping automatic preload for $threadDescriptor (network condition no longer met)")
            _toastEvents.tryEmit("Stopping preload (not on Wi-Fi)")
            break
          }

          val semaphore = if (postImage.isPlayableType()) videoSemaphore else imageSemaphore
          semaphore.withPermit {
            val file = downloadSingle(threadDescriptor, postImage)
            if (file != null) {
              cachedCount++
              remainingUncached = (remainingUncached - 1).coerceAtLeast(0)
              remainingBytes = (remainingBytes - postImage.size.coerceAtLeast(0L)).coerceAtLeast(0L)
              updateState(
                threadDescriptor,
                ThreadPrefetchUiState(
                  threadDescriptor = threadDescriptor,
                  totalCount = candidates.size,
                  cachedCount = cachedCount,
                  uncachedCount = remainingUncached,
                  uncachedBytes = remainingBytes,
                  hasUncertainSize = hasUncertain,
                  isPreloading = true
                )
              )
            }
          }
        }
      } catch (cancel: CancellationException) {
        throw cancel
      } catch (error: Throwable) {
        Logger.e(TAG, "Prefetch loop error for $threadDescriptor: ${error.errorMessageOrClassName()}")
      } finally {
        activeJobs.remove(threadDescriptor)
        stateFlows[threadDescriptor]?.let { flow ->
          flow.value = flow.value.copy(isPreloading = false)
        }
      }
    }

    activeJobs[threadDescriptor] = job
  }

  private suspend fun downloadSingle(
    threadDescriptor: ChanDescriptor.ThreadDescriptor,
    postImage: ChanPostImage
  ): File? {
    val imageUrl = postImage.imageUrl ?: return null

    // Double check cache before enqueuing
    val alreadyCached = attachmentCacheRegistry.optimisticallyFindFile(postImage, threadDescriptor)
    if (alreadyCached != null) {
      return alreadyCached
    }

    val cancelableDownload = chunkedMediaDownloader.enqueueDownloadFileRequest(
      mediaUrl = imageUrl,
      cacheFileType = CacheFileType.PostMediaFull,
      extraInfo = DownloadRequestExtraInfo(isPrefetchDownload = true)
    ) ?: return null

    return suspendCancellableCoroutine { continuation ->
      continuation.invokeOnCancellation {
        cancelableDownload.cancelPrefetch()
      }

      prefetchStateManager.onPrefetchStarted(postImage)
      attachmentCacheRegistry.notifyCaching(imageUrl, 0f)

      cancelableDownload.addCallback(object : FileCacheListener() {
        override fun onProgress(chunkIndex: Int, downloaded: Long, total: Long) {
          val progress = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
          prefetchStateManager.onPrefetchProgress(postImage, progress)
          attachmentCacheRegistry.notifyCaching(imageUrl, progress)
        }

        override fun onSuccess(file: File) {
          prefetchStateManager.onPrefetchCompleted(postImage, success = true)
          attachmentCacheRegistry.notifyCached(imageUrl, file)
          if (continuation.isActive) {
            continuation.resume(file)
          }
        }

        override fun onFail(exception: Exception?) {
          prefetchStateManager.onPrefetchCompleted(postImage, success = false)
          attachmentCacheRegistry.notifyUncached(imageUrl)
          if (continuation.isActive) {
            continuation.resume(null)
          }
        }

        override fun onNotFound() {
          prefetchStateManager.onPrefetchCompleted(postImage, success = false)
          attachmentCacheRegistry.notifyUncached(imageUrl)
          if (continuation.isActive) {
            continuation.resume(null)
          }
        }

        override fun onStop(file: File?) {
          prefetchStateManager.onPrefetchCompleted(postImage, success = file != null)
          if (file != null) {
            attachmentCacheRegistry.notifyCached(imageUrl, file)
          } else {
            attachmentCacheRegistry.notifyUncached(imageUrl)
          }
          if (continuation.isActive) {
            continuation.resume(file)
          }
        }

        override fun onCancel() {
          prefetchStateManager.onPrefetchCompleted(postImage, success = false)
          attachmentCacheRegistry.notifyUncached(imageUrl)
          if (continuation.isActive) {
            continuation.resume(null)
          }
        }
      })
    }
  }

  private fun extractCacheableImages(
    threadDescriptor: ChanDescriptor.ThreadDescriptor,
    posts: List<ChanPost>
  ): List<ChanPostImage> {
    if (archivesManager.isSiteArchive(threadDescriptor.siteDescriptor())) {
      return emptyList()
    }
    val seen = HashSet<String>()
    val result = ArrayList<ChanPostImage>()
    for (post in posts) {
      if (post.isDeleted) {
        continue
      }
      for (img in post.postImages) {
        val url = img.imageUrl?.toString() ?: continue
        if (!attachmentCacheRegistry.isCacheable(img)) {
          continue
        }
        if (seen.add(url)) {
          result.add(img)
        }
      }
    }
    return result
  }

  private suspend fun computeSnapshot(
    threadDescriptor: ChanDescriptor.ThreadDescriptor,
    candidates: List<ChanPostImage>,
    isPreloading: Boolean
  ): ThreadPrefetchUiState {
    var cachedCount = 0
    var uncachedBytes = 0L
    var hasUncertain = false

    for (img in candidates) {
      if (attachmentCacheRegistry.optimisticallyFindFile(img, threadDescriptor) != null) {
        cachedCount++
      } else {
        if (img.size <= 0L) {
          hasUncertain = true
        } else {
          uncachedBytes += img.size
        }
      }
    }

    return ThreadPrefetchUiState(
      threadDescriptor = threadDescriptor,
      totalCount = candidates.size,
      cachedCount = cachedCount,
      uncachedCount = (candidates.size - cachedCount).coerceAtLeast(0),
      uncachedBytes = uncachedBytes,
      hasUncertainSize = hasUncertain,
      isPreloading = isPreloading
    )
  }

  private suspend fun shouldAutoCacheNow(): Boolean {
    val mode = kurobaSettings.application.autoCacheAttachmentsMode.read()
    return AppModuleAndroidUtils.shouldLoadForNetworkType(mode)
  }

  private fun updateState(
    threadDescriptor: ChanDescriptor.ThreadDescriptor,
    state: ThreadPrefetchUiState
  ) {
    stateFlows.getOrPut(threadDescriptor) { MutableStateFlow(state) }.value = state
  }

  companion object {
    private const val TAG = "ThreadAttachmentPrefetchManager"
    private const val BYTES_PER_MB = 1024L * 1024L
    private const val IMAGE_CONCURRENCY = 2
    private const val VIDEO_CONCURRENCY = 1
  }
}
