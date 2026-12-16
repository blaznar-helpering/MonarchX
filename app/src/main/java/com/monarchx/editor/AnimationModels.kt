package com.monarchx.editor

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.pow

data class Keyframe(
    val timeMs: Long,
    val x: Float = 0f,
    val y: Float = 0f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val opacity: Float = 1f
) {
    fun json() = JSONObject().apply {
        put("timeMs", timeMs); put("x", x); put("y", y)
        put("scale", scale); put("rotation", rotation); put("opacity", opacity)
    }
    companion object {
        fun parse(o: JSONObject) = Keyframe(
            o.optLong("timeMs"), o.optDouble("x").toFloat(), o.optDouble("y").toFloat(),
            o.optDouble("scale", 1.0).toFloat(), o.optDouble("rotation").toFloat(),
            o.optDouble("opacity", 1.0).toFloat()
        )
    }
}

data class BezierCurve(
    val x1: Float = 0.25f, val y1: Float = 0.1f,
    val x2: Float = 0.25f, val y2: Float = 1f
) {
    fun transform(t: Float): Float {
        val u = 1f - t.coerceIn(0f, 1f)
        val value = 3f * u * u * t * y1 + 3f * u * t * t * y2 + t.pow(3)
        return value.coerceIn(0f, 1f)
    }
}

object KeyframeEngine {
    fun evaluate(frames: List<Keyframe>, timeMs: Long, curve: BezierCurve = BezierCurve(0f, 0f, 1f, 1f)): Keyframe? {
        if (frames.isEmpty()) return null
        val sorted = frames.sortedBy { it.timeMs }
        if (timeMs <= sorted.first().timeMs) return sorted.first()
        if (timeMs >= sorted.last().timeMs) return sorted.last()
        val rightIndex = sorted.indexOfFirst { it.timeMs >= timeMs }
        val left = sorted[rightIndex - 1]
        val right = sorted[rightIndex]
        val span = (right.timeMs - left.timeMs).coerceAtLeast(1L)
        val raw = (timeMs - left.timeMs).toFloat() / span
        val t = curve.transform(raw)
        fun mix(a: Float, b: Float) = a + (b - a) * t
        return Keyframe(timeMs, mix(left.x, right.x), mix(left.y, right.y),
            mix(left.scale, right.scale), mix(left.rotation, right.rotation),
            mix(left.opacity, right.opacity))
    }
}

data class TextOverlay(
    val id: String = java.util.UUID.randomUUID().toString(),
    val text: String,
    val fontUri: String? = null,
    val colorArgb: Long = 0xFFFFFFFF,
    val outlineArgb: Long = 0xFF000000,
    val outlineWidth: Float = 3f,
    val shadow: Boolean = true,
    val startMs: Long = 0L,
    val endMs: Long = 3000L,
    val keyframes: List<Keyframe> = emptyList(),
    val fontFamilyName: String = "Sans",
    val fontSizeSp: Float = 32f,
    val bold: Boolean = false
)

data class AudioTrack(
    val id: String = java.util.UUID.randomUUID().toString(),
    val uri: String,
    val name: String,
    val startMs: Long = 0L,
    val sourceOffsetMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 1f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L
)

enum class VideoEffect { NONE, MONOCHROME, SEPIA, VINTAGE, CONTRAST, BLUR }
data class ClipEffect(val clipId: String, val effect: VideoEffect = VideoEffect.NONE, val intensity: Float = 1f)

data class Transition(val fromClipId: String, val toClipId: String, val durationMs: Long = 300L)

data class ExportSettings(
    val width: Int = 1920,
    val height: Int = 1080,
    val frameRate: Int = 60,
    val videoBitrate: Int = 12_000_000,
    val includeAudio: Boolean = true
) {
    fun validated() = copy(
        width = width.coerceIn(320, 3840),
        height = height.coerceIn(320, 2160),
        frameRate = frameRate.coerceIn(24, 60),
        videoBitrate = videoBitrate.coerceIn(1_000_000, 50_000_000)
    )
}
