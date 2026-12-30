package com.kanzz.editor

data class MotionGraphicClip(
    val id: String = java.util.UUID.randomUUID().toString(),
    var jsonFilePath: String,
    var displayName: String,
    var startTimeMs: Long,
    var durationMs: Long,
    var positionX: Float = 0f,
    var positionY: Float = 0f,
    var scale: Float = 1f,
    var rotation: Float = 0f,
    var opacity: Float = 1f
) {
    val endTimeMs: Long get() = startTimeMs + durationMs.coerceAtLeast(0L)
}
