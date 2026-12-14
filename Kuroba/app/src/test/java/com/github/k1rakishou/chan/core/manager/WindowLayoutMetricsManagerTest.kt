package com.github.k1rakishou.chan.core.manager

import com.github.k1rakishou.v2.parameters.LayoutMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowLayoutMetricsManagerTest {

  @Test
  fun `standard phone portrait uses Slide mode and is narrow`() {
    val snapshot = WindowLayoutMetricsManager.computeSnapshot(
      widthPx = 1080,
      heightPx = 2400,
      density = 2.625f // ~411x914dp
    )

    assertFalse(snapshot.isTabletSize)
    assertTrue(snapshot.isNarrowScreen)
    assertEquals(LayoutMode.Slide, WindowLayoutMetricsManager.resolveEffectiveLayoutMode(LayoutMode.Auto, snapshot))
    // Manual Split collapses safely to Slide on narrow screens (< 520dp)
    assertEquals(LayoutMode.Slide, WindowLayoutMetricsManager.resolveEffectiveLayoutMode(LayoutMode.Split, snapshot))
    assertEquals(LayoutMode.Phone, WindowLayoutMetricsManager.resolveEffectiveLayoutMode(LayoutMode.Phone, snapshot))
  }

  @Test
  fun `standard phone landscape does NOT trigger Split mode because height is under 480dp`() {
    val snapshot = WindowLayoutMetricsManager.computeSnapshot(
      widthPx = 2400,
      heightPx = 1080,
      density = 2.625f // ~914x411dp
    )

    assertFalse(snapshot.isTabletSize)
    assertFalse(snapshot.isNarrowScreen)
    assertEquals(LayoutMode.Slide, WindowLayoutMetricsManager.resolveEffectiveLayoutMode(LayoutMode.Auto, snapshot))
    // Manual Split is allowed because width >= 520dp
    assertEquals(LayoutMode.Split, WindowLayoutMetricsManager.resolveEffectiveLayoutMode(LayoutMode.Split, snapshot))
  }

  @Test
  fun `Pixel Fold cover screen uses Slide mode and unfolded inner screen uses Split mode`() {
    val coverSnapshot = WindowLayoutMetricsManager.computeSnapshot(
      widthPx = 1080,
      heightPx = 2092,
      density = 3.0f // 360x697dp
    )
    assertFalse(coverSnapshot.isTabletSize)
    assertTrue(coverSnapshot.isNarrowScreen)
    assertEquals(LayoutMode.Slide, WindowLayoutMetricsManager.resolveEffectiveLayoutMode(LayoutMode.Auto, coverSnapshot))
    assertEquals(LayoutMode.Slide, WindowLayoutMetricsManager.resolveEffectiveLayoutMode(LayoutMode.Split, coverSnapshot))

    val unfoldedSnapshot = WindowLayoutMetricsManager.computeSnapshot(
      widthPx = 2208,
      heightPx = 1840,
      density = 2.625f // ~841x701dp
    )
    assertTrue(unfoldedSnapshot.isTabletSize)
    assertFalse(unfoldedSnapshot.isNarrowScreen)
    assertEquals(LayoutMode.Split, WindowLayoutMetricsManager.resolveEffectiveLayoutMode(LayoutMode.Auto, unfoldedSnapshot))
    assertEquals(LayoutMode.Split, WindowLayoutMetricsManager.resolveEffectiveLayoutMode(LayoutMode.Split, unfoldedSnapshot))
    // Explicit Slide/Phone override stays respected even unfolded
    assertEquals(LayoutMode.Slide, WindowLayoutMetricsManager.resolveEffectiveLayoutMode(LayoutMode.Slide, unfoldedSnapshot))
    assertEquals(LayoutMode.Phone, WindowLayoutMetricsManager.resolveEffectiveLayoutMode(LayoutMode.Phone, unfoldedSnapshot))
  }

  @Test
  fun `multi-window half of unfolded foldable collapses cleanly to Slide mode`() {
    val halfWindowSnapshot = WindowLayoutMetricsManager.computeSnapshot(
      widthPx = 1104,
      heightPx = 1840,
      density = 2.625f // ~420x701dp
    )

    assertFalse(halfWindowSnapshot.isTabletSize)
    assertTrue(halfWindowSnapshot.isNarrowScreen)
    assertEquals(LayoutMode.Slide, WindowLayoutMetricsManager.resolveEffectiveLayoutMode(LayoutMode.Auto, halfWindowSnapshot))
    assertEquals(LayoutMode.Slide, WindowLayoutMetricsManager.resolveEffectiveLayoutMode(LayoutMode.Split, halfWindowSnapshot))
  }

  @Test
  fun `tablet portrait and landscape use Split mode`() {
    val tabletPortrait = WindowLayoutMetricsManager.computeSnapshot(
      widthPx = 1600,
      heightPx = 2560,
      density = 2.0f // 800x1280dp
    )
    assertTrue(tabletPortrait.isTabletSize)
    assertEquals(LayoutMode.Split, WindowLayoutMetricsManager.resolveEffectiveLayoutMode(LayoutMode.Auto, tabletPortrait))

    val tabletLandscape = WindowLayoutMetricsManager.computeSnapshot(
      widthPx = 2560,
      heightPx = 1600,
      density = 2.0f // 1280x800dp
    )
    assertTrue(tabletLandscape.isTabletSize)
    assertEquals(LayoutMode.Split, WindowLayoutMetricsManager.resolveEffectiveLayoutMode(LayoutMode.Auto, tabletLandscape))
  }
}
