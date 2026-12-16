package com.monarchx.editor

object TimelineEditor {
    fun split(clip: EditorClip, sourcePositionMs: Long): List<EditorClip>? {
        val cut = sourcePositionMs.coerceIn(clip.startMs, clip.endMs)
        if (cut <= clip.startMs || cut >= clip.endMs) return null
        return listOf(
            clip.copy(id = java.util.UUID.randomUUID().toString(), endMs = cut),
            clip.copy(id = java.util.UUID.randomUUID().toString(), startMs = cut)
        )
    }

    fun trim(clip: EditorClip, startMs: Long, endMs: Long): EditorClip? {
        val start = startMs.coerceIn(0L, clip.sourceDurationMs)
        val end = endMs.coerceIn(0L, clip.sourceDurationMs)
        if (end - start < 100L) return null
        return clip.copy(startMs = start, endMs = end)
    }

    fun formatTime(ms: Long): String {
        val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
        return "%02d:%02d.%02d".format(
            totalSeconds / 60, totalSeconds % 60, (ms % 1000L) / 10L
        )
    }
}
