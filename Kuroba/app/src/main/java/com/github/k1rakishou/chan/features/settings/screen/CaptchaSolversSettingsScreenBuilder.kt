package com.github.k1rakishou.chan.features.settings.screen

import android.content.Context
import com.github.k1rakishou.chan.R
import com.github.k1rakishou.chan.core.helper.DialogFactory
import com.github.k1rakishou.chan.features.settings.SettingsScreen
import com.github.k1rakishou.chan.features.settings.setting.SettingUiElement
import com.github.k1rakishou.chan.ui.helper.AppResources
import com.github.k1rakishou.v2.ApplicationSettings
import com.github.k1rakishou.v2.KurobaSettings
import com.github.k1rakishou.v2.parameters.CloudCaptchaSolverConsent
import com.github.k1rakishou.v2.settings.AbstractKurobaSetting

class CaptchaSolversSettingsScreenBuilder(
  private val kurobaSettings: KurobaSettings,
  private val appResources: AppResources
) : SettingsScreenBuilder {

  override suspend fun build(
    context: Context,
    settingActions: SettingActions,
    settingsScreen: SettingsScreen
  ) {
    with(settingsScreen) {
      buildChan4CloudCaptchaGroup()
    }
  }

  private suspend fun SettingsScreen.buildChan4CloudCaptchaGroup() {
    addGroup(
      key = "Chan4CloudCaptchaSolverGroup",
      title = appResources.string(R.string.settings_captcha_solver_chan4_group)
    ) {
      addSetting(
        SettingUiElement.Items(
          title = { appResources.string(R.string.settings_captcha_cloud_solver_mode) },
          description = { appResources.string(R.string.settings_captcha_cloud_solver_mode_description) },
          items = CloudCaptchaSolverConsent.entries.toList(),
          itemNameMapper = { mode ->
            when (mode) {
              CloudCaptchaSolverConsent.Unset -> appResources.string(R.string.settings_captcha_cloud_solver_ask)
              CloudCaptchaSolverConsent.Enabled -> appResources.string(R.string.settings_captcha_cloud_solver_enabled)
              CloudCaptchaSolverConsent.Disabled -> appResources.string(R.string.settings_captcha_cloud_solver_disabled)
            }
          },
          setting = kurobaSettings.application.cloudCaptchaSolverConsent
            as AbstractKurobaSetting<CloudCaptchaSolverConsent, CloudCaptchaSolverConsent>
        )
      )

      addSetting(
        SettingUiElement.Bool(
          title = { appResources.string(R.string.settings_captcha_headless_solve) },
          description = { appResources.string(R.string.settings_captcha_headless_solve_description) },
          setting = kurobaSettings.application.useHeadlessCloudCaptchaSolver
        )
      )

      addSetting(
        SettingUiElement.Input(
          title = { appResources.string(R.string.settings_captcha_cloud_solver_url) },
          description = {
            val current = kurobaSettings.application.cloudCaptchaSolverBaseUrl.read()
              .ifBlank { ApplicationSettings.DEFAULT_CLOUD_CAPTCHA_SOLVER_URL }
            appResources.string(R.string.settings_captcha_cloud_solver_url_description, current)
          },
          dialogInputType = DialogFactory.DialogInputType.String,
          setting = kurobaSettings.application.cloudCaptchaSolverBaseUrl
        )
      )

      addSetting(
        SettingUiElement.Bool(
          title = { appResources.string(R.string.settings_captcha_contribute) },
          description = { appResources.string(R.string.settings_captcha_contribute_description) },
          setting = kurobaSettings.application.contributeCaptchas
        )
      )

      addSetting(
        SettingUiElement.Bool(
          title = { appResources.string(R.string.settings_captcha_spam_filter_workarounds) },
          description = { appResources.string(R.string.settings_captcha_spam_filter_workarounds_description) },
          setting = kurobaSettings.application.useChan4SpamFilterWorkarounds
        )
      )
    }
  }
}
