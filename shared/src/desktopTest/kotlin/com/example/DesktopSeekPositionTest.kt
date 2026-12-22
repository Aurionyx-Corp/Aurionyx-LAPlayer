package com.example

import com.example.data.audio.millisecondsToPcmBytes
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopSeekPositionTest {

    @Test
    fun `converts milliseconds to aligned PCM byte offsets`() {
        // 44.1 kHz stereo, 16-bit PCM: 44,100 frames * 4 bytes per second.
        assertEquals(176_400L, millisecondsToPcmBytes(1_000L, 44_100f, 4))
        assertEquals(44_100L, millisecondsToPcmBytes(250L, 44_100f, 2))
    }

    @Test
    fun `returns zero for invalid or non-positive seek inputs`() {
        assertEquals(0L, millisecondsToPcmBytes(0L, 44_100f, 4))
        assertEquals(0L, millisecondsToPcmBytes(-500L, 44_100f, 4))
        assertEquals(0L, millisecondsToPcmBytes(1_000L, 0f, 4))
        assertEquals(0L, millisecondsToPcmBytes(1_000L, 44_100f, 0))
    }
}
