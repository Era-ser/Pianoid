package com.pianoid.app.ui

import com.pianoid.app.model.PitchInfo
import com.pianoid.app.model.VisibleKeyboard
import kotlin.math.min

data class KeyRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    fun contains(x: Float, y: Float): Boolean =
        x >= left && x <= right && y >= top && y <= bottom
}

data class PositionedKey(
    val pitch: PitchInfo,
    val rect: KeyRect,
)

data class KeyboardLayout(
    val width: Float,
    val height: Float,
    val whiteKeyWidth: Float,
    val blackKeyWidth: Float,
    val blackKeyHeight: Float,
    val whiteKeys: List<PositionedKey>,
    val blackKeys: List<PositionedKey>,
)

object KeyboardGeometry {
    const val BLACK_KEY_WIDTH_RATIO = 0.62f
    const val BLACK_KEY_HEIGHT_RATIO = 0.59f
    private const val BLACK_KEY_TOUCH_PAD_RATIO = 0.03f

    fun blackKeyOffsetRatio(pitchClass: Int): Float = when (pitchClass) {
        1 -> -0.08f // C#
        3 -> +0.08f // D#
        6 -> -0.10f // F#
        8 -> 0.00f  // G#
        10 -> +0.10f // A#
        else -> 0.00f
    }

    fun computeLayout(
        visibleKeyboard: VisibleKeyboard,
        width: Float,
        height: Float,
    ): KeyboardLayout {
        if (width <= 0f || height <= 0f || visibleKeyboard.whiteKeys.isEmpty()) {
            return KeyboardLayout(
                width = width,
                height = height,
                whiteKeyWidth = 0f,
                blackKeyWidth = 0f,
                blackKeyHeight = 0f,
                whiteKeys = emptyList(),
                blackKeys = emptyList(),
            )
        }

        val whiteCount = visibleKeyboard.whiteKeys.size
        val whiteW = width / whiteCount
        val blackW = whiteW * BLACK_KEY_WIDTH_RATIO
        val blackH = height * BLACK_KEY_HEIGHT_RATIO

        val whiteLayouts = visibleKeyboard.whiteKeys.mapIndexed { index, pitch ->
            val left = index * whiteW
            val right = if (index == whiteCount - 1) width else (index + 1) * whiteW
            PositionedKey(pitch, KeyRect(left, 0f, right, height))
        }

        val blackLayouts = visibleKeyboard.blackKeys.map { (leftWhiteIdx, pitch) ->
            val boundaryX = (leftWhiteIdx + 1) * whiteW
            val centerX = boundaryX + blackKeyOffsetRatio(pitch.pitchClass) * whiteW
            val left = (centerX - blackW / 2f).coerceIn(0f, width - blackW)
            val right = left + blackW
            PositionedKey(pitch, KeyRect(left, 0f, right, blackH))
        }

        return KeyboardLayout(
            width = width,
            height = height,
            whiteKeyWidth = whiteW,
            blackKeyWidth = blackW,
            blackKeyHeight = blackH,
            whiteKeys = whiteLayouts,
            blackKeys = blackLayouts,
        )
    }

    /**
     * Hit-tests a touch point against the keyboard layout.
     * Black keys have priority over underlying white keys, with a small horizontal touch pad
     * clamped so adjacent black keys never steal each other's center.
     */
    fun hitTest(x: Float, y: Float, layout: KeyboardLayout): Int? {
        if (layout.whiteKeys.isEmpty() || x < 0f || x > layout.width || y < 0f || y > layout.height) {
            return null
        }

        if (y <= layout.blackKeyHeight && layout.blackKeys.isNotEmpty()) {
            val basePad = layout.whiteKeyWidth * BLACK_KEY_TOUCH_PAD_RATIO
            val blacks = layout.blackKeys
            for (i in blacks.indices) {
                val rect = blacks[i].rect
                val leftPad = if (i > 0) {
                    val gap = (rect.left - blacks[i - 1].rect.right).coerceAtLeast(0f)
                    min(basePad, gap * 0.45f)
                } else {
                    basePad
                }
                val rightPad = if (i < blacks.lastIndex) {
                    val gap = (blacks[i + 1].rect.left - rect.right).coerceAtLeast(0f)
                    min(basePad, gap * 0.45f)
                } else {
                    basePad
                }
                if (x >= rect.left - leftPad && x <= rect.right + rightPad) {
                    return blacks[i].pitch.midi
                }
            }
        }

        val whiteIndex = (x / layout.whiteKeyWidth).toInt().coerceIn(0, layout.whiteKeys.lastIndex)
        return layout.whiteKeys[whiteIndex].pitch.midi
    }
}
