package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.util.DeviceInfoHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NushaLiteViewModel : ViewModel() {

  private val _uiState = MutableStateFlow(NushaLiteUiState())
  val uiState: StateFlow<NushaLiteUiState> = _uiState.asStateFlow()

  private var welcomeHideJob: Job? = null

  fun triggerEntryWelcomeBanner() {
    welcomeHideJob?.cancel()
    _uiState.update { current ->
      current.copy(
        isWelcomeBannerVisible = true,
        welcomeSessionTick = current.welcomeSessionTick + 1,
        hourOfDay = DeviceInfoHelper.currentHourOfDay(),
      )
    }
    welcomeHideJob =
      viewModelScope.launch {
        delay(1800L)
        _uiState.update { it.copy(isWelcomeBannerVisible = false) }
      }
  }

  fun onPageStarted(url: String?, canGoBack: Boolean) {
    _uiState.update { current ->
      current.copy(
        isLoading = true,
        hasError = false,
        errorMessage = null,
        currentUrl = url ?: current.currentUrl,
        canGoBack = canGoBack,
        hourOfDay = DeviceInfoHelper.currentHourOfDay(),
      )
    }
  }

  fun onProgressChanged(progress: Int) {
    _uiState.update { current ->
      current.copy(
        progress = progress.coerceIn(0, 100),
        isLoading = progress < 100,
      )
    }
  }

  fun onPageFinished(
    url: String?,
    canGoBack: Boolean,
    hasLoginCookie: Boolean,
    extractedUserName: String?,
  ) {
    val cleanName =
      extractedUserName
        ?.trim()
        ?.takeIf {
          it.isNotEmpty() &&
            !it.equals("null", ignoreCase = true) &&
            !it.equals("undefined", ignoreCase = true) &&
            !it.equals("Facebook", ignoreCase = true) &&
            !it.contains("Log in", ignoreCase = true) &&
            !it.contains("Log In", ignoreCase = true) &&
            !it.contains("Sign up", ignoreCase = true)
        }

    _uiState.update { current ->
      val resolvedName =
        if (hasLoginCookie) {
          cleanName ?: current.loggedInUserName ?: current.pendingLoginIdentifier
        } else {
          null
        }
      current.copy(
        isLoading = false,
        progress = 100,
        currentUrl = url ?: current.currentUrl,
        canGoBack = canGoBack,
        isLoggedIn = hasLoginCookie,
        loggedInUserName = resolvedName,
        pendingLoginIdentifier = if (!hasLoginCookie) current.pendingLoginIdentifier else null,
        hourOfDay = DeviceInfoHelper.currentHourOfDay(),
      )
    }
  }

  fun onLoginIdentifierCaptured(identifier: String) {
    val trimmed = identifier.trim()
    if (trimmed.isNotEmpty()) {
      _uiState.update { it.copy(pendingLoginIdentifier = trimmed) }
    }
  }

  fun onReceivedError(description: String?) {
    _uiState.update {
      it.copy(
        isLoading = false,
        hasError = true,
        errorMessage = description,
      )
    }
  }

  fun onReloadTriggered(message: String) {
    _uiState.update {
      it.copy(
        isLoading = true,
        hasError = false,
        errorMessage = null,
        statusBannerMessage = message,
        hourOfDay = DeviceInfoHelper.currentHourOfDay(),
      )
    }
  }

  fun onDataCleared(message: String) {
    _uiState.update {
      it.copy(
        isLoading = true,
        isLoggedIn = false,
        loggedInUserName = null,
        pendingLoginIdentifier = null,
        canGoBack = false,
        hasError = false,
        errorMessage = null,
        currentUrl = FACEBOOK_HOME_URL,
        statusBannerMessage = message,
        hourOfDay = DeviceInfoHelper.currentHourOfDay(),
      )
    }
  }

  fun dismissStatusBanner() {
    _uiState.update { it.copy(statusBannerMessage = null) }
  }
}
