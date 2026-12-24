package com.xp.drink_anytime.ops

import android.content.Context
import androidx.compose.runtime.Composable
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 开源纯净离线版（foss）空实现：
 * 零网络请求、零云端依赖、零联网权限，所有数据 100% 留存本机。
 */
@Singleton
class FossRemoteOpsPlugin @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : RemoteOpsPlugin {

    private val versionName: String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    }.getOrDefault("").ifBlank { "2.0.0" }

    private val _snapshot = MutableStateFlow(
        RemoteOpsSnapshot(
            remoteCapabilitiesEnabled = false,
            appVersionName = versionName,
        ),
    )
    override val snapshot: StateFlow<RemoteOpsSnapshot> = _snapshot.asStateFlow()

    override suspend fun checkOnLaunch() = Unit

    override fun onAppResumed() = Unit

    override fun openLatestAnnouncement() = Unit

    override fun checkUpdateManually() = Unit

    override fun clearUpdateCheckMessage() = Unit

    @Composable
    override fun HomeAnnouncementDock() = Unit

    @Composable
    override fun RootOverlays() = Unit
}

@Module
@InstallIn(SingletonComponent::class)
abstract class FossRemoteOpsModule {

    @Binds
    @Singleton
    abstract fun bindRemoteOpsPlugin(impl: FossRemoteOpsPlugin): RemoteOpsPlugin
}
