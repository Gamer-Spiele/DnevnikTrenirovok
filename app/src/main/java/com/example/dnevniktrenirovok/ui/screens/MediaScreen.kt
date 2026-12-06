package com.example.dnevniktrenirovok.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.dnevniktrenirovok.data.MediaKinds
import com.example.dnevniktrenirovok.ui.DiaryViewModel
import com.example.dnevniktrenirovok.util.MediaFiles
import com.example.dnevniktrenirovok.util.VideoFrameSize
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Просмотр медиа упражнения на весь экран: шапки нет, системные бары скрыты,
 * вернуться можно кнопкой поверх кадра.
 *
 * Горизонтальное видео разворачивает экран в ландшафт: иначе кадр 16:9 остаётся
 * полоской посреди чёрного поля. Вертикальное видео и фото ориентацию следуют
 * за датчиком — на подставке телефон может лежать и горизонтально.
 */
@Composable
fun MediaScreen(vm: DiaryViewModel, fileName: String, kind: String) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val file = remember(fileName) { vm.mediaFile(fileName) }
    val isVideo = MediaKinds.isVideo(kind)

    // В базе ширина и высота кадра записаны без учёта поворота контейнера,
    // поэтому размер для выбора ориентации читается из самого файла.
    val frame by produceState<VideoFrameSize?>(initialValue = null, fileName, isVideo) {
        value = if (isVideo) MediaFiles.probeVideoFrame(file) else null
    }

    ImmersiveScreen(activity)
    LockOrientation(activity, isVideo, frame)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        when {
            !file.isFile -> Text("Файл не найден", color = Color.White)
            isVideo -> VideoPlayer(file)
            else -> Photo(file)
        }

        // Кнопка читается на любом кадре: полупрозрачный чёрный круг под белой стрелкой.
        IconButton(
            onClick = { vm.back() },
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(8.dp)
                .background(Color.Black.copy(alpha = 0.45f), CircleShape),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Назад",
                tint = Color.White,
            )
        }
    }
}

/**
 * Скрывает статус-бар и панель навигации, пока открыт просмотр. Свайп от края
 * показывает бары поверх кадра, после выхода они возвращаются в прежнее состояние.
 */
@Composable
private fun ImmersiveScreen(activity: Activity?) {
    DisposableEffect(activity) {
        val window = activity?.window
        if (window == null) return@DisposableEffect onDispose { }
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        val previousBehavior = controller.systemBarsBehavior
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller.systemBarsBehavior = previousBehavior
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

/**
 * Горизонтальное видео требует ландшафта: кадр 16:9 иначе не читается в вертикальном окне.
 * Прежняя ориентация возвращается при выходе, чтобы остальные экраны дневника
 * не унаследовали поворот.
 */
@Composable
private fun LockOrientation(activity: Activity?, isVideo: Boolean, frame: VideoFrameSize?) {
    DisposableEffect(activity, isVideo, frame) {
        val previous = activity?.requestedOrientation
        if (activity != null && isVideo && frame?.isLandscape == true) {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        onDispose {
            if (activity != null && previous != null) activity.requestedOrientation = previous
        }
    }
}

/** Activity из контекста: нужна для ориентации окна и системных баров. */
private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

@Composable
private fun Photo(file: File) {
    val bitmap by produceState<Bitmap?>(initialValue = null, file.path, file.lastModified()) {
        value = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
        }
    }
    val image = bitmap
    if (image == null) {
        Text("Не удалось открыть фото", color = Color.White)
        return
    }
    // Фото вписывается целиком: вертикальный снимок тоже должен быть виден, а не обрезан.
    Image(
        bitmap = image.asImageBitmap(),
        contentDescription = "Фото упражнения",
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun VideoPlayer(file: File) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var player by remember { mutableStateOf<ExoPlayer?>(null) }

    DisposableEffect(file.path) {
        val exo = ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            prepare()
            playWhenReady = true
        }
        player = exo
        onDispose {
            player = null
            exo.release()
        }
    }

    // Уходя в фон, видео останавливается: иначе звук продолжает играть.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) player?.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = true
                // Кадр вписывается целиком: обрезка краёв скрыла бы часть схемы упражнения.
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                // Пока кадр готовится, экран чёрный, а не белый.
                setShutterBackgroundColor(android.graphics.Color.BLACK)
                // Пока смотрят видео, экран не гаснет; разрешение WAKE_LOCK для этого не нужно.
                keepScreenOn = true
            }
        },
        update = { view -> view.player = player },
        modifier = Modifier.fillMaxSize(),
    )
}
