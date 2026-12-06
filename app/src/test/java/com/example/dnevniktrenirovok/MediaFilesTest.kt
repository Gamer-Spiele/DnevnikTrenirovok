package com.example.dnevniktrenirovok

import com.example.dnevniktrenirovok.util.MediaFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Имена и размеры медиа: чистые помощники, которые не требуют Android. */
class MediaFilesTest {

    @Test
    fun `расширение берётся из MIME-типа, а не из исходного имени`() {
        assertEquals("jpg", MediaFiles.extensionFor("image/jpeg"))
        assertEquals("png", MediaFiles.extensionFor("image/png"))
        assertEquals("png", MediaFiles.extensionFor("IMAGE/PNG; charset=binary"))
        assertEquals("mp4", MediaFiles.extensionFor("video/mp4"))
        assertEquals("mov", MediaFiles.extensionFor("video/quicktime"))
        assertEquals("3gp", MediaFiles.extensionFor("video/3gpp"))
        assertEquals("mp4", MediaFiles.extensionFor("video/x-matroska"))
        assertEquals("jpg", MediaFiles.extensionFor(null))
        assertEquals("jpg", MediaFiles.extensionFor("application/octet-stream"))
    }

    @Test
    fun `новое имя файла уникально и без кириллицы`() {
        val first = MediaFiles.newFileName("image/jpeg")
        val second = MediaFiles.newFileName("image/jpeg")
        assertTrue(first != second)
        assertTrue(first.endsWith(".jpg"))
        assertTrue(first.all { it in 'a'..'z' || it in '0'..'9' || it == '.' })
        assertTrue(MediaFiles.newFileName("video/mp4").endsWith(".mp4"))
    }

    @Test
    fun `видео распознаётся по типу`() {
        assertTrue(MediaFiles.isVideoMime("video/mp4"))
        assertTrue(MediaFiles.isVideoMime("Video/QuickTime"))
        assertFalse(MediaFiles.isVideoMime("image/jpeg"))
        assertFalse(MediaFiles.isVideoMime(null))
    }

    @Test
    fun `уменьшение фото сохраняет пропорции`() {
        // 4000x3000 при лимите 1920 сначала уменьшается в 2 раза по стороне.
        assertEquals(1, MediaFiles.sampleSize(4000, 3000, 3840))
        assertEquals(2, MediaFiles.sampleSize(8000, 6000, 3840))
        assertEquals(1, MediaFiles.sampleSize(1200, 900, 1920))
        assertEquals(1, MediaFiles.sampleSize(0, 0, 1920))
        assertEquals(1, MediaFiles.sampleSize(100, 100, 0))
    }

    @Test
    fun `размер файла читается по-русски`() {
        assertEquals("512 Б", MediaFiles.formatSize(512))
        assertEquals("2 КБ", MediaFiles.formatSize(2048))
        assertEquals("1,5 МБ", MediaFiles.formatSize((1.5 * 1024 * 1024).toLong()))
        assertEquals("2 ГБ", MediaFiles.formatSize(2L * 1024 * 1024 * 1024))
    }

    @Test
    fun `поворот кадра меняет стороны местами`() {
        // Портретная съёмка обычно кодируется как 1920x1080 с поворотом на 90 градусов.
        val portrait = MediaFiles.frameSize(1920, 1080, 90)
        assertEquals(1080, portrait?.widthPx)
        assertEquals(1920, portrait?.heightPx)
        assertFalse(portrait!!.isLandscape)

        val landscape = MediaFiles.frameSize(1920, 1080, 0)
        assertTrue(landscape!!.isLandscape)
        assertEquals(1920, landscape.widthPx)

        // 180 градусов стороны не меняют, 270 — меняют так же, как 90.
        assertTrue(MediaFiles.frameSize(1920, 1080, 180)!!.isLandscape)
        assertEquals(1920, MediaFiles.frameSize(1920, 1080, 270)?.heightPx)
        assertEquals(1920, MediaFiles.frameSize(1920, 1080, -90)?.heightPx)
    }

    @Test
    fun `неизвестный размер кадра не навязывает ориентацию`() {
        assertNull(MediaFiles.frameSize(null, 1080, 90))
        assertNull(MediaFiles.frameSize(1920, null, 90))
        assertNull(MediaFiles.frameSize(0, 1080, 90))
        assertNull(MediaFiles.frameSize(1920, -1, 90))
        // Отсутствующий поворот считается нормальным.
        assertTrue(MediaFiles.frameSize(1920, 1080, null)!!.isLandscape)
    }
}
