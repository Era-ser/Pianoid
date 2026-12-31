package com.pianoid.app.audio

/**
 * Original additive-synthesis voicings inspired by concert grands.
 * IDs are stable across translations and menu reordering.
 */
enum class PianoTone(
    val id: String,
    val label: String,
    val model: String,
    val description: String,
    private val partials: DoubleArray,
    internal val attackMs: Double,
    internal val hammerBoost: Double,
    internal val hammerMs: Double,
    internal val decaySeconds: Double,
    internal val damping: Double,
    internal val stiffness: Double,
) {
    BRIGHT(
        "bright", "明亮", "Yamaha CFX", "起音利落，泛音鲜明",
        doubleArrayOf(1.0, 0.52, 0.36, 0.23, 0.17, 0.125, 0.080, 0.060, 0.045, 0.032, 0.023, 0.014),
        attackMs = 2.2, hammerBoost = 0.66, hammerMs = 24.0,
        decaySeconds = 1.12, damping = 0.43, stiffness = 0.00019,
    ),
    BALANCED(
        "balanced", "均衡", "Steinway D", "中音饱满，余音自然",
        doubleArrayOf(1.0, 0.58, 0.31, 0.18, 0.12, 0.070, 0.049, 0.032, 0.021, 0.014, 0.009, 0.006),
        attackMs = 3.4, hammerBoost = 0.44, hammerMs = 32.0,
        decaySeconds = 1.30, damping = 0.51, stiffness = 0.00015,
    ),
    WARM(
        "warm", "温暖", "Bösendorfer 290", "低音浑厚，触键柔和",
        doubleArrayOf(1.0, 0.64, 0.24, 0.125, 0.060, 0.032, 0.022, 0.014, 0.009, 0.006, 0.004, 0.002),
        attackMs = 5.0, hammerBoost = 0.27, hammerMs = 38.0,
        decaySeconds = 1.48, damping = 0.69, stiffness = 0.00011,
    ),
    CRYSTAL(
        "crystal", "通透", "Fazioli F308", "高音清澈，尾音轻盈",
        doubleArrayOf(1.0, 0.36, 0.395, 0.165, 0.19, 0.065, 0.080, 0.029, 0.036, 0.018, 0.014, 0.008),
        attackMs = 2.9, hammerBoost = 0.56, hammerMs = 19.0,
        decaySeconds = 1.38, damping = 0.37, stiffness = 0.00022,
    );

    internal val partialCount: Int get() = partials.size
    internal fun amplitude(index: Int): Double = partials[index]

    companion object {
        val DEFAULT = BRIGHT
        fun fromId(id: String?): PianoTone = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}
