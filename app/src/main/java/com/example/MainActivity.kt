package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.core.configureAppCheck
import com.example.ui.navigation.BoliGuruAppNavigation
import com.example.ui.theme.BoliGuruTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // CRITICAL: Configure Firebase App Check as the very first call in onCreate,
        // before any UI, ViewModel, or Firebase SDK initialization.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            BoliGuruTheme {
                BoliGuruAppNavigation()
            }
        }
    }
}
