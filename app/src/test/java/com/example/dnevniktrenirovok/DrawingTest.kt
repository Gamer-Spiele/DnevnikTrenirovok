package com.example.dnevniktrenirovok

import com.example.dnevniktrenirovok.util.DrawingCodec
import com.example.dnevniktrenirovok.util.DrawingGeometry
import com.example.dnevniktrenirovok.util.Sketch
import com.example.dnevniktrenirovok.util.SketchBounds
import com.example.dnevniktrenirovok.util.Stroke
import com.example.dnevniktrenirovok.util.StrokeEraser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Штрихи рисунка: формат хранения, границы и точечное стирание. */
class DrawingTest {

    private val green = 0xFF2E7D32.toInt()

    @Test
    fun `рисунок переживает сохранение и чтение`() {
        val sketch = Sketch(listOf(Stroke(4f, green, listOf(10.5f, 20f, 30.2f, 40f))))
        val decoded = DrawingCodec.decode(DrawingCodec.encode(sketch))
        assertEquals(1, decoded.strokes.size)
        val stroke = decoded.strokes.single()
        assertEquals(4f, stroke.width, 0.001f)
        assertEquals(green, stroke.color)
        assertEquals(listOf(10.5f, 20f, 30.2f, 40f), stroke.points)
    }

    @Test
    fun `пустой рисунок кодируется как отсутствие штрихов`() {
        assertEquals("""{"v":1,"strokes":[]}""", DrawingCodec.encode(Sketch()))
        assertTrue(DrawingCodec.decode("""{"v":1,"strokes":[]}""").isEmpty)
        assertTrue(DrawingCodec.decode(null).isEmpty)
        assertTrue(DrawingCodec.decode("   ").isEmpty)
    }

    @Test
    fun `повреждённая строка даёт пустой рисунок, а не падение`() {
        assertTrue(DrawingCodec.decode("не json вовсе").isEmpty)
        assertTrue(DrawingCodec.decode("{").isEmpty)
        assertTrue(DrawingCodec.decode("""{"v":1,"strokes":[{"w":3""").isEmpty)
        assertTrue(DrawingCodec.decode("""{"v":99,"strokes":null}""").isEmpty)
    }

    @Test
    fun `штрих из одной точки отбрасывается, нечётная координата обрезается`() {
        val single = DrawingCodec.decode("""{"v":1,"strokes":[{"w":3,"c":"#2E7D32","p":[5]}]}""")
        assertTrue(single.isEmpty)

        val odd = DrawingCodec.decode("""{"v":1,"strokes":[{"w":3,"c":"#2E7D32","p":[1,2,3]}]}""")
        assertEquals(listOf(1f, 2f), odd.strokes.single().points)
    }

    @Test
    fun `цвет с прозрачностью и без неё читается одинаково`() {
        val opaque = Stroke(2f, green, listOf(0f, 0f, 1f, 1f))
        assertTrue(DrawingCodec.encode(Sketch(listOf(opaque))).contains("\"c\":\"#2E7D32\""))

        val translucent = Stroke(2f, 0x802E7D32.toInt(), listOf(0f, 0f, 1f, 1f))
        val encoded = DrawingCodec.encode(Sketch(listOf(translucent)))
        assertTrue(encoded.contains("\"c\":\"#802E7D32\""))
        assertEquals(0x802E7D32.toInt(), DrawingCodec.decode(encoded).strokes.single().color)
    }

    @Test
    fun `границы учитывают толщину штриха`() {
        val bounds = DrawingGeometry.bounds(listOf(Stroke.line(10f, 10f, 30f, 30f, width = 4f)))
        assertEquals(8f, bounds!!.left, 0.001f)
        assertEquals(8f, bounds.top, 0.001f)
        assertEquals(32f, bounds.right, 0.001f)
        assertEquals(32f, bounds.bottom, 0.001f)
        assertEquals(null, DrawingGeometry.bounds(emptyList()))
    }

    /** Координаты X штриха: в плоском списке точек они стоят на чётных местах. */
    private fun Stroke.xs(): List<Float> = points.filterIndexed { index, _ -> index % 2 == 0 }

    @Test
    fun `ластик режет штрих на два куска вместо удаления целиком`() {
        val stroke = Stroke.line(0f, 0f, 100f, 0f, width = 2f)
        val erased = StrokeEraser.erase(listOf(stroke), listOf(50f, -10f, 50f, 10f), radius = 5f)

        assertEquals(2, erased.size)
        // Цвет и толщина наследуются: рисунок не перекрашивается.
        erased.forEach {
            assertEquals(stroke.color, it.color)
            assertEquals(stroke.width, it.width, 0.001f)
        }
        // Левый кусок кончается у ластика, правый начинается за ним.
        assertEquals(0f, erased[0].xs().first(), 0.001f)
        assertTrue("левый конец", erased[0].xs().max() < 48f)
        assertTrue("правый конец", erased[1].xs().min() > 52f)
        assertEquals(100f, erased[1].xs().max(), 0.001f)
    }

    @Test
    fun `ластик стирает середину и оставляет края нетронутыми`() {
        val stroke = Stroke.line(0f, 0f, 10f, 0f, width = 1f)
        val erased = StrokeEraser.erase(listOf(stroke), listOf(5f, -5f, 5f, 5f), radius = 2f)

        val left = erased.first()
        val right = erased.last()
        assertEquals(0f, left.xs().first(), 0.001f)
        assertEquals(10f, right.xs().last(), 0.001f)
        assertTrue(left.xs().max() < 4f)
        assertTrue(right.xs().min() > 6f)
    }

    @Test
    fun `ластик стирает весь штрих, если провести по всей линии`() {
        val stroke = Stroke.line(0f, 0f, 100f, 0f, width = 2f)
        val erased = StrokeEraser.erase(listOf(stroke), listOf(-5f, 0f, 105f, 0f), radius = 5f)
        assertTrue(erased.isEmpty())
    }

    @Test
    fun `ластик не трогает штрихи в стороне`() {
        val near = Stroke.line(0f, 0f, 100f, 0f, width = 2f)
        val far = Stroke.line(0f, 200f, 100f, 200f, width = 2f)
        val erased = StrokeEraser.erase(listOf(near, far), listOf(50f, -10f, 50f, 10f), radius = 5f)

        assertEquals(3, erased.size)
        // Дальний штрих вернулся тем же объектом: его никто не пересобирал.
        assertTrue(erased.any { it === far })
        // Ближний порезан на два куска.
        assertEquals(2, erased.count { it !== far })
    }

    @Test
    fun `ластик не оставляет коротких обрывков`() {
        val stroke = Stroke.line(0f, 0f, 100f, 0f, width = 2f)
        // Стираем почти весь штрих, оставляя у правого края меньше точки.
        val erased = StrokeEraser.erase(listOf(stroke), listOf(3f, -10f, 3f, 10f), radius = 4f)
        erased.forEach { fragment ->
            assertTrue("фрагмент из одной точки", fragment.points.size >= 4)
        }
    }

    @Test
    fun `ластик стирает точку-кружок целиком`() {
        val dot = Stroke(6f, green, listOf(50f, 50f))
        assertTrue(StrokeEraser.erase(listOf(dot), listOf(50f, 40f, 50f, 60f), radius = 3f).isEmpty())
        assertTrue(StrokeEraser.erase(listOf(dot), listOf(50f, 0f, 50f, 5f), radius = 3f).isNotEmpty())
    }

    @Test
    fun `пустая траектория и нулевой радиус не меняют рисунок`() {
        val stroke = Stroke.line(0f, 0f, 100f, 0f)
        assertSame(stroke, StrokeEraser.erase(listOf(stroke), emptyList(), radius = 5f).single())
        assertSame(stroke, StrokeEraser.erase(listOf(stroke), listOf(50f, 50f), radius = 5f).single())
        assertSame(stroke, StrokeEraser.erase(listOf(stroke), listOf(50f, 0f, 50f, 0f), radius = 0f).single())
    }

    @Test
    fun `план растеризации уменьшает крупный рисунок и не режет его`() {
        val bounds = SketchBounds(0f, 0f, 100f, 100f)
        val plan = DrawingGeometry.plan(bounds, maxWidth = 100, maxHeight = 100)!!
        assertTrue("ширина ${plan.width}", plan.width in 99..101)
        assertTrue("высота ${plan.height}", plan.height in 99..101)
        assertTrue("масштаб ${plan.scale}", plan.scale < 1f)
        assertTrue(plan.offsetX > 0f)
        assertTrue(kotlin.math.abs(plan.offsetX / plan.scale - 24f) < 0.05f)
    }

    @Test
    fun `мелкий рисунок увеличивается, но не больше чем вдвое`() {
        val bounds = SketchBounds(0f, 0f, 20f, 10f)
        val plan = DrawingGeometry.plan(bounds, maxWidth = 1400, maxHeight = 1400)!!
        assertTrue("масштаб ${plan.scale}", plan.scale == 2f)
        assertEquals(136, plan.width)
        assertEquals(116, plan.height)
    }

    @Test
    fun `пустые границы не дают картинки`() {
        assertNull(DrawingGeometry.plan(null, 1400, 1400))
    }
}
