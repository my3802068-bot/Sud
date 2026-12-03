package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.NushaLiteScreen
import com.example.ui.NushaLiteViewModel
import com.example.ui.theme.NushaLiteTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      NushaLiteTheme {
        val nushaViewModel: NushaLiteViewModel = viewModel()
        NushaLiteScreen(viewModel = nushaViewModel)
      }
    }
  }
}
