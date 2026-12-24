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
    private val keyMarketIntelJson = stringPreferencesKey("market_intel_report_json")
    private val keyChannelManagerJson = stringPreferencesKey("channel_manager_state_json")
    private val keyWhatsAppHubJson = stringPreferencesKey("whatsapp_hub_state_json")
    private val keyAiEngineMode = stringPreferencesKey("ai_engine_mode")
    private val keyGemmaModelMetaJson = stringPreferencesKey("gemma_model_meta_json")
    private val keyGuideCompleted = booleanPreferencesKey("app_guide_completed")
    private val keyDashboardFullPulse = booleanPreferencesKey("dashboard_full_pulse")
    private val keyRoleAuthJson = stringPreferencesKey("role_auth_store_json")
    private val keyDailyBriefingJson = stringPreferencesKey("daily_briefing_json")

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

    val marketIntelJson: Flow<String?> = context.hotelPrefsDataStore.data.map { prefs ->
        prefs[keyMarketIntelJson]
    }

    val channelManagerJson: Flow<String?> = context.hotelPrefsDataStore.data.map { prefs ->
        prefs[keyChannelManagerJson]
    }

    val whatsAppHubJson: Flow<String?> = context.hotelPrefsDataStore.data.map { prefs ->
        prefs[keyWhatsAppHubJson]
    }

    val aiEngineMode: Flow<AiEngineMode> = context.hotelPrefsDataStore.data.map { prefs ->
        val raw = prefs[keyAiEngineMode] ?: AiEngineMode.AUTO_HYBRID.name
        AiEngineMode.entries.firstOrNull { it.name == raw } ?: AiEngineMode.AUTO_HYBRID
    }

    val gemmaModelMetaJson: Flow<String?> = context.hotelPrefsDataStore.data.map { prefs ->
        prefs[keyGemmaModelMetaJson]
    }

    val guideCompleted: Flow<Boolean> = context.hotelPrefsDataStore.data.map { prefs ->
        prefs[keyGuideCompleted] ?: false
    }

    val dashboardFullPulse: Flow<Boolean> = context.hotelPrefsDataStore.data.map { prefs ->
        prefs[keyDashboardFullPulse] ?: false
    }

    val roleAuthJson: Flow<String?> = context.hotelPrefsDataStore.data.map { prefs ->
        prefs[keyRoleAuthJson]
    }

    val dailyBriefingJson: Flow<String?> = context.hotelPrefsDataStore.data.map { prefs ->
        prefs[keyDailyBriefingJson]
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

    suspend fun saveMarketIntelJson(json: String) {
        context.hotelPrefsDataStore.edit { it[keyMarketIntelJson] = json }
    }

    suspend fun clearMarketIntelJson() {
        context.hotelPrefsDataStore.edit { it.remove(keyMarketIntelJson) }
    }

    suspend fun saveChannelManagerJson(json: String) {
        context.hotelPrefsDataStore.edit { it[keyChannelManagerJson] = json }
    }

    suspend fun clearChannelManagerJson() {
        context.hotelPrefsDataStore.edit { it.remove(keyChannelManagerJson) }
    }

    suspend fun saveWhatsAppHubJson(json: String) {
        context.hotelPrefsDataStore.edit { it[keyWhatsAppHubJson] = json }
    }

    suspend fun clearWhatsAppHubJson() {
        context.hotelPrefsDataStore.edit { it.remove(keyWhatsAppHubJson) }
    }

    suspend fun setAiEngineMode(mode: AiEngineMode) {
        context.hotelPrefsDataStore.edit { it[keyAiEngineMode] = mode.name }
    }

    suspend fun saveGemmaModelMeta(json: String) {
        context.hotelPrefsDataStore.edit { it[keyGemmaModelMetaJson] = json }
    }

    suspend fun clearGemmaModelMeta() {
        context.hotelPrefsDataStore.edit { it.remove(keyGemmaModelMetaJson) }
    }

    suspend fun setGuideCompleted(completed: Boolean) {
        context.hotelPrefsDataStore.edit { it[keyGuideCompleted] = completed }
    }

    suspend fun setDashboardFullPulse(fullPulse: Boolean) {
        context.hotelPrefsDataStore.edit { it[keyDashboardFullPulse] = fullPulse }
    }

    suspend fun saveRoleAuthJson(json: String) {
        context.hotelPrefsDataStore.edit { it[keyRoleAuthJson] = json }
    }

    suspend fun saveDailyBriefingJson(json: String) {
        context.hotelPrefsDataStore.edit { it[keyDailyBriefingJson] = json }
    }

    suspend fun clearDailyBriefingJson() {
        context.hotelPrefsDataStore.edit { it.remove(keyDailyBriefingJson) }
    }
}
