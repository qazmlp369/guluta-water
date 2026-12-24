package com.xp.drink_anytime.ops

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.StateFlow

/**
 * 远程运维扩展插件的状态快照（可插拔边界）：
 * - 开源纯净版（foss）：[remoteCapabilitiesEnabled] 恒为 false，零联网代码、零联网权限；
 * - 个人云端版（official）：接入独立后端实现远程公告、强制/非强制更新与应用内覆盖安装。
 */
@Immutable
data class RemoteOpsSnapshot(
    val remoteCapabilitiesEnabled: Boolean = false,
    val hasAnnouncement: Boolean = false,
    val hasUnreadAnnouncement: Boolean = false,
    val announcementPulseSignal: Int = 0,
    val appVersionName: String = "2.0.0",
    val checkingUpdate: Boolean = false,
    val updateCheckMessage: String? = null,
)

/**
 * 可插拔的远程公告与版本更新扩展接口（唯一跨风味契约）。
 */
interface RemoteOpsPlugin {
    val snapshot: StateFlow<RemoteOpsSnapshot>

    suspend fun checkOnLaunch()

    fun onAppResumed()

    fun openLatestAnnouncement()

    fun checkUpdateManually()

    fun clearUpdateCheckMessage()

    /** 首页顶栏右上角公告小挂件插槽（开源离线版为空实现）。 */
    @Composable
    fun HomeAnnouncementDock()

    /** 根容器最顶层覆盖层插槽（公告弹层 / 强制更新弹窗；开源离线版为空实现）。 */
    @Composable
    fun RootOverlays()
}
