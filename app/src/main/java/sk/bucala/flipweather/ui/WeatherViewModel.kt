package sk.bucala.flipweather.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import sk.bucala.flipweather.AppContainer
import sk.bucala.flipweather.data.RefreshResult
import sk.bucala.flipweather.data.WeatherRepository
import sk.bucala.flipweather.data.local.WidgetSettingsStore
import sk.bucala.flipweather.data.model.GeoLocation
import sk.bucala.flipweather.data.model.LocationSettings
import sk.bucala.flipweather.data.model.WeatherSnapshot
import sk.bucala.flipweather.settings.WidgetSettings

sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data class Results(val items: List<GeoLocation>) : SearchState
    data class Error(val message: String) : SearchState
}

class WeatherViewModel(
    private val repository: WeatherRepository,
    private val settingsStore: WidgetSettingsStore,
) : ViewModel() {

    val widgetSettings: StateFlow<WidgetSettings> =
        settingsStore.settings.stateIn(viewModelScope, SharingStarted.Eagerly, WidgetSettings())

    fun updateWidgetSettings(transform: (WidgetSettings) -> WidgetSettings) {
        viewModelScope.launch { settingsStore.update(transform) }
    }

    val snapshot: StateFlow<WeatherSnapshot?> =
        repository.snapshot.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val locationSettings: StateFlow<LocationSettings> =
        repository.locationSettings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LocationSettings())

    private val _refreshing = MutableStateFlow(false)
    val refreshing: StateFlow<Boolean> = _refreshing.asStateFlow()

    private val _lastResult = MutableStateFlow<RefreshResult?>(null)
    val lastResult: StateFlow<RefreshResult?> = _lastResult.asStateFlow()

    private val _search = MutableStateFlow<SearchState>(SearchState.Idle)
    val search: StateFlow<SearchState> = _search.asStateFlow()

    private var refreshJob: Job? = null
    private var searchJob: Job? = null

    fun refresh(force: Boolean = false) {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            _refreshing.value = true
            try {
                _lastResult.value = repository.refresh(force = force, foreground = true)
            } finally {
                _refreshing.value = false
            }
        }
    }

    /** Vyhľadávanie s oneskorením (debounce), aby sa nevolalo API pri každom písmene. */
    fun search(query: String, language: String) {
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _search.value = SearchState.Idle
            return
        }
        searchJob = viewModelScope.launch {
            kotlinx.coroutines.delay(350)
            _search.value = SearchState.Loading
            _search.value = try {
                SearchState.Results(repository.searchCities(query, language))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                SearchState.Error(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    fun selectCity(location: GeoLocation) {
        searchJob?.cancel()
        _search.value = SearchState.Idle
        viewModelScope.launch {
            repository.selectManualLocation(location)
            refreshJob?.join()
            refresh(force = true)
        }
    }

    fun useDeviceLocation() {
        viewModelScope.launch {
            repository.useDeviceLocation()
            refreshJob?.join()
            refresh(force = true)
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { WeatherViewModel(container.repository, container.settingsStore) }
        }
    }
}
