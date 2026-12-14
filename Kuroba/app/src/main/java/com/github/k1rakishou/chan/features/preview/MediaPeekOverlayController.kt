package com.github.k1rakishou.chan.features.preview

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import com.github.k1rakishou.chan.core.cache.AttachmentCacheRegistry
import com.github.k1rakishou.chan.core.cache.CacheFileType
import com.github.k1rakishou.chan.core.cache.downloader.CancelableDownload
import com.github.k1rakishou.chan.core.cache.downloader.ChunkedMediaDownloader
import com.github.k1rakishou.chan.core.cache.downloader.DownloadRequestExtraInfo
import com.github.k1rakishou.chan.core.cache.downloader.FileCacheListener
import com.github.k1rakishou.chan.core.manager.HapticFeedbackManager
import com.github.k1rakishou.chan.utils.AppModuleAndroidUtils.dp
import com.github.k1rakishou.core_logger.Logger
import com.github.k1rakishou.model.data.post.ChanPostImage
import com.github.k1rakishou.v2.KurobaSettings
import com.github.k1rakishou.v2.parameters.ImagePeekingMode
import com.google.android.exoplayer2.ExoPlayer
import com.google.android.exoplayer2.MediaItem
import com.google.android.exoplayer2.Player
import com.google.android.exoplayer2.ui.StyledPlayerView
import dagger.Lazy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.droidsonroids.gif.GifDrawable
import java.io.File
import java.lang.ref.WeakReference

/**
 * Press-and-hold & hardware hover live media peeking overlay (ported from Chance's `HoverPopup` +
 * `PopupAttachment` + `_ScalerBlurrer`).
 *
 * Features:
 * - Instant thumbnail preview upgrading seamlessly to full image, animated GIF, or muted video.
 * - Drag-to-unblur (vertical) & drag-to-zoom (horizontal) with API 31+ hardware [RenderEffect]
 *   blur and API 23–30 frosted scrim fallback.
 * - 30-second soft-cleanup cache so re-peeking the same attachment resumes immediately.
 * - Hardware mouse/stylus cursor-tracking hover preview.
 */
class MediaPeekOverlayController(
  private val appScope: CoroutineScope,
  private val kurobaSettings: KurobaSettings,
  private val attachmentCacheRegistryLazy: Lazy<AttachmentCacheRegistry>,
  private val chunkedMediaDownloaderLazy: Lazy<ChunkedMediaDownloader>,
  private val hapticFeedbackManagerLazy: Lazy<HapticFeedbackManager>
) {
  private val mainHandler = Handler(Looper.getMainLooper())

  private var activeOverlay: FrameLayout? = null
  private var activeContentContainer: FrameLayout? = null
  private var activeScrimOverlay: View? = null
  private var activeHostRoot: WeakReference<ViewGroup>? = null
  private var activePostImage: ChanPostImage? = null
  private var activeLoadJob: Job? = null
  private var activeDownload: CancelableDownload? = null

  // 30-second soft-cleanup retention (matching Chance's HoverPopup valueLifetime)
  private var cachedUrl: String? = null
  private var cachedFile: File? = null
  private var cachedPlayer: ExoPlayer? = null
  private var softCleanupJob: Job? = null

  fun isPeeking(): Boolean = activeOverlay != null

  fun showPeek(
    anchorView: View,
    postImage: ChanPostImage,
    mode: ImagePeekingMode,
    floatingHover: Boolean = false,
    cursorX: Float = 0f,
    cursorY: Float = 0f
  ) {
    if (mode == ImagePeekingMode.Disabled && !floatingHover) {
      return
    }
    val activity = findActivity(anchorView.context) ?: return
    val contentRoot = activity.findViewById<ViewGroup>(android.R.id.content) ?: return

    dismissImmediate(keepSoftCache = true)
    softCleanupJob?.cancel()

    val overlay = FrameLayout(activity).apply {
      isClickable = false
      isFocusable = false
      setBackgroundColor(if (floatingHover) Color.TRANSPARENT else Color.argb(150, 0, 0, 0))
    }

    val contentContainer = FrameLayout(activity).apply {
      val paddingPx = dp(24f)
      layoutParams = if (floatingHover) {
        val maxW = (contentRoot.width * 0.45f).toInt().coerceAtLeast(dp(200f))
        val maxH = (contentRoot.height * 0.65f).toInt().coerceAtLeast(dp(200f))
        FrameLayout.LayoutParams(maxW, maxH).apply {
          gravity = Gravity.TOP or Gravity.START
          val gap = dp(30f)
          leftMargin = if (cursorX > contentRoot.width / 2f) {
            (cursorX - maxW - gap).toInt().coerceAtLeast(0)
          } else {
            (cursorX + gap).toInt().coerceAtMost((contentRoot.width - maxW).coerceAtLeast(0))
          }
          topMargin = ((cursorY / contentRoot.height.coerceAtLeast(1)) * (contentRoot.height - maxH))
            .toInt()
            .coerceIn(0, (contentRoot.height - maxH).coerceAtLeast(0))
        }
      } else {
        FrameLayout.LayoutParams(
          ViewGroup.LayoutParams.MATCH_PARENT,
          ViewGroup.LayoutParams.MATCH_PARENT
        ).apply {
          setMargins(paddingPx, paddingPx, paddingPx, paddingPx)
          gravity = Gravity.CENTER
        }
      }
    }

    val scrimView = View(activity).apply {
      setBackgroundColor(Color.argb(0, 18, 18, 18))
      layoutParams = FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT
      )
    }

    val imageView = ImageView(activity).apply {
      scaleType = ImageView.ScaleType.FIT_CENTER
      layoutParams = FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT
      )
    }

    contentContainer.addView(imageView)
    contentContainer.addView(scrimView)
    overlay.addView(contentContainer)
    contentRoot.addView(
      overlay,
      ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    )

    activeOverlay = overlay
    activeContentContainer = contentContainer
    activeScrimOverlay = scrimView
    activeHostRoot = WeakReference(contentRoot)
    activePostImage = postImage

    if (!floatingHover) {
      hapticFeedbackManagerLazy.get().tap()
      applyTransform(PeekGestureMath.initialTransform(mode))
    }

    loadMediaIntoPeek(activity, contentContainer, imageView, postImage)
  }

  fun updatePeekDrag(
    mode: ImagePeekingMode,
    touchStartX: Float,
    touchStartY: Float,
    currentX: Float,
    currentY: Float
  ) {
    val root = activeHostRoot?.get() ?: return
    val transform = PeekGestureMath.computeMoveTransform(
      mode = mode,
      touchStartX = touchStartX,
      touchStartY = touchStartY,
      currentX = currentX,
      currentY = currentY,
      windowWidthPx = root.width.toFloat(),
      windowHeightPx = root.height.toFloat(),
      maxShortestSidePx = dp(400f).toFloat()
    )
    applyTransform(transform)
  }

  fun updateHoverPosition(cursorX: Float, cursorY: Float) {
    val root = activeHostRoot?.get() ?: return
    val container = activeContentContainer ?: return
    val lp = container.layoutParams as? FrameLayout.LayoutParams ?: return
    val gap = dp(30f)
    lp.leftMargin = if (cursorX > root.width / 2f) {
      (cursorX - lp.width - gap).toInt().coerceAtLeast(0)
    } else {
      (cursorX + gap).toInt().coerceAtMost((root.width - lp.width).coerceAtLeast(0))
    }
    lp.topMargin = ((cursorY / root.height.coerceAtLeast(1)) * (root.height - lp.height))
      .toInt()
      .coerceIn(0, (root.height - lp.height).coerceAtLeast(0))
    container.layoutParams = lp
  }

  fun dismissPeek(withHaptic: Boolean = true) {
    if (activeOverlay == null) {
      return
    }
    if (withHaptic) {
      hapticFeedbackManagerLazy.get().tap()
    }
    dismissImmediate(keepSoftCache = true)
    scheduleSoftCleanup()
  }

  fun forceCleanup() {
    dismissImmediate(keepSoftCache = false)
  }

  private fun applyTransform(transform: PeekGestureMath.PeekTransform) {
    val container = activeContentContainer ?: return
    container.scaleX = transform.scale
    container.scaleY = transform.scale

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      if (transform.blurRadiusDp > 0.2f) {
        val blurPx = dp(transform.blurRadiusDp).toFloat().coerceAtLeast(1f)
        container.setRenderEffect(
          RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.DECAL)
        )
      } else {
        container.setRenderEffect(null)
      }
      activeScrimOverlay?.setBackgroundColor(Color.TRANSPARENT)
    } else {
      // Smooth pre-Android 12 obscured scrim fallback proportional to blur ratio
      val alpha = ((transform.blurRadiusDp / PeekGestureMath.INITIAL_BLUR_DP).coerceIn(0f, 1f) * 235f).toInt()
      activeScrimOverlay?.setBackgroundColor(Color.argb(alpha, 16, 16, 16))
    }
  }

  private fun loadMediaIntoPeek(
    activity: Activity,
    container: FrameLayout,
    imageView: ImageView,
    postImage: ChanPostImage
  ) {
    val imageUrl = postImage.imageUrl ?: return
    val urlStr = imageUrl.toString()

    // Reuse 30s soft-cached player or file if peeking the same attachment again
    if (cachedUrl == urlStr && cachedFile?.exists() == true) {
      bindLocalFile(activity, container, imageView, postImage, cachedFile!!)
      return
    }

    activeLoadJob = appScope.launch(Dispatchers.IO) {
      val registry = attachmentCacheRegistryLazy.get()
      val existing = registry.optimisticallyFindFile(postImage)
      if (existing != null) {
        withContext(Dispatchers.Main) {
          if (activePostImage == postImage) {
            cachedUrl = urlStr
            cachedFile = existing
            bindLocalFile(activity, container, imageView, postImage, existing)
          }
        }
        return@launch
      }

      // Download full attachment into shared CacheHandler(PostMediaFull)
      val cancelable = chunkedMediaDownloaderLazy.get().enqueueDownloadFileRequest(
        mediaUrl = imageUrl,
        cacheFileType = CacheFileType.PostMediaFull,
        extraInfo = DownloadRequestExtraInfo(isPrefetchDownload = false)
      ) ?: return@launch

      activeDownload = cancelable
      cancelable.addCallback(object : FileCacheListener() {
        override fun onSuccess(file: File) {
          registry.notifyCached(imageUrl, file)
          mainHandler.post {
            if (activePostImage == postImage) {
              cachedUrl = urlStr
              cachedFile = file
              bindLocalFile(activity, container, imageView, postImage, file)
            }
          }
        }

        override fun onFail(exception: Exception?) {
          Logger.d(TAG, "Peek download failed for $urlStr: ${exception?.message}")
        }
      })
    }
  }

  private fun bindLocalFile(
    activity: Activity,
    container: FrameLayout,
    imageView: ImageView,
    postImage: ChanPostImage,
    file: File
  ) {
    when {
      postImage.isPlayableType() -> {
        val player = (if (cachedUrl == postImage.imageUrl?.toString()) cachedPlayer else null)
          ?: ExoPlayer.Builder(activity.applicationContext).build().also { newPlayer ->
            cachedPlayer?.release()
            cachedPlayer = newPlayer
            newPlayer.volume = 0f // Muted peek playback (matching Chance)
            newPlayer.repeatMode = Player.REPEAT_MODE_ALL
            newPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            newPlayer.prepare()
          }
        player.playWhenReady = true
        player.play()

        val playerView = StyledPlayerView(activity).apply {
          useController = false
          this.player = player
          layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
          )
        }
        imageView.visibility = View.GONE
        container.addView(playerView, 0)
      }
      postImage.type == com.github.k1rakishou.model.data.post.ChanPostImageType.GIF -> {
        try {
          imageView.setImageDrawable(GifDrawable(file))
        } catch (_: Throwable) {
          decodeAndBindBitmap(imageView, file)
        }
      }
      else -> {
        decodeAndBindBitmap(imageView, file)
      }
    }
  }

  private fun decodeAndBindBitmap(imageView: ImageView, file: File) {
    appScope.launch(Dispatchers.IO) {
      val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(file.absolutePath, opts)
      val maxDim = 2048
      var sample = 1
      while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
        sample *= 2
      }
      val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
      val bmp = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
      if (bmp != null) {
        withContext(Dispatchers.Main) {
          imageView.setImageBitmap(bmp)
        }
      }
    }
  }

  private fun dismissImmediate(keepSoftCache: Boolean) {
    activeLoadJob?.cancel()
    activeLoadJob = null
    activeDownload?.cancel()
    activeDownload = null

    cachedPlayer?.pause()

    activeOverlay?.let { overlay ->
      (overlay.parent as? ViewGroup)?.removeView(overlay)
    }
    activeOverlay = null
    activeContentContainer = null
    activeScrimOverlay = null
    activeHostRoot = null
    activePostImage = null

    if (!keepSoftCache) {
      softCleanupJob?.cancel()
      softCleanupJob = null
      cachedPlayer?.release()
      cachedPlayer = null
      cachedUrl = null
      cachedFile = null
    }
  }

  private fun scheduleSoftCleanup() {
    softCleanupJob?.cancel()
    softCleanupJob = appScope.launch(Dispatchers.Main) {
      delay(SOFT_CLEANUP_LIFETIME_MS)
      if (activeOverlay == null) {
        cachedPlayer?.release()
        cachedPlayer = null
        cachedUrl = null
        cachedFile = null
      }
    }
  }

  fun attachToThumbnailView(
    view: View,
    postImageProvider: () -> ChanPostImage?
  ) {
    val touchSlop = ViewConfiguration.get(view.context).scaledTouchSlop
    val peekDelayMs = ViewConfiguration.getLongPressTimeout().toLong().coerceIn(350L, 500L)

    var downX = 0f
    var downY = 0f
    var peekingThisGesture = false
    var pendingPeekRunnable: Runnable? = null

    fun cancelPendingAndDismissIfPeeking(v: View) {
      pendingPeekRunnable?.let { mainHandler.removeCallbacks(it) }
      pendingPeekRunnable = null
      if (peekingThisGesture) {
        peekingThisGesture = false
        v.parent?.requestDisallowInterceptTouchEvent(false)
        dismissPeek(withHaptic = false)
      }
    }

    view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
      override fun onViewAttachedToWindow(v: View) = Unit
      override fun onViewDetachedFromWindow(v: View) {
        cancelPendingAndDismissIfPeeking(v)
      }
    })

    view.setOnTouchListener { v, event ->
      val mode = kurobaSettings.application.imagePeekingMode.readBlocking()
      if (mode == ImagePeekingMode.Disabled) {
        cancelPendingAndDismissIfPeeking(v)
        return@setOnTouchListener false
      }

      if (!v.isClickable && !v.isLongClickable) {
        cancelPendingAndDismissIfPeeking(v)
        return@setOnTouchListener false
      }

      val postImage = postImageProvider() ?: return@setOnTouchListener false

      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          downX = event.rawX
          downY = event.rawY
          peekingThisGesture = false

          pendingPeekRunnable?.let { mainHandler.removeCallbacks(it) }
          val runnable = Runnable {
            if (!v.isAttachedToWindow || !v.hasWindowFocus()) {
              return@Runnable
            }
            peekingThisGesture = true
            v.parent?.requestDisallowInterceptTouchEvent(true)
            showPeek(
              anchorView = v,
              postImage = postImage,
              mode = mode,
              floatingHover = false
            )
          }
          pendingPeekRunnable = runnable
          mainHandler.postDelayed(runnable, peekDelayMs)
          false
        }
        MotionEvent.ACTION_MOVE -> {
          if (peekingThisGesture) {
            updatePeekDrag(
              mode = mode,
              touchStartX = downX,
              touchStartY = downY,
              currentX = event.rawX,
              currentY = event.rawY
            )
            true
          } else {
            val moved = kotlin.math.hypot(event.rawX - downX, event.rawY - downY)
            if (moved > touchSlop) {
              pendingPeekRunnable?.let { mainHandler.removeCallbacks(it) }
              pendingPeekRunnable = null
            }
            false
          }
        }
        MotionEvent.ACTION_UP,
        MotionEvent.ACTION_CANCEL -> {
          pendingPeekRunnable?.let { mainHandler.removeCallbacks(it) }
          pendingPeekRunnable = null
          if (peekingThisGesture) {
            peekingThisGesture = false
            v.parent?.requestDisallowInterceptTouchEvent(false)
            dismissPeek(withHaptic = true)
            true
          } else {
            false
          }
        }
        else -> false
      }
    }

    var hoverRunnable: Runnable? = null
    view.setOnHoverListener { v, event ->
      val postImage = postImageProvider() ?: return@setOnHoverListener false
      when (event.actionMasked) {
        MotionEvent.ACTION_HOVER_ENTER -> {
          hoverRunnable?.let { mainHandler.removeCallbacks(it) }
          val delayMs = kurobaSettings.application.hoverPopupDelayMs.readBlocking().toLong()
          val r = Runnable {
            showPeek(
              anchorView = v,
              postImage = postImage,
              mode = ImagePeekingMode.UltraUnsafe,
              floatingHover = true,
              cursorX = event.rawX,
              cursorY = event.rawY
            )
          }
          hoverRunnable = r
          if (delayMs <= 0L) {
            r.run()
          } else {
            mainHandler.postDelayed(r, delayMs)
          }
          false
        }
        MotionEvent.ACTION_HOVER_MOVE -> {
          if (isPeeking()) {
            updateHoverPosition(event.rawX, event.rawY)
          }
          false
        }
        MotionEvent.ACTION_HOVER_EXIT -> {
          hoverRunnable?.let { mainHandler.removeCallbacks(it) }
          hoverRunnable = null
          dismissPeek(withHaptic = false)
          false
        }
        else -> false
      }
    }
  }

  private fun findActivity(context: Context): Activity? {
    var current: Context? = context
    while (current is ContextWrapper) {
      if (current is Activity) {
        return current
      }
      current = current.baseContext
    }
    return null
  }

  companion object {
    private const val TAG = "MediaPeekOverlayController"
    private const val SOFT_CLEANUP_LIFETIME_MS = 30_000L
  }
}
