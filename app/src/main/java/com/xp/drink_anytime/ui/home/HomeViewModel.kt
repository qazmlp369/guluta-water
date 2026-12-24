package com.xp.drink_anytime.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xp.drink_anytime.data.repository.HydrationRepositoryImpl
import com.xp.drink_anytime.domain.model.DrinkType
import com.xp.drink_anytime.domain.model.HydrationRecord
import com.xp.drink_anytime.domain.model.MascotColorStyle
import com.xp.drink_anytime.domain.model.MascotSpecies
import com.xp.drink_anytime.domain.model.ReminderMode
import com.xp.drink_anytime.domain.model.UserSettings
import com.xp.drink_anytime.domain.repository.HydrationRepository
import com.xp.drink_anytime.domain.repository.SettingsRepository
import com.xp.drink_anytime.domain.usecase.BuildDailyTimelineUseCase
import com.xp.drink_anytime.reminder.ReminderScheduler
import com.xp.drink_anytime.ui.components.UndoToastData
import com.xp.drink_anytime.widget.HydrationWidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
    private val hydrationRepository: HydrationRepository,
    private val settingsRepository: SettingsRepository,
    private val buildDailyTimelineUseCase: BuildDailyTimelineUseCase,
    private val reminderScheduler: ReminderScheduler,
) : ViewModel() {

    private val toastData = MutableStateFlow<UndoToastData?>(null)
    private val feedImpulseKey = MutableStateFlow(0)
    private val foregroundTick = MutableStateFlow(0L)

    fun refreshOnForeground() {
        foregroundTick.value = System.currentTimeMillis()
    }

    private fun computeSevenDaysAgoStartMillis(): Long = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -6)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    val uiState: StateFlow<HomeUiState> = foregroundTick.flatMapLatest {
        combine(
            hydrationRepository.observeRecordsSince(computeSevenDaysAgoStartMillis()),
            settingsRepository.settings,
            toastData,
            feedImpulseKey,
        ) { recentRecords, settings, toast, feedKey ->
            val nowMillis = System.currentTimeMillis()
            val todayStart = startOfTodayMillis()
            val todayRecords = recentRecords.filter { it.timestamp >= todayStart }
            val totalEff = todayRecords.sumOf { it.effectiveAmountMl }

            val breakdown = DrinkBreakdown(
                waterMl = todayRecords
                    .filter { it.drinkType == DrinkType.WATER || it.drinkType == DrinkType.SPARKLING }
                    .sumOf { it.effectiveAmountMl },
                teaMl = todayRecords.filter { it.drinkType == DrinkType.TEA }.sumOf { it.effectiveAmountMl },
                coffeeMl = todayRecords.filter { it.drinkType == DrinkType.COFFEE }.sumOf { it.effectiveAmountMl },
                electrolyteMl = todayRecords.filter { it.drinkType == DrinkType.ELECTROLYTE }.sumOf { it.effectiveAmountMl },
            )

            val weekDots = buildWeekGoalDots(recentRecords, settings.dailyGoalMl, nowMillis)
            val streak = hydrationRepository.computeCurrentStreakDays()
            val (timeLabel, cdVal, cdUnit) = buildReminderCountdown(settings, nowMillis)
            val summary = if (settings.reminderMode == ReminderMode.SPRINT) {
                "冲刺中 · ${settings.sprintDurationHours}h 冲 ${settings.sprintGoalMl}ml"
            } else {
                buildString {
                    append("每 ${settings.intervalMinutes} 分")
                    if (settings.noonQuietEnabled) append(" · 午休免打扰")
                }
            }

            HomeUiState(
                isLoaded = true,
                dateHeader = SimpleDateFormat("M月d日 · E", Locale.CHINA).format(Date(nowMillis)),
                todayEffectiveMl = totalEff,
                dailyGoalMl = settings.dailyGoalMl,
                weightKg = settings.weightKg,
                streakDays = streak,
                selectedDrink = settings.selectedDrink,
                customVolumeMl = settings.customVolumeMl,
                quickCupVolumes = settings.quickCupVolumes,
                mascot = settings.mascot,
                feedImpulseKey = feedKey,
                todayBreakdown = breakdown,
                weekGoalDots = weekDots,
                todayRecords = todayRecords,
                reminderEnabled = settings.reminderEnabled,
                nextReminderTimeLabel = timeLabel,
                nextReminderCountdownValue = cdVal,
                nextReminderCountdownUnit = cdUnit,
                reminderSubSummary = if (settings.reminderEnabled) summary else "提醒已暂停 · 轻点开启",
                toastData = toast,
            )
        }
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState(),
        )

    fun selectDrink(drinkType: DrinkType) {
        viewModelScope.launch {
            settingsRepository.updateSelectedDrink(drinkType)
        }
    }

    fun recordIntake(rawAmountMl: Int) {
        viewModelScope.launch {
            val current = uiState.value
            val drink = current.selectedDrink
            val inserted = hydrationRepository.addRecord(rawAmountMl, drink)
            feedImpulseKey.value += 1
            reminderScheduler.syncSchedule()
            HydrationWidgetUpdater.refreshAllAsync(appContext)

            val newTotal = current.todayEffectiveMl + inserted.effectiveAmountMl
            val pct = ((newTotal * 100f) / current.dailyGoalMl.coerceAtLeast(1)).toInt()
            val sub = if (inserted.rawAmountMl != inserted.effectiveAmountMl) {
                "实饮 ${inserted.rawAmountMl}ml · ${current.mascot.displayName}更开心啦（$pct%）"
            } else {
                "${current.mascot.displayName}元气值 +1 · 今日进度 $pct%"
            }
            toastData.value = UndoToastData(
                id = System.nanoTime(),
                recordId = inserted.id,
                drinkType = drink,
                title = "已记录 ${drink.displayName} +${inserted.effectiveAmountMl} ml",
                subtitle = sub,
            )
        }
    }

    fun updateQuickCupSlot(slotIndex: Int, newVolumeMl: Int, alsoRecordNow: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateQuickCupVolume(slotIndex, newVolumeMl)
            if (alsoRecordNow) {
                recordIntake(newVolumeMl)
            } else {
                HydrationWidgetUpdater.refreshAllAsync(appContext)
            }
        }
    }

    fun updateMascot(species: MascotSpecies, colorStyle: MascotColorStyle, nickname: String) {
        viewModelScope.launch {
            settingsRepository.updateMascot(species, colorStyle, nickname)
            feedImpulseKey.value += 1
            HydrationWidgetUpdater.refreshAllAsync(appContext)
        }
    }

    fun deleteRecord(recordId: Long) {
        viewModelScope.launch {
            hydrationRepository.deleteRecordById(recordId)
            if (toastData.value?.recordId == recordId) {
                toastData.value = null
            }
            HydrationWidgetUpdater.refreshAllAsync(appContext)
        }
    }

    fun dismissToast() {
        toastData.value = null
    }

    fun updateDailyGoal(goalMl: Int) {
        viewModelScope.launch {
            settingsRepository.updateDailyGoal(goalMl)
            HydrationWidgetUpdater.refreshAllAsync(appContext)
        }
    }

    fun updateDailyGoalAndWeight(goalMl: Int, weightKg: Int) {
        viewModelScope.launch {
            settingsRepository.updateDailyGoalAndWeight(goalMl, weightKg)
            HydrationWidgetUpdater.refreshAllAsync(appContext)
        }
    }

    fun updateWeightAndGoal(weightKg: Int) {
        viewModelScope.launch {
            settingsRepository.updateWeightAndGoal(weightKg)
            HydrationWidgetUpdater.refreshAllAsync(appContext)
        }
    }

    private fun startOfTodayMillis(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun buildWeekGoalDots(
        records: List<HydrationRecord>,
        goalMl: Int,
        nowMillis: Long,
    ): List<Boolean> {
        val cal = Calendar.getInstance()
        val buckets = mutableMapOf<Long, Int>()
        for (rec in records) {
            val key = HydrationRepositoryImpl.localEpochDay(rec.timestamp, cal)
            buckets[key] = (buckets[key] ?: 0) + rec.effectiveAmountMl
        }
        val todayKey = HydrationRepositoryImpl.localEpochDay(nowMillis, cal)
        return (6 downTo 0).map { offset ->
            (buckets[todayKey - offset] ?: 0) >= goalMl
        }
    }

    private fun buildReminderCountdown(
        settings: UserSettings,
        now: Long,
    ): Triple<String, String, String> {
        if (!settings.reminderEnabled) return Triple("已静音", "关闭", "")
        val storedValid = settings.nextReminderTimeMillis > now &&
            buildDailyTimelineUseCase.isWithinAllowedWindow(settings, settings.nextReminderTimeMillis, respectNoonQuiet = true)
        val target = if (storedValid) {
            settings.nextReminderTimeMillis
        } else {
            buildDailyTimelineUseCase.computeNextTriggerMillis(settings, now)
        }
        val timeFmt = SimpleDateFormat("HH:mm", Locale.CHINA)
        val timeLabel = timeFmt.format(Date(target))
        val diffMins = ((target - now) / 60_000L).coerceAtLeast(1)
        return if (diffMins < 60) {
            Triple(timeLabel, diffMins.toString(), "分钟后")
        } else {
            val hrs = diffMins / 60
            Triple(timeLabel, "${hrs}h", "${diffMins % 60}m后")
        }
    }
}
