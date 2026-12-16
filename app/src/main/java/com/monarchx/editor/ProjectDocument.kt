package com.monarchx.editor

import org.json.JSONArray
import org.json.JSONObject

data class ProjectDocument(
    val clips: List<EditorClip> = emptyList(),
    val audioTracks: List<AudioTrack> = emptyList(),
    val textOverlays: List<TextOverlay> = emptyList(),
    val imageOverlays: List<ImageOverlay> = emptyList(),
    val effects: List<ClipEffect> = emptyList(),
    val transitions: List<Transition> = emptyList(),
    val exportSettings: ExportSettings = ExportSettings()
) {
    fun toJson(): String = JSONObject().apply {
        put("version", 4)
        put("clips", JSONArray().also { a -> clips.forEach { a.put(it.toJson()) } })
        put("audioTracks", JSONArray().also { a -> audioTracks.forEach { track ->
            a.put(JSONObject().apply {
                put("id", track.id); put("uri", track.uri); put("name", track.name)
                put("startMs", track.startMs); put("sourceOffsetMs", track.sourceOffsetMs)
                put("durationMs", track.durationMs); put("volume", track.volume)
                put("fadeInMs", track.fadeInMs); put("fadeOutMs", track.fadeOutMs)
            })
        } })
        put("textOverlays", JSONArray().also { a -> textOverlays.forEach { overlay ->
            a.put(JSONObject().apply {
                put("id", overlay.id); put("text", overlay.text); put("fontUri", overlay.fontUri)
                put("colorArgb", overlay.colorArgb); put("outlineArgb", overlay.outlineArgb)
                put("outlineWidth", overlay.outlineWidth); put("shadow", overlay.shadow)
                put("startMs", overlay.startMs); put("endMs", overlay.endMs)
                put("fontFamilyName", overlay.fontFamilyName); put("fontSizeSp", overlay.fontSizeSp); put("bold", overlay.bold)
                put("keyframes", JSONArray().also { k -> overlay.keyframes.forEach { k.put(it.json()) } })
            })
        } })
        put("imageOverlays", JSONArray().also { a -> imageOverlays.forEach { item ->
            a.put(JSONObject().apply {
                put("id", item.id); put("uri", item.uri); put("name", item.name)
                put("startMs", item.startMs); put("endMs", item.endMs); put("x", item.x); put("y", item.y); put("scale", item.scale)
            })
        } })
        put("effects", JSONArray().also { a -> effects.forEach { e ->
            a.put(JSONObject().apply { put("clipId", e.clipId); put("effect", e.effect.name); put("intensity", e.intensity) })
        } })
        put("transitions", JSONArray().also { a -> transitions.forEach { t ->
            a.put(JSONObject().apply { put("from", t.fromClipId); put("to", t.toClipId); put("durationMs", t.durationMs) })
        } })
        put("export", JSONObject().apply {
            put("width", exportSettings.width); put("height", exportSettings.height)
            put("frameRate", exportSettings.frameRate); put("videoBitrate", exportSettings.videoBitrate)
            put("includeAudio", exportSettings.includeAudio)
        })
    }.toString()

    companion object {
        fun parse(raw: String): ProjectDocument = runCatching {
            val o = JSONObject(raw)
            val clips = o.optJSONArray("clips").objects().map { EditorClip.fromJson(it) }
            val audio = o.optJSONArray("audioTracks").objects().map { a ->
                AudioTrack(a.optString("id"), a.optString("uri"), a.optString("name"),
                    a.optLong("startMs"), a.optLong("sourceOffsetMs"), a.optLong("durationMs"),
                    a.optDouble("volume", 1.0).toFloat(), a.optLong("fadeInMs"), a.optLong("fadeOutMs"))
            }
            val text = o.optJSONArray("textOverlays").objects().map { a ->
                val keys = a.optJSONArray("keyframes").objects().map(Keyframe::parse)
                TextOverlay(a.optString("id"), a.optString("text"), a.optString("fontUri").ifBlank { null },
                    a.optLong("colorArgb", 0xFFFFFFFF), a.optLong("outlineArgb", 0xFF000000),
                    a.optDouble("outlineWidth", 3.0).toFloat(), a.optBoolean("shadow", true),
                    a.optLong("startMs"), a.optLong("endMs", 3000L), keys,
                    a.optString("fontFamilyName", "Sans"), a.optDouble("fontSizeSp", 32.0).toFloat(),
                    a.optBoolean("bold", false))
            }
            val images = o.optJSONArray("imageOverlays").objects().map { a ->
                ImageOverlay(a.optString("id"), a.optString("uri"), a.optString("name"),
                    a.optLong("startMs"), a.optLong("endMs", 3000L),
                    a.optDouble("x").toFloat(), a.optDouble("y").toFloat(),
                    a.optDouble("scale", 0.55).toFloat())
            }
            val effects = o.optJSONArray("effects").objects().map {
                ClipEffect(it.optString("clipId"), runCatching { VideoEffect.valueOf(it.optString("effect")) }.getOrDefault(VideoEffect.NONE),
                    it.optDouble("intensity", 1.0).toFloat())
            }
            val transitions = o.optJSONArray("transitions").objects().map {
                Transition(it.optString("from"), it.optString("to"), it.optLong("durationMs", 300L))
            }
            val e = o.optJSONObject("export") ?: JSONObject()
            ProjectDocument(clips, audio, text, images, effects, transitions,
                ExportSettings(e.optInt("width", 1920), e.optInt("height", 1080),
                    e.optInt("frameRate", 60), e.optInt("videoBitrate", 12_000_000),
                    e.optBoolean("includeAudio", true)))
        }.getOrDefault(ProjectDocument())
    }
}

private fun JSONArray?.objects(): List<JSONObject> {
    if (this == null) return emptyList()
    return (0 until length()).mapNotNull { optJSONObject(it) }
}
