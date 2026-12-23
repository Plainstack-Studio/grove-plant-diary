package com.grove.plantcare.ui.plants

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grove.plantcare.data.local.PlantEntity
import com.grove.plantcare.di.AppContainer
import com.grove.plantcare.domain.profile.PlantStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class PlantFilter { ACTIVE, ARCHIVED }

data class PlantsUiState(
    val plants: List<PlantEntity> = emptyList(),
    val filter: PlantFilter = PlantFilter.ACTIVE,
    val query: String = "",
)

class PlantsViewModel(container: AppContainer) : ViewModel() {
    private val filter = MutableStateFlow(PlantFilter.ACTIVE)
    private val query = MutableStateFlow("")

    val state: StateFlow<PlantsUiState> = combine(
        container.plantRepository.observePlants(),
        filter,
        query,
    ) { plants, currentFilter, q ->
        val filtered = plants.filter { plant ->
            val status = PlantStatus.fromStorage(plant.status)
            val matchesFilter = when (currentFilter) {
                PlantFilter.ACTIVE -> status.isActive
                PlantFilter.ARCHIVED -> !status.isActive
            }
            val haystack = listOfNotNull(plant.nickname, plant.commonName, plant.scientificName)
                .joinToString(" ")
                .lowercase()
            matchesFilter && (q.isBlank() || haystack.contains(q.trim().lowercase()))
        }
        PlantsUiState(filtered, currentFilter, q)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlantsUiState())

    fun setFilter(value: PlantFilter) {
        filter.value = value
    }

    fun setQuery(value: String) {
        query.value = value
    }
}
