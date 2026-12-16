package com.monarchx.editor

import android.content.Context
import org.json.JSONArray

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

    fun saveProject(project: ProjectDocument) {
        prefs.edit()
            .putString("project_document", project.toJson())
            .putString("clips", JSONArray().also { a -> project.clips.forEach { a.put(it.toJson()) } }.toString())
            .apply()
    }

    fun loadProject(): ProjectDocument {
        val document = prefs.getString("project_document", null)
        return if (document != null) ProjectDocument.parse(document)
        else ProjectDocument(clips = load())
    }
}
