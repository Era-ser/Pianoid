package com.pianoid.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pianoid.app.model.KeyDensity
import com.pianoid.app.model.VisibleKeyboard

@Composable
fun PianoKeyboard(
    visibleKeyboard: VisibleKeyboard,
    keyDensity: KeyDensity,
    pressedNotes: Set<Int>,
    quizHighlightMidi: Int?,
    quizHighlightColor: Color?,
    onNoteDown: (Int) -> Unit,
    onNoteUp: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnNoteDown by rememberUpdatedState(onNoteDown)
    val currentOnNoteUp by rememberUpdatedState(onNoteUp)

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val layout = remember(visibleKeyboard, canvasSize) {
        KeyboardGeometry.computeLayout(
            visibleKeyboard = visibleKeyboard,
            width = canvasSize.width.toFloat(),
            height = canvasSize.height.toFloat(),
        )
    }

    val activePointers = remember { mutableMapOf<PointerId, Int>() }

    // Ensure no stuck notes when the visible range or density changes.
    DisposableEffect(visibleKeyboard) {
        val visibleMidis = visibleKeyboard.allVisibleMidis(whiteKeysOnly = false).toSet()
        val toRelease = activePointers.entries.filter { it.value !in visibleMidis }
        for ((pointerId, midi) in toRelease) {
            activePointers.remove(pointerId)
            if (midi !in activePointers.values) {
                currentOnNoteUp(midi)
            }
        }
        onDispose { }
    }

    val textMeasurer = rememberTextMeasurer()

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(PitchColors.SurfaceBg)
            .onSizeChanged { canvasSize = it }
            .pointerInput(visibleKeyboard, canvasSize) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        for (change in event.changes) {
                            val pointerId = change.id
                            val previousMidi = activePointers[pointerId]
                            when {
                                change.changedToDown() -> {
                                    val midi = KeyboardGeometry.hitTest(
                                        x = change.position.x,
                                        y = change.position.y,
                                        layout = layout,
                                    )
                                    if (midi != null) {
                                        activePointers[pointerId] = midi
                                        currentOnNoteDown(midi)
                                    }
                                    change.consume()
                                }

                                change.changedToUpIgnoreConsumed() || !change.pressed -> {
                                    if (previousMidi != null) {
                                        activePointers.remove(pointerId)
                                        if (previousMidi !in activePointers.values) {
                                            currentOnNoteUp(previousMidi)
                                        }
                                    }
                                    change.consume()
                                }

                                else -> {
                                    // Smooth glissando dragging across keys with zero touch-slop delay.
                                    val nextMidi = KeyboardGeometry.hitTest(
                                        x = change.position.x,
                                        y = change.position.y,
                                        layout = layout,
                                    )
                                    if (nextMidi != previousMidi) {
                                        if (previousMidi != null) {
                                            activePointers.remove(pointerId)
                                            if (previousMidi !in activePointers.values) {
                                                currentOnNoteUp(previousMidi)
                                            }
                                        }
                                        if (nextMidi != null) {
                                            val alreadyHeld = nextMidi in activePointers.values
                                            activePointers[pointerId] = nextMidi
                                            if (!alreadyHeld) {
                                                currentOnNoteDown(nextMidi)
                                            }
                                        }
                                    }
                                    change.consume()
                                }
                            }
                        }
                    }
                }
            },
    ) {
        if (layout.whiteKeys.isEmpty()) return@Canvas

        val cornerRadius = 7.dp.toPx()
        val showHzOnWhite = keyDensity != KeyDensity.WIDE
        val showFlatOnBlack = keyDensity != KeyDensity.WIDE

        val whiteMainSize = when (keyDensity) {
            KeyDensity.LARGE -> 18.sp
            KeyDensity.MEDIUM -> 14.5.sp
            KeyDensity.WIDE -> 11.5.sp
        }
        val whiteSubSize = when (keyDensity) {
            KeyDensity.LARGE -> 12.sp
            KeyDensity.MEDIUM -> 10.sp
            KeyDensity.WIDE -> 8.5.sp
        }
        val whiteHzSize = when (keyDensity) {
            KeyDensity.LARGE -> 10.sp
            KeyDensity.MEDIUM -> 8.5.sp
            KeyDensity.WIDE -> 7.5.sp
        }
        val blackMainSize = when (keyDensity) {
            KeyDensity.LARGE -> 12.sp
            KeyDensity.MEDIUM -> 9.5.sp
            KeyDensity.WIDE -> 8.sp
        }
        val blackSubSize = when (keyDensity) {
            KeyDensity.LARGE -> 10.sp
            KeyDensity.MEDIUM -> 8.sp
            KeyDensity.WIDE -> 7.sp
        }

        // 1. Draw white keys
        for (pos in layout.whiteKeys) {
            val pitch = pos.pitch
            val rect = pos.rect
            val isPressed = pitch.midi in pressedNotes
            val isQuizTarget = pitch.midi == quizHighlightMidi && quizHighlightColor != null
            val accent = PitchColors.pitchClassColor(pitch.pitchClass)

            val topColor = when {
                isPressed -> lerp(PitchColors.WhiteKeyIdleTop, accent, 0.24f)
                isQuizTarget -> lerp(PitchColors.WhiteKeyIdleTop, quizHighlightColor, 0.22f)
                else -> PitchColors.WhiteKeyIdleTop
            }
            val bottomColor = when {
                isPressed -> lerp(PitchColors.WhiteKeyIdleBottom, accent, 0.42f)
                isQuizTarget -> lerp(PitchColors.WhiteKeyIdleBottom, quizHighlightColor, 0.34f)
                else -> PitchColors.WhiteKeyIdleBottom
            }

            val insetLeft = rect.left + 0.5f
            val insetRight = rect.right - 0.5f
            val keyW = (insetRight - insetLeft).coerceAtLeast(1f)
            val keyH = rect.height

            val path = bottomRoundedRectPath(insetLeft, 0f, keyW, keyH, cornerRadius)
            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    colors = listOf(topColor, bottomColor),
                    startY = 0f,
                    endY = keyH,
                ),
            )

            // Crisp right border divider
            drawPath(
                path = path,
                color = PitchColors.WhiteKeyDivider,
                style = Stroke(width = 1.dp.toPx()),
            )

            // Active accent bar or quiz highlight border
            if (isPressed) {
                drawRect(
                    color = accent,
                    topLeft = Offset(insetLeft + 2.dp.toPx(), keyH - 6.dp.toPx()),
                    size = Size((keyW - 4.dp.toPx()).coerceAtLeast(0f), 6.dp.toPx()),
                )
                drawRect(
                    color = Color.Black.copy(alpha = 0.08f),
                    topLeft = Offset(insetLeft, 0f),
                    size = Size(keyW, 10.dp.toPx()),
                )
            } else {
                // Subtle bottom color indicator dot/bar to reinforce absolute pitch association.
                drawRect(
                    color = accent.copy(alpha = 0.55f),
                    topLeft = Offset(insetLeft + keyW * 0.2f, keyH - 3.dp.toPx()),
                    size = Size(keyW * 0.6f, 3.dp.toPx()),
                )
            }

            if (isQuizTarget) {
                drawPath(
                    path = path,
                    color = quizHighlightColor,
                    style = Stroke(width = 3.dp.toPx()),
                )
            }

            // White key labels anchored near the bottom
            val centerX = insetLeft + keyW / 2f
            val bottomPadding = 10.dp.toPx()

            var cursorY = keyH - bottomPadding
            if (showHzOnWhite) {
                val hzLayout = textMeasurer.measure(
                    text = "${pitch.compactHz}Hz",
                    style = TextStyle(
                        color = if (isPressed) PitchColors.WhiteKeyLabel.copy(alpha = 0.85f) else PitchColors.WhiteKeyHzLabel,
                        fontSize = whiteHzSize,
                        fontWeight = FontWeight.Normal,
                        fontFeatureSettings = "tnum",
                    ),
                )
                cursorY -= hzLayout.size.height
                drawText(
                    textLayoutResult = hzLayout,
                    topLeft = Offset(centerX - hzLayout.size.width / 2f, cursorY),
                )
                cursorY -= 2.dp.toPx()
            }

            val solfegeLayout = textMeasurer.measure(
                text = pitch.fixedDoSolfege,
                style = TextStyle(
                    color = if (isPressed) PitchColors.WhiteKeyLabel else PitchColors.WhiteKeySubLabel,
                    fontSize = whiteSubSize,
                    fontWeight = FontWeight.Medium,
                ),
            )
            cursorY -= solfegeLayout.size.height
            drawText(
                textLayoutResult = solfegeLayout,
                topLeft = Offset(centerX - solfegeLayout.size.width / 2f, cursorY),
            )
            cursorY -= 1.dp.toPx()

            val mainLayout = textMeasurer.measure(
                text = pitch.scientificName,
                style = TextStyle(
                    color = if (isPressed) Color(0xFF0B0E14) else PitchColors.WhiteKeyLabel,
                    fontSize = whiteMainSize,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
            )
            cursorY -= mainLayout.size.height
            drawText(
                textLayoutResult = mainLayout,
                topLeft = Offset(centerX - mainLayout.size.width / 2f, cursorY),
            )

            // Subtle Middle C pill above C4 label
            if (pitch.isMiddleC) {
                val pillText = textMeasurer.measure(
                    text = "中央C",
                    style = TextStyle(
                        color = Color.White,
                        fontSize = if (keyDensity == KeyDensity.WIDE) 7.5.sp else 8.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
                val pillPadH = 4.dp.toPx()
                val pillPadV = 2.dp.toPx()
                val pillW = pillText.size.width + pillPadH * 2
                val pillH = pillText.size.height + pillPadV * 2
                val pillY = cursorY - pillH - 4.dp.toPx()
                drawRoundRect(
                    color = accent,
                    topLeft = Offset(centerX - pillW / 2f, pillY),
                    size = Size(pillW, pillH),
                    cornerRadius = CornerRadius(pillH / 2f, pillH / 2f),
                )
                drawText(
                    textLayoutResult = pillText,
                    topLeft = Offset(centerX - pillText.size.width / 2f, pillY + pillPadV),
                )
            }
        }

        // 2. Draw black keys on top
        val blackCorner = 5.dp.toPx()
        for (pos in layout.blackKeys) {
            val pitch = pos.pitch
            val rect = pos.rect
            val isPressed = pitch.midi in pressedNotes
            val isQuizTarget = pitch.midi == quizHighlightMidi && quizHighlightColor != null
            val accent = PitchColors.pitchClassColor(pitch.pitchClass)

            // Soft drop shadow
            val shadowPath = bottomRoundedRectPath(
                x = rect.left + 1.5.dp.toPx(),
                y = 0f,
                width = rect.width,
                height = rect.height + 3.dp.toPx(),
                radius = blackCorner,
            )
            drawPath(
                path = shadowPath,
                color = Color.Black.copy(alpha = if (isPressed) 0.25f else 0.45f),
            )

            val topColor = when {
                isPressed -> lerp(PitchColors.BlackKeyIdleTop, accent, 0.55f)
                isQuizTarget -> lerp(PitchColors.BlackKeyIdleTop, quizHighlightColor, 0.45f)
                else -> PitchColors.BlackKeyIdleTop
            }
            val bottomColor = when {
                isPressed -> lerp(PitchColors.BlackKeyIdleBottom, accent, 0.65f)
                isQuizTarget -> lerp(PitchColors.BlackKeyIdleBottom, quizHighlightColor, 0.55f)
                else -> PitchColors.BlackKeyIdleBottom
            }

            val bodyPath = bottomRoundedRectPath(rect.left, 0f, rect.width, rect.height, blackCorner)
            drawPath(
                path = bodyPath,
                brush = Brush.verticalGradient(
                    colors = listOf(topColor, bottomColor),
                    startY = 0f,
                    endY = rect.height,
                ),
            )

            // Subtle 3D bevel highlight near lower half of black key
            if (!isPressed) {
                val bevelH = 12.dp.toPx()
                val bevelInset = 2.5.dp.toPx()
                drawRoundRect(
                    color = PitchColors.BlackKeyBevel.copy(alpha = 0.35f),
                    topLeft = Offset(rect.left + bevelInset, rect.height - bevelH - 4.dp.toPx()),
                    size = Size((rect.width - bevelInset * 2).coerceAtLeast(0f), bevelH),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                )
            }

            // Accent bottom bar
            drawRect(
                color = if (isPressed) Color.White.copy(alpha = 0.9f) else accent.copy(alpha = 0.7f),
                topLeft = Offset(rect.left + rect.width * 0.16f, rect.height - 3.dp.toPx()),
                size = Size(rect.width * 0.68f, 3.dp.toPx()),
            )

            if (isQuizTarget) {
                drawPath(
                    path = bodyPath,
                    color = quizHighlightColor,
                    style = Stroke(width = 2.5.dp.toPx()),
                )
            } else {
                drawPath(
                    path = bodyPath,
                    color = Color.Black.copy(alpha = 0.65f),
                    style = Stroke(width = 0.8.dp.toPx()),
                )
            }

            // Crisp absolute pitch labels on black keys
            val centerX = rect.left + rect.width / 2f
            var cursorY = rect.height - 9.dp.toPx()

            if (showFlatOnBlack) {
                val flatLayout = textMeasurer.measure(
                    text = pitch.flatName,
                    style = TextStyle(
                        color = if (isPressed) Color.White.copy(alpha = 0.92f) else PitchColors.BlackKeySubLabel,
                        fontSize = blackSubSize,
                        fontWeight = FontWeight.Medium,
                    ),
                )
                cursorY -= flatLayout.size.height
                drawText(
                    textLayoutResult = flatLayout,
                    topLeft = Offset(centerX - flatLayout.size.width / 2f, cursorY),
                )
                cursorY -= 1.dp.toPx()
            }

            val sharpLayout = textMeasurer.measure(
                text = pitch.scientificName,
                style = TextStyle(
                    color = PitchColors.BlackKeyLabel,
                    fontSize = blackMainSize,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
            )
            cursorY -= sharpLayout.size.height
            drawText(
                textLayoutResult = sharpLayout,
                topLeft = Offset(centerX - sharpLayout.size.width / 2f, cursorY),
            )
        }

        // Subtle top shadow strip separating header from keyboard
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent),
                startY = 0f,
                endY = 8.dp.toPx(),
            ),
            topLeft = Offset.Zero,
            size = Size(layout.width, 8.dp.toPx()),
        )
    }
}

private fun DrawScope.bottomRoundedRectPath(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    radius: Float,
): Path {
    val r = radius.coerceAtMost(width / 2f).coerceAtMost(height / 2f)
    return Path().apply {
        moveTo(x, y)
        lineTo(x + width, y)
        lineTo(x + width, y + height - r)
        quadraticTo(x + width, y + height, x + width - r, y + height)
        lineTo(x + r, y + height)
        quadraticTo(x, y + height, x, y + height - r)
        close()
    }
}
