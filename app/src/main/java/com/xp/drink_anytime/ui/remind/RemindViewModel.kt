package com.xp.drink_anytime.ui.remind

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xp.drink_anytime.domain.model.ReminderMode
import com.xp.drink_anytime.domain.model.ReminderSlot
import com.xp.drink_anytime.domain.model.ReminderSlotStatus
import com.xp.drink_anytime.domain.model.ReminderSoundType
import com.xp.drink_anytime.domain.model.SprintPlan
import com.xp.drink_anytime.domain.model.UserSettings
import com.xp.drink_anytime.domain.repository.HydrationRepository
import com.xp.drink_anytime.domain.repository.SettingsRepository
import com.xp.drink_anytime.domain.usecase.BuildDailyTimelineUseCase
import com.xp.drink_anytime.domain.usecase.CalculateSprintPlanUseCase
import com.xp.drink_anytime.domain.usecase.SprintScheduleResult
import com.xp.drink_anytime.reminder.ReminderNotificationHelper
import com.xp.drink_anytime.reminder.ReminderScheduler
import com.xp.drink_anytime.reminder.ReminderSoundPlayer
import com.xp.drink_anytime.widget.HydrationWidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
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
class RemindViewModel @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
    private val settingsRepository: SettingsRepository,
    private val hydrationRepository: HydrationRepository,
    private val buildDailyTimelineUseCase: BuildDailyTimelineUseCase,
    private val calculateSprintPlanUseCase: CalculateSprintPlanUseCase,
    private val reminderScheduler: ReminderScheduler,
    private val notificationHelper: ReminderNotificationHelper,
) : ViewModel() {

    private val _testStatusBanner = MutableStateFlow<String?>(null)
    val testStatusBanner: StateFlow<String?> = _testStatusBanner.asStateFlow()

    private val _modeNoticeBanner = MutableStateFlow<String?>(null)
    val modeNoticeBanner: StateFlow<String?> = _modeNoticeBanner.asStateFlow()

    private val foregroundTick = MutableStateFlow(0L)

    fun refreshOnForeground() {
        foregroundTick.value = System.currentTimeMillis()
    }

    private val todayStartMillis: Long
        get() = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    val uiState: StateFlow<RemindUiState> = foregroundTick.flatMapLatest {
        val currentDayStart = todayStartMillis
        combine(
            settingsRepository.settings,
            hydrationRepository.observeRecordsSince(currentDayStart),
        ) { settings, todayRecords ->
            val now = System.currentTimeMillis()
            val cal = Calendar.getInstance()
            val todayDrinkMinutes = todayRecords
                .filter { it.timestamp >= currentDayStart }
                .map { rec ->
                    cal.timeInMillis = rec.timestamp
                    cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                }

            val plan = calculateSprintPlanUseCase(
                totalMl = settings.sprintGoalMl,
                durationHours = settings.sprintDurationHours,
                preferredCupMl = settings.selectedVolumeMl,
            )

            val sprintSchedule = if (settings.reminderMode == ReminderMode.SPRINT) {
                buildDailyTimelineUseCase.computeSprintSchedule(
                    settings = settings,
                    plan = plan,
                    baseMillis = now,
                    configuredEndMillis = settings.sprintEndTimeMillis,
                )
            } else {
                null
            }

            val slots = if (settings.reminderMode == ReminderMode.SPRINT && sprintSchedule != null) {
                buildSprintSlots(plan, sprintSchedule, now)
            } else {
                buildDailyTimelineUseCase(
                    settings = settings,
                    nowMillis = now,
                    todayDrinkMinutes = todayDrinkMinutes,
                )
            }

            val (nextTime, countdown) = buildNextInfo(settings, plan, sprintSchedule, now)
            val sprintNotice = sprintSchedule?.let { buildSprintWindowNotice(settings, it, now) }
            RemindUiState(
                reminderEnabled = settings.reminderEnabled,
                mode = settings.reminderMode,
                startHour = settings.startHour,
                startMinute = settings.startMinute,
                endHour = settings.endHour,
                endMinute = settings.endMinute,
                intervalMinutes = settings.intervalMinutes,
                noonQuietEnabled = settings.noonQuietEnabled,
                noonQuietStartMinutes = settings.noonQuietStartMinutes,
                noonQuietEndMinutes = settings.noonQuietEndMinutes,
                soundEnabled = settings.soundEnabled,
                vibrationEnabled = settings.vibrationEnabled,
                soundType = settings.reminderSoundType,
                customSoundUri = settings.customSoundUri,
                soundDisplayLabel = settings.soundDisplayLabel,
                timelineSlots = slots,
                nextTimeLabel = nextTime,
                nextCountdownText = countdown,
                sprintGoalMl = settings.sprintGoalMl,
                sprintDurationHours = settings.sprintDurationHours,
                sprintPlan = plan,
                sprintWindowNotice = sprintNotice,
                sprintDeferredToNextWindow = sprintSchedule?.deferredToNextWindow == true,
                preferredReminderMl = settings.selectedVolumeMl,
                defaultPreviewMl = if (settings.reminderMode == ReminderMode.SPRINT) plan.doseMl else settings.selectedVolumeMl,
                todayDrinkCount = todayDrinkMinutes.size,
            )
        }
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = RemindUiState(),
        )

    fun toggleMaster(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateReminderEnabled(enabled)
            reminderScheduler.syncSchedule()
            HydrationWidgetUpdater.refreshAllAsync(appContext)
        }
    }

    fun selectMode(mode: ReminderMode) {
        viewModelScope.launch {
            settingsRepository.updateReminderMode(mode)
            if (mode == ReminderMode.SPRINT) {
                val now = System.currentTimeMillis()
                val snapshot = settingsRepository.getSnapshot().copy(
                    reminderMode = ReminderMode.SPRINT,
                    sprintEndTimeMillis = 0L,
                )
                val plan = calculateSprintPlanUseCase(
                    totalMl = snapshot.sprintGoalMl,
                    durationHours = snapshot.sprintDurationHours,
                    preferredCupMl = snapshot.selectedVolumeMl,
                )
                val schedule = buildDailyTimelineUseCase.computeSprintSchedule(
                    settings = snapshot,
                    plan = plan,
                    baseMillis = now,
                    configuredEndMillis = 0L,
                )
                settingsRepository.updateSprintConfig(
                    goalMl = snapshot.sprintGoalMl,
                    durationHours = snapshot.sprintDurationHours,
                    endTimeMillis = schedule.effectiveEndMillis,
                )
                val notice = buildSprintWindowNotice(snapshot, schedule, now)
                _modeNoticeBanner.value = notice ?: String.format(
                    Locale.CHINA,
                    "冲刺已启动！同样受提醒时段 %02d:%02d–%02d:%02d 保护，绝不半夜打扰",
                    snapshot.startHour,
                    snapshot.startMinute,
                    snapshot.endHour,
                    snapshot.endMinute,
                )
            } else {
                _modeNoticeBanner.value = null
            }
            reminderScheduler.syncSchedule()
            HydrationWidgetUpdater.refreshAllAsync(appContext)
        }
    }

    fun clearModeNoticeBanner() {
        _modeNoticeBanner.value = null
    }

    /** 立刻发送一条高优先级测试通知（含智能手表/手环穿戴动作，方便当场核验横幅与腕上震动）。 */
    fun sendImmediateTestNotification() {
        viewModelScope.launch(Dispatchers.IO) {
            val settings = settingsRepository.getSnapshot()
            val todayMl = runCatching {
                hydrationRepository.observeRecordsSince(todayStartMillis).first().sumOf { it.effectiveAmountMl }
            }.getOrDefault(0)
            val suggestedMl = uiState.value.defaultPreviewMl
            val sent = notificationHelper.showHydrationReminder(
                suggestedMl = suggestedMl,
                settings = settings,
                todayEffectiveMl = todayMl,
                isTest = true,
            )
            if (sent && settings.soundEnabled) {
                ReminderSoundPlayer.play(appContext, settings)
            }
            _testStatusBanner.value = if (sent) {
                "已发出测试通知！横幅与已配对手表/手环会立即同步提醒"
            } else {
                "通知权限未开启，请先点击上方红灯项授予通知权限"
            }
        }
    }

    /** 预约 5 秒后真实精准闹钟：点击后可直接按电源键锁屏，实测息屏亮屏弹窗与手表震动。 */
    fun scheduleFiveSecondLockscreenTest() {
        viewModelScope.launch(Dispatchers.IO) {
            val suggestedMl = uiState.value.defaultPreviewMl
            reminderScheduler.scheduleTestReminderInSeconds(seconds = 5, suggestedMl = suggestedMl)
            _testStatusBanner.value = "已设好 5 秒后真实闹钟！现在可按电源键锁屏等待唤醒"
        }
    }

    fun clearTestStatusBanner() {
        _testStatusBanner.value = null
    }

    fun updateWakeWindow(startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
        viewModelScope.launch {
            settingsRepository.updateWakeWindow(
                startHour = startHour,
                endHour = endHour,
                startMinute = startMinute,
                endMinute = endMinute,
            )
            reminderScheduler.syncSchedule()
            HydrationWidgetUpdater.refreshAllAsync(appContext)
        }
    }

    fun updateIntervalMinutes(minutes: Int) {
        viewModelScope.launch {
            settingsRepository.updateIntervalMinutes(minutes)
            reminderScheduler.syncSchedule()
            HydrationWidgetUpdater.refreshAllAsync(appContext)
        }
    }

    fun toggleNoonQuiet(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateNoonQuiet(enabled)
            reminderScheduler.syncSchedule()
        }
    }

    fun updateNoonQuietWindow(startMinutes: Int, endMinutes: Int) {
        viewModelScope.launch {
            settingsRepository.updateNoonQuietWindow(startMinutes, endMinutes)
            reminderScheduler.syncSchedule()
        }
    }

    fun toggleSoundAndVibration(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateSoundAndVibration(enabled, enabled)
            if (!enabled) ReminderSoundPlayer.stop()
        }
    }

    fun updateCustomReminderSound(
        type: ReminderSoundType,
        uriOrPath: String,
        displayName: String,
    ) {
        viewModelScope.launch {
            settingsRepository.updateCustomReminderSound(type, uriOrPath, displayName)
        }
    }

    fun updatePreferredReminderMl(volumeMl: Int) {
        viewModelScope.launch {
            settingsRepository.updateSelectedVolume(volumeMl.coerceIn(10, 1000))
            reminderScheduler.syncSchedule()
        }
    }

    fun updateSprintConfig(goalMl: Int, durationHours: Int) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val safeGoal = goalMl.coerceIn(300, 4000)
            val safeHours = durationHours.coerceIn(1, 12)
            val snapshot = settingsRepository.getSnapshot().copy(
                sprintGoalMl = safeGoal,
                sprintDurationHours = safeHours,
                sprintEndTimeMillis = 0L,
            )
            val freshEnd = if (snapshot.reminderMode == ReminderMode.SPRINT) {
                val plan = calculateSprintPlanUseCase(
                    totalMl = safeGoal,
                    durationHours = safeHours,
                    preferredCupMl = snapshot.selectedVolumeMl,
                )
                val schedule = buildDailyTimelineUseCase.computeSprintSchedule(
                    settings = snapshot,
                    plan = plan,
                    baseMillis = now,
                    configuredEndMillis = 0L,
                )
                buildSprintWindowNotice(snapshot, schedule, now)?.let { _modeNoticeBanner.value = it }
                schedule.effectiveEndMillis
            } else {
                0L
            }
            settingsRepository.updateSprintConfig(
                goalMl = safeGoal,
                durationHours = safeHours,
                endTimeMillis = freshEnd,
            )
            if (snapshot.reminderMode == ReminderMode.SPRINT && snapshot.reminderEnabled) {
                reminderScheduler.syncSchedule()
                HydrationWidgetUpdater.refreshAllAsync(appContext)
            }
        }
    }

    fun adjustSprintGoal(deltaMl: Int) {
        val s = uiState.value
        updateSprintConfig(s.sprintGoalMl + deltaMl, s.sprintDurationHours)
    }

    fun adjustSprintHours(deltaHours: Int) {
        val s = uiState.value
        updateSprintConfig(s.sprintGoalMl, s.sprintDurationHours + deltaHours)
    }

    private fun buildSprintSlots(
        plan: SprintPlan,
        schedule: SprintScheduleResult,
        nowMillis: Long,
    ): List<ReminderSlot> {
        val fmt = SimpleDateFormat("HH:mm", Locale.US)
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val todayDay = nowCal.get(Calendar.YEAR) * 400 + nowCal.get(Calendar.DAY_OF_YEAR)
        val cal = Calendar.getInstance()
        return schedule.triggerMillisList.mapIndexed { idx, targetMillis ->
            cal.timeInMillis = targetMillis
            val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
            val targetDay = cal.get(Calendar.YEAR) * 400 + cal.get(Calendar.DAY_OF_YEAR)
            val dayPrefix = if (targetDay > todayDay) "明 " else ""
            ReminderSlot(
                minuteOfDay = minuteOfDay,
                label = "$dayPrefix${fmt.format(Date(targetMillis))}",
                status = if (idx == 0) ReminderSlotStatus.NEXT else ReminderSlotStatus.UPCOMING,
                subText = "+${plan.doseMl}ml",
            )
        }
    }

    private fun buildSprintWindowNotice(
        settings: UserSettings,
        schedule: SprintScheduleResult,
        nowMillis: Long,
    ): String? {
        val rangeLabel = String.format(
            Locale.US,
            "%02d:%02d–%02d:%02d",
            settings.startHour,
            settings.startMinute,
            settings.endHour,
            settings.endMinute,
        )
        val firstTrigger = schedule.triggerMillisList.firstOrNull()
        val firstTimeText = firstTrigger?.let { SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(it)) } ?: ""
        return when {
            schedule.deferredToNextWindow -> {
                val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
                val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                val inNoon = settings.noonQuietEnabled &&
                    nowMin in settings.noonQuietStartMinutes until settings.noonQuietEndMinutes
                if (inNoon) {
                    "当前处于午休免打扰时段，冲刺已自动顺延至 $firstTimeText 启动，不打扰休息"
                } else {
                    val dayWord = if (firstTrigger != null && isNextDay(nowMillis, firstTrigger)) "明日 " else "今日 "
                    "当前不在提醒时段（$rangeLabel）内，冲刺已自动顺延至 ${dayWord}${firstTimeText} 启动，夜间绝不打扰"
                }
            }
            schedule.clippedByNightWindow -> {
                val endLabel = String.format(Locale.US, "%02d:%02d", settings.endHour, settings.endMinute)
                "冲刺同样遵守 $rangeLabel 提醒时段，超出 $endLabel 的夜间波次已自动静音"
            }
            else -> null
        }
    }

    private fun isNextDay(nowMillis: Long, targetMillis: Long): Boolean {
        val c1 = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val c2 = Calendar.getInstance().apply { timeInMillis = targetMillis }
        return c2.get(Calendar.YEAR) != c1.get(Calendar.YEAR) ||
            c2.get(Calendar.DAY_OF_YEAR) != c1.get(Calendar.DAY_OF_YEAR)
    }

    private fun buildNextInfo(
        settings: UserSettings,
        plan: SprintPlan,
        sprintSchedule: SprintScheduleResult?,
        now: Long,
    ): Pair<String, String> {
        if (!settings.reminderEnabled) return "已暂停" to "开启开关恢复智能节律提醒"
        val suggestMl = if (settings.reminderMode == ReminderMode.SPRINT) plan.doseMl else settings.selectedVolumeMl
        val storedValid = settings.nextReminderTimeMillis > now &&
            buildDailyTimelineUseCase.isWithinAllowedWindow(settings, settings.nextReminderTimeMillis, respectNoonQuiet = true)
        val target = if (storedValid) {
            settings.nextReminderTimeMillis
        } else if (settings.reminderMode == ReminderMode.SPRINT) {
            sprintSchedule?.triggerMillisList?.firstOrNull()
                ?: buildDailyTimelineUseCase.computeNextTriggerMillis(settings, now)
        } else {
            buildDailyTimelineUseCase.computeNextTriggerMillis(settings, now)
        }
        val timeLabel = SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(target))
        val diffMins = ((target - now) / 60_000L).coerceAtLeast(1)
        val dayPrefix = if (isNextDay(now, target)) "明日 " else ""
        val cd = if (diffMins < 60) {
            "$diffMins 分钟后提醒 · 建议 $suggestMl ml"
        } else {
            val h = diffMins / 60
            val m = diffMins % 60
            if (m == 0L) "${dayPrefix}$h 小时后提醒 · 建议 $suggestMl ml"
            else "${dayPrefix}${h}小时${m}分后提醒 · 建议 $suggestMl ml"
        }
        return timeLabel to cd
    }
}
