package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.models.AppLanguage
import com.example.models.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tawasolDataStore by preferencesDataStore(name = "tawasol_prefs")

class PreferencesManager(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val THEME = stringPreferencesKey("theme_preference")
    }

    val languageFlow: Flow<AppLanguage> = context.tawasolDataStore.data.map { prefs ->
        val raw = prefs[Keys.LANGUAGE]
        enumValues<AppLanguage>().firstOrNull { it.name == raw } ?: AppLanguage.ARABIC
    }

    val themeFlow: Flow<ThemePreference> = context.tawasolDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME]
        enumValues<ThemePreference>().firstOrNull { it.name == raw } ?: ThemePreference.SYSTEM
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.tawasolDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.name
        }
    }

    suspend fun setTheme(theme: ThemePreference) {
        context.tawasolDataStore.edit { prefs ->
            prefs[Keys.THEME] = theme.name
        }
    }
}
