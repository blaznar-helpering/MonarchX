package com.monarchx.editor

import android.net.Uri
import org.json.JSONObject
import java.util.UUID

data class EditorClip(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val name: String,
    val sourceDurationMs: Long,
    val startMs: Long = 0L,
    val endMs: Long = sourceDurationMs,
    val speed: Float = 1f
) {
    val durationMs: Long get() = ((endMs - startMs) / speed.coerceAtLeast(0.1f)).toLong()

    fun toJson() = JSONObject().apply {
        put("id", id); put("uri", uri); put("name", name)
        put("sourceDurationMs", sourceDurationMs); put("startMs", startMs)
        put("endMs", endMs); put("speed", speed.toDouble())
    }

    companion object {
        fun fromJson(json: JSONObject) = EditorClip(
            id = json.optString("id", UUID.randomUUID().toString()),
            uri = json.getString("uri"),
            name = json.optString("name", "Video"),
            sourceDurationMs = json.optLong("sourceDurationMs", 0L),
            startMs = json.optLong("startMs", 0L),
            endMs = json.optLong("endMs", json.optLong("sourceDurationMs", 0L)),
            speed = json.optDouble("speed", 1.0).toFloat()
        )
    }
}
