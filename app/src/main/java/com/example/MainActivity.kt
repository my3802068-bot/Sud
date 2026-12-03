package com.example

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.NushaLiteScreen
import com.example.ui.NushaLiteViewModel
import com.example.ui.theme.NushaLiteTheme
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheck"
private const val PREFS_NAME = "app_check_prefs"
private const val KEY_DEBUG_TOKEN_LOGGED = "debug_token_logged"

fun configureAppCheck(context: Context, intent: Intent?) {
  try {
    val appCheck = Firebase.appCheck
    if (BuildConfig.DEBUG) {
      appCheck.installAppCheckProviderFactory(
        DebugAppCheckProviderFactory.getInstance()
      )
      val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      if (!prefs.getBoolean(KEY_DEBUG_TOKEN_LOGGED, false)) {
        Log.d(TAG, "==================================================")
        Log.d(TAG, "App Check Debug Provider installed.")
        Log.d(TAG, "==================================================")
        prefs.edit().putBoolean(KEY_DEBUG_TOKEN_LOGGED, true).commit()
      }
    } else {
      val resId = context.resources.getIdentifier("recaptcha_site_key", "string", context.packageName)
      if (resId != 0) {
        val siteKey = context.getString(resId)
        if (siteKey.isNotBlank()) {
          appCheck.installAppCheckProviderFactory(
            RecaptchaAppCheckProviderFactory.getInstance(siteKey)
          )
        }
      }
    }
  } catch (e: Exception) {
    Log.e(TAG, "Failed to initialize App Check", e)
  }
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    setContent {
      NushaLiteTheme {
        val nushaViewModel: NushaLiteViewModel = viewModel()
        NushaLiteScreen(viewModel = nushaViewModel)
      }
    }
  }
}

