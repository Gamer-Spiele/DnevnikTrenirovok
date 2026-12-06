package com.example.dnevniktrenirovok.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import com.example.dnevniktrenirovok.data.MediaKinds
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Файл, выбранный пользователем и уже скопированный во внутреннее хранилище. */
data class ImportedMedia(
    val kind: String,
    val fileName: String,
    val mime: String?,
    val widthPx: Int?,
    val heightPx: Int?,
    val durationMs: Long?,
)

/**
 * Фактический размер кадра видео. Отличается от записанного в базе: портретная съёмка
 * на телефон часто кодируется как 1920×1080 с поворотом в контейнере, поэтому
 * сохранённые `widthPx`/`heightPx` без [rotation] не говорят, где у кадра верх.
 */
data class VideoFrameSize(val widthPx: Int, val heightPx: Int) {

    val isLandscape: Boolean get() = widthPx > heightPx
}

sealed interface MediaImportResult {
    data class Ok(val media: ImportedMedia) : MediaImportResult

    /** Файл больше лимита: приложение не пытается его переварить. */
    data class TooBig(val bytes: Long) : MediaImportResult

    data object Failed : MediaImportResult
}

/**
 * Медиа упражнений: копирование выбранного файла в `filesDir/media`, миниатюры,
 * удаление и сборка мусора.
 *
 * Ничего не удаляется «на всякий случай» сразу: сначала черновик сохраняется,
 * и только потом файлы, на которые не ссылается база, вычищаются.
 */
object MediaFiles {

    const val DIR_NAME = "media"

    /** Длинную сторону фото уменьшаем до этого размера: хватает, чтобы разглядеть снаряд. */
    const val MAX_IMAGE_SIDE = 1920
    const val MAX_VIDEO_BYTES = 200L * 1024 * 1024
    private const val JPEG_QUALITY = 85
    private const val HEAD_BYTES = 128 * 1024

    private val thumbs by lazy { LruCache<String, Bitmap>(24) }

    /**
     * Копирование файла и сборка мусора не должны идти одновременно: иначе
     * уборщик может удалить файл, который ещё копируется, и медиа останется битым.
     */
    private val fileLock = Mutex()

    fun directory(context: Context): File = File(context.filesDir, DIR_NAME).apply { mkdirs() }

    fun file(context: Context, fileName: String): File = File(directory(context), fileName)

    fun exists(context: Context, fileName: String): Boolean = file(context, fileName).isFile

    // --- Чистые помощники (проверяются тестами без Android) ---

    /** Расширение по MIME-типу: имя файла не должно зависеть от того, как его назвал источник. */
    fun extensionFor(mime: String?): String {
        val value = mime?.lowercase()?.substringBefore(';')?.trim().orEmpty()
        return when {
            value == "image/png" -> "png"
            value == "image/webp" -> "webp"
            value == "image/heic" || value == "image/heif" -> "heic"
            value == "image/gif" -> "gif"
            value == "video/mp4" -> "mp4"
            value == "video/3gpp" -> "3gp"
            value == "video/webm" -> "webm"
            value == "video/quicktime" -> "mov"
            value.startsWith("video/") -> "mp4"
            else -> "jpg"
        }
    }

    fun isVideoMime(mime: String?): Boolean = mime?.lowercase()?.startsWith("video/") == true

    fun newFileName(mime: String?): String = UUID.randomUUID().toString().replace("-", "") + "." + extensionFor(mime)

    /** `inSampleSize` для декодирования: степень двойки, при которой сторона не больше лимита. */
    fun sampleSize(width: Int, height: Int, maxSide: Int): Int {
        if (width <= 0 || height <= 0 || maxSide <= 0) return 1
        var sample = 1
        var longest = max(width, height)
        while (longest / 2 >= maxSide) {
            longest /= 2
            sample *= 2
        }
        return sample
    }

    fun formatSize(bytes: Long): String = when {
        bytes >= 1024L * 1024L * 1024L -> Numbers.format(bytes / (1024.0 * 1024.0 * 1024.0), 1) + " ГБ"
        bytes >= 1024L * 1024L -> Numbers.format(bytes / (1024.0 * 1024.0), 1) + " МБ"
        bytes >= 1024L -> "${bytes / 1024} КБ"
        else -> "$bytes Б"
    }

    /**
     * Размер кадра с учётом поворота: при 90 и 270 градусах ширина и высота меняются
     * местами. Неизвестный размер или испорченное значение дают null — тогда экран
     * просмотра не навязывает ориентацию и вписывает кадр как получится.
     */
    fun frameSize(width: Int?, height: Int?, rotation: Int?): VideoFrameSize? {
        if (width == null || height == null || width <= 0 || height <= 0) return null
        val turned = ((rotation ?: 0) % 360 + 360) % 360 in setOf(90, 270)
        return if (turned) VideoFrameSize(height, width) else VideoFrameSize(width, height)
    }

    // --- Импорт ---

    suspend fun import(context: Context, uri: Uri, mimeHint: String? = null): MediaImportResult =
        fileLock.withLock {
            withContext(Dispatchers.IO) {
                val mime = mimeHint ?: runCatching { context.contentResolver.getType(uri) }.getOrNull()
                if (isVideoMime(mime)) importVideo(context, uri, mime) else importImage(context, uri, mime)
            }
        }

    private fun importImage(context: Context, uri: Uri, mime: String?): MediaImportResult {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return MediaImportResult.Failed
        val sample = sampleSize(bounds.outWidth, bounds.outHeight, MAX_IMAGE_SIDE * 2)
        val decoded = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        }.getOrNull() ?: return MediaImportResult.Failed

        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val head = ByteArray(HEAD_BYTES)
                val read = stream.read(head)
                if (read <= 0) Exif.NORMAL else Exif.orientation(head.copyOf(read))
            }
        }.getOrNull() ?: Exif.NORMAL

        val oriented = applyOrientation(decoded, orientation)
        val fitted = scaleDown(oriented, MAX_IMAGE_SIDE)
        val fileName = newFileName("image/jpeg")
        val target = file(context, fileName)
        val written = runCatching {
            FileOutputStream(target).use { output -> fitted.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output) }
        }.getOrDefault(false)
        val result = if (written) {
            ImportedMedia(
                kind = MediaKinds.IMAGE,
                fileName = fileName,
                mime = "image/jpeg",
                widthPx = fitted.width,
                heightPx = fitted.height,
                durationMs = null,
            )
        } else {
            target.delete()
            null
        }
        if (fitted !== decoded) fitted.recycle()
        if (oriented !== decoded && oriented !== fitted) oriented.recycle()
        decoded.recycle()
        return result?.let(MediaImportResult::Ok) ?: MediaImportResult.Failed
    }

    private fun importVideo(context: Context, uri: Uri, mime: String?): MediaImportResult {
        val fileName = newFileName(mime ?: "video/mp4")
        val target = file(context, fileName)
        var total = 0L
        var tooBig = false
        val copied = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_VIDEO_BYTES) {
                            tooBig = true
                            break
                        }
                        output.write(buffer, 0, read)
                    }
                }
            }
            !tooBig && total > 0
        }.getOrDefault(false)
        if (!copied) {
            target.delete()
            return if (tooBig) MediaImportResult.TooBig(total) else MediaImportResult.Failed
        }

        var width: Int? = null
        var height: Int? = null
        var duration: Long? = null
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(target.absolutePath)
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
                duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            } finally {
                retriever.release()
            }
        }
        return MediaImportResult.Ok(
            ImportedMedia(
                kind = MediaKinds.VIDEO,
                fileName = fileName,
                mime = mime ?: "video/mp4",
                widthPx = width,
                heightPx = height,
                durationMs = duration,
            ),
        )
    }

    /**
     * Размер кадра видео так, как его видит зритель: поворот из контейнера применяется
     * к сторонам. Читается только при открытии просмотра — это один разбор заголовка
     * файла, без декодирования кадра.
     */
    suspend fun probeVideoFrame(file: File): VideoFrameSize? = withContext(Dispatchers.IO) {
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                frameSize(
                    width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull(),
                    height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull(),
                    rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                        ?.toIntOrNull(),
                )
            } finally {
                retriever.release()
            }
        }.getOrNull()
    }

    private fun applyOrientation(source: Bitmap, orientation: Int): Bitmap {
        if (orientation == Exif.NORMAL) return source
        val matrix = Matrix()
        when (orientation) {
            2 -> matrix.setScale(-1f, 1f)
            3 -> matrix.setRotate(180f)
            4 -> matrix.setScale(1f, -1f)
            5 -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }

            6 -> matrix.setRotate(90f)
            7 -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }

            8 -> matrix.setRotate(-90f)
            else -> return source
        }
        return runCatching {
            Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        }.getOrDefault(source)
    }

    private fun scaleDown(source: Bitmap, maxSide: Int): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= maxSide) return source
        val factor = maxSide.toFloat() / longest
        val width = (source.width * factor).roundToInt().coerceAtLeast(1)
        val height = (source.height * factor).roundToInt().coerceAtLeast(1)
        return runCatching { Bitmap.createScaledBitmap(source, width, height, true) }.getOrDefault(source)
    }

    // --- Миниатюры и кадр видео ---

    fun thumbnail(context: Context, fileName: String, kind: String?, widthPx: Int): Bitmap? {
        val key = "$fileName@$widthPx"
        thumbs.get(key)?.let { return it }
        val target = file(context, fileName)
        if (!target.isFile) return null
        val bitmap = if (MediaKinds.isVideo(kind)) videoFrame(target, widthPx) else imageThumb(target, widthPx)
        bitmap?.let { thumbs.put(key, it) }
        return bitmap
    }

    private fun imageThumb(file: File, widthPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, widthPx * 2)
        }
        return runCatching { BitmapFactory.decodeFile(file.absolutePath, options) }.getOrNull()
    }

    private fun videoFrame(file: File, widthPx: Int): Bitmap? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            val frame = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            frame?.let { scaleDown(it, widthPx * 2) }
        } finally {
            retriever.release()
        }
    }.getOrNull()

    fun invalidate(fileName: String) {
        val keys = thumbs.snapshot().keys.filter { it.startsWith("$fileName@") }
        keys.forEach { thumbs.remove(it) }
    }

    // --- Удаление и сборка мусора ---

    fun delete(context: Context, fileName: String): Boolean {
        if (fileName.contains('/') || fileName.contains('\\')) return false
        invalidate(fileName)
        return file(context, fileName).delete()
    }

    /**
     * Удаляет файлы, на которые не ссылается база. Вызывается после сохранения и удаления
     * тренировки: отменённое редактирование не оставляет за собой фотографий.
     */
    suspend fun garbageCollect(context: Context, keep: Set<String>): Int = fileLock.withLock {
        val directory = directory(context)
        val files = directory.listFiles() ?: return@withLock 0
        var removed = 0
        for (entry in files) {
            if (entry.isFile && entry.name !in keep) {
                if (entry.delete()) {
                    invalidate(entry.name)
                    removed++
                }
            }
        }
        removed
    }
}
