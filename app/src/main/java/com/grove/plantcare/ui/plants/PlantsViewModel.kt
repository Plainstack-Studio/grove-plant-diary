package com.grove.plantcare.ui.plants

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grove.plantcare.data.local.PlantEntity
import com.grove.plantcare.di.AppContainer
import com.grove.plantcare.domain.plants.PlantListFilter
import com.grove.plantcare.domain.plants.PlantListItem
import com.grove.plantcare.domain.plants.PlantStatusFilter
import com.grove.plantcare.domain.plants.PlantTagFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

typealias PlantFilter = PlantStatusFilter

data class PlantsUiState(
    val plants: List<PlantEntity> = emptyList(),
    val filter: PlantStatusFilter = PlantStatusFilter.ACTIVE,
    val tagFilter: PlantTagFilter = PlantTagFilter.ALL,
    val query: String = "",
)

class PlantsViewModel(container: AppContainer) : ViewModel() {
    private val filter = MutableStateFlow(PlantStatusFilter.ACTIVE)
    private val tagFilter = MutableStateFlow(PlantTagFilter.ALL)
    private val query = MutableStateFlow("")

    val state: StateFlow<PlantsUiState> = combine(
        container.plantRepository.observePlants(),
        filter,
        tagFilter,
        query,
    ) { plants, currentFilter, currentTag, q ->
        val today = LocalDate.now().toEpochDay()
        val filtered = plants.filter { plant ->
            PlantListFilter.matches(
                plant = PlantListItem(
                    nickname = plant.nickname,
                    commonName = plant.commonName,
                    scientificName = plant.scientificName,
                    status = plant.status,
                    placement = plant.placement,
                    nextWateringEpochDay = plant.nextWateringEpochDay,
                ),
                statusFilter = currentFilter,
                tagFilter = currentTag,
                query = q,
                todayEpochDay = today,
            )
        }
        PlantsUiState(filtered, currentFilter, currentTag, q)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlantsUiState())

    fun setFilter(value: PlantStatusFilter) {
        filter.value = value
    }

    fun setTagFilter(value: PlantTagFilter) {
        tagFilter.value = value
    }

    fun setQuery(value: String) {
        query.value = value
    }
}
