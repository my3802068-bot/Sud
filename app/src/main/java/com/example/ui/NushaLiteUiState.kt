package com.example.ui

import com.example.util.DeviceInfoHelper

const val FACEBOOK_HOME_URL = "https://m.facebook.com/login.php"

data class NushaLiteUiState(
  val isLoading: Boolean = true,
  val progress: Int = 0,
  val canGoBack: Boolean = false,
  val currentUrl: String = FACEBOOK_HOME_URL,
  val isLoggedIn: Boolean = false,
  val loggedInUserName: String? = null,
  val pendingLoginIdentifier: String? = null,
  val deviceName: String = DeviceInfoHelper.getDeviceDisplayName(),
  val hasError: Boolean = false,
  val errorMessage: String? = null,
  val isWelcomeBannerVisible: Boolean = false,
  val welcomeSessionTick: Int = 0,
  val statusBannerMessage: String? = null,
  val hourOfDay: Int = DeviceInfoHelper.currentHourOfDay(),
) {
  val activeIdentityText: String?
    get() =
      if (isLoggedIn) {
        loggedInUserName?.takeIf { it.isNotBlank() }
          ?: pendingLoginIdentifier?.takeIf { it.isNotBlank() }
      } else {
        null
      }
}
