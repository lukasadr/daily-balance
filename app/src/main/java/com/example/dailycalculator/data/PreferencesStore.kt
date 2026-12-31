package com.example.dailycalculator.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("preferences")
data class UserPreferences(val theme: String = "system")

class PreferencesStore(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme")
    val preferences = context.dataStore.data.map { UserPreferences(it[themeKey] ?: "system") }
    suspend fun setTheme(theme: String) { context.dataStore.edit { it[themeKey] = theme } }
}
