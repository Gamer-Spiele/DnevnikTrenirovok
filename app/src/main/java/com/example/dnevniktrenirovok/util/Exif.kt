package com.example.dnevniktrenirovok.util

/**
 * Чтение EXIF-ориентации JPEG без внешних библиотек.
 *
 * Фото из галереи часто лежит «боком»: сама матрица не повёрнута, а поворот записан
 * в EXIF. Если его не учесть, снимок тренажёра в приложении и в превью будет повёрнут.
 * Разбирается только нужный тег (0x0112) в первом APP1-блоке.
 */
object Exif {

    const val NORMAL = 1

    /** 1..8; всё непонятное считается нормальной ориентацией. */
    fun orientation(jpeg: ByteArray): Int {
        if (jpeg.size < 4) return NORMAL
        if (u8(jpeg, 0) != 0xFF || u8(jpeg, 1) != 0xD8) return NORMAL
        var index = 2
        while (index + 3 < jpeg.size) {
            if (u8(jpeg, index) != 0xFF) {
                index++
                continue
            }
            var markerIndex = index + 1
            while (markerIndex < jpeg.size && u8(jpeg, markerIndex) == 0xFF) markerIndex++
            if (markerIndex >= jpeg.size) return NORMAL
            val marker = u8(jpeg, markerIndex)
            // Маркеры без длины.
            if (marker == 0xD8 || marker == 0x01 || marker in 0xD0..0xD7) {
                index = markerIndex + 1
                continue
            }
            // Начало сжатых данных: метаданные уже позади.
            if (marker == 0xDA || marker == 0xD9) return NORMAL
            if (markerIndex + 2 >= jpeg.size) return NORMAL
            val length = (u8(jpeg, markerIndex + 1) shl 8) or u8(jpeg, markerIndex + 2)
            if (length < 2) return NORMAL
            val dataStart = markerIndex + 3
            val dataEnd = minOf(jpeg.size, dataStart + length - 2)
            if (marker == 0xE1) {
                parseApp1(jpeg, dataStart, dataEnd)?.let { return it }
            }
            index = dataEnd
        }
        return NORMAL
    }

    /** Ориентации 5..8 меняют стороны местами: после поворота ширина и высота меняются. */
    fun swapsSides(orientation: Int): Boolean = orientation in 5..8

    private fun parseApp1(raw: ByteArray, start: Int, end: Int): Int? {
        if (start + 6 > end) return null
        if (u8(raw, start) != 0x45 || u8(raw, start + 1) != 0x78 ||
            u8(raw, start + 2) != 0x69 || u8(raw, start + 3) != 0x66 ||
            u8(raw, start + 4) != 0x00 || u8(raw, start + 5) != 0x00
        ) {
            return null
        }
        val tiff = start + 6
        if (tiff + 8 > end) return null
        val littleEndian = when {
            u8(raw, tiff) == 0x49 && u8(raw, tiff + 1) == 0x49 -> true
            u8(raw, tiff) == 0x4D && u8(raw, tiff + 1) == 0x4D -> false
            else -> return null
        }
        if (readU16(raw, tiff + 2, littleEndian, end) != 42) return null
        val ifdOffset = readU32(raw, tiff + 4, littleEndian, end) ?: return null
        val ifd = tiff + ifdOffset
        val count = readU16(raw, ifd, littleEndian, end) ?: return null
        for (entryIndex in 0 until count) {
            val entry = ifd + 2 + entryIndex * 12
            if (entry + 12 > end) return null
            val tag = readU16(raw, entry, littleEndian, end) ?: return null
            if (tag == 0x0112) {
                val value = readU16(raw, entry + 8, littleEndian, end) ?: return null
                return if (value in 1..8) value else null
            }
        }
        return null
    }

    private fun u8(raw: ByteArray, index: Int): Int = raw[index].toInt() and 0xFF

    private fun readU16(raw: ByteArray, offset: Int, littleEndian: Boolean, end: Int): Int? {
        if (offset + 2 > end) return null
        val a = u8(raw, offset)
        val b = u8(raw, offset + 1)
        return if (littleEndian) (b shl 8) or a else (a shl 8) or b
    }

    private fun readU32(raw: ByteArray, offset: Int, littleEndian: Boolean, end: Int): Int? {
        if (offset + 4 > end) return null
        val b0 = u8(raw, offset).toLong()
        val b1 = u8(raw, offset + 1).toLong()
        val b2 = u8(raw, offset + 2).toLong()
        val b3 = u8(raw, offset + 3).toLong()
        val value = if (littleEndian) {
            (b3 shl 24) or (b2 shl 16) or (b1 shl 8) or b0
        } else {
            (b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3
        }
        return if (value > Int.MAX_VALUE) null else value.toInt()
    }
}
