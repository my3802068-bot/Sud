package com.example.ui

import android.app.Activity
import android.webkit.WebView
import androidx.activity.compose.BackHandler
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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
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
    contentWindowInsets = WindowInsets.safeDrawing,
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      // Top Control Bar with Back, App Title, Clear Data, and Reload
      TopControlBar(
        canGoBack = uiState.canGoBack,
        isLoading = uiState.isLoading,
        progress = uiState.progress,
        onGoBack = { webViewRef?.takeIf { it.canGoBack() }?.goBack() },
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

      // Main Facebook WebView Container + Floating Stylish Dynamic Bottom Welcome Card
      Box(
        modifier = Modifier.weight(1f).fillMaxWidth(),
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

        // Offline / Error Fallback Overlay
        if (uiState.hasError) {
          ErrorOverlayCard(
            errorMessage = uiState.errorMessage,
            onReloadClick = {
              viewModel.onReloadTriggered(statusReloadingText)
              webViewRef?.loadUrl(uiState.currentUrl)
            },
            modifier = Modifier.align(Alignment.Center).padding(24.dp),
          )
        }

        // Transient feedback pill (e.g. Data Cleared / Reloading)
        androidx.compose.animation.AnimatedVisibility(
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

        // Stylish Staggered Dynamic Bottom Welcome, Device/Account & Developer Card
        androidx.compose.animation.AnimatedVisibility(
          visible = uiState.isWelcomeBannerVisible,
          enter =
            slideInVertically(
              animationSpec =
                spring(
                  dampingRatio = 0.78f,
                  stiffness = Spring.StiffnessMediumLow,
                ),
            ) { it } + fadeIn(tween(220)) + scaleIn(initialScale = 0.94f, animationSpec = tween(220)),
          exit =
            slideOutVertically(animationSpec = tween(280)) { it } +
              fadeOut(animationSpec = tween(220)),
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
}

@Composable
private fun TopControlBar(
  canGoBack: Boolean,
  isLoading: Boolean,
  progress: Int,
  onGoBack: () -> Unit,
  onClearData: () -> Unit,
  onReload: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 3.dp,
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (canGoBack) {
          IconButton(
            onClick = onGoBack,
            modifier = Modifier.size(48.dp).testTag("back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.action_go_back),
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
        } else {
          Box(
            modifier =
              Modifier
                .padding(start = 4.dp)
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.background)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "f",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.ExtraBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }

        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )

        OutlinedButton(
          onClick = onClearData,
          modifier = Modifier.heightIn(min = 48.dp).testTag("clear_data_button"),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
          colors =
            ButtonDefaults.outlinedButtonColors(
              containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.42f),
              contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
        ) {
          Icon(
            imageVector = Icons.Rounded.DeleteSweep,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = stringResource(R.string.action_clear_data),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
          )
        }

        Button(
          onClick = onReload,
          modifier = Modifier.heightIn(min = 48.dp).testTag("reload_button"),
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.secondary,
              contentColor = MaterialTheme.colorScheme.onSecondary,
            ),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = stringResource(R.string.action_reload),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
          )
        }
      }

      if (isLoading) {
        LinearProgressIndicator(
          progress = { (progress / 100f).coerceIn(0.08f, 1f) },
          modifier = Modifier.fillMaxWidth().height(2.5.dp),
          color = MaterialTheme.colorScheme.primary,
          trackColor = MaterialTheme.colorScheme.surface,
        )
      } else {
        HorizontalDivider(
          thickness = 1.dp,
          color = MaterialTheme.colorScheme.outline,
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

  // Staggered entrance visibility for internal rows + smooth countdown progress bar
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

  Card(
    modifier = modifier.fillMaxWidth().widthIn(max = 520.dp).testTag("welcome_bottom_banner"),
    shape = RoundedCornerShape(22.dp),
    border =
      BorderStroke(
        width = 1.2.dp,
        brush =
          Brush.linearGradient(
            colors =
              listOf(
                primaryBlue.copy(alpha = 0.75f),
                outlineColor,
                secondaryBlue.copy(alpha = 0.55f),
              ),
          ),
      ),
    elevation = CardDefaults.cardElevation(defaultElevation = 14.dp),
    colors = CardDefaults.cardColors(containerColor = surfaceColor),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .drawBehind {
              drawRect(color = surfaceColor)
              drawCircle(
                brush =
                  Brush.radialGradient(
                    colors =
                      listOf(
                        secondaryBlue.copy(alpha = 0.24f),
                        surfaceColor.copy(alpha = 0f),
                      ),
                    center = Offset(size.width * 0.14f, size.height * 0.12f),
                    radius = size.width * 0.78f,
                  ),
              )
              drawCircle(
                brush =
                  Brush.radialGradient(
                    colors =
                      listOf(
                        primaryBlue.copy(alpha = 0.12f),
                        surfaceColor.copy(alpha = 0f),
                      ),
                    center = Offset(size.width * 0.9f, size.height * 0.85f),
                    radius = size.width * 0.5f,
                  ),
              )
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // 1. Header Row: Mini Black Facebook Icon + Dynamic Greeting
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Box(
            modifier =
              Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(MaterialTheme.colorScheme.background)
                .border(1.dp, primaryBlue.copy(alpha = 0.5f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "f",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Black,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }

          Spacer(modifier = Modifier.width(10.dp))

          Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(
                modifier =
                  Modifier
                    .size(8.dp)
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
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = greetingText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        // 2. Staggered Identity Pill: Logged-in Name OR Mobile Device Name
        AnimatedVisibility(
          visible = showIdentityRow,
          enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 2 },
        ) {
          Row(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.86f))
                .border(
                  width = 1.dp,
                  color =
                    if (isShowingAccount) {
                      primaryBlue.copy(alpha = 0.55f)
                    } else {
                      outlineColor
                    },
                  shape = RoundedCornerShape(12.dp),
                )
                .padding(horizontal = 12.dp, vertical = 9.dp),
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
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("identity_text"),
            )
          }
        }

        // 3. Staggered Developer Badge: "Developer • by shakib"
        AnimatedVisibility(
          visible = showDeveloperRow,
          enter = fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 2 },
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
              border = BorderStroke(1.dp, primaryBlue.copy(alpha = 0.35f)),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.AutoAwesome,
                  contentDescription = null,
                  tint = primaryBlue,
                  modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                  text = stringResource(R.string.credit_by_shakib),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.testTag("credit_text"),
                )
              }
            }

            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            )
          }
        }
      }

      // 4. Sleek Auto-Dismiss Shimmer Progress Strip along the bottom edge
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(3.dp)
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
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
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
