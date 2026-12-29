package sh.warner.sol

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

data class LauncherState(
    val isLoading: Boolean = true,
    val allApps: List<AppEntry> = emptyList(),
    val favorites: List<String> = emptyList(),
    val pinnedTopRow: List<String> = emptyList(),
    val hiddenApps: Set<String> = emptySet(),
    val customLabels: Map<String, String> = emptyMap(),
    val customIcons: Map<String, String> = emptyMap(),
    val showLabels: Boolean = true,
    val drawerOpen: Boolean = false,
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val repository = AppRepository(appContext)
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(
        LauncherState(showLabels = prefs.getBoolean(KEY_SHOW_LABELS, true))
    )
    val state: StateFlow<LauncherState> = _state.asStateFlow()
    private var refreshJob: Job? = null

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_PACKAGE_ADDED,
                Intent.ACTION_PACKAGE_REMOVED,
                Intent.ACTION_PACKAGE_CHANGED,
                Intent.ACTION_PACKAGE_REPLACED,
                Intent.ACTION_LOCALE_CHANGED -> refreshApps()
            }
        }
    }

    init {
        val packageFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        val localeFilter = IntentFilter(Intent.ACTION_LOCALE_CHANGED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(packageReceiver, packageFilter, Context.RECEIVER_EXPORTED)
            appContext.registerReceiver(packageReceiver, localeFilter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            appContext.registerReceiver(packageReceiver, packageFilter)
            @Suppress("UnspecifiedRegisterReceiverFlag")
            appContext.registerReceiver(packageReceiver, localeFilter)
        }
        refreshApps()
    }

    override fun onCleared() {
        try {
            appContext.unregisterReceiver(packageReceiver)
        } catch (_: IllegalArgumentException) {
            // Receiver was already unregistered.
        }
        super.onCleared()
    }

    fun refreshApps() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _state.update { if (it.allApps.isEmpty()) it.copy(isLoading = true) else it }
            val apps = repository.loadApps()
            val installedKeys = apps.mapTo(HashSet()) { it.key }

            val firstRun = !prefs.getBoolean(KEY_INITIALIZED, false)
            val savedFavorites = parseKeys(prefs.getString(KEY_FAVORITES, ""))
            val savedPinned = parseKeys(prefs.getString(KEY_PINNED_TOP_ROW, ""))
            val savedHidden = parseKeys(prefs.getString(KEY_HIDDEN_APPS, "")).toSet()
            val savedLabels = loadStringMap(KEY_APP_LABELS)
            val savedIcons = loadStringMap(KEY_APP_ICONS)
            val favorites = savedFavorites.filter { it in installedKeys }
            val pinned = savedPinned.filter { it in installedKeys }
            val hidden = savedHidden.filterTo(LinkedHashSet()) { it in installedKeys }
            val labels = savedLabels.filterKeys { it in installedKeys }
            val icons = savedIcons.filterKeys { it in installedKeys }
            if (labels.size != savedLabels.size) {
                saveStringMap(KEY_APP_LABELS, labels)
            }
            if (icons.size != savedIcons.size) {
                saveStringMap(KEY_APP_ICONS, icons)
            }

            if (firstRun ||
                favorites.size != savedFavorites.size ||
                pinned.size != savedPinned.size ||
                hidden.size != savedHidden.size
            ) {
                persist(favorites, pinned, hidden)
            }

            _state.update {
                it.copy(
                    isLoading = false,
                    allApps = apps,
                    favorites = favorites,
                    pinnedTopRow = pinned,
                    hiddenApps = hidden,
                    customLabels = labels,
                    customIcons = icons,
                )
            }
        }
    }

    fun openDrawer() {
        _state.update { it.copy(drawerOpen = true) }
    }

    fun closeDrawer() {
        _state.update { it.copy(drawerOpen = false) }
    }

    fun addFavorite(app: AppEntry) {
        val current = _state.value
        if (app.key in current.favorites) return
        updateLists(current.favorites + app.key)
    }

    fun removeFavorite(key: String) {
        val current = _state.value
        updateLists(current.favorites - key)
    }

    fun setPinnedTopRow(keys: List<String>) {
        val current = _state.value
        val pinned = keys.distinct()
        _state.update { it.copy(pinnedTopRow = pinned) }
        persist(current.favorites, pinned, current.hiddenApps)
    }

    fun hideApp(app: AppEntry) {
        val current = _state.value
        if (app.key in current.hiddenApps) return
        val hidden = current.hiddenApps + app.key
        _state.update { it.copy(hiddenApps = hidden) }
        persist(current.favorites, current.pinnedTopRow, hidden)
    }

    fun unhideApp(key: String) {
        val current = _state.value
        if (key !in current.hiddenApps) return
        val hidden = current.hiddenApps - key
        _state.update { it.copy(hiddenApps = hidden) }
        persist(current.favorites, current.pinnedTopRow, hidden)
    }

    fun unhideAllApps() {
        val current = _state.value
        if (current.hiddenApps.isEmpty()) return
        _state.update { it.copy(hiddenApps = emptySet()) }
        persist(current.favorites, current.pinnedTopRow, emptySet())
    }

    fun resetHomeLayout() {
        updateLists(emptyList())
    }

    fun setShowLabels(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_LABELS, show).apply()
        _state.update { it.copy(showLabels = show) }
    }

    fun renameApp(app: AppEntry, newLabel: String) {
        val trimmed = newLabel.trim()
        if (trimmed.isEmpty()) return
        val current = _state.value
        val labels = current.customLabels.toMutableMap()
        if (trimmed == app.defaultLabel) {
            labels.remove(app.key)
        } else {
            labels[app.key] = trimmed
        }
        _state.update { it.copy(customLabels = labels) }
        saveStringMap(KEY_APP_LABELS, labels)
    }

    fun resetAppLabel(key: String) {
        val current = _state.value
        if (key !in current.customLabels) return
        val labels = current.customLabels - key
        _state.update { it.copy(customLabels = labels) }
        saveStringMap(KEY_APP_LABELS, labels)
    }

    fun setAppIcon(key: String, iconKey: String?) {
        val current = _state.value
        val icons = current.customIcons.toMutableMap()
        if (iconKey == null) {
            icons.remove(key)
        } else {
            icons[key] = iconKey
        }
        _state.update { it.copy(customIcons = icons) }
        saveStringMap(KEY_APP_ICONS, icons)
    }

    private fun updateLists(favorites: List<String>) {
        val current = _state.value
        _state.update { it.copy(favorites = favorites) }
        persist(favorites, current.pinnedTopRow, current.hiddenApps)
    }

    private fun persist(
        favorites: List<String>,
        pinnedTopRow: List<String>,
        hidden: Set<String>,
    ) {
        prefs.edit()
            .putBoolean(KEY_INITIALIZED, true)
            .putString(KEY_FAVORITES, favorites.joinToString("\n"))
            .putString(KEY_PINNED_TOP_ROW, pinnedTopRow.joinToString("\n"))
            .putString(KEY_HIDDEN_APPS, hidden.joinToString("\n"))
            .apply()
    }

    private fun parseKeys(raw: String?): List<String> =
        raw.orEmpty().split('\n').filter { it.isNotBlank() }

    private fun loadStringMap(prefsKey: String): Map<String, String> {
        val raw = prefs.getString(prefsKey, null) ?: return emptyMap()
        return runCatching {
            val json = JSONObject(raw)
            buildMap {
                val keys = json.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = json.optString(key)
                    if (value.isNotBlank()) {
                        put(key, value)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun saveStringMap(prefsKey: String, values: Map<String, String>) {
        val json = JSONObject()
        values.forEach { (key, value) -> json.put(key, value) }
        prefs.edit().putString(prefsKey, json.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "launcher_prefs"
        private const val KEY_INITIALIZED = "initialized"
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_PINNED_TOP_ROW = "pinned_top_row"
        private const val KEY_HIDDEN_APPS = "hidden_apps"
        private const val KEY_APP_LABELS = "app_labels"
        private const val KEY_APP_ICONS = "app_icons"
        private const val KEY_SHOW_LABELS = "show_labels"
    }
}
