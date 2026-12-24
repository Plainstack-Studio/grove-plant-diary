package com.grove.plantcare.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.grove.plantcare.di.AppContainer
import com.grove.plantcare.ui.add.AddPlantViewModel
import com.grove.plantcare.ui.detail.PlantDetailViewModel
import com.grove.plantcare.ui.identify.IdentifyPlantViewModel
import com.grove.plantcare.ui.plants.PlantsViewModel
import com.grove.plantcare.ui.settings.SettingsViewModel
import com.grove.plantcare.ui.today.TodayViewModel

class GroveViewModelFactory(
    private val container: AppContainer,
    private val plantId: Long? = null,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val vm = when {
            modelClass.isAssignableFrom(TodayViewModel::class.java) -> TodayViewModel(container)
            modelClass.isAssignableFrom(PlantsViewModel::class.java) -> PlantsViewModel(container)
            modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(container)
            modelClass.isAssignableFrom(AddPlantViewModel::class.java) -> AddPlantViewModel(container)
            modelClass.isAssignableFrom(PlantDetailViewModel::class.java) ->
                PlantDetailViewModel(container, requireNotNull(plantId))
            modelClass.isAssignableFrom(IdentifyPlantViewModel::class.java) ->
                IdentifyPlantViewModel(container, requireNotNull(plantId))
            else -> error("Unknown ViewModel ${modelClass.name}")
        }
        return vm as T
    }
}
