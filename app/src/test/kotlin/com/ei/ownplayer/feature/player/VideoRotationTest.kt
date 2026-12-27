package com.ei.ownplayer.feature.player

import com.ei.ownplayer.feature.player.surface.ScreenRotationMode
import com.ei.ownplayer.feature.player.surface.VideoRotation
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoRotationTest {

    @Test fun `ffmpeg path reports raw size so the rotation is left to apply`() =
        assertEquals(90, VideoRotation.unapplied(3840, 2160, 90, 3840, 2160))

    @Test fun `270 flag is handled the same way`() =
        assertEquals(270, VideoRotation.unapplied(1920, 1080, 270, 1920, 1080))

    @Test fun `mediacodec path reports the rotated size so nothing is left`() =
        assertEquals(0, VideoRotation.unapplied(1920, 1080, 90, 1080, 1920))

    @Test fun `no flag means no rotation`() =
        assertEquals(0, VideoRotation.unapplied(1280, 720, 0, 1280, 720))

    @Test fun `a 180 flag cannot be detected from the size and is ignored`() =
        assertEquals(0, VideoRotation.unapplied(1920, 1080, 180, 1920, 1080))

    @Test fun `negative and over-range flags are normalised`() {
        assertEquals(270, VideoRotation.unapplied(1920, 1080, -90, 1920, 1080))
        assertEquals(90, VideoRotation.unapplied(1920, 1080, 450, 1920, 1080))
    }

    @Test fun `unknown sizes are ignored`() {
        assertEquals(0, VideoRotation.unapplied(3840, 2160, 90, 0, 0))
        assertEquals(0, VideoRotation.unapplied(0, 0, 90, 3840, 2160))
    }

    @Test fun `square video has nothing to compare`() =
        assertEquals(0, VideoRotation.unapplied(1080, 1080, 90, 1080, 1080))

    @Test fun `rotate button on a landscape video cycles portrait, auto, then landscape`() {
        assertEquals(ScreenRotationMode.PORTRAIT, VideoRotation.nextRotationMode(null, 1920, 1080))
        assertEquals(ScreenRotationMode.AUTO, VideoRotation.nextRotationMode(ScreenRotationMode.PORTRAIT, 1920, 1080))
        assertEquals(ScreenRotationMode.LANDSCAPE, VideoRotation.nextRotationMode(ScreenRotationMode.AUTO, 1920, 1080))
        assertEquals(ScreenRotationMode.PORTRAIT, VideoRotation.nextRotationMode(ScreenRotationMode.LANDSCAPE, 1920, 1080))
    }

    @Test fun `rotate button on a portrait video cycles landscape, portrait, then auto`() {
        assertEquals(ScreenRotationMode.LANDSCAPE, VideoRotation.nextRotationMode(null, 1080, 1920))
        assertEquals(ScreenRotationMode.PORTRAIT, VideoRotation.nextRotationMode(ScreenRotationMode.LANDSCAPE, 1080, 1920))
        assertEquals(ScreenRotationMode.AUTO, VideoRotation.nextRotationMode(ScreenRotationMode.PORTRAIT, 1080, 1920))
    }

    @Test fun `rotate button uses the displayed size for a portrait camera clip`() {
        val (w, h) = VideoRotation.displayed(3840, 2160, unappliedRotation = 90)
        assertEquals(ScreenRotationMode.LANDSCAPE, VideoRotation.nextRotationMode(null, w, h))
    }

    @Test fun `displayed size swaps for quarter turns only`() {
        assertEquals(2160 to 3840, VideoRotation.displayed(3840, 2160, 90))
        assertEquals(2160 to 3840, VideoRotation.displayed(3840, 2160, 270))
        assertEquals(3840 to 2160, VideoRotation.displayed(3840, 2160, 0))
    }
}
