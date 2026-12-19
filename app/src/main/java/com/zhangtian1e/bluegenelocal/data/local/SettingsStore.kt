package com.zhangtian1e.bluegenelocal.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

/** 主题模式：system / light / dark */
class SettingsStore(private val context: Context) {
    private val keyTheme = stringPreferencesKey("theme_mode")

    val themeMode: Flow<String> = context.dataStore.data.map { it[keyTheme] ?: "system" }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[keyTheme] = mode }
    }
}
