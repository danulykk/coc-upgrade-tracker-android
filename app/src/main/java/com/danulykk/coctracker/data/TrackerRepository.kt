package com.danulykk.coctracker.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.danulykk.coctracker.domain.AppState
import com.danulykk.coctracker.domain.GameData
import com.danulykk.coctracker.domain.VillageImporter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "coc_th19_tracker_store")

class TrackerRepository(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private val appStateKey = stringPreferencesKey("app_state_v1")

    val gameData: GameData by lazy { loadGameDataFromAssets() }

    private fun loadGameDataFromAssets(): GameData {
        return try {
            val raw = context.assets.open("gamedata.json").bufferedReader().use { it.readText() }
            val parsed = json.decodeFromString<GameData>(raw)
            parsed.copy(
                slotDefinitions = parsed.slotDefinitions.map { def ->
                    def.copy(name = def.name.replace(Regex("^[^A-Za-z0-9]+\\s*"), "").trim())
                }
            )
        } catch (e: Exception) {
            GameData()
        }
    }

    val stateFlow: Flow<AppState> = context.dataStore.data.map { prefs ->
        val raw = prefs[appStateKey]
        if (raw.isNullOrBlank()) {
            AppState()
        } else {
            try {
                val decoded = json.decodeFromString<AppState>(raw)
                VillageImporter.sanitizeState(decoded, gameData)
            } catch (e: Exception) {
                AppState()
            }
        }
    }

    suspend fun getCurrentState(): AppState = stateFlow.first()

    suspend fun saveState(newState: AppState) {
        val sanitized = VillageImporter.sanitizeState(newState, gameData)
        val serialized = json.encodeToString(sanitized)
        context.dataStore.edit { prefs ->
            prefs[appStateKey] = serialized
        }
    }

    companion object {
        fun buildLaunchClashIntent(context: Context, playerTag: String = ""): Intent? {
            val pm = context.packageManager
            val launchIntent = pm.getLaunchIntentForPackage("com.supercell.clashofclans")
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return launchIntent
            }
            val cleanTag = playerTag.trim().removePrefix("#")
            val deepLinkUri = if (cleanTag.isNotEmpty()) {
                Uri.parse("https://link.clashofclans.com/?action=OpenPlayerProfile&tag=%23$cleanTag")
            } else {
                Uri.parse("https://link.clashofclans.com/")
            }
            return Intent(Intent.ACTION_VIEW, deepLinkUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }
}
