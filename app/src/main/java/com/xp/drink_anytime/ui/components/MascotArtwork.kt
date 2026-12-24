package com.xp.drink_anytime.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.xp.drink_anytime.R
import com.xp.drink_anytime.domain.model.MascotSpecies
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * 贴纸位图后台异步解码 + 全局内存缓存：
 * - 彻底消除主线程同步 `BitmapFactory.decodeResource` 阻塞；
 * - 使用限流协程池（`limitedParallelism(2)`）分批温和预热，绝不在冷启动头 250ms 并发 10+ 线程与主线程抢 CPU 大核。
 */
@OptIn(ExperimentalCoroutinesApi::class)
object StickerBitmapCache {
    private val cache = ConcurrentHashMap<Int, ImageBitmap>(32)
    private val decodeDispatcher = Dispatchers.IO.limitedParallelism(2)

    fun getCached(@DrawableRes resId: Int): ImageBitmap? = cache[resId]

    fun decodeSync(context: Context, @DrawableRes resId: Int): ImageBitmap? {
        cache[resId]?.let { return it }
        val opts = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bmp = BitmapFactory.decodeResource(context.resources, resId, opts) ?: return null
        val img = bmp.asImageBitmap()
        cache.putIfAbsent(resId, img)
        return cache[resId] ?: img
    }

    /** 首批仅温和预解码首屏绝对可见的 6 张小贴纸（2 并发，不与主线程抢核）。 */
    suspend fun prewarmAboveFoldStickers(context: Context) = kotlinx.coroutines.coroutineScope {
        val aboveFold = intArrayOf(
            R.drawable.sticker_peek_puppy,
            R.drawable.sticker_peek_otter,
            R.drawable.sticker_chibi_snake,
            R.drawable.sticker_chibi_bird,
            R.drawable.pet_white_otter_4,
            R.drawable.pet_penguin_4,
        )
        for (res in aboveFold) {
            launch(decodeDispatcher) {
                runCatching { decodeSync(context, res) }
            }
        }
    }

    /** 次批在首帧稳定后（+360ms）预热成长卡与提醒页贴纸。 */
    suspend fun prewarmSecondaryStickers(context: Context) = kotlinx.coroutines.coroutineScope {
        val secondary = intArrayOf(
            R.drawable.pet_otter_1,
            R.drawable.pet_otter_2,
            R.drawable.pet_otter_3,
            R.drawable.pet_otter_4,
            R.drawable.sticker_sprint_otter,
        )
        for (res in secondary) {
            launch(decodeDispatcher) {
                runCatching { decodeSync(context, res) }
            }
        }
    }
}

/**
 * 零主线程解码阻塞的高性能贴纸图片组件：
 * - 命中缓存时首帧同步绘制（0ms 延迟）；
 * - 未命中时在限流 IO 池异步解码，永不抢占主线程 VSync。
 */
@Composable
fun AsyncStickerImage(
    @DrawableRes drawableRes: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
) {
    val context = LocalContext.current.applicationContext
    var bitmap by remember(drawableRes) {
        mutableStateOf(StickerBitmapCache.getCached(drawableRes))
    }

    LaunchedEffect(drawableRes) {
        if (bitmap == null) {
            bitmap = withContext(Dispatchers.IO) {
                StickerBitmapCache.decodeSync(context, drawableRes)
            }
        }
    }

    val current = bitmap
    if (current != null) {
        Image(
            bitmap = current,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
    } else {
        Box(modifier = modifier)
    }
}

/**
 * 全局贴边 Q 版手绘小动物彩蛋组件（轻点会 Q 弹摇头跳动，陪你喝水不孤单）
 */
@Composable
fun PeekingPetSticker(
    @DrawableRes drawableRes: Int,
    contentDescription: String,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val jumpScale = remember { Animatable(1f) }
    val tilt = remember { Animatable(0f) }

    AsyncStickerImage(
        drawableRes = drawableRes,
        contentDescription = contentDescription,
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = jumpScale.value
                scaleY = jumpScale.value
                rotationZ = tilt.value
            }
            .bounceClickable(pressedScale = 0.88f) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                scope.launch {
                    jumpScale.snapTo(1.20f)
                    jumpScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 320f))
                }
                scope.launch {
                    tilt.snapTo(-10f)
                    tilt.animateTo(8f, spring(stiffness = 500f))
                    tilt.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 320f))
                }
            },
    )
}

/**
 * 根据喝水完成百分比（0..100+）映射 4 个成长养成阶段（0..3）
 */
fun growthStageIndex(percent: Int): Int = when {
    percent < 25 -> 0
    percent < 50 -> 1
    percent < 75 -> 2
    else -> 3
}

fun growthStageRangeLabel(stage: Int): String = when (stage) {
    0 -> "0–25%"
    1 -> "25–50%"
    2 -> "50–75%"
    else -> "75–100%"
}

fun growthStageTitle(stage: Int): String = when (stage) {
    0 -> "有点口渴了..."
    1 -> "开始有活力啦"
    2 -> "精神满满!"
    else -> "元气满满!"
}

fun growthStageSpeech(stage: Int, justDrank: Boolean, petName: String): String {
    if (justDrank) {
        return when (stage) {
            0 -> "咕噜咕噜~\n第一口水真舒服呀"
            1 -> "喝完啦！\n水水真好喝~"
            2 -> "太棒了！\n你今天好努力呀~"
            else -> "元气爆棚！\n今天目标拿下啦~"
        }
    }
    return when (stage) {
        0 -> "${petName}有点渴啦\n快喂我喝一口水吧~"
        1 -> "再喝一口，\n状态会越来越好哦~"
        2 -> "太棒了！\n你今天好努力呀~"
        else -> "继续保持！\n和你一起变得更好~"
    }
}

/**
 * 映射高精度绘本手绘 PNG 贴纸资源（全 6 只萌宠均有独立 4 阶段成长形态）
 */
@DrawableRes
fun mascotStageDrawable(species: MascotSpecies, stage: Int): Int {
    val s = stage.coerceIn(0, 3)
    return when (species) {
        MascotSpecies.OTTER -> when (s) {
            0 -> R.drawable.pet_otter_1
            1 -> R.drawable.pet_otter_2
            2 -> R.drawable.pet_otter_3
            else -> R.drawable.pet_otter_4
        }
        MascotSpecies.WHITE_OTTER -> when (s) {
            0 -> R.drawable.pet_white_otter_1
            1 -> R.drawable.pet_white_otter_2
            2 -> R.drawable.pet_white_otter_3
            else -> R.drawable.pet_white_otter_4
        }
        MascotSpecies.PENGUIN -> when (s) {
            0 -> R.drawable.pet_penguin_1
            1 -> R.drawable.pet_penguin_2
            2 -> R.drawable.pet_penguin_3
            else -> R.drawable.pet_penguin_4
        }
        MascotSpecies.PUPPY -> when (s) {
            0 -> R.drawable.pet_puppy_1
            1 -> R.drawable.pet_puppy_2
            2 -> R.drawable.pet_puppy_3
            else -> R.drawable.pet_puppy_4
        }
        MascotSpecies.SNAKE -> when (s) {
            0 -> R.drawable.pet_snake_1
            1 -> R.drawable.pet_snake_2
            2 -> R.drawable.pet_snake_3
            else -> R.drawable.pet_snake_4
        }
        MascotSpecies.BIRD -> when (s) {
            0 -> R.drawable.pet_bird_1
            1 -> R.drawable.pet_bird_2
            2 -> R.drawable.pet_bird_3
            else -> R.drawable.pet_bird_4
        }
    }
}

@DrawableRes
fun mascotThumbnailDrawable(species: MascotSpecies): Int = mascotStageDrawable(species, 3)
