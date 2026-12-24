package com.xp.drink_anytime.domain.model

data class HydrationRecord(
    val id: Long = 0L,
    val rawAmountMl: Int,
    val effectiveAmountMl: Int,
    val drinkType: DrinkType,
    val timestamp: Long,
)
