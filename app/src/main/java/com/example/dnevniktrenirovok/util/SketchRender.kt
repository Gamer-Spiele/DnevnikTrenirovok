package com.example.dnevniktrenirovok.util

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as StrokeStyle
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import android.graphics.Bitmap
import java.io.ByteArrayOutputStream

/**
 * Картинка для отчёта: PNG плюс фактические размеры, чтобы Word и Excel
 * поставили её без угадывания пропорций.
 */
data class ReportImage(
    val caption: String,
    val png: ByteArray,
    val widthPx: Int,
    val heightPx: Int,
)

/**
 * Единственный рендерер рисунка: и превью в интерфейсе, и PNG для отчётов
 * рисуются этим кодом, поэтому картинка в Word совпадает с тем, что видно на экране.
 */
fun DrawScope.drawSketch(strokes: List<Stroke>) {
    for (stroke in strokes) {
        val points = stroke.points
        if (points.size < 2) continue
        val color = Color(stroke.color)
        if (points.size == 2) {
            // Одиночная точка — кружок размером с толщину штриха.
            drawCircle(color = color, radius = stroke.width / 2f, center = Offset(points[0], points[1]))
            continue
        }
        val path = Path()
        path.moveTo(points[0], points[1])
        var index = 2
        while (index + 1 < points.size) {
            path.lineTo(points[index], points[index + 1])
            index += 2
        }
        drawPath(
            path = path,
            color = color,
            style = StrokeStyle(width = stroke.width, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/** Превью рисунка в произвольном прямоугольнике: штрихи вписываются целиком. */
fun DrawScope.drawSketchFitted(strokes: List<Stroke>) {
    val bounds = DrawingGeometry.bounds(strokes) ?: return
    val scale = minOf(size.width / bounds.width, size.height / bounds.height).coerceAtMost(4f)
    if (!scale.isFinite() || scale <= 0f) return
    val offsetX = (size.width - bounds.width * scale) / 2f - bounds.left * scale
    val offsetY = (size.height - bounds.height * scale) / 2f - bounds.top * scale
    withTransform({
        translate(offsetX, offsetY)
        scale(scale, scale, pivot = Offset.Zero)
    }) {
        drawSketch(strokes)
    }
}

object SketchRaster {

    /** Растеризация для отчёта: белый фон, штрихи обрезаны по своим границам с полем. */
    fun render(sketch: Sketch, maxWidth: Int = 1400, maxHeight: Int = 1400): ReportImage? {
        val bounds = DrawingGeometry.bounds(sketch.strokes) ?: return null
        val plan = DrawingGeometry.plan(bounds, maxWidth, maxHeight) ?: return null
        val bitmap = ImageBitmap(plan.width, plan.height)
        CanvasDrawScope().draw(
            density = Density(1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = Canvas(bitmap),
            size = Size(plan.width.toFloat(), plan.height.toFloat()),
        ) {
            drawRect(color = Color.White)
            withTransform({
                translate(plan.offsetX, plan.offsetY)
                scale(plan.scale, plan.scale, pivot = Offset.Zero)
            }) {
                drawSketch(sketch.strokes)
            }
        }
        val output = ByteArrayOutputStream()
        val compressed = runCatching {
            bitmap.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, output)
        }.getOrDefault(false)
        if (!compressed) return null
        return ReportImage(
            caption = "",
            png = output.toByteArray(),
            widthPx = plan.width,
            heightPx = plan.height,
        )
    }
}
