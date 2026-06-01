package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.ui.StockMainScreen
import com.example.ui.StockViewModel
import com.example.ui.theme.MyApplicationTheme

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        // Simple and robust instantiation of the StockViewModel passing the Application context
        val viewModel = StockViewModel(application)

        setContent {
            val isDarkTheme by viewModel.darkTheme.collectAsState()
            val isAuthenticated by viewModel.isAuthenticated.collectAsState()

            MyApplicationTheme(darkTheme = isDarkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.background
                ) {
                    if (isAuthenticated) {
                        StockMainScreen(viewModel = viewModel)
                    } else {
                        com.example.ui.LoginScreen(viewModel = viewModel)
                    }
                }
            }
        }
    }
}
