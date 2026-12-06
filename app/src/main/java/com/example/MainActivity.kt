package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.models.AppLanguage
import com.example.models.ThemePreference
import com.example.navigation.TawasolRootNavigation
import com.example.ui.state.TawasolAppContainer
import com.example.ui.theme.TawasolTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val container = remember { TawasolAppContainer(applicationContext) }
            val language by container.preferencesManager.languageFlow
                .collectAsStateWithLifecycle(initialValue = AppLanguage.ARABIC)
            val themePreference by container.preferencesManager.themeFlow
                .collectAsStateWithLifecycle(initialValue = ThemePreference.SYSTEM)

            TawasolTheme(
                themePreference = themePreference,
                language = language
            ) {
                TawasolRootNavigation(
                    container = container,
                    currentLanguage = language,
                    currentTheme = themePreference
                )
            }
        }
    }
}
