package com.xp.drink_anytime.domain.model

import kotlin.math.roundToInt

enum class DrinkType(
    val id: String,
    val shortName: String,
    val displayName: String,
    val hydrationFactor: Float,
) {
    WATER("water", "纯水", "纯净水", 1.00f),
    SPARKLING("sparkling", "气泡", "气泡水", 1.00f),
    TEA("tea", "热茶", "热茶", 0.95f),
    COFFEE("coffee", "咖啡", "美式咖啡", 0.80f),
    ELECTROLYTE("electrolyte", "电解", "电解质", 1.15f);

    fun toEffectiveMl(rawMl: Int): Int = (rawMl * hydrationFactor).roundToInt()

    companion object {
        fun fromId(id: String?): DrinkType =
            entries.firstOrNull { it.id == id } ?: WATER
    }
}
