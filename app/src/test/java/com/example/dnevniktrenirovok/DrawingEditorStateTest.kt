package com.example.dnevniktrenirovok

import com.example.dnevniktrenirovok.ui.DrawingEditorState
import com.example.dnevniktrenirovok.ui.DrawingTool
import com.example.dnevniktrenirovok.util.Stroke
import com.example.dnevniktrenirovok.util.StrokeEraser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** История рисования: отмена, возврат, точечный ластик и ограничения полотна. */
class DrawingEditorStateTest {

    private fun stroke(x: Float) = Stroke.line(x, 0f, x, 10f)

    @Test
    fun `штрих добавляется и снимается отменой`() {
        val state = DrawingEditorState().withStroke(stroke(1f))
        assertEquals(1, state.strokes.size)
        assertTrue(state.canUndo)
        assertFalse(state.canRedo)

        val undone = state.undone()
        assertTrue(undone.strokes.isEmpty())
        assertTrue(undone.canRedo)

        val redone = undone.redone()
        assertEquals(1, redone.strokes.size)
        assertEquals(stroke(1f).points, redone.strokes.single().points)
    }

    @Test
    fun `новый штрих сбрасывает возврат`() {
        val state = DrawingEditorState().withStroke(stroke(1f)).undone().withStroke(stroke(2f))
        assertFalse(state.canRedo)
        assertEquals(1, state.strokes.size)
    }

    @Test
    fun `пустой штрих не попадает в рисунок и не занимает шаг истории`() {
        val state = DrawingEditorState().withStroke(Stroke(3f, 0xFF000000.toInt(), listOf(1f)))
        assertTrue(state.strokes.isEmpty())
        assertFalse(state.canUndo)
    }

    @Test
    fun `отмена ластика возвращает рисунок целиком`() {
        val line = Stroke.line(0f, 0f, 100f, 0f, width = 2f)
        val state = DrawingEditorState().withStroke(line)
        val erased = state.erased(StrokeEraser.erase(state.strokes, listOf(50f, -20f, 50f, 20f), 5f))
        // Один штрих распался на два фрагмента, но стирание — один шаг истории поверх штриха.
        assertEquals(2, erased.strokes.size)
        assertEquals(2, erased.undoStack.size)

        val restored = erased.undone()
        assertEquals(1, restored.strokes.size)
        assertEquals(line.points, restored.strokes.single().points)
        assertTrue(restored.canRedo)

        assertEquals(2, restored.redone().strokes.size)
    }

    @Test
    fun `ластик без попадания не создаёт шаг истории`() {
        val state = DrawingEditorState().withStroke(stroke(1f))
        val untouched = state.erased(state.strokes)
        assertTrue(untouched.canUndo)
        assertEquals(1, untouched.undoStack.size)
        assertSame(state.strokes, untouched.strokes)
    }

    @Test
    fun `очистка возвращается целиком`() {
        val state = DrawingEditorState().withStroke(stroke(1f)).withStroke(stroke(2f))
        val cleared = state.cleared()
        assertTrue(cleared.strokes.isEmpty())
        assertTrue(cleared.canUndo)

        val restored = cleared.undone()
        assertEquals(2, restored.strokes.size)
        assertEquals(state.strokes, restored.strokes)
    }

    @Test
    fun `глубина истории ограничена`() {
        var state = DrawingEditorState()
        repeat(DrawingEditorState.HISTORY_LIMIT + 20) { index ->
            state = state.withStroke(stroke(index.toFloat()))
        }
        assertEquals(DrawingEditorState.HISTORY_LIMIT, state.undoStack.size)
        // Самая старая ступень уже недоступна, но текущее состояние цело.
        assertEquals(DrawingEditorState.HISTORY_LIMIT + 20, state.strokes.size)
    }

    @Test
    fun `масштаб ограничен снизу и сверху`() {
        var state = DrawingEditorState()
        repeat(30) { state = state.zoomedAround(2f, 0f, 0f) }
        assertEquals(DrawingEditorState.MAX_ZOOM, state.zoom, 0.0001f)

        repeat(60) { state = state.zoomedAround(0.5f, 0f, 0f) }
        assertEquals(DrawingEditorState.MIN_ZOOM, state.zoom, 0.0001f)
    }

    @Test
    fun `масштаб вокруг центра не уводит полотно`() {
        val state = DrawingEditorState(zoom = 1f, panX = 100f, panY = 50f)
        val zoomed = state.zoomedAround(2f, centerX = 200f, centerY = 100f)
        assertEquals(2f, zoomed.zoom, 0.0001f)
        // Точка под центром осталась на том же месте экрана.
        val worldBefore = (200f - state.panX) / state.zoom
        val worldAfter = (200f - zoomed.panX) / zoomed.zoom
        assertEquals(worldBefore, worldAfter, 0.0001f)
    }

    @Test
    fun `сдвиг полотна ограничен`() {
        val state = DrawingEditorState().withView(1f, 999_999f, -999_999f)
        assertEquals(DrawingEditorState.PAN_LIMIT, state.panX, 0.0001f)
        assertEquals(-DrawingEditorState.PAN_LIMIT, state.panY, 0.0001f)
    }

    @Test
    fun `инструмент запоминается и переключается`() {
        val eraser = DrawingEditorState().copy(tool = DrawingTool.ERASER)
        assertEquals(DrawingTool.ERASER, eraser.tool)
        val moved = eraser.copy(tool = DrawingTool.MOVE)
        assertEquals(DrawingTool.MOVE, moved.tool)
    }
}
