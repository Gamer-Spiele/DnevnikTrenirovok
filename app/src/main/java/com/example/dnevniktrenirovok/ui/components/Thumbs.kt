package com.example.dnevniktrenirovok.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import android.graphics.Bitmap
import com.example.dnevniktrenirovok.data.MediaKinds
import com.example.dnevniktrenirovok.ui.MediaDraft
import com.example.dnevniktrenirovok.ui.theme.PaperColor
import com.example.dnevniktrenirovok.util.MediaFiles
import com.example.dnevniktrenirovok.util.Sketch
import com.example.dnevniktrenirovok.util.drawSketchFitted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Миниатюра медиа упражнения: кадр видео или уменьшенное фото.
 * Нажатие открывает просмотр, крестик убирает файл из упражнения.
 */
@Composable
fun MediaThumbnail(
    media: MediaDraft,
    size: Dp = 60.dp,
    onClick: () -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    // Кадр видео и уменьшение фото — работа для фонового потока, а не для композиции.
    val bitmap by produceState<Bitmap?>(initialValue = null, media.fileName) {
        value = withContext(Dispatchers.IO) {
            MediaFiles.thumbnail(context, media.fileName, media.kind, 240)
        }
    }
    val isVideo = MediaKinds.isVideo(media.kind)

    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = if (isVideo) "Видео упражнения" else "Фото упражнения",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                text = if (isVideo) "Видео" else "Фото",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(2.dp),
            )
        }
        if (isVideo) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(28.dp)
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                    .padding(3.dp),
            )
        }
        if (onRemove != null) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Убрать медиа",
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(18.dp)
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                    .padding(2.dp)
                    .clickable(onClick = onRemove),
            )
        }
    }
}

/** Превью рисунка от руки: те же штрихи, что и на полотне, вписанные в квадрат. */
@Composable
fun SketchThumbnail(
    sketch: Sketch,
    size: Dp = 72.dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(PaperColor)
            .clickable(onClick = onClick),
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            drawSketchFitted(sketch.strokes)
        }
    }
}
