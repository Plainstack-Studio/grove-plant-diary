package com.grove.plantcare.data.alerts

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class ApiLimitAlert {
    data class PlantNetRemaining(val remaining: Int) : ApiLimitAlert()
    data object PlantNetQuotaExceeded : ApiLimitAlert()
    data object WeatherRateLimited : ApiLimitAlert()
}

class ApiAlertCenter {
    private val _alert = MutableStateFlow<ApiLimitAlert?>(null)
    val alert: StateFlow<ApiLimitAlert?> = _alert.asStateFlow()

    fun show(alert: ApiLimitAlert) {
        _alert.value = alert
    }

    fun dismiss() {
        _alert.value = null
    }
}
