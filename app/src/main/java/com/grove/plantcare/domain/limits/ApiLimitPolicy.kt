package com.grove.plantcare.domain.limits

object ApiLimitPolicy {
    const val PLANTNET_WARN_AT_OR_BELOW = 25

    fun shouldWarnPlantNetRemaining(remaining: Int?): Boolean =
        remaining != null && remaining <= PLANTNET_WARN_AT_OR_BELOW

    fun isQuotaOrRateLimit(httpCode: Int, body: String? = null): Boolean {
        if (httpCode == 429) return true
        val text = body.orEmpty().lowercase()
        return httpCode in listOf(402, 403) && (
            text.contains("quota") ||
                text.contains("limit") ||
                text.contains("rate")
            )
    }
}
