package com.github.k1rakishou.chan.features.settings.screen

import android.content.Context
import com.github.k1rakishou.chan.R
import com.github.k1rakishou.chan.features.settings.SettingsScreen
import com.github.k1rakishou.chan.features.settings.setting.SettingUiElement
import com.github.k1rakishou.chan.ui.helper.AppResources
import com.github.k1rakishou.v2.KurobaSettings
import com.github.k1rakishou.v2.parameters.ImagePeekingMode
import com.github.k1rakishou.v2.parameters.NetworkContentAutoLoadMode
import com.github.k1rakishou.v2.settings.AbstractKurobaSetting

class MediaSettingsScreenBuilder(
  private val kurobaSettings: KurobaSettings,
  private val appResources: AppResources,
) : SettingsScreenBuilder {

  override suspend fun build(
    context: Context,
    settingActions: SettingActions,
    settingsScreen: SettingsScreen
  ) {
    with(settingsScreen) {
      buildLoadingSettingsGroup()
      buildPreviewAndPreloadSettingsGroup()
      buildMiscSettingsGroup()
    }
  }

  private suspend fun SettingsScreen.buildLoadingSettingsGroup() {
    addGroup(
      key = "loading",
      title = appResources.string(R.string.settings_group_media_loading)
    ) {
      addSetting(
        SettingUiElement.Items(
          title = { appResources.string(R.string.setting_image_auto_load) },
          items = NetworkContentAutoLoadMode.entries,
          itemNameMapper = { loadMode ->
            when (loadMode) {
              NetworkContentAutoLoadMode.All -> appResources.string(R.string.setting_image_auto_load_all)
              NetworkContentAutoLoadMode.Unmetered -> appResources.string(R.string.setting_image_auto_load_unmetered)
              NetworkContentAutoLoadMode.None -> appResources.string(R.string.setting_image_auto_load_none)
            }
          },
          setting = kurobaSettings.application.imageAutoLoadNetwork
            as AbstractKurobaSetting<NetworkContentAutoLoadMode, NetworkContentAutoLoadMode>
        )
      )

      addSetting(
        SettingUiElement.Items(
          title = { appResources.string(R.string.setting_video_auto_load) },
          items = NetworkContentAutoLoadMode.entries,
          itemNameMapper = { loadMode ->
            when (loadMode) {
              NetworkContentAutoLoadMode.All -> appResources.string(R.string.setting_image_auto_load_all)
              NetworkContentAutoLoadMode.Unmetered -> appResources.string(R.string.setting_image_auto_load_unmetered)
              NetworkContentAutoLoadMode.None -> appResources.string(R.string.setting_image_auto_load_none)
            }
          },
          setting = kurobaSettings.application.videoAutoLoadNetwork
            as AbstractKurobaSetting<NetworkContentAutoLoadMode, NetworkContentAutoLoadMode>
        )
      )
    }
  }

  private suspend fun SettingsScreen.buildPreviewAndPreloadSettingsGroup() {
    addGroup(
      key = "nexoba_preview_preload",
      title = appResources.string(R.string.settings_nexoba_preview_prefetch_group)
    ) {
      addSetting(
        SettingUiElement.Items(
          title = { appResources.string(R.string.settings_image_peeking_mode) },
          description = { appResources.string(R.string.settings_image_peeking_mode_description) },
          items = ImagePeekingMode.entries,
          itemNameMapper = { mode ->
            when (mode) {
              ImagePeekingMode.Disabled -> appResources.string(R.string.settings_image_peeking_disabled)
              ImagePeekingMode.Standard -> appResources.string(R.string.settings_image_peeking_standard)
              ImagePeekingMode.Unsafe -> appResources.string(R.string.settings_image_peeking_unsafe)
              ImagePeekingMode.UltraUnsafe -> appResources.string(R.string.settings_image_peeking_ultra_unsafe)
            }
          },
          setting = kurobaSettings.application.imagePeekingMode
            as AbstractKurobaSetting<ImagePeekingMode, ImagePeekingMode>
        )
      )

      addSetting(
        SettingUiElement.Items(
          title = { appResources.string(R.string.settings_auto_cache_attachments) },
          description = { appResources.string(R.string.settings_auto_cache_attachments_description) },
          items = NetworkContentAutoLoadMode.entries,
          itemNameMapper = { loadMode ->
            when (loadMode) {
              NetworkContentAutoLoadMode.All -> appResources.string(R.string.setting_image_auto_load_all)
              NetworkContentAutoLoadMode.Unmetered -> appResources.string(R.string.setting_image_auto_load_unmetered)
              NetworkContentAutoLoadMode.None -> appResources.string(R.string.setting_image_auto_load_none)
            }
          },
          setting = kurobaSettings.application.autoCacheAttachmentsMode
            as AbstractKurobaSetting<NetworkContentAutoLoadMode, NetworkContentAutoLoadMode>
        )
      )

      addSetting(
        SettingUiElement.Items(
          title = { appResources.string(R.string.settings_full_quality_thumbnails) },
          description = { appResources.string(R.string.settings_full_quality_thumbnails_description) },
          items = NetworkContentAutoLoadMode.entries,
          itemNameMapper = { loadMode ->
            when (loadMode) {
              NetworkContentAutoLoadMode.All -> appResources.string(R.string.setting_image_auto_load_all)
              NetworkContentAutoLoadMode.Unmetered -> appResources.string(R.string.setting_image_auto_load_unmetered)
              NetworkContentAutoLoadMode.None -> appResources.string(R.string.setting_image_auto_load_none)
            }
          },
          setting = kurobaSettings.application.fullQualityThumbnailsMode
            as AbstractKurobaSetting<NetworkContentAutoLoadMode, NetworkContentAutoLoadMode>
        )
      )

      addSetting(
        SettingUiElement.Bool(
          title = { appResources.string(R.string.settings_always_autoload_tapped) },
          description = { appResources.string(R.string.settings_always_autoload_tapped_description) },
          setting = kurobaSettings.application.alwaysAutoloadTappedAttachment
        )
      )

      addSetting(
        SettingUiElement.Range(
          title = { appResources.string(R.string.settings_prefetch_max_file_size) },
          description = {
            val mb = kurobaSettings.application.prefetchMaxFileSizeMb.read()
            appResources.string(R.string.settings_prefetch_max_file_size_description, mb)
          },
          currentValue = { "${kurobaSettings.application.prefetchMaxFileSizeMb.read()} MB" },
          setting = kurobaSettings.application.prefetchMaxFileSizeMb
        )
      )
    }
  }

  private suspend fun SettingsScreen.buildMiscSettingsGroup() {
    addGroup(
      key = "misc",
      title = appResources.string(R.string.settings_group_misc)
    ) {
      addSetting(
        SettingUiElement.Link(
          composeKey = "alwaysRandomizePickedFilesNames",
          enabled = false,
          title = { appResources.string(R.string.setting_always_randomize_picked_files_names) },
          description = { "Setting was moved into the reply layout settings (three dot menu)" },
          deprecated = true,
          callback = {}
        )
      )
    }
  }
}