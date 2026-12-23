package com.example.metaforge

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import com.example.metaforge.ui.theme.MFThemeState

/**
 * Android MainActivity
 * 
 * Entry point untuk Android app.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Enable edge-to-edge display
        enableEdgeToEdge()
        
        setContent {
            // The clock and the system's buttons follow the look chosen in the app, not the phone's own.
            val isDark = MFThemeState.isDark
            LaunchedEffect(isDark) {
                val bars = if (isDark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.argb(0x80, 0x07, 0x1A, 0x2C))
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            App()
        }
    }
}
