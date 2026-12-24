package com.xp.drink_anytime.reminder

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.util.Locale

/**
 * 全安卓主流品牌 ROM 识别枚举：
 * 覆盖国内五大品牌（小米/红米、OPPO/一加/真我、vivo/iQOO、华为/荣耀）及三星/Pixel/原生 Android。
 */
enum class DeviceRomFamily(
    val brandDisplayName: String,
    val romPermissionChipTitle: String,
    val romLockscreenGuide: String,
    val manualWidgetPath: String,
    val needsSpecialRomPermissionCheck: Boolean,
) {
    XIAOMI_HYPEROS(
        brandDisplayName = "小米 / 红米",
        romPermissionChipTitle = "小米专属：锁屏显示 + 后台弹出",
        romLockscreenGuide = "小米 HyperOS / MIUI 请在权限管理中勾选「锁屏显示」「后台弹出界面」与「桌面快捷方式」。",
        manualWidgetPath = "回到桌面双指捏合 → 添加小部件 → 滑到最底「安卓小部件」→ 拖出「咕噜獭」",
        needsSpecialRomPermissionCheck = true,
    ),
    OPPO_COLOROS(
        brandDisplayName = "OPPO / 一加 / 真我",
        romPermissionChipTitle = "ColorOS：允许自启动 + 后台弹出",
        romLockscreenGuide = "OPPO / 一加 ColorOS 请在应用详情中开启「允许自启动」「允许完全后台行为」与锁屏通知。",
        manualWidgetPath = "回到桌面双指捏合 → 卡片 / 插件 → 滑到底部「系统插件 / 安卓小部件」→ 拖出「咕噜獭」",
        needsSpecialRomPermissionCheck = true,
    ),
    VIVO_ORIGINOS(
        brandDisplayName = "vivo / iQOO",
        romPermissionChipTitle = "OriginOS：锁屏显示 + 后台弹出",
        romLockscreenGuide = "vivo / iQOO OriginOS 请在权限管理中开启「后台弹出界面」「锁屏显示」与「允许后台高耗电」。",
        manualWidgetPath = "回到桌面双指捏合 → 原子组件 → 底部「安卓小部件」→ 拖出「咕噜獭」",
        needsSpecialRomPermissionCheck = true,
    ),
    HUAWEI_HONOR(
        brandDisplayName = "华为 / 荣耀",
        romPermissionChipTitle = "鸿蒙 / MagicOS：手动允许后台启动",
        romLockscreenGuide = "华为 / 荣耀请在「应用启动管理」关闭自动管理，勾选「允许自启动」「允许后台活动」。",
        manualWidgetPath = "回到桌面双指捏合 → 窗口小工具 / 服务卡片 → 底部「经典小工具」→ 拖出「咕噜獭」",
        needsSpecialRomPermissionCheck = true,
    ),
    SAMSUNG_ONEUI(
        brandDisplayName = "三星 One UI",
        romPermissionChipTitle = "三星：电池不受限制",
        romLockscreenGuide = "三星 One UI 请在「应用信息 → 电池」选择「不受限制」，即可 100% 准点提醒。",
        manualWidgetPath = "长按桌面空白处 → 小组件 → 搜索「咕噜獭」选择尺寸拖到桌面",
        needsSpecialRomPermissionCheck = false,
    ),
    GENERIC_ANDROID(
        brandDisplayName = "Android",
        romPermissionChipTitle = "系统后台与锁屏权限",
        romLockscreenGuide = "确保上方 4 项基础权限全绿，即可支持准点闹钟、锁屏滑屏打卡与手表/手环同步。",
        manualWidgetPath = "长按桌面空白处或双指捏合 → 小部件 → 找到「咕噜獭」选择喜欢的尺寸拖到桌面",
        needsSpecialRomPermissionCheck = false,
    );

    companion object {
        fun detect(
            brand: String = Build.BRAND.orEmpty(),
            manufacturer: String = Build.MANUFACTURER.orEmpty(),
        ): DeviceRomFamily {
            val combined = "$brand $manufacturer".lowercase(Locale.US)
            return when {
                combined.contains("xiaomi") || combined.contains("redmi") || combined.contains("poco") ->
                    XIAOMI_HYPEROS
                combined.contains("oppo") || combined.contains("oneplus") || combined.contains("realme") ->
                    OPPO_COLOROS
                combined.contains("vivo") || combined.contains("iqoo") ->
                    VIVO_ORIGINOS
                combined.contains("huawei") || combined.contains("honor") ->
                    HUAWEI_HONOR
                combined.contains("samsung") ->
                    SAMSUNG_ONEUI
                else -> GENERIC_ANDROID
            }
        }
    }
}

/**
 * 全安卓品牌 ROM 权限页面安全跳转适配器：
 * 每一家均配备多级官方 Activity 候选列表，并统一回退至标准 `ACTION_APPLICATION_DETAILS_SETTINGS`，
 * 在任何机型与 Android 版本上 100% 零崩溃。
 */
object DeviceRomAdapter {

    fun currentRom(): DeviceRomFamily = DeviceRomFamily.detect()

    fun openRomPermissionPage(context: Context, rom: DeviceRomFamily = currentRom()) {
        val pkg = context.packageName
        val candidates: List<Intent> = when (rom) {
            DeviceRomFamily.XIAOMI_HYPEROS -> listOf(
                Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                    setClassName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.permissions.PermissionsEditorActivity",
                    )
                    putExtra("extra_pkgname", pkg)
                },
                Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                    putExtra("extra_pkgname", pkg)
                },
            )
            DeviceRomFamily.OPPO_COLOROS -> listOf(
                Intent().apply {
                    component = ComponentName(
                        "com.oplus.safecenter",
                        "com.oplus.safecenter.permission.PermissionManagerActivity",
                    )
                    putExtra("packageName", pkg)
                },
                Intent().apply {
                    component = ComponentName(
                        "com.coloros.safecenter",
                        "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                    )
                    putExtra("packageName", pkg)
                },
                Intent().apply {
                    component = ComponentName(
                        "com.oppo.safe",
                        "com.oppo.safe.permission.startup.StartupAppListActivity",
                    )
                },
            )
            DeviceRomFamily.VIVO_ORIGINOS -> listOf(
                Intent().apply {
                    component = ComponentName(
                        "com.vivo.permissionmanager",
                        "com.vivo.permissionmanager.activity.SoftPermissionDetailActivity",
                    )
                    putExtra("packagename", pkg)
                },
                Intent().apply {
                    component = ComponentName(
                        "com.iqoo.secure",
                        "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
                    )
                },
            )
            DeviceRomFamily.HUAWEI_HONOR -> listOf(
                Intent().apply {
                    component = ComponentName(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                    )
                },
                Intent().apply {
                    component = ComponentName(
                        "com.hihonor.systemmanager",
                        "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                    )
                },
                Intent().apply {
                    component = ComponentName(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.optimize.process.ProtectActivity",
                    )
                },
            )
            DeviceRomFamily.SAMSUNG_ONEUI,
            DeviceRomFamily.GENERIC_ANDROID,
            -> emptyList()
        }

        for (intent in candidates) {
            val ok = runCatching {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                true
            }.getOrDefault(false)
            if (ok) return
        }

        // 全品牌统一兜底：跳转 Android 标准应用详情页
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:$pkg")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
        }
    }
}
