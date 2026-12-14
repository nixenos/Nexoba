package com.github.k1rakishou.v2

data class NonBackupableSettingsParameters(
  val applicationMigrationVersion: Int
)

data class ApplicationSettingsParameters(
  val applicationId: String,
  val isTabletProvider: () -> Boolean,
  val isNarrowScreenProvider: () -> Boolean = { false },
  val defaultFilterOrderName: String,
  val isDevBuild: Boolean,
  val isBetaBuild: Boolean,
  val bookmarkGridViewInfo: BookmarkGridViewInfo
) {
  val isTablet: Boolean
    get() = isTabletProvider()

  val isNarrowScreen: Boolean
    get() = isNarrowScreenProvider()

  fun isDevOrBetaBuild(): Boolean = isDevBuild || isBetaBuild

  data class BookmarkGridViewInfo(
    val defaultWidth: Int,
    val minWidth: Int,
    val maxWidth: Int
  )
}