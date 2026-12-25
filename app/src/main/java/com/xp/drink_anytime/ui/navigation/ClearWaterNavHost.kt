package com.xp.drink_anytime.ui.navigation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xp.drink_anytime.ops.RemoteOpsPlugin
import com.xp.drink_anytime.reminder.ReminderActivity
import com.xp.drink_anytime.reminder.ReminderHealthInspector
import com.xp.drink_anytime.reminder.ReminderNotificationHelper
import com.xp.drink_anytime.reminder.ReminderReceiver
import com.xp.drink_anytime.ui.components.WidgetGallerySheet
import com.xp.drink_anytime.ui.components.WidgetPermissionGuideDialog
import com.xp.drink_anytime.ui.components.WidgetStudioBridge
import com.xp.drink_anytime.ui.home.HomeScreen
import com.xp.drink_anytime.ui.icons.AntIcons
import com.xp.drink_anytime.ui.remind.RemindScreen
import com.xp.drink_anytime.ui.stats.StatsScreen
import com.xp.drink_anytime.ui.theme.ClearWaterBackdrop
import com.xp.drink_anytime.ui.theme.ClearWaterThemeTokens
import com.xp.drink_anytime.ui.theme.LocalPageActive
import com.xp.drink_anytime.widget.HydrationWidgetUpdater
import com.xp.drink_anytime.widget.PinWidgetResult
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface RemoteOverlayEntryPoint {
    fun remoteOpsPlugin(): RemoteOpsPlugin
    fun reminderNotificationHelper(): ReminderNotificationHelper
}

private enum class TopDestination(
    val index: Int,
    val label: String,
    val icon: ImageVector,
) {
    HOME(0, "概览", AntIcons.Dashboard),
    REMIND(1, "提醒", AntIcons.Bell),
    STATS(2, "统计", AntIcons.Chart),
}

/**
 * 咕噜獭顶层根壳（极致 120fps 零卡顿切页架构）：
 * 1. 全屏零重组预缓存弥散画布 [ClearWaterBackdrop]，切页与冲刺切换 0 重组；
 * 2. 双层零重排保活容器 [KeepAliveTabHost]：
 *    - 首帧提交到屏幕后立即在 120ms / 240ms 空闲帧静默预热提醒页与统计页，确保用户刚进 App 点底栏时目标页已常驻就绪；
 *    - 若用户在极短时间内首次切到未预热页，主动等待一帧 `withFrameNanos` 让首帧组合完成后再启动 200ms GPU 滑移，绝不吞帧瞬移；
 * 3. GPU 物理弹簧滑移三色语义底栏（动画值读取推迟至 graphicsLayer，切页期间 0 重组）。
 */
@Composable
fun ClearWaterAppRoot() {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val haptic = LocalHapticFeedback.current

    val remoteEntryPoint = remember(appContext) {
        EntryPointAccessors.fromApplication(appContext, RemoteOverlayEntryPoint::class.java)
    }
    val remoteOps = remember(remoteEntryPoint) { remoteEntryPoint.remoteOpsPlugin() }
    val notificationHelper = remember(remoteEntryPoint) { remoteEntryPoint.reminderNotificationHelper() }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, remoteOps) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                remoteOps.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val remoteSnapshot by remoteOps.snapshot.collectAsStateWithLifecycle()
    val showWidgetGallery by WidgetStudioBridge.showGallery.collectAsStateWithLifecycle()
    val widgetGuideRequest by WidgetStudioBridge.pendingGuide.collectAsStateWithLifecycle()
    val homeNavTick by WidgetStudioBridge.homeNavigationTick.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var remindSprintActive by remember { mutableStateOf(false) }

    LaunchedEffect(homeNavTick) {
        if (homeNavTick > 0L) {
            selectedTab = TopDestination.HOME.index
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        // 延后通知权限弹窗检查至首帧稳定，避免刚进 App 时弹出系统弹窗打断首屏渲染
        delay(600L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // 冷启动延后 950ms 在 IO 线程清理历史废弃通知渠道并执行可插拔远程扩展检查（开源版自动空实现），0ms 阻塞首帧
    LaunchedEffect(appContext) {
        delay(950L)
        launch(Dispatchers.IO) { runCatching { notificationHelper.cleanupLegacyChannelsOnce() } }
        launch(Dispatchers.IO) { runCatching { remoteOps.checkOnLaunch() } }
    }

    val openFullScreenReminder: (Int) -> Unit = remember(context) {
        { suggestedMl ->
            val intent = Intent(context, ReminderActivity::class.java).apply {
                putExtra(ReminderReceiver.EXTRA_SUGGESTED_ML, suggestedMl)
            }
            context.startActivity(intent)
        }
    }

    val selectTab: (Int) -> Unit = remember {
        { target ->
            val clamped = target.coerceIn(0, TopDestination.entries.lastIndex)
            if (clamped != selectedTab) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                selectedTab = clamped
            }
        }
    }

    val backdropTabPos = animateFloatAsState(
        targetValue = selectedTab.toFloat(),
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "backdropTabPos",
    )
    val sprintOverlayAlpha = animateFloatAsState(
        targetValue = if (selectedTab == TopDestination.REMIND.index && remindSprintActive) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "backdropSprintAlpha",
    )

    ClearWaterBackdrop(
        tabPositionProvider = { backdropTabPos.value },
        sprintWeightProvider = { sprintOverlayAlpha.value },
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
            ) {
                KeepAliveTabHost(
                    selectedTabIndex = selectedTab,
                    remoteCapabilitiesEnabled = remoteSnapshot.remoteCapabilitiesEnabled,
                    hasAnnouncement = remoteSnapshot.hasAnnouncement,
                    homeAnnouncementDock = { remoteOps.HomeAnnouncementDock() },
                    onOpenAnnouncement = { remoteOps.openLatestAnnouncement() },
                    appVersionName = remoteSnapshot.appVersionName,
                    checkingUpdate = remoteSnapshot.checkingUpdate,
                    updateCheckMessage = remoteSnapshot.updateCheckMessage,
                    onCheckUpdate = { remoteOps.checkUpdateManually() },
                    onClearUpdateMessage = { remoteOps.clearUpdateCheckMessage() },
                    onSelectTab = selectTab,
                    onOpenReminderPreview = openFullScreenReminder,
                    onRemindSprintChanged = { remindSprintActive = it },
                )
            }

            ClearWaterBottomBar(
                selectedIndex = selectedTab,
                sprintActive = selectedTab == TopDestination.REMIND.index && remindSprintActive,
                onSelect = selectTab,
                modifier = Modifier.align(Alignment.BottomCenter),
            )

            // 柔彩绘本风「桌面小卡片工坊」抽屉（5 款多彩尺寸可视化挑选）
            if (showWidgetGallery) {
                WidgetGallerySheet(
                    onPickStyle = { style ->
                        val result = HydrationWidgetUpdater.requestPinWidget(context, style)
                        WidgetStudioBridge.closeGallery()
                        if (result != PinWidgetResult.REQUESTED) {
                            WidgetStudioBridge.showGuide(
                                style = style,
                                needXiaomiPermission = result == PinWidgetResult.NEED_XIAOMI_SHORTCUT_PERMISSION,
                            )
                        }
                    },
                    onDismiss = { WidgetStudioBridge.closeGallery() },
                )
            }

            // 柔彩绘本风「添加桌面卡片指引」弹窗（全面替换原生生硬白框 AlertDialog）
            widgetGuideRequest?.let { req ->
                WidgetPermissionGuideDialog(
                    request = req,
                    onOpenPermission = {
                        WidgetStudioBridge.dismissGuide()
                        ReminderHealthInspector.openRomPermissionSettings(context)
                    },
                    onDismiss = { WidgetStudioBridge.dismissGuide() },
                )
            }

            // 可插拔顶层覆盖层（开源离线版为空实现；个人发行版承载远程公告弹层与强制更新弹窗）
            remoteOps.RootOverlays()
        }
    }
}

@Composable
private fun KeepAliveTabHost(
    selectedTabIndex: Int,
    remoteCapabilitiesEnabled: Boolean,
    hasAnnouncement: Boolean,
    homeAnnouncementDock: @Composable () -> Unit,
    onOpenAnnouncement: () -> Unit,
    appVersionName: String,
    checkingUpdate: Boolean,
    updateCheckMessage: String?,
    onCheckUpdate: () -> Unit,
    onClearUpdateMessage: () -> Unit,
    onSelectTab: (Int) -> Unit,
    onOpenReminderPreview: (Int) -> Unit,
    onRemindSprintChanged: (Boolean) -> Unit,
) {
    val density = LocalDensity.current
    val enterShiftPx = remember(density) { with(density) { 24.dp.toPx() } }
    val exitShiftPx = remember(density) { with(density) { 16.dp.toPx() } }

    val mountedTabs = remember { mutableStateListOf(selectedTabIndex) }

    // 首页首帧提交屏幕后，先留足 480ms 黄金窗口让首帧与首屏数据彻底落定，再按 420ms 错峰静默预热提醒页与统计页，
    // 彻底杜绝冷启动与后台 Tab 挂载撞车造成的慢帧；若用户在预热前极速点击底栏，仍由 withFrameNanos 保护绝不吞帧！
    LaunchedEffect(Unit) {
        withFrameNanos { }
        var isFirstWarm = true
        for (tab in listOf(0, 1, 2)) {
            if (tab in mountedTabs) continue
            delay(if (isFirstWarm) 480L else 420L)
            isFirstWarm = false
            withFrameNanos { }
            if (tab !in mountedTabs) {
                mountedTabs.add(tab)
            }
        }
    }

    var animatingToTab by remember { mutableIntStateOf(selectedTabIndex) }
    var leavingTab by remember { mutableIntStateOf(-1) }
    var slideDirection by remember { mutableIntStateOf(1) }
    val transitionProgress = remember { Animatable(1f) }

    LaunchedEffect(selectedTabIndex) {
        val wasAlreadyMounted = selectedTabIndex in mountedTabs
        if (!wasAlreadyMounted) {
            mountedTabs.add(selectedTabIndex)
        }
        if (selectedTabIndex == animatingToTab) return@LaunchedEffect
        val fromTab = animatingToTab
        leavingTab = fromTab
        slideDirection = if (selectedTabIndex > fromTab) 1 else -1
        transitionProgress.snapTo(0f)
        animatingToTab = selectedTabIndex
        // 若用户极快点到尚未预热完的 Tab，先等一帧完成首帧组合再开跑动画，绝不吞掉动画前半段！
        if (!wasAlreadyMounted) {
            withFrameNanos { }
        }
        transitionProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        )
        leavingTab = -1
    }

    val isPending = selectedTabIndex != animatingToTab
    val effectiveLeaving = if (isPending) animatingToTab else leavingTab
    val effectiveDirection = if (isPending) {
        if (selectedTabIndex > animatingToTab) 1 else -1
    } else {
        slideDirection
    }

    Box(modifier = Modifier.fillMaxSize()) {
        for (tab in 0 until TopDestination.entries.size) {
            val isSelected = tab == selectedTabIndex
            val isLeaving = tab == effectiveLeaving && !isSelected
            val shouldMount = isSelected || isLeaving || tab in mountedTabs
            if (!shouldMount) continue

            val isVisible = isSelected || isLeaving
            key(tab) {
                CompositionLocalProvider(LocalPageActive provides isSelected) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (!isSelected) Modifier.clearAndSetSemantics {} else Modifier)
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                layout(placeable.width, placeable.height) {
                                    if (!isVisible) return@layout
                                    placeable.placeRelativeWithLayer(
                                        x = 0,
                                        y = 0,
                                        zIndex = if (isSelected) 1f else 0f,
                                    ) {
                                        val p = if (isPending) 0f else transitionProgress.value
                                        if (isSelected) {
                                            if (effectiveLeaving >= 0 && p < 1f) {
                                                translationX = effectiveDirection * enterShiftPx * (1f - p)
                                                val sc = lerp(0.985f, 1f, p)
                                                scaleX = sc
                                                scaleY = sc
                                                alpha = lerp(0.25f, 1f, p)
                                            }
                                        } else {
                                            translationX = -effectiveDirection * exitShiftPx * p
                                            val sc = lerp(1f, 0.988f, p)
                                            scaleX = sc
                                            scaleY = sc
                                            alpha = (1f - p * 1.15f).coerceIn(0f, 1f)
                                        }
                                    }
                                }
                            },
                    ) {
                        when (tab) {
                            0 -> HomeScreen(
                                announcementDock = homeAnnouncementDock,
                                onOpenRemindTab = { onSelectTab(TopDestination.REMIND.index) },
                                onOpenStatsTab = { onSelectTab(TopDestination.STATS.index) },
                            )
                            1 -> RemindScreen(
                                onOpenReminderPreview = onOpenReminderPreview,
                                onSprintModeChanged = onRemindSprintChanged,
                            )
                            2 -> StatsScreen(
                                remoteCapabilitiesEnabled = remoteCapabilitiesEnabled,
                                appVersionName = appVersionName,
                                checkingUpdate = checkingUpdate,
                                updateCheckMessage = updateCheckMessage,
                                hasAnnouncement = hasAnnouncement,
                                onCheckUpdate = onCheckUpdate,
                                onClearUpdateMessage = onClearUpdateMessage,
                                onOpenAnnouncement = onOpenAnnouncement,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClearWaterBottomBar(
    selectedIndex: Int,
    sprintActive: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClearWaterThemeTokens.colors
    // 关键性能优化：不在此处用 `by` 解包，将动画读取推迟至指示丸的 `graphicsLayer`，避免 120Hz 每帧重组整个底栏！
    val indicatorPosState = animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "bottomBarSlide",
    )
    val indicatorBgState = animateColorAsState(
        targetValue = when (selectedIndex) {
            0 -> colors.blueSoft
            1 -> if (sprintActive) Color(0xFFFFE2CF) else colors.peachSoft
            else -> colors.mintSoft
        },
        animationSpec = tween(220),
        label = "bottomBarPillBg",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface.copy(alpha = 0.96f)),
    ) {
        HorizontalDivider(thickness = 0.6.dp, color = colors.hairline)
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(62.dp)
                .padding(horizontal = 16.dp, vertical = 11.dp),
        ) {
            val count = TopDestination.entries.size
            val slotWidth = maxWidth / count
            val slotWidthPx = with(LocalDensity.current) { slotWidth.toPx() }

            Box(
                modifier = Modifier
                    .width(slotWidth)
                    .fillMaxHeight()
                    .graphicsLayer { translationX = indicatorPosState.value * slotWidthPx }
                    .padding(horizontal = 4.dp)
                    .clip(CircleShape)
                    .drawBehind { drawRect(indicatorBgState.value) },
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TopDestination.entries.forEach { dest ->
                    val selected = dest.index == selectedIndex
                    val activeAccent = when (dest) {
                        TopDestination.HOME -> colors.blue
                        TopDestination.REMIND -> if (sprintActive) Color(0xFFEA580C) else colors.peach
                        TopDestination.STATS -> colors.mint
                    }
                    val contentCol by animateColorAsState(
                        targetValue = if (selected) activeAccent else colors.inkTertiary,
                        animationSpec = tween(180),
                        label = "tabTxt_${dest.index}",
                    )
                    val iconScaleState = animateFloatAsState(
                        targetValue = if (selected) 1.08f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                        label = "tabScale_${dest.index}",
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = null,
                                indication = null,
                                role = Role.Tab,
                                onClick = { onSelect(dest.index) },
                            ),
                    ) {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = dest.label,
                            tint = contentCol,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer {
                                    val s = iconScaleState.value
                                    scaleX = s
                                    scaleY = s
                                },
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = dest.label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = contentCol,
                        )
                    }
                }
            }
        }
    }
}
