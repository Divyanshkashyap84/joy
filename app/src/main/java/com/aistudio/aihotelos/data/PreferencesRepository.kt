package com.aistudio.aihotelos.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.hotelPrefsDataStore by preferencesDataStore(name = "hotel_os_prefs")

class PreferencesRepository(private val context: Context) {
    private val keyRole = stringPreferencesKey("active_staff_role")
    private val keyDemoMode = booleanPreferencesKey("demo_view_only_mode")
    private val keyTheme = stringPreferencesKey("theme_mode")

    val activeRole: Flow<StaffRole> = context.hotelPrefsDataStore.data.map { prefs ->
        val raw = prefs[keyRole] ?: StaffRole.GENERAL_MANAGER.name
        StaffRole.entries.firstOrNull { it.name == raw } ?: StaffRole.GENERAL_MANAGER
    }

    val isDemoMode: Flow<Boolean> = context.hotelPrefsDataStore.data.map { prefs ->
        prefs[keyDemoMode] ?: false
    }

    val themeMode: Flow<ThemeMode> = context.hotelPrefsDataStore.data.map { prefs ->
        val raw = prefs[keyTheme] ?: ThemeMode.SYSTEM.name
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    suspend fun setRole(role: StaffRole) {
        context.hotelPrefsDataStore.edit { it[keyRole] = role.name }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        context.hotelPrefsDataStore.edit { it[keyDemoMode] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.hotelPrefsDataStore.edit { it[keyTheme] = mode.name }
    }
}
