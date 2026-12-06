package com.example.dnevniktrenirovok.ui

import com.example.dnevniktrenirovok.util.Stroke

/** Инструменты полотна: перо, ластик по штрихам и сдвиг полотна. */
enum class DrawingTool { PEN, ERASER, MOVE }

/** Цвета пера: тёмно-зелёный дневника, зелёный, синий, терракотовый и графит. */
val PenColors: List<Int> = listOf(
    0xFF1B5E20.toInt(),
    0xFF2E7D32.toInt(),
    0xFF1565C0.toInt(),
    0xFFB23B2E.toInt(),
    0xFF212121.toInt(),
)

/** Толщины пера в пикселях полотна. */
val PenWidths: List<Float> = listOf(2f, 4f, 7f)

/**
 * Состояние экрана рисования. Штрихи и история живут здесь, а не в Composable:
 * поворот экрана или пересоздание Activity не теряют рисунок.
 *
 * История хранится снимками списка штрихов, а не отдельными штрихами: точечный ластик
 * заменяет один штрих несколькими фрагментами, и отменить это «по штрихам» невозможно.
 * Снимок — это ссылка на неизменяемый список, поэтому шаг истории почти ничего не весит.
 *
 * Масштаб и сдвиг ограничены, чтобы полотно нельзя было «увезти» за пределы разумного.
 */
data class DrawingEditorState(
    val strokes: List<Stroke> = emptyList(),
    val undoStack: List<List<Stroke>> = emptyList(),
    val redoStack: List<List<Stroke>> = emptyList(),
    val color: Int = Stroke.DEFAULT_COLOR,
    val width: Float = Stroke.DEFAULT_WIDTH,
    val tool: DrawingTool = DrawingTool.PEN,
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
) {
    val isEmpty: Boolean get() = strokes.isEmpty()

    val canUndo: Boolean get() = undoStack.isNotEmpty()

    val canRedo: Boolean get() = redoStack.isNotEmpty()

    /** Новый штрих от пера: одна операция — один шаг отмены. */
    fun withStroke(stroke: Stroke): DrawingEditorState = if (stroke.isEmpty) this else changedBy(strokes + stroke)

    /** Результат прохода ластиком: рисунок уже порезан на фрагменты. */
    fun erased(result: List<Stroke>): DrawingEditorState = if (result == strokes) this else changedBy(result)

    fun cleared(): DrawingEditorState = if (strokes.isEmpty()) this else changedBy(emptyList())

    fun undone(): DrawingEditorState {
        val previous = undoStack.lastOrNull() ?: return this
        return copy(
            strokes = previous,
            undoStack = undoStack.dropLast(1),
            redoStack = (redoStack + listOf(strokes)).takeLast(HISTORY_LIMIT),
        )
    }

    fun redone(): DrawingEditorState {
        val next = redoStack.lastOrNull() ?: return this
        return copy(
            strokes = next,
            undoStack = (undoStack + listOf(strokes)).takeLast(HISTORY_LIMIT),
            redoStack = redoStack.dropLast(1),
        )
    }

    fun withView(zoom: Float, panX: Float, panY: Float): DrawingEditorState = copy(
        zoom = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM),
        panX = panX.coerceIn(-PAN_LIMIT, PAN_LIMIT),
        panY = panY.coerceIn(-PAN_LIMIT, PAN_LIMIT),
    )

    /** Масштаб вокруг центра видимой области: кнопки «+» и «−» не прыгают к углу. */
    fun zoomedAround(factor: Float, centerX: Float, centerY: Float): DrawingEditorState {
        val next = (zoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val ratio = next / zoom
        return withView(
            zoom = next,
            panX = centerX - (centerX - panX) * ratio,
            panY = centerY - (centerY - panY) * ratio,
        )
    }

    private fun changedBy(result: List<Stroke>): DrawingEditorState = copy(
        strokes = result,
        undoStack = (undoStack + listOf(strokes)).takeLast(HISTORY_LIMIT),
        redoStack = emptyList(),
    )

    companion object {
        const val MIN_ZOOM = 0.3f
        const val MAX_ZOOM = 5f
        const val PAN_LIMIT = 6000f

        /** Глубина истории: больше сотни шагов в рисунке от руки не нужны, а память не бесконечна. */
        const val HISTORY_LIMIT = 100
    }
}
