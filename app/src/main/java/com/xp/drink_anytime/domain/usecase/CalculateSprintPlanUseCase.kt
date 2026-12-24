package com.xp.drink_anytime.domain.usecase

import com.xp.drink_anytime.domain.model.SprintPlan
import javax.inject.Inject
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

class CalculateSprintPlanUseCase @Inject constructor() {

    operator fun invoke(totalMl: Int, durationHours: Int, preferredCupMl: Int = 250): SprintPlan {
        val safeTotal = totalMl.coerceIn(200, 4000)
        val safeHours = durationHours.coerceIn(1, 12)
        val safeCup = preferredCupMl.coerceIn(100, 600)

        val count = max(1, ceil(safeTotal.toDouble() / safeCup).toInt())
        val rawInterval = (safeHours * 60) / count
        val interval = max(15, rawInterval)
        val adjustedCount = max(1, (safeHours * 60) / interval)
        val finalCount = minOf(count, adjustedCount)
        val dose = (safeTotal.toFloat() / finalCount).roundToInt()

        return SprintPlan(
            totalMl = safeTotal,
            durationHours = safeHours,
            reminderCount = finalCount,
            doseMl = dose,
            intervalMinutes = interval,
        )
    }
}
