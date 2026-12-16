package com.monarchx.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TimelineEditorTest {
    @Test fun splitCreatesTwoAdjacentParts() {
        val clip = EditorClip(uri = "content://video", name = "clip", sourceDurationMs = 10000)
        val parts = TimelineEditor.split(clip, 4000)
        assertNotNull(parts)
        assertEquals(4000L, parts!![0].endMs)
        assertEquals(4000L, parts[1].startMs)
    }

    @Test fun splitAtBoundaryIsRejected() {
        val clip = EditorClip(uri = "content://video", name = "clip", sourceDurationMs = 10000)
        assertNull(TimelineEditor.split(clip, 0))
    }

    @Test fun keyframesInterpolateAtMidpoint() {
        val a = Keyframe(0, x = 0f, scale = 1f)
        val b = Keyframe(1000, x = 100f, scale = 3f)
        val value = KeyframeEngine.evaluate(listOf(a, b), 500)
        assertNotNull(value)
        assertEquals(50f, value!!.x, 0.01f)
        assertEquals(2f, value.scale, 0.01f)
    }
}
