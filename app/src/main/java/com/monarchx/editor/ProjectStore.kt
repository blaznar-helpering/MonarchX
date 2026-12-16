package com.monarchx.editor

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class ProjectStore(context: Context) {
    private val prefs = context.getSharedPreferences("monarchx_project", Context.MODE_PRIVATE)

    fun save(clips: List<EditorClip>) {
        val array = JSONArray()
        clips.forEach { array.put(it.toJson()) }
        prefs.edit().putString("clips", array.toString()).apply()
    }

    fun load(): List<EditorClip> = runCatching {
        val array = JSONArray(prefs.getString("clips", "[]") ?: "[]")
        (0 until array.length()).mapNotNull { index ->
            runCatching { EditorClip.fromJson(array.getJSONObject(index)) }.getOrNull()
        }
    }.getOrDefault(emptyList())
}
