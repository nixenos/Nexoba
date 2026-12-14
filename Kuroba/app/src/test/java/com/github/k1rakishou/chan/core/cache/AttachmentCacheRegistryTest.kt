package com.github.k1rakishou.chan.core.cache

import com.github.k1rakishou.chan.core.manager.ThreadDownloadManager
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import dagger.Lazy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AttachmentCacheRegistryTest {

  @get:Rule
  val tempFolder = TemporaryFolder()

  @Test
  fun `notifyCached updates fast cache state and emits reactive event`() = runBlocking {
    val cacheHandler = mock<CacheHandler>()
    val threadDownloadManager = mock<ThreadDownloadManager>()
    val registry = AttachmentCacheRegistry(
      cacheHandlerLazy = Lazy { cacheHandler },
      threadDownloadManagerLazy = Lazy { threadDownloadManager }
    )

    val url = "https://i.4cdn.org/g/123456.jpg".toHttpUrl()
    val file = tempFolder.newFile("cached.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }

    assertFalse(registry.isKnownCachedFast(url))

    var received: AttachmentCacheRegistry.CacheEvent? = null
    val collector = launch {
      received = registry.cacheEvents.first()
    }
    kotlinx.coroutines.yield()

    registry.notifyCached(url, file)
    collector.join()

    assertTrue(registry.isKnownCachedFast(url))
    assertNotNull(received)
    assertEquals(url, received!!.url)
    assertEquals(AttachmentCacheRegistry.AttachmentCacheStatus.Cached, received!!.status)
    assertEquals(file, received!!.file)
  }

  @Test
  fun `optimisticallyFindFileByUrl reads completed file from CacheHandler PostMediaFull`() = runBlocking {
    val cacheHandler = mock<CacheHandler>()
    val threadDownloadManager = mock<ThreadDownloadManager>()
    val url = "https://i.4cdn.org/g/999999.webm".toHttpUrl()
    val file = tempFolder.newFile("video.cache").apply { writeBytes(byteArrayOf(0x1A, 0x45, 0xDF.toByte())) }

    whenever(cacheHandler.isAlreadyDownloaded(CacheFileType.PostMediaFull, url.toString())).thenReturn(true)
    whenever(cacheHandler.getCacheFileOrNull(CacheFileType.PostMediaFull, url.toString())).thenReturn(file)

    val registry = AttachmentCacheRegistry(
      cacheHandlerLazy = Lazy { cacheHandler },
      threadDownloadManagerLazy = Lazy { threadDownloadManager }
    )

    val found = registry.optimisticallyFindFileByUrl(url)
    assertEquals(file, found)
    assertTrue(registry.isKnownCachedFast(url))
  }
}
