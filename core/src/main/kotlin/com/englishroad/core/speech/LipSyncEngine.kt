package com.englishroad.core.speech

enum class MouthShape {
    CLOSED,
    HALF,
    WIDE_A,
    SMILE_E,
    ROUND_O,
    SMALL_U,
    SOFT_F
}

data class LipSyncFrame(
    val shape: MouthShape,
    val durationMs: Long
)

object LipSyncEngine {
    fun buildFrames(textEn: String, speechRate: Float = 1.0f): List<LipSyncFrame> {
        if (textEn.isBlank()) return listOf(LipSyncFrame(MouthShape.CLOSED, 120L))
        val rate = speechRate.coerceIn(0.5f, 1.8f)
        val baseMs = (95f / rate).toLong().coerceAtLeast(45L)
        val frames = mutableListOf<LipSyncFrame>()

        val lower = textEn.lowercase()
        var i = 0
        while (i < lower.length) {
            val c = lower[i]
            val shape = when {
                c == ' ' -> MouthShape.HALF
                c == ',' || c == ';' -> MouthShape.CLOSED
                c == '.' || c == '?' || c == '!' -> MouthShape.CLOSED
                c == 'a' -> MouthShape.WIDE_A
                c == 'e' || c == 'i' || c == 'y' -> MouthShape.SMILE_E
                c == 'o' -> MouthShape.ROUND_O
                c == 'u' || c == 'w' -> MouthShape.SMALL_U
                c == 'f' || c == 'v' -> MouthShape.SOFT_F
                c == 'm' || c == 'b' || c == 'p' -> MouthShape.CLOSED
                else -> MouthShape.HALF
            }
            val duration = when (c) {
                '.', '?', '!' -> baseMs * 2
                ',' -> (baseMs * 1.5).toLong()
                ' ' -> (baseMs * 0.6).toLong()
                else -> baseMs
            }
            if (frames.isNotEmpty() && frames.last().shape == shape) {
                val prev = frames.removeAt(frames.lastIndex)
                frames += prev.copy(durationMs = (prev.durationMs + duration).coerceAtMost(320L))
            } else {
                frames += LipSyncFrame(shape, duration)
            }
            i++
        }
        frames += LipSyncFrame(MouthShape.CLOSED, 120L)
        return frames
    }
}
