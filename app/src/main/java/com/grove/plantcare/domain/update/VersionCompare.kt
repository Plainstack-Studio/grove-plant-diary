package com.grove.plantcare.domain.update

object VersionCompare {
    fun normalize(raw: String): String =
        raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
            .trim()

    fun isNewer(latestTag: String, currentVersion: String): Boolean {
        val latest = parse(normalize(latestTag))
        val current = parse(normalize(currentVersion))
        val size = maxOf(latest.size, current.size)
        for (i in 0 until size) {
            val left = latest.getOrElse(i) { 0 }
            val right = current.getOrElse(i) { 0 }
            if (left != right) return left > right
        }
        return false
    }

    private fun parse(version: String): List<Int> =
        version.split('.')
            .map { part -> part.filter { it.isDigit() }.toIntOrNull() ?: 0 }
            .ifEmpty { listOf(0) }
}
