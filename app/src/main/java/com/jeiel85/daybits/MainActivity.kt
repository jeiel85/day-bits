package com.jeiel85.daybits

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.jeiel85.daybits.ui.navigation.DayBitsNavGraph
import com.jeiel85.daybits.ui.theme.DayBitsTheme
import com.jeiel85.daybits.ui.viewmodel.VlogViewModel

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      DayBitsTheme {
        val viewModel: VlogViewModel = viewModel()
        val navController = rememberNavController()
        
        DayBitsNavGraph(
          navController = navController,
          viewModel = viewModel
        )
      }
    }
  }
}

