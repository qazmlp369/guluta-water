package com.xp.drink_anytime.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.xp.drink_anytime.domain.model.DrinkType
import com.xp.drink_anytime.domain.model.HydrationRecord

@Entity(tableName = "hydration_records")
data class HydrationRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val amountMl: Int,
    val timestamp: Long,
    val drinkType: String = DrinkType.WATER.id,
    val effectiveAmountMl: Int = amountMl,
) {
    fun toDomain(): HydrationRecord = HydrationRecord(
        id = id,
        rawAmountMl = amountMl,
        effectiveAmountMl = if (effectiveAmountMl > 0) effectiveAmountMl else amountMl,
        drinkType = DrinkType.fromId(drinkType),
        timestamp = timestamp,
    )
}
