package com.example.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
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
  val context = LocalContext.current
  val voicePrompt = stringResource(R.string.voice_prompt_question)

  var textToSpeech by remember { mutableStateOf<TextToSpeech?>(null) }
  var isTtsInitialized by remember { mutableStateOf(false) }
  var showCloudAppsDialog by remember { mutableStateOf(false) }

  DisposableEffect(context) {
    val tts = TextToSpeech(context) { status ->
      if (status == TextToSpeech.SUCCESS) {
        textToSpeech?.language = Locale.ENGLISH
        isTtsInitialized = true
      }
    }
    textToSpeech = tts
    onDispose {
      tts.stop()
      tts.shutdown()
    }
  }

  val coroutineScope = rememberCoroutineScope()

  val speechRecognizerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
      val data = result.data
      val results = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
      val spokenText = results?.firstOrNull() ?: ""

      if (spokenText.isNotBlank()) {
        coroutineScope.launch(Dispatchers.IO) {
          try {
            val model = Firebase.ai.generativeModel(
              modelName = "gemini-3.5-flash-lite",
              generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                  thinkingLevel = ThinkingLevel.MINIMAL
                }
              }
            )
            val prompt = """
              You are Gemini AI assistant integrated into Nusha lite Facebook web client. The user spoke: "$spokenText".
              Analyze what the user wants. If they ask a general question, answer it. If they want to perform an action or open a specific Facebook version / page, classify it into an ACTION.
              Available actions:
              - NAVIGATE:https://m.facebook.com (Mobile Facebook)
              - NAVIGATE:https://www.facebook.com (Full Desktop Facebook)
              - NAVIGATE:https://mbasic.facebook.com (mBasic Facebook)
              - NAVIGATE:https://limited.facebook.com/reg/ (Limited Facebook Reg)
              - NAVIGATE:https://m.facebook.com/recover/initiate/ (Forget Password / Recovery page)
              - NAVIGATE:https://m.facebook.com/login.php (Login page)
              - CLEAR_DATA (Clear cache & cookies)
              - RELOAD (Reload page)
              - CHAT (General conversation or question)

              Format your response strictly as:
              ACTION: <action>
              REPLY: <short friendly spoken reply in Bengali or English answering the user or confirming navigation>
            """.trimIndent()

            val response = model.generateContent(prompt)
            val text = response.text.orEmpty()

            val actionLine = text.lines().find { it.startsWith("ACTION:") }?.substringAfter("ACTION:")?.trim() ?: "NAVIGATE:https://m.facebook.com"
            val replyLine = text.lines().find { it.startsWith("REPLY:") }?.substringAfter("REPLY:")?.trim() ?: "Opening Facebook."

            withContext(Dispatchers.Main) {
              if (isTtsInitialized) {
                textToSpeech?.speak(replyLine, TextToSpeech.QUEUE_FLUSH, null, null)
              }
              when {
                actionLine.startsWith("NAVIGATE:") -> {
                  val url = actionLine.substringAfter("NAVIGATE:")
                  onLoadUrl(url)
                }
                actionLine == "CLEAR_DATA" -> onClearData()
                actionLine == "RELOAD" -> onReload()
                else -> {
                  // general chat reply spoken via TTS
                }
              }
            }
          } catch (e: Exception) {
            withContext(Dispatchers.Main) {
              if (isTtsInitialized) {
                textToSpeech?.speak("Opening Facebook", TextToSpeech.QUEUE_FLUSH, null, null)
              }
              onLoadUrl("https://m.facebook.com")
            }
          }
        }
      }
    }

  var menuExpanded by remember { mutableStateOf(false) }

  if (showCloudAppsDialog) {
    CloudAppsDialog(
      onDismiss = { showCloudAppsDialog = false },
      onLoadUrl = onLoadUrl,
      onClearData = onClearData,
      onReload = onReload,
    )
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
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "f",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Black,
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

        // 1. Voice Button (speaks question first, then listens)
        IconButton(
          onClick = {
            if (isTtsInitialized) {
              textToSpeech?.speak(voicePrompt, TextToSpeech.QUEUE_FLUSH, null, "voice_prompt_id")
            }
            try {
              val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PROMPT, voicePrompt)
              }
              speechRecognizerLauncher.launch(intent)
            } catch (_: Exception) {
              // Fallback if no speech recognizer package available
            }
          },
          modifier = Modifier.size(48.dp).testTag("voice_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Mic,
            contentDescription = "Voice command",
            tint = MaterialTheme.colorScheme.primary,
          )
        }

        // 2. Arrow Dropdown Menu Button (তীর অপশন)
        Box {
          IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier.size(48.dp).testTag("menu_dropdown_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.ArrowDropDown,
              contentDescription = "Options menu",
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }

          DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
          ) {
            DropdownMenuItem(
              text = { Text(stringResource(R.string.cloud_apps_title)) },
              onClick = {
                menuExpanded = false
                showCloudAppsDialog = true
              }
            )
            HorizontalDivider()
            DropdownMenuItem(
              text = { Text(stringResource(R.string.menu_full_facebook)) },
              onClick = {
                menuExpanded = false
                onLoadUrl("https://www.facebook.com")
              }
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.menu_mbasic_facebook)) },
              onClick = {
                menuExpanded = false
                onLoadUrl("https://mbasic.facebook.com")
              }
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.menu_limited_facebook)) },
              onClick = {
                menuExpanded = false
                onLoadUrl("https://limited.facebook.com/reg/")
              }
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.menu_mobile_facebook)) },
              onClick = {
                menuExpanded = false
                onLoadUrl("https://m.facebook.com")
              }
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.cloud_app_forget)) },
              onClick = {
                menuExpanded = false
                onLoadUrl("https://m.facebook.com/recover/initiate/")
              }
            )
            HorizontalDivider()
            DropdownMenuItem(
              text = { Text(stringResource(R.string.action_reload)) },
              onClick = {
                menuExpanded = false
                onReload()
              }
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.action_clear_data)) },
              onClick = {
                menuExpanded = false
                onClearData()
              }
            )
          }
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
