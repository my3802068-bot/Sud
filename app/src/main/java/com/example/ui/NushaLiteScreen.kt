package com.example.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.webkit.CookieManager
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import java.util.Locale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import kotlinx.coroutines.delay

@Composable
fun NushaLiteScreen(
  viewModel: NushaLiteViewModel,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var webViewKey by remember { mutableIntStateOf(0) }

  val statusClearedText = stringResource(R.string.status_data_cleared)
  val statusReloadingText = stringResource(R.string.status_reloading)

  // Trigger the dynamic bottom welcome banner every time the user enters the app
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_START) {
        viewModel.triggerEntryWelcomeBanner()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(uiState.statusBannerMessage) {
    if (uiState.statusBannerMessage != null) {
      delay(2000)
      viewModel.dismissStatusBanner()
    }
  }

  BackHandler(enabled = true) {
    val web = webViewRef
    if (web != null && web.canGoBack()) {
      web.goBack()
    } else {
      (context as? Activity)?.finish()
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.navigationBars,
    topBar = {
      TopControlBar(
        canGoBack = uiState.canGoBack,
        isLoading = uiState.isLoading,
        progress = uiState.progress,
        onGoBack = { webViewRef?.takeIf { it.canGoBack() }?.goBack() },
        onLoadUrl = { url -> webViewRef?.loadUrl(url) },
        onClearData = {
          val web = webViewRef
          if (web != null) {
            clearAllFacebookWebData(web) {
              viewModel.onDataCleared(statusClearedText)
            }
          }
        },
        onReload = {
          viewModel.onReloadTriggered(statusReloadingText)
          webViewRef?.reload()
        },
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      key(webViewKey) {
        FacebookWebView(
          modifier = Modifier.fillMaxSize(),
          onWebViewReady = { web -> webViewRef = web },
          onPageStarted = viewModel::onPageStarted,
          onProgressChanged = viewModel::onProgressChanged,
          onPageFinished = viewModel::onPageFinished,
          onLoginIdentifierCaptured = viewModel::onLoginIdentifierCaptured,
          onReceivedError = viewModel::onReceivedError,
          onRendererCrash = {
            webViewRef = null
            webViewKey += 1
          },
        )
      }

      // Offline / Error / Blank-Page Recovery Overlay
      if (uiState.hasError) {
        ErrorOverlayCard(
          errorMessage = uiState.errorMessage,
          onReloadClick = {
            viewModel.onReloadTriggered(statusReloadingText)
            webViewRef?.loadUrl(uiState.currentUrl)
          },
          onClearDataAndRetry = {
            val web = webViewRef
            if (web != null) {
              clearAllFacebookWebData(web) {
                viewModel.onDataCleared(statusClearedText)
              }
            } else {
              viewModel.onDataCleared(statusClearedText)
              webViewKey += 1
            }
          },
          onLoadUrl = { url ->
            viewModel.onReloadTriggered(statusReloadingText)
            webViewRef?.loadUrl(url)
          },
          modifier = Modifier.align(Alignment.Center).padding(24.dp),
        )
      }

      // Transient feedback pill (e.g. Data Cleared / Reloading)
      AnimatedVisibility(
        visible = uiState.statusBannerMessage != null && !uiState.isWelcomeBannerVisible,
        enter = fadeIn(tween(180)) + slideInVertically { it / 2 },
        exit = fadeOut(tween(180)) + slideOutVertically { it / 2 },
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
      ) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(999.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          tonalElevation = 6.dp,
        ) {
          Text(
            text = uiState.statusBannerMessage.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
          )
        }
      }

      // Clean, Non-Boxy Staggered Dynamic Bottom Welcome Banner
      AnimatedVisibility(
        visible = uiState.isWelcomeBannerVisible,
        enter =
          slideInVertically(
            animationSpec =
              spring(
                dampingRatio = 0.8f,
                stiffness = Spring.StiffnessMediumLow,
              ),
          ) { it } + fadeIn(tween(220)),
        exit =
          slideOutVertically(animationSpec = tween(260)) { it } +
            fadeOut(animationSpec = tween(200)),
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .padding(horizontal = 14.dp, vertical = 14.dp),
      ) {
        key(uiState.welcomeSessionTick) {
          DynamicWelcomeBottomBanner(uiState = uiState)
        }
      }
    }
  }
}

@Composable
private fun TopControlBar(
  canGoBack: Boolean,
  isLoading: Boolean,
  progress: Int,
  onGoBack: () -> Unit,
  onLoadUrl: (String) -> Unit,
  onClearData: () -> Unit,
  onReload: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showUidDialog by remember { mutableStateOf(false) }

  if (showUidDialog) {
    UidCookiesDialog(onDismiss = { showUidDialog = false })
  }

  Surface(
    modifier = modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 3.dp,
  ) {
    Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (canGoBack) {
          IconButton(
            onClick = onGoBack,
            modifier = Modifier.size(38.dp).testTag("back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.action_go_back),
              tint = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(20.dp),
            )
          }
        } else {
          Box(
            modifier =
              Modifier
                .padding(start = 2.dp)
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "f",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Black,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }

        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )

        // 1. Compact UID & Cookies Button
        IconButton(
          onClick = { showUidDialog = true },
          modifier = Modifier.size(36.dp).testTag("uid_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.VerifiedUser,
            contentDescription = "UID & Cookies",
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(18.dp),
          )
        }

        // 2. Compact Reload Button
        IconButton(
          onClick = onReload,
          modifier = Modifier.size(36.dp).testTag("reload_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = "Reload",
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(18.dp),
          )
        }

        // 3. Compact Clear Data Button
        IconButton(
          onClick = onClearData,
          modifier = Modifier.size(36.dp).testTag("clear_data_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.DeleteSweep,
            contentDescription = "Clear Data",
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      if (isLoading) {
        LinearProgressIndicator(
          progress = { (progress / 100f).coerceIn(0.08f, 1f) },
          modifier = Modifier.fillMaxWidth().height(2.dp),
          color = MaterialTheme.colorScheme.primary,
          trackColor = MaterialTheme.colorScheme.surface,
        )
      } else {
        HorizontalDivider(
          thickness = 0.8.dp,
          color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
        )
      }
    }
  }
}

@Composable
private fun UidCookiesDialog(
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val clipboardManager = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
  var copyMessage by remember { mutableStateOf<String?>(null) }

  val cookieManager = CookieManager.getInstance()
  val domains = listOf("https://m.facebook.com", "https://www.facebook.com", "https://facebook.com")
  val cookies = domains.map { cookieManager.getCookie(it) }.filterNot { it.isNullOrBlank() }.joinToString("; ")

  val userIdMatch = Regex("""c_user=([^;]+)""").find(cookies)
  val uid = userIdMatch?.groupValues?.getOrNull(1)?.trim() ?: "Not Logged In"

  androidx.compose.material3.AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(20.dp),
    title = {
      Text("Facebook UID & Cookies", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Logged-In UID:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
          OutlinedButton(
            onClick = {
              clipboardManager.setPrimaryClip(android.content.ClipData.newPlainText("Facebook UID", uid))
              copyMessage = "UID Copied to Clipboard!"
            },
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            modifier = Modifier.height(32.dp)
          ) {
            Text("Copy UID", style = MaterialTheme.typography.labelSmall)
          }
        }
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = uid,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(10.dp)
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Active Cookies:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
          OutlinedButton(
            onClick = {
              clipboardManager.setPrimaryClip(android.content.ClipData.newPlainText("Facebook Cookies", cookies))
              copyMessage = "Cookies Copied to Clipboard!"
            },
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            modifier = Modifier.height(32.dp)
          ) {
            Text("Copy Cookies", style = MaterialTheme.typography.labelSmall)
          }
        }
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(8.dp),
          modifier = Modifier.fillMaxWidth().heightIn(max = 120.dp)
        ) {
          Text(
            text = cookies.ifBlank { "No cookies found yet. Please log in." },
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(10.dp)
          )
        }

        if (copyMessage != null) {
          Text(
            text = copyMessage!!,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.tertiary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.CenterHorizontally)
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onDismiss,
        shape = RoundedCornerShape(10.dp),
      ) {
        Text("Close")
      }
    }
  )
}

@Composable
private fun CloudAppsDialog(
  onDismiss: () -> Unit,
  onLoadUrl: (String) -> Unit,
  onClearData: () -> Unit,
  onReload: () -> Unit,
) {
  androidx.compose.material3.AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(24.dp),
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Rounded.CloudOff,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = stringResource(R.string.cloud_apps_title),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        CloudAppItem(
          title = stringResource(R.string.cloud_app_mobile),
          url = "https://m.facebook.com",
          onClick = { onLoadUrl("https://m.facebook.com"); onDismiss() }
        )
        CloudAppItem(
          title = stringResource(R.string.cloud_app_full),
          url = "https://www.facebook.com",
          onClick = { onLoadUrl("https://www.facebook.com"); onDismiss() }
        )
        CloudAppItem(
          title = stringResource(R.string.cloud_app_mbasic),
          url = "https://mbasic.facebook.com",
          onClick = { onLoadUrl("https://mbasic.facebook.com"); onDismiss() }
        )
        CloudAppItem(
          title = stringResource(R.string.cloud_app_limited),
          url = "https://limited.facebook.com/reg/",
          onClick = { onLoadUrl("https://limited.facebook.com/reg/"); onDismiss() }
        )
        CloudAppItem(
          title = stringResource(R.string.cloud_app_forget),
          url = "https://m.facebook.com/recover/initiate/",
          onClick = { onLoadUrl("https://m.facebook.com/recover/initiate/"); onDismiss() }
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        CloudAppItem(
          title = stringResource(R.string.action_reload),
          url = "Refresh app",
          onClick = { onReload(); onDismiss() }
        )
        CloudAppItem(
          title = stringResource(R.string.action_clear_data),
          url = "Clear cookies & cache",
          onClick = { onClearData(); onDismiss() }
        )
      }
    },
    confirmButton = {
      Button(
        onClick = onDismiss,
        shape = RoundedCornerShape(12.dp),
      ) {
        Text("Close")
      }
    }
  )
}

@Composable
private fun CloudAppItem(
  title: String,
  url: String,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(32.dp)
          .clip(CircleShape)
          .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = "☁",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.primary
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = url,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun DynamicWelcomeBottomBanner(
  uiState: NushaLiteUiState,
  modifier: Modifier = Modifier,
) {
  val surfaceColor = MaterialTheme.colorScheme.surface
  val primaryBlue = MaterialTheme.colorScheme.primary
  val secondaryBlue = MaterialTheme.colorScheme.secondary
  val outlineColor = MaterialTheme.colorScheme.outline

  val greetingText = resolveDynamicGreeting(uiState.hourOfDay, uiState.activeIdentityText)

  // Staggered entrance for smooth, clean typography reveal without nested boxes
  var showIdentityRow by remember { mutableStateOf(false) }
  var showDeveloperRow by remember { mutableStateOf(false) }
  var startCountdown by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) {
    startCountdown = true
    delay(80)
    showIdentityRow = true
    delay(90)
    showDeveloperRow = true
  }

  val countdownFraction by
    animateFloatAsState(
      targetValue = if (startCountdown) 0f else 1f,
      animationSpec = tween(durationMillis = 1750, easing = LinearEasing),
      label = "welcome_countdown",
    )

  val infiniteTransition = rememberInfiniteTransition(label = "welcome_pulse")
  val pulseAlpha by
    infiniteTransition.animateFloat(
      initialValue = 0.45f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 520),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "welcome_pulse_alpha",
    )

  val accountName = uiState.activeIdentityText
  val isShowingAccount = accountName != null
  val identityLabel =
    if (isShowingAccount) {
      stringResource(R.string.identity_logged_in, accountName)
    } else {
      stringResource(R.string.identity_device, uiState.deviceName)
    }

  Surface(
    modifier = modifier.fillMaxWidth().widthIn(max = 480.dp).testTag("welcome_bottom_banner"),
    shape = RoundedCornerShape(20.dp),
    color = surfaceColor.copy(alpha = 0.96f),
    border =
      BorderStroke(
        width = 1.dp,
        brush =
          Brush.horizontalGradient(
            colors =
              listOf(
                primaryBlue.copy(alpha = 0.65f),
                outlineColor,
                secondaryBlue.copy(alpha = 0.55f),
              ),
          ),
      ),
    shadowElevation = 12.dp,
    tonalElevation = 6.dp,
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        // 1. Dynamic Welcome Greeting Row (no extra inner box)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
          ) {
            Box(
              modifier =
                Modifier
                  .size(9.dp)
                  .alpha(pulseAlpha)
                  .clip(CircleShape)
                  .background(
                    if (uiState.isLoggedIn) {
                      MaterialTheme.colorScheme.tertiary
                    } else {
                      primaryBlue
                    },
                  ),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = greetingText,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          Spacer(modifier = Modifier.width(10.dp))

          Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.labelMedium,
            color = primaryBlue,
          )
        }

        // 2. Clean Borderless Identity Line (Logged-in Account OR Device Name)
        AnimatedVisibility(
          visible = showIdentityRow,
          enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 2 },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector =
                if (isShowingAccount) {
                  Icons.Rounded.VerifiedUser
                } else {
                  Icons.Rounded.PhoneAndroid
                },
              contentDescription =
                stringResource(
                  if (isShowingAccount) R.string.cd_user_identity else R.string.cd_device_identity,
                ),
              tint =
                if (isShowingAccount) {
                  primaryBlue
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = identityLabel,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("identity_text"),
            )
          }
        }

        // 3. Clean Borderless Developer Credit Line ("Developer • by shakib")
        AnimatedVisibility(
          visible = showDeveloperRow,
          enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 2 },
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              tint = primaryBlue,
              modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.credit_by_shakib),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.testTag("credit_text"),
            )
          }
        }
      }

      // 4. Sleek Auto-Dismiss Progress Line
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(2.5.dp)
            .background(MaterialTheme.colorScheme.background),
      ) {
        Box(
          modifier =
            Modifier
              .fillMaxWidth(countdownFraction.coerceIn(0f, 1f))
              .fillMaxHeight()
              .background(
                brush =
                  Brush.horizontalGradient(
                    colors = listOf(secondaryBlue, primaryBlue),
                  ),
              ),
        )
      }
    }
  }
}

@Composable
private fun ErrorOverlayCard(
  errorMessage: String?,
  onReloadClick: () -> Unit,
  onClearDataAndRetry: () -> Unit,
  onLoadUrl: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.widthIn(max = 360.dp),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier.padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.CloudOff,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(40.dp),
      )
      Text(
        text = stringResource(R.string.error_no_connection),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = errorMessage?.takeIf { it.isNotBlank() } ?: stringResource(R.string.error_check_internet),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Button(
        onClick = onReloadClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("error_reload_button"),
        shape = RoundedCornerShape(12.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Refresh,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = stringResource(R.string.action_reload))
      }
      OutlinedButton(
        onClick = onClearDataAndRetry,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("error_clear_retry_button"),
        shape = RoundedCornerShape(12.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.DeleteSweep,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = stringResource(R.string.action_clear_retry))
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = { onLoadUrl("https://mbasic.facebook.com/") },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("error_try_mbasic_button"),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
          Text(
            text = stringResource(R.string.action_try_mbasic),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        OutlinedButton(
          onClick = { onLoadUrl("https://m.facebook.com/") },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("error_try_mobile_button"),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 8.dp),
        ) {
          Text(
            text = stringResource(R.string.action_try_mobile),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun resolveDynamicGreeting(hourOfDay: Int, loggedInName: String?): String {
  if (!loggedInName.isNullOrBlank()) {
    return stringResource(R.string.welcome_user_back, loggedInName)
  }
  return when (hourOfDay) {
    in 5..11 -> stringResource(R.string.welcome_morning)
    in 12..16 -> stringResource(R.string.welcome_afternoon)
    in 17..20 -> stringResource(R.string.welcome_evening)
    else -> stringResource(R.string.welcome_night)
  }
}
