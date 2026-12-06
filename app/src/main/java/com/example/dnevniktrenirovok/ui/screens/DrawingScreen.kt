package com.example.dnevniktrenirovok.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.dnevniktrenirovok.ui.DiaryViewModel
import com.example.dnevniktrenirovok.ui.DrawingEditorState
import com.example.dnevniktrenirovok.ui.DrawingTool
import com.example.dnevniktrenirovok.ui.PenColors
import com.example.dnevniktrenirovok.ui.PenWidths
import com.example.dnevniktrenirovok.ui.components.ConfirmDialog
import com.example.dnevniktrenirovok.ui.theme.InkOnPaper
import com.example.dnevniktrenirovok.ui.theme.PaperColor
import com.example.dnevniktrenirovok.util.Stroke
import com.example.dnevniktrenirovok.util.StrokeEraser
import com.example.dnevniktrenirovok.util.drawSketch
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/** Радиус ластика в экранных dp: палец закрывает пятно крупнее, точный размер не нужен. */
private val EraserSize = 16.dp

/**
 * Полноэкранное рисование от руки. Полотно бесконечное: его можно двигать и масштабировать,
 * поэтому рисунок не упирается в размер экрана.
 *
 * Жесты: палец или стилус рисует, два пальца двигают и масштабируют в любом режиме,
 * в режиме «Сдвиг» одним пальцем двигается полотно. Ластик удаляет штрих целиком.
 * Рисунок необязателен: выход без штрихов ничего не прикрепляет и ничего не сообщает.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrawingScreen(vm: DiaryViewModel) {
    val state by vm.drawing.collectAsStateWithLifecycle()
    val current = state ?: return

    var livePoints by remember { mutableStateOf<List<Float>>(emptyList()) }
    // Промежуточный результат прохода ластиком: рисуется сразу, в историю уходит по отрыву пальца.
    var erasedPreview by remember { mutableStateOf<List<Stroke>?>(null) }
    var viewport by remember { mutableStateOf(Size.Zero) }
    var clearConfirm by remember { mutableStateOf(false) }
    var centered by remember { mutableStateOf(false) }
    val eraserRadius = with(LocalDensity.current) { EraserSize.toPx() }

    // Полотно стартует с центром экрана в начале координат: рисунок всегда виден.
    LaunchedEffect(viewport, centered) {
        if (!centered && viewport.width > 0f) {
            vm.setDrawView(current.zoom, viewport.width / 2f, viewport.height / 2f)
            centered = true
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text("Рисунок от руки") },
                navigationIcon = {
                    IconButton(onClick = vm::discardDrawing) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Выйти без изменений")
                    }
                },
                actions = {
                    IconButton(onClick = vm::applyDrawing) {
                        Icon(Icons.Default.Check, contentDescription = "Прикрепить рисунок")
                    }
                },
            )
        },
        bottomBar = {
            DrawingToolbar(
                state = current,
                onUndo = vm::undoStroke,
                onRedo = vm::redoStroke,
                onClear = { clearConfirm = true },
                onTool = vm::setTool,
                onColor = vm::setPenColor,
                onWidth = vm::setPenWidth,
                onZoomOut = { vm.zoomDrawingAround(1f / 1.25f, viewport) },
                onZoomIn = { vm.zoomDrawingAround(1.25f, viewport) },
                onFit = { vm.setDrawView(1f, viewport.width / 2f, viewport.height / 2f) },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .onSizeChanged { viewport = Size(it.width.toFloat(), it.height.toFloat()) },
        ) {
            PaperCanvas(
                state = current,
                livePoints = livePoints,
                erasedPreview = erasedPreview,
                eraserRadius = eraserRadius,
                onStroke = vm::addStroke,
                onErase = vm::eraseStrokes,
                onErasePreview = { erasedPreview = it },
                onLive = { livePoints = it },
                onView = vm::setDrawView,
            )
            if (current.strokes.isEmpty() && livePoints.isEmpty()) {
                Text(
                    text = when (current.tool) {
                        DrawingTool.MOVE -> "Сдвиг: одним пальцем двигайте полотно"
                        DrawingTool.ERASER -> "Стирайте пальцем: линия исчезает только там, где провели"
                        DrawingTool.PEN -> "Рисуйте пальцем или стилусом. Два пальца — двигать и увеличивать."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = InkOnPaper,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(12.dp),
                )
            }
        }
    }

    if (clearConfirm) {
        ConfirmDialog(
            title = "Очистить рисунок?",
            text = "Все штрихи уйдут с полотна. Вернуть их можно кнопкой «Отменить».",
            confirmLabel = "Очистить",
            onConfirm = {
                vm.clearDrawing()
                clearConfirm = false
            },
            onDismiss = { clearConfirm = false },
        )
    }
}

@Composable
private fun PaperCanvas(
    state: DrawingEditorState,
    livePoints: List<Float>,
    erasedPreview: List<Stroke>?,
    eraserRadius: Float,
    onStroke: (Stroke) -> Unit,
    onErase: (List<Stroke>) -> Unit,
    onErasePreview: (List<Stroke>?) -> Unit,
    onLive: (List<Float>) -> Unit,
    onView: (Float, Float, Float) -> Unit,
) {
    // Жест захватывает состояние на момент касания: так инструмент и масштаб всегда актуальны.
    val latest = rememberUpdatedState(state)

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(PaperColor)
            .pointerInput(eraserRadius) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val editor = latest.value
                    var zoom = editor.zoom
                    var panX = editor.panX
                    var panY = editor.panY
                    val mode = editor.tool
                    val points = ArrayList<Float>()
                    var transforming = false
                    // Ластик режет рисунок по мере движения: результат виден сразу, а не после отрыва.
                    var erasedStrokes: List<Stroke> = editor.strokes
                    var erasedAnything = false
                    var lastX = 0f
                    var lastY = 0f
                    var hasLast = false

                    fun eraseAt(screenX: Float, screenY: Float) {
                        val x = worldX(screenX, zoom, panX)
                        val y = worldY(screenY, zoom, panY)
                        val radius = eraserRadius / zoom
                        if (hasLast && hypot(x - lastX, y - lastY) < max(radius / 3f, 0.5f)) return
                        if (!hasLast) {
                            lastX = x
                            lastY = y
                            hasLast = true
                            return
                        }
                        val next = StrokeEraser.erase(erasedStrokes, listOf(lastX, lastY, x, y), radius)
                        lastX = x
                        lastY = y
                        if (next != erasedStrokes) {
                            erasedStrokes = next
                            erasedAnything = true
                            onErasePreview(next)
                        }
                    }

                    if (mode == DrawingTool.PEN) {
                        points += worldX(down.position.x, zoom, panX)
                        points += worldY(down.position.y, zoom, panY)
                        onLive(points.toList())
                    } else if (mode == DrawingTool.ERASER) {
                        eraseAt(down.position.x, down.position.y)
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break

                        if (pressed.size > 1) {
                            // Два пальца: незавершённый штрих отменяется, полотно двигается и растёт.
                            if (!transforming) {
                                transforming = true
                                points.clear()
                                onLive(emptyList())
                                // Стёртое до этого момента остаётся стёртым: пользователь это видел.
                                if (erasedAnything) onErase(erasedStrokes)
                                erasedAnything = false
                                hasLast = false
                            }
                            val centroid = pressed.fold(Offset.Zero) { acc, change ->
                                acc + change.position
                            } / pressed.size.toFloat()
                            val factor = event.calculateZoom().takeIf { it > 0f } ?: 1f
                            val panChange = event.calculatePan()
                            val newZoom = (zoom * factor).coerceIn(
                                DrawingEditorState.MIN_ZOOM,
                                DrawingEditorState.MAX_ZOOM,
                            )
                            val ratio = newZoom / zoom
                            // Точка под пальцами остаётся на месте.
                            zoom = newZoom
                            panX = (centroid.x - (centroid.x - panX) * ratio + panChange.x)
                                .coerceIn(-DrawingEditorState.PAN_LIMIT, DrawingEditorState.PAN_LIMIT)
                            panY = (centroid.y - (centroid.y - panY) * ratio + panChange.y)
                                .coerceIn(-DrawingEditorState.PAN_LIMIT, DrawingEditorState.PAN_LIMIT)
                            onView(zoom, panX, panY)
                            pressed.forEach { it.consume() }
                            continue
                        }

                        val change = pressed.first()
                        val delta = change.positionChange()
                        change.consume()
                        when (mode) {
                            DrawingTool.PEN -> if (!transforming) {
                                val x = worldX(change.position.x, zoom, panX)
                                val y = worldY(change.position.y, zoom, panY)
                                val penX = points.getOrNull(points.size - 2)
                                val penY = points.getOrNull(points.size - 1)
                                val far = penX == null || penY == null || hypot(x - penX, y - penY) >= 1.5f
                                if (far) {
                                    points += x
                                    points += y
                                    onLive(points.toList())
                                }
                            }

                            DrawingTool.ERASER -> if (!transforming) {
                                eraseAt(change.position.x, change.position.y)
                            }

                            DrawingTool.MOVE -> {
                                panX = (panX + delta.x)
                                    .coerceIn(-DrawingEditorState.PAN_LIMIT, DrawingEditorState.PAN_LIMIT)
                                panY = (panY + delta.y)
                                    .coerceIn(-DrawingEditorState.PAN_LIMIT, DrawingEditorState.PAN_LIMIT)
                                onView(zoom, panX, panY)
                            }
                        }
                    }

                    if (mode == DrawingTool.PEN && !transforming) {
                        // Цвет и толщина берутся из состояния касания, а не из лямбды первого кадра.
                        if (points.size >= 2) onStroke(Stroke(editor.width, editor.color, points.toList()))
                        onLive(emptyList())
                    }
                    if (mode == DrawingTool.ERASER && erasedAnything && !transforming) {
                        onErase(erasedStrokes)
                    }
                    onErasePreview(null)
                }
            },
    ) {
        withTransform({
            translate(state.panX, state.panY)
            scale(state.zoom, state.zoom, pivot = Offset.Zero)
        }) {
            drawSketch(erasedPreview ?: state.strokes)
            if (livePoints.size >= 2) {
                drawSketch(listOf(Stroke(state.width, state.color, livePoints)))
            }
        }
    }
}

private fun worldX(screenX: Float, zoom: Float, panX: Float): Float = (screenX - panX) / zoom

private fun worldY(screenY: Float, zoom: Float, panY: Float): Float = (screenY - panY) / zoom

@Composable
private fun DrawingToolbar(
    state: DrawingEditorState,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClear: () -> Unit,
    onTool: (DrawingTool) -> Unit,
    onColor: (Int) -> Unit,
    onWidth: (Float) -> Unit,
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit,
    onFit: () -> Unit,
) {
    Surface(tonalElevation = 3.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToolButton("Отменить", enabled = state.canUndo, onClick = onUndo)
                ToolButton("Вернуть", enabled = state.canRedo, onClick = onRedo)
                ToolButton("Стереть", selected = state.tool == DrawingTool.ERASER) {
                    onTool(if (state.tool == DrawingTool.ERASER) DrawingTool.PEN else DrawingTool.ERASER)
                }
                ToolButton("Сдвиг", selected = state.tool == DrawingTool.MOVE) {
                    onTool(if (state.tool == DrawingTool.MOVE) DrawingTool.PEN else DrawingTool.MOVE)
                }
                ToolButton("Очистить", enabled = state.strokes.isNotEmpty(), onClick = onClear)
                ToolButton("−", onClick = onZoomOut)
                Text(
                    text = "${(state.zoom * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                )
                ToolButton("+", onClick = onZoomIn)
                ToolButton("Сброс", onClick = onFit)
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PenColors.forEach { color ->
                    val selected = state.tool == DrawingTool.PEN && state.color == color
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(Color(color), CircleShape)
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.outline
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = CircleShape,
                            )
                            .pointerInput(color) {
                                awaitEachGesture {
                                    awaitFirstDown().consume()
                                    onColor(color)
                                }
                            },
                    )
                }
                Box(Modifier.width(4.dp))
                PenWidths.forEach { width ->
                    val selected = state.tool == DrawingTool.PEN && state.width == width
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(
                                color = if (selected) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    Color.Transparent
                                },
                                shape = RoundedCornerShape(8.dp),
                            )
                            .pointerInput(width) {
                                awaitEachGesture {
                                    awaitFirstDown().consume()
                                    onWidth(width)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size((width + 4).dp)
                                .background(MaterialTheme.colorScheme.onSurface, CircleShape),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolButton(
    label: String,
    enabled: Boolean = true,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick, enabled = enabled) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = when {
                !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                selected -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
    }
}
