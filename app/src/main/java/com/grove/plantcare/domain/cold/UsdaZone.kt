package com.grove.plantcare.domain.cold

/**
 * USDA Plant Hardiness Zones from 3a through 13b.
 * Rank increases as the climate gets warmer, so 10a is colder than 10b.
 */
data class UsdaZone(
    val number: Int,
    val half: Char,
) : Comparable<UsdaZone> {
    init {
        require(number in 3..13) { "USDA zone number must be between 3 and 13" }
        require(half == 'a' || half == 'b') { "USDA zone half must be a or b" }
    }

    val label: String get() = "$number$half"

    /** Half-zone steps from 3a (0) through 13b (21). */
    val rank: Int get() = (number - 3) * 2 + if (half == 'b') 1 else 0

    /**
     * Lower bound of the zone's average annual extreme minimum temperature, °F.
     * USDA bands are 5°F wide; the "a" half is the colder 5°F slice.
     */
    val extremeMinLowF: Double
        get() {
            val zoneFloor = -40.0 + (number - 1) * 10.0
            return if (half == 'a') zoneFloor else zoneFloor + 5.0
        }

    val extremeMinHighF: Double get() = extremeMinLowF + 5.0

    fun isColderThan(other: UsdaZone): Boolean = rank < other.rank

    fun isWarmerThan(other: UsdaZone): Boolean = rank > other.rank

    /** A plant hardy to [this] zone can live outdoors in [userZone] when userZone is this warm or warmer. */
    fun hardyIn(userZone: UsdaZone): Boolean = userZone.rank >= rank

    fun halfStepsColderThan(plantZone: UsdaZone): Int = (plantZone.rank - rank).coerceAtLeast(0)

    override fun compareTo(other: UsdaZone): Int = rank.compareTo(other.rank)

    override fun toString(): String = label

    companion object {
        val ALL: List<UsdaZone> = buildList {
            for (n in 3..13) {
                add(UsdaZone(n, 'a'))
                add(UsdaZone(n, 'b'))
            }
        }

        fun parse(raw: String): UsdaZone {
            val cleaned = raw.trim().lowercase()
            require(cleaned.length >= 2) { "Invalid USDA zone: $raw" }
            val half = cleaned.last()
            val number = cleaned.dropLast(1).toIntOrNull()
                ?: throw IllegalArgumentException("Invalid USDA zone: $raw")
            return UsdaZone(number, half)
        }

        fun parseOrNull(raw: String?): UsdaZone? =
            raw?.takeIf { it.isNotBlank() }?.let { runCatching { parse(it) }.getOrNull() }
    }
}
