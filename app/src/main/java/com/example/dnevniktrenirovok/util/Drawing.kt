package com.example.dnevniktrenirovok.util

import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round

/**
 * Штрих рисунка от руки: цвет, толщина и плоский список координат `x, y, x, y, ...`.
 * Координаты — в «мировых» единицах полотна, поэтому масштаб и сдвиг не портят рисунок.
 */
data class Stroke(
    val width: Float,
    /** ARGB. */
    val color: Int,
    /** Пары координат; нечётный последний элемент отбрасывается при разборе. */
    val points: List<Float>,
) {
    val isEmpty: Boolean get() = points.size < 2

    companion object {
        const val DEFAULT_COLOR = 0xFF1B5E20.toInt()
        const val DEFAULT_WIDTH = 3f

        /** Отрезок по двум точкам: удобно в тестах и в превью. */
        fun line(
            fromX: Float,
            fromY: Float,
            toX: Float,
            toY: Float,
            width: Float = DEFAULT_WIDTH,
            color: Int = DEFAULT_COLOR,
        ): Stroke = Stroke(width, color, listOf(fromX, fromY, toX, toY))
    }
}

/** Рисунок целиком. Пустой рисунок — это отсутствие рисунка, а не ошибка. */
data class Sketch(val strokes: List<Stroke> = emptyList()) {
    val isEmpty: Boolean get() = strokes.isEmpty()

    val pointCount: Int get() = strokes.sumOf { it.points.size / 2 }
}

/**
 * Формат хранения штрихов в базе. Свой разбор вместо библиотеки сериализации:
 * формат узкий и закрытый, а лишняя зависимость проекту не нужна.
 *
 * ```
 * {"v":1,"strokes":[{"w":3,"c":"#1B5E20","p":[10.5,20,11,21.5]}]}
 * ```
 *
 * Повреждённая строка не роняет приложение: разбор возвращает то, что удалось прочитать,
 * вплоть до пустого рисунка.
 */
object DrawingCodec {

    const val VERSION = 1

    fun encode(sketch: Sketch): String = buildString {
        append("{\"v\":").append(VERSION).append(",\"strokes\":[")
        sketch.strokes.forEachIndexed { index, stroke ->
            if (index > 0) append(',')
            append("{\"w\":").append(number(stroke.width, 2))
            append(",\"c\":\"").append(hex(stroke.color)).append('"')
            append(",\"p\":[")
            stroke.points.forEachIndexed { pointIndex, value ->
                if (pointIndex > 0) append(',')
                append(number(value, 1))
            }
            append("]}")
        }
        append("]}")
    }

    fun decode(raw: String?): Sketch {
        if (raw.isNullOrBlank()) return Sketch()
        val strokesBody = section(raw, "strokes", '[', ']') ?: return Sketch()
        val strokes = splitObjects(strokesBody).mapNotNull(::parseStroke)
        return Sketch(strokes)
    }

    private fun parseStroke(source: String): Stroke? {
        val points = numbers(section(source, "p", '[', ']')).toMutableList()
        if (points.size % 2 != 0) points.removeAt(points.lastIndex)
        if (points.size < 2) return null
        if (points.any { it.isNaN() || it.isInfinite() }) return null
        val width = numberField(source, "w")?.toFloat()?.takeIf { it > 0f && it.isFinite() }
            ?: Stroke.DEFAULT_WIDTH
        val color = colorField(source) ?: Stroke.DEFAULT_COLOR
        return Stroke(width = min(width, 256f), color = color, points = points)
    }

    /** Содержимое внутри парных скобок после ключа: `"p":[ ... ]`. */
    private fun section(raw: String, key: String, open: Char, close: Char): String? {
        val keyIndex = raw.indexOf("\"$key\"")
        if (keyIndex < 0) return null
        val start = raw.indexOf(open, keyIndex)
        if (start < 0) return null
        var depth = 0
        for (index in start until raw.length) {
            when (raw[index]) {
                open -> depth++
                close -> {
                    depth--
                    if (depth == 0) return raw.substring(start + 1, index)
                }
            }
        }
        return null
    }

    /** Объекты верхнего уровня внутри массива штрихов. */
    private fun splitObjects(body: String): List<String> {
        val objects = ArrayList<String>()
        var depth = 0
        var start = -1
        for (index in body.indices) {
            when (body[index]) {
                '{' -> {
                    if (depth == 0) start = index
                    depth++
                }
                '}' -> {
                    depth--
                    if (depth == 0 && start >= 0) {
                        objects += body.substring(start + 1, index)
                        start = -1
                    }
                }
            }
        }
        return objects
    }

    private fun numbers(raw: String?): List<Float> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(',')
            .mapNotNull { token -> token.trim().takeIf { it.isNotEmpty() }?.toFloatOrNull() }
    }

    private fun numberField(raw: String, key: String): Double? {
        val keyIndex = raw.indexOf("\"$key\"")
        if (keyIndex < 0) return null
        val colon = raw.indexOf(':', keyIndex)
        if (colon < 0) return null
        var index = colon + 1
        val start = index
        while (index < raw.length) {
            val ch = raw[index]
            val allowed = ch.isDigit() || ch == '-' || ch == '+' || ch == '.' || ch == 'e' || ch == 'E'
            if (!allowed) break
            index++
        }
        return raw.substring(start, index).trim().toDoubleOrNull()
    }

    private fun colorField(raw: String): Int? {
        val keyIndex = raw.indexOf("\"c\"")
        if (keyIndex < 0) return null
        val quote = raw.indexOf('"', raw.indexOf(':', keyIndex).takeIf { it >= 0 } ?: return null)
        if (quote < 0) return null
        val close = raw.indexOf('"', quote + 1)
        if (close < 0) return null
        val digits = raw.substring(quote + 1, close).removePrefix("#")
        return when (digits.length) {
            6 -> (0xFF000000L or digits.toLongOrNull(16).orZero()).toInt()
            8 -> digits.toLongOrNull(16)?.toInt()
            else -> null
        }
    }

    private fun Long?.orZero(): Long = this ?: 0L

    private fun hex(color: Int): String {
        val alpha = (color ushr 24) and 0xFF
        val rgb = color and 0xFFFFFF
        val digits = rgb.toString(16).uppercase().padStart(6, '0')
        return if (alpha == 0xFF) "#$digits" else "#" + alpha.toString(16).uppercase().padStart(2, '0') + digits
    }

    private fun number(value: Float, digits: Int): String {
        if (!value.isFinite()) return "0"
        val factor = if (digits <= 0) 1.0 else 10.0.pow(digits)
        val rounded = round(value.toDouble() * factor) / factor
        if (rounded == rounded.toLong().toDouble()) return rounded.toLong().toString()
        return rounded.toString()
    }
}

/** Прямоугольник, охватывающий рисунок. */
data class SketchBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}

/** План растеризации: размеры картинки и преобразование координат штрихов в пиксели. */
data class SketchPlan(
    val width: Int,
    val height: Int,
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
)

object DrawingGeometry {

    /** Границы всех штрихов с учётом их толщины; null — рисовать нечего. */
    fun bounds(strokes: List<Stroke>): SketchBounds? {
        var left = Float.MAX_VALUE
        var top = Float.MAX_VALUE
        var right = -Float.MAX_VALUE
        var bottom = -Float.MAX_VALUE
        var found = false
        for (stroke in strokes) {
            val half = stroke.width / 2f
            var index = 0
            while (index + 1 < stroke.points.size) {
                val x = stroke.points[index]
                val y = stroke.points[index + 1]
                left = min(left, x - half)
                top = min(top, y - half)
                right = max(right, x + half)
                bottom = max(bottom, y + half)
                found = true
                index += 2
            }
        }
        return if (!found) null else SketchBounds(left, top, right, bottom)
    }

    /**
     * План картинки для отчёта: обрезаем по штрихам с полем, уменьшаем до `maxWidth`
     * и слегка увеличиваем мелкие рисунки, чтобы они не терялись в документе.
     */
    fun plan(
        bounds: SketchBounds?,
        maxWidth: Int,
        maxHeight: Int,
        padding: Float = 24f,
    ): SketchPlan? {
        if (bounds == null) return null
        val left = bounds.left - padding
        val top = bounds.top - padding
        val width = max(bounds.width + padding * 2f, 8f)
        val height = max(bounds.height + padding * 2f, 8f)
        val fit = min(maxWidth / width, maxHeight / height)
        if (!fit.isFinite() || fit <= 0f) return null
        // Мелкие рисунки увеличиваем не больше чем вдвое, крупные уменьшаем свободно.
        val scale = fit.coerceAtMost(2f)
        val pixelWidth = ceil(width * scale).toInt().coerceIn(1, maxWidth)
        val pixelHeight = ceil(height * scale).toInt().coerceIn(1, maxHeight)
        return SketchPlan(
            width = pixelWidth,
            height = pixelHeight,
            scale = scale,
            offsetX = -left * scale,
            offsetY = -top * scale,
        )
    }
}

/**
 * Точечный ластик: стирает не штрих целиком, а ту его часть, куда попал палец.
 *
 * Попадание считается как расстояние от точки полотна до траектории ластика;
 * порог включает половину толщины штриха, поэтому тонкая линия исчезает ровно там,
 * где её перечеркнули, а не рядом. Задетый штрих распадается на куски, которые
 * сохраняют цвет, толщину и место в порядке наложения — рисунок не «перекрашивается».
 *
 * Штрихи, до которых ластик не достал, возвращаются теми же объектами: вызывающий
 * код по равенству списков понимает, что стирать нечего.
 */
object StrokeEraser {

    /**
     * @param path плоский список координат траектории ластика `x, y, x, y, ...`
     * @param radius радиус ластика в единицах полотна
     */
    fun erase(strokes: List<Stroke>, path: List<Float>, radius: Float): List<Stroke> {
        if (radius <= 0f || !radius.isFinite() || path.size < 4) return strokes
        val trail = segments(path) ?: return strokes
        var left = Float.MAX_VALUE
        var top = Float.MAX_VALUE
        var right = -Float.MAX_VALUE
        var bottom = -Float.MAX_VALUE
        trail.forEach { segment ->
            left = min(left, min(segment.ax, segment.bx))
            top = min(top, min(segment.ay, segment.by))
            right = max(right, max(segment.ax, segment.bx))
            bottom = max(bottom, max(segment.ay, segment.by))
        }
        val reach = radius + 1f
        left -= reach
        top -= reach
        right += reach
        bottom += reach

        val result = ArrayList<Stroke>(strokes.size)
        for (stroke in strokes) {
            if (stroke.isEmpty) continue
            // Штрих вне досягаемости ластика не трогаем совсем: дешёвая проверка по габаритам.
            if (!touches(stroke, left, top, right, bottom)) {
                result += stroke
                continue
            }
            val threshold = radius + stroke.width / 2f
            val cut = split(stroke, trail, threshold, radius)
            if (cut == null) result += stroke else result += cut
        }
        return result
    }

    private class Segment(val ax: Float, val ay: Float, val bx: Float, val by: Float)

    private fun segments(path: List<Float>): List<Segment>? {
        val points = ArrayList<Segment>(path.size / 2)
        var index = 0
        while (index + 3 < path.size) {
            val ax = path[index]
            val ay = path[index + 1]
            val bx = path[index + 2]
            val by = path[index + 3]
            if (ax.isFinite() && ay.isFinite() && bx.isFinite() && by.isFinite()) {
                points += Segment(ax, ay, bx, by)
            }
            index += 2
        }
        return points.ifEmpty { null }
    }

    /**
     * Пересекаются ли габариты штриха с областью вокруг траектории. Проверять
     * только вершины нельзя: горизонтальная линия проходит сквозь вертикальный
     * взмах ластика, хотя обе её точки лежат снаружи.
     */
    private fun touches(stroke: Stroke, left: Float, top: Float, right: Float, bottom: Float): Boolean {
        val half = stroke.width / 2f
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        var index = 0
        while (index + 1 < stroke.points.size) {
            val x = stroke.points[index]
            val y = stroke.points[index + 1]
            minX = min(minX, x)
            minY = min(minY, y)
            maxX = max(maxX, x)
            maxY = max(maxY, y)
            index += 2
        }
        if (minX > maxX) return false
        return minX - half <= right && maxX + half >= left && minY - half <= bottom && maxY + half >= top
    }

    /**
     * Режет один штрих. Возвращает null, если стирать нечего; иначе — новый список
     * штрихов, который займёт место исходного.
     */
    private fun split(
        stroke: Stroke,
        trail: List<Segment>,
        threshold: Float,
        radius: Float,
    ): List<Stroke>? {
        val points = stroke.points
        // Одиночная точка рисуется кружком: её либо стирают целиком, либо не трогают.
        if (points.size == 2) {
            return if (near(points[0], points[1], trail, threshold)) emptyList() else null
        }

        // Штрих превращается в плотную ломаную: шаг мельче радиуса ластика гарантирует,
        // что он не «проскочит» сквозь линию между двумя соседними точками.
        val step = max(radius / 2f, 0.5f)
        val samples = ArrayList<Float>(points.size + 32)
        samples += points[0]
        samples += points[1]
        var index = 0
        while (index + 3 < points.size) {
            val ax = points[index]
            val ay = points[index + 1]
            val bx = points[index + 2]
            val by = points[index + 3]
            val steps = ceil(hypot(bx - ax, by - ay) / step).toInt().coerceIn(1, MAX_SUBDIVISIONS)
            for (part in 1..steps) {
                val t = part.toFloat() / steps
                samples += ax + (bx - ax) * t
                samples += ay + (by - ay) * t
            }
            index += 2
        }

        val fragments = ArrayList<Stroke>(2)
        val run = ArrayList<Float>(samples.size)
        var erasedAny = false
        var offset = 0
        while (offset + 1 < samples.size) {
            val x = samples[offset]
            val y = samples[offset + 1]
            if (near(x, y, trail, threshold)) {
                erasedAny = true
                if (run.size >= 4) fragments += Stroke(stroke.width, stroke.color, run.toList())
                run.clear()
            } else {
                run += x
                run += y
            }
            offset += 2
        }
        if (!erasedAny) return null
        if (run.size >= 4) fragments += Stroke(stroke.width, stroke.color, run.toList())
        return fragments
    }

    /** Ближе ли точка к траектории ластика, чем порог. */
    private fun near(x: Float, y: Float, trail: List<Segment>, threshold: Float): Boolean {
        for (segment in trail) {
            if (segmentDistance(segment.ax, segment.ay, segment.bx, segment.by, x, y) <= threshold) return true
        }
        return false
    }

    private fun segmentDistance(
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
        px: Float,
        py: Float,
    ): Float {
        val dx = bx - ax
        val dy = by - ay
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared == 0f) return hypot(px - ax, py - ay)
        val t = (((px - ax) * dx + (py - ay) * dy) / lengthSquared).coerceIn(0f, 1f)
        return hypot(px - (ax + t * dx), py - (ay + t * dy))
    }

    /** Предел дробления одного сегмента: защита от «бесконечного» ластика на длинных линиях. */
    private const val MAX_SUBDIVISIONS = 4096
}
