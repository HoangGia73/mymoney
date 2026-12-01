package com.mymoney.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mymoney.app.ui.main.MyMoneyScreen
import com.mymoney.app.ui.theme.MyMoneyTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    enableEdgeToEdge()
    setContent {
      MyMoneyTheme {
        MyMoneyScreen()
      }
    }
  }
}
