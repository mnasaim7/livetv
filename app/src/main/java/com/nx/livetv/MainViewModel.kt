package com.nx.livetv

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class UiState(
    val catalog: Catalog? = null,
    val selected: String = ALL,
    val refreshing: Boolean = false,
    val error: String? = null,
    val update: AppVersion? = null,
) {
    companion object { const val ALL = "All" }
}

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = Repo(app)
    private val lock = Mutex()
    private val _state = MutableStateFlow(UiState(catalog = repo.cachedCatalog()))
    val state = _state.asStateFlow()

    fun select(category: String) = _state.update { it.copy(selected = category) }

    /** userInitiated = pull-to-refresh / refresh button */
    fun refresh(userInitiated: Boolean): Job = viewModelScope.launch {
        if (lock.isLocked) return@launch
        lock.withLock {
            if (userInitiated) _state.update { it.copy(refreshing = true) }
            val result = withContext(Dispatchers.IO) { runCatching { repo.fetchCatalog() } }
            result.onSuccess { cat ->
                _state.update { s ->
                    val keep = cat ?: s.catalog
                    val sel = if (keep != null && s.selected != UiState.ALL && s.selected !in keep.categories) UiState.ALL else s.selected
                    s.copy(catalog = keep, selected = sel, error = null)
                }
            }.onFailure { e ->
                if (userInitiated || _state.value.catalog == null) {
                    _state.update { it.copy(error = e.message ?: "Internet check karein") }
                }
            }
            _state.update { it.copy(refreshing = false) }
        }
    }

    fun checkUpdate() = viewModelScope.launch {
        val v = withContext(Dispatchers.IO) { runCatching { repo.fetchVersion() }.getOrNull() }
        if (v != null && v.code > BuildConfig.VERSION_CODE && v.apkUrl.isNotBlank()) {
            _state.update { it.copy(update = v) }
        }
    }

    fun dismissUpdate() = _state.update { it.copy(update = null) }
}
