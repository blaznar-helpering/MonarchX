package com.monarchx.editor

data class ImageOverlay(
    val id: String = java.util.UUID.randomUUID().toString(),
    val uri: String,
    val name: String,
    val startMs: Long = 0L,
    val endMs: Long = 3000L,
    val x: Float = 0f,
    val y: Float = 0f,
    val scale: Float = 0.55f
)