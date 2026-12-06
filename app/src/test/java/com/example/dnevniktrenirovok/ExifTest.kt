package com.example.dnevniktrenirovok

import com.example.dnevniktrenirovok.util.Exif
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ориентация из EXIF: фото с телефона должно открываться не боком.
 * JPEG собирается руками — нужен ровно один APP1-блок с тегом 0x0112.
 */
class ExifTest {

    private fun exifJpeg(orientation: Int, littleEndian: Boolean = true): ByteArray {
        val tiff = ArrayList<Byte>()
        val little = { value: Int, size: Int ->
            if (littleEndian) {
                (0 until size).map { ((value shr (8 * it)) and 0xFF).toByte() }
            } else {
                (size - 1 downTo 0).map { ((value shr (8 * it)) and 0xFF).toByte() }
            }
        }
        if (littleEndian) {
            tiff += byteArrayOf(0x49, 0x49).toList()
        } else {
            tiff += byteArrayOf(0x4D, 0x4D).toList()
        }
        tiff += little(42, 2)
        tiff += little(8, 4) // IFD0 сразу за заголовком
        tiff += little(1, 2) // одна запись
        tiff += little(0x0112, 2) // тег Orientation
        tiff += little(3, 2) // тип SHORT
        tiff += little(1, 4) // количество
        tiff += little(orientation, 2)
        tiff += little(0, 2) // выравнивание значения до 4 байт
        tiff += little(0, 4) // следующего IFD нет

        val payload = ArrayList<Byte>()
        payload += byteArrayOf(0x45, 0x78, 0x69, 0x66, 0x00, 0x00).toList()
        payload += tiff
        val length = payload.size + 2

        val jpeg = ArrayList<Byte>()
        jpeg += byteArrayOf(0xFF.toByte(), 0xD8.toByte()).toList()
        jpeg += byteArrayOf(0xFF.toByte(), 0xE1.toByte()).toList()
        jpeg += ((length shr 8) and 0xFF).toByte()
        jpeg += (length and 0xFF).toByte()
        jpeg += payload
        jpeg += byteArrayOf(0xFF.toByte(), 0xD9.toByte()).toList()
        return jpeg.toByteArray()
    }

    @Test
    fun `ориентация читается в обоих порядках байтов`() {
        assertEquals(6, Exif.orientation(exifJpeg(6, littleEndian = true)))
        assertEquals(8, Exif.orientation(exifJpeg(8, littleEndian = false)))
        assertEquals(3, Exif.orientation(exifJpeg(3)))
    }

    @Test
    fun `ориентации 5-8 меняют стороны местами`() {
        assertTrue(Exif.swapsSides(5))
        assertTrue(Exif.swapsSides(6))
        assertTrue(Exif.swapsSides(8))
        assertFalse(Exif.swapsSides(1))
        assertFalse(Exif.swapsSides(3))
    }

    @Test
    fun `без EXIF и на мусоре ориентация нормальная`() {
        assertEquals(Exif.NORMAL, Exif.orientation(ByteArray(0)))
        assertEquals(Exif.NORMAL, Exif.orientation(byteArrayOf(1, 2, 3, 4)))
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        assertEquals(Exif.NORMAL, Exif.orientation(png))
        // SOI без APP1: сразу EOI.
        assertEquals(Exif.NORMAL, Exif.orientation(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte())))
    }

    @Test
    fun `некорректный тег не считается ориентацией`() {
        assertEquals(Exif.NORMAL, Exif.orientation(exifJpeg(0)))
        assertEquals(Exif.NORMAL, Exif.orientation(exifJpeg(9)))
    }
}
