package com.github.k1rakishou.chan.ui.captcha.chan4

import com.github.k1rakishou.v2.ApplicationSettings
import com.github.k1rakishou.v2.KurobaSettings
import com.github.k1rakishou.v2.settings.KurobaBooleanSetting
import com.github.k1rakishou.v2.settings.KurobaStringSetting
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import com.nhaarman.mockitokotlin2.mock
import com.nhaarman.mockitokotlin2.whenever
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Chan4CloudCaptchaSolverTest {

  private lateinit var server: MockWebServer
  private lateinit var kurobaSettings: KurobaSettings
  private lateinit var appSettings: ApplicationSettings
  private lateinit var baseUrlSetting: KurobaStringSetting
  private lateinit var contributeSetting: KurobaBooleanSetting
  private lateinit var solver: Chan4CloudCaptchaSolver

  @Before
  fun setUp() {
    server = MockWebServer()
    server.start()

    kurobaSettings = mock()
    appSettings = mock()
    baseUrlSetting = mock()
    contributeSetting = mock()

    whenever(kurobaSettings.application).thenReturn(appSettings)
    whenever(appSettings.cloudCaptchaSolverBaseUrl).thenReturn(baseUrlSetting)
    whenever(appSettings.contributeCaptchas).thenReturn(contributeSetting)

    runBlocking {
      whenever(baseUrlSetting.read()).thenReturn(server.url("").toString().trimEnd('/'))
      whenever(contributeSetting.read()).thenReturn(true)
    }

    solver = Chan4CloudCaptchaSolver(
      kurobaSettings = kurobaSettings,
      baseOkHttpClient = OkHttpClient()
    )
  }

  @After
  fun tearDown() {
    server.shutdown()
  }

  @Test
  fun `solveTasks sends twister JSON to solve2 without cookies and parses confidence`() = runBlocking {
    server.enqueue(
      MockResponse()
        .setResponseCode(200)
        .addHeader("Chance-Confidence", "1.0")
        .addHeader("Chance-X-Forwarded-For", "203.0.113.5")
        .setBody("021")
    )

    val result = solver.solveTasks("""{"challenge":"abc","tasks":[]}""").unwrap()
    assertEquals("021", result.answer)
    assertEquals(1.0, result.confidence, 0.001)
    assertTrue(result.isConfident)
    assertEquals("203.0.113.5", result.ip)

    val recorded = server.takeRequest()
    assertEquals("/solve2", recorded.path)
    assertEquals("POST", recorded.method)
    assertNull("Solver request must never leak cookies", recorded.getHeader("Cookie"))
    assertEquals("""{"challenge":{"challenge":"abc","tasks":[]}}""", recorded.body.readUtf8())
  }

  @Test
  fun `solveText parses low confidence guess properly`() = runBlocking {
    server.enqueue(
      MockResponse()
        .setResponseCode(200)
        .addHeader("Chance-Confidence", "0.62")
        .setBody("AB12C")
    )

    val pngStub = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)
    val result = solver.solveText(pngStub).unwrap()
    assertEquals("AB12C", result.answer)
    assertEquals(0.62, result.confidence, 0.001)
    assertFalse(result.isConfident)

    val recorded = server.takeRequest()
    assertEquals("/solve", recorded.path)
    assertEquals(pngStub.size.toLong(), recorded.bodySize)
  }

  @Test
  fun `contributeIfEnabledForChallenge posts multipart form to json php`() = runBlocking {
    server.enqueue(MockResponse().setResponseCode(200).setBody("ok"))

    solver.recordPendingContribution(
      challenge = "ch123",
      response = "102",
      rawTwisterJson = """{"challenge":"ch123"}""",
      slide = null
    )
    solver.contributeIfEnabledForChallenge("ch123")

    val recorded = server.takeRequest()
    assertEquals("/json.php", recorded.path)
    val bodyText = recorded.body.readUtf8()
    assertTrue(bodyText.contains("name=\"text\""))
    assertTrue(bodyText.contains("102"))
    assertTrue(bodyText.contains("\"challenge\":{\"challenge\":\"ch123\"}"))
  }
}
