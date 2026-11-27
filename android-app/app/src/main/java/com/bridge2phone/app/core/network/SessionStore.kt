package com.bridge2phone.app.core.network

import android.content.Context
import com.bridge2phone.app.core.design.ThemeMode
import com.bridge2phone.app.core.haptics.HapticIntensity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SavedHostProfile(
    val id: String,
    val host: String,
    val port: Int,
    val token: String,
    val serverName: String,
    val deviceId: String = "",
    val lastConnectedAt: Long = System.currentTimeMillis(),
)

class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("bridge2phone_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun loadHosts(): List<SavedHostProfile> {
        val raw = prefs.getString("saved_hosts_json", null)
        if (!raw.isNullOrBlank()) {
            val parsed = runCatching { json.decodeFromString<List<SavedHostProfile>>(raw) }.getOrNull()
            if (parsed != null) return parsed
        }
        // Migrate legacy single-session storage seamlessly
        val legacyHost = prefs.getString("host", null)?.takeIf { it.isNotBlank() } ?: return emptyList()
        val legacyToken = prefs.getString("token", null)?.takeIf { it.isNotBlank() } ?: return emptyList()
        val legacyPort = prefs.getInt("port", 8765)
        val legacyName = prefs.getString("serverName", "PC Antigravity") ?: "PC Antigravity"
        val migrated = SavedHostProfile(
            id = "$legacyHost:$legacyPort",
            host = legacyHost,
            port = legacyPort,
            token = legacyToken,
            serverName = legacyName,
        )
        saveHosts(listOf(migrated), migrated.id)
        return listOf(migrated)
    }

    fun loadActiveHostId(): String? = prefs.getString("active_host_id", null)

    fun loadActiveHost(): SavedHostProfile? {
        val hosts = loadHosts()
        if (hosts.isEmpty()) return null
        val activeId = loadActiveHostId()
        return hosts.firstOrNull { it.id == activeId } ?: hosts.first()
    }

    fun upsertHost(profile: SavedHostProfile, makeActive: Boolean = true): List<SavedHostProfile> {
        val current = loadHosts().filterNot {
            it.id == profile.id || (it.host.equals(profile.host, ignoreCase = true) && it.port == profile.port)
        }
        val updated = listOf(profile) + current
        saveHosts(updated, if (makeActive) profile.id else loadActiveHostId())
        prefs.edit()
            .putString("host", profile.host)
            .putInt("port", profile.port)
            .apply()
        return updated
    }

    fun setActiveHostId(id: String?) {
        prefs.edit().putString("active_host_id", id).apply()
    }

    fun removeHost(id: String): List<SavedHostProfile> {
        val remaining = loadHosts().filterNot { it.id == id }
        val nextActive = if (loadActiveHostId() == id) remaining.firstOrNull()?.id else loadActiveHostId()
        saveHosts(remaining, nextActive)
        if (remaining.isEmpty()) {
            prefs.edit().remove("token").apply()
        }
        return remaining
    }

    private fun saveHosts(hosts: List<SavedHostProfile>, activeId: String?) {
        prefs.edit()
            .putString("saved_hosts_json", json.encodeToString(hosts))
            .putString("active_host_id", activeId)
            .apply()
    }

    fun loadLastHost(): String = prefs.getString("host", "10.0.2.2") ?: "10.0.2.2"

    fun loadLastPort(): Int = prefs.getInt("port", 8765)

    fun loadThemeMode(): ThemeMode {
        val name = prefs.getString("themeMode", ThemeMode.SYSTEM.name)
        return ThemeMode.entries.firstOrNull { it.name == name } ?: ThemeMode.SYSTEM
    }

    fun saveThemeMode(mode: ThemeMode) {
        prefs.edit().putString("themeMode", mode.name).apply()
    }

    fun loadHapticsEnabled(): Boolean = prefs.getBoolean("hapticsEnabled", true)

    fun saveHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("hapticsEnabled", enabled).apply()
    }

    fun loadHapticIntensity(): HapticIntensity {
        val name = prefs.getString("hapticIntensity", HapticIntensity.MEDIUM.name)
        return HapticIntensity.entries.firstOrNull { it.name == name } ?: HapticIntensity.MEDIUM
    }

    fun saveHapticIntensity(intensity: HapticIntensity) {
        prefs.edit().putString("hapticIntensity", intensity.name).apply()
    }
}
