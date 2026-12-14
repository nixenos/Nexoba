package com.github.k1rakishou.chan.features.album

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlin.random.Random

/**
 * LIFO viewport-prioritized media preload scheduler for Album grid (ported from Chance's
 * `lib/pages/attachments.dart` `_AttachmentPreloader`).
 *
 * - Images run in a bounded pool of 3 concurrent workers taking from the tail (LIFO) so freshly
 *   scrolled-in items load first; offscreen items are demoted back to the head with 50% probability
 *   when queue depth > 3.
 * - Videos are serialized behind a single [Mutex] so decoding/downloading never saturates bandwidth.
 */
class AlbumPreloadScheduler<T>(
  private val scope: CoroutineScope,
  private val isVideo: (T) -> Boolean,
  private val isOnscreen: (T) -> Boolean,
  private val preloadAction: suspend (T) -> Unit
) {
  private val queueLock = Mutex()
  private val imageQueue = ArrayDeque<T>()
  private val videoQueue = ArrayDeque<T>()
  private val enqueued = HashSet<T>()

  private val imageSemaphore = Semaphore(IMAGE_POOL_SIZE)
  private val videoMutex = Mutex()
  private var activeWorkers = mutableListOf<Job>()

  fun enqueue(item: T) {
    scope.launch(Dispatchers.Default) {
      val added = queueLock.withLock {
        if (!enqueued.add(item)) {
          return@withLock false
        }
        if (isVideo(item)) {
          videoQueue.addLast(item)
        } else {
          imageQueue.addLast(item)
        }
        true
      }

      if (!added) {
        return@launch
      }

      if (isVideo(item)) {
        launchVideoWorker()
      } else {
        launchImageWorker()
      }
    }
  }

  fun cancelAll() {
    val toCancel = activeWorkers.toList()
    activeWorkers.clear()
    toCancel.forEach { it.cancel() }
    scope.launch(Dispatchers.Default) {
      queueLock.withLock {
        imageQueue.clear()
        videoQueue.clear()
        enqueued.clear()
      }
    }
  }

  private fun launchImageWorker() {
    val job = scope.launch(Dispatchers.IO) {
      imageSemaphore.withPermit {
        while (true) {
          val next = queueLock.withLock {
            if (imageQueue.isEmpty()) {
              return@withLock null
            }
            val candidate = imageQueue.removeLast()
            if (imageQueue.size > IMAGE_POOL_SIZE && !isOnscreen(candidate) && Random.nextBoolean()) {
              imageQueue.addFirst(candidate)
              imageQueue.removeLast()
            } else {
              candidate
            }
          } ?: break

          try {
            preloadAction(next)
          } finally {
            queueLock.withLock { enqueued.remove(next) }
          }
        }
      }
    }
    activeWorkers.add(job)
  }

  private fun launchVideoWorker() {
    val job = scope.launch(Dispatchers.IO) {
      videoMutex.withLock {
        while (true) {
          val next = queueLock.withLock {
            if (videoQueue.isEmpty()) null else videoQueue.removeLast()
          } ?: break

          try {
            preloadAction(next)
          } finally {
            queueLock.withLock { enqueued.remove(next) }
          }
        }
      }
    }
    activeWorkers.add(job)
  }

  companion object {
    private const val IMAGE_POOL_SIZE = 3
  }
}
