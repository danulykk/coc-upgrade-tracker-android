package com.danulykk.coctracker.ui

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.danulykk.coctracker.data.TrackerRepository
import com.danulykk.coctracker.domain.AppSettings
import com.danulykk.coctracker.domain.AppState
import com.danulykk.coctracker.domain.GameData
import com.danulykk.coctracker.domain.OreSettings
import com.danulykk.coctracker.domain.VillageImporter
import com.danulykk.coctracker.notifications.NotificationScheduler
import com.danulykk.coctracker.widget.TrackerGlanceWidget
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class TrackerViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val repository = TrackerRepository(appContext)

    val gameData: GameData = repository.gameData

    val state: StateFlow<AppState> = repository.stateFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppState()
    )

    private val _nowMs = MutableStateFlow(System.currentTimeMillis())
    val nowMs: StateFlow<Long> = _nowMs.asStateFlow()

    private val _clipboardJson = MutableStateFlow<String?>(null)
    val clipboardJson: StateFlow<String?> = _clipboardJson.asStateFlow()

    private var lastDismissedClipboardHash: Int? = null

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    init {
        // 1-second live countdown ticker + deferred auto-helper advancement
        viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                _nowMs.value = now
                val cur = state.value
                val (changed, advanced) = VillageImporter.advanceAllDeferredSlots(cur, now)
                if (changed) {
                    persistAndSchedule(advanced)
                }
                delay(1_000L)
            }
        }
    }

    fun checkClipboardForVillageJson() {
        try {
            val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            if (!cm.hasPrimaryClip()) return
            val text = cm.primaryClip?.getItemAt(0)?.coerceToText(appContext)?.toString() ?: return
            if (VillageImporter.looksLikeVillageExport(text) && text.hashCode() != lastDismissedClipboardHash) {
                _clipboardJson.value = text
            } else if (!VillageImporter.looksLikeVillageExport(text)) {
                _clipboardJson.value = null
            }
        } catch (_: Exception) {
            // Clipboard access restricted in background on Android 10+
        }
    }

    fun dismissClipboardBanner() {
        lastDismissedClipboardHash = _clipboardJson.value?.hashCode()
        _clipboardJson.value = null
    }

    fun importVillageJson(rawJson: String): Boolean {
        return try {
            val now = System.currentTimeMillis()
            val updated = VillageImporter.parseAndApplyVillageJson(
                rawJson = rawJson,
                currentState = state.value,
                gameData = gameData,
                now = now
            )
            lastDismissedClipboardHash = rawJson.hashCode()
            _clipboardJson.value = null
            viewModelScope.launch {
                persistAndSchedule(updated)
                val activeCount = updated.slotsData.values.count { it.finishTime > now }
                _toastEvents.emit("Imported TH19 village! $activeCount active timers scheduled.")
            }
            true
        } catch (e: Exception) {
            viewModelScope.launch {
                _toastEvents.emit("Import failed: ${e.message ?: "Invalid Village JSON"}")
            }
            false
        }
    }

    fun clearSlot(slotId: Int) {
        viewModelScope.launch {
            val cur = state.value
            val updated = cur.copy(
                slotsData = cur.slotsData - slotId,
                updatedAt = System.currentTimeMillis()
            )
            persistAndSchedule(updated)
            _toastEvents.emit("Slot cleared.")
        }
    }

    fun toggleApprentice(slotId: Int, isOnce: Boolean) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updated = VillageImporter.toggleAutoHelper(
                state = state.value,
                slotId = slotId,
                isOnce = isOnce,
                now = now
            )
            persistAndSchedule(updated)
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val cur = state.value
            val newSettings = transform(cur.settings)
            val refreshed = VillageImporter.refreshAutoHelperSlots(
                cur.copy(settings = newSettings, updatedAt = now),
                now
            )
            persistAndSchedule(refreshed)
        }
    }

    fun updateOreSettings(transform: (OreSettings) -> OreSettings) {
        updateSettings { s -> s.copy(oreSettings = transform(s.oreSettings)) }
    }

    fun togglePriorityEquipment(equipId: Int) {
        updateSettings { s ->
            val next = if (equipId in s.priorityEquipIds) {
                s.priorityEquipIds - equipId
            } else {
                s.priorityEquipIds + equipId
            }
            s.copy(priorityEquipIds = next)
        }
    }

    fun togglePriorityOnly() {
        updateSettings { s -> s.copy(priorityOnlyOres = !s.priorityOnlyOres) }
    }

    fun sendTestNotification() {
        NotificationScheduler.showNotificationNow(
            context = appContext,
            notifId = 8888,
            channel = NotificationScheduler.CHANNEL_UPGRADES,
            title = "Firecracker Tower (Lv 2) Complete!",
            body = "Test notification works! Exact Pixel alarms are active. Tap to launch Clash of Clans.",
            playerTag = state.value.settings.playerTag
        )
        viewModelScope.launch {
            _toastEvents.emit("Test notification sent!")
        }
    }

    fun launchClashOfClans() {
        val intent = TrackerRepository.buildLaunchClashIntent(appContext, state.value.settings.playerTag)
        if (intent != null) {
            try {
                appContext.startActivity(intent)
            } catch (_: Exception) {
                viewModelScope.launch { _toastEvents.emit("Could not launch Clash of Clans.") }
            }
        }
    }

    private suspend fun persistAndSchedule(newState: AppState) {
        repository.saveState(newState)
        NotificationScheduler.rescheduleAll(appContext, newState)
        TrackerGlanceWidget.updateAllWidgets(appContext)
    }
}
