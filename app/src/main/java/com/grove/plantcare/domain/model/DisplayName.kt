package com.grove.plantcare.domain.model

object DisplayName {
    fun primary(nickname: String?, commonName: String, scientificName: String): String {
        val nick = nickname?.trim().orEmpty()
        if (nick.isNotEmpty()) return nick
        val common = commonName.trim()
        if (common.isNotEmpty()) return common
        return scientificName.trim().ifBlank { "Untitled plant" }
    }

    fun hasNickname(nickname: String?): Boolean = !nickname.isNullOrBlank()
}
