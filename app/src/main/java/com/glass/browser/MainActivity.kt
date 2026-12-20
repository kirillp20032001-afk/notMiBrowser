package com.glass.browser

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme

class MainActivity : ComponentActivity() {

    private lateinit var browserController: BrowserController
    private lateinit var settingsState: BrowserSettingsState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        browserController = BrowserController(this)
        settingsState = BrowserSettingsState(this)

        setContent {
            val colorScheme = if (isSystemInDarkTheme()) {
                dynamicDarkColorScheme(this)
            } else {
                dynamicLightColorScheme(this)
            }

            MaterialTheme(colorScheme = colorScheme) {
                GlassBrowserScreen(
                    controller = browserController,
                    settings = settingsState
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::browserController.isInitialized) {
            browserController.destroyAll()
        }
    }
}
