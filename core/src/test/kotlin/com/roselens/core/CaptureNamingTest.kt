package com.roselens.core

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class CaptureNamingTest {
    private val utc = ZoneId.of("UTC")
    // 2026-12-04T17:15:03Z
    private val at = 1796404503000L

    @Test
    fun `normal mode name has no condition`() {
        assertEquals(
            "RoseLens_20261204_171503_normal.jpg",
            CaptureNaming.fileName(MediaKind.PHOTO, at, ViewState(), utc),
        )
    }

    @Test
    fun `color deficiency appears in the name`() {
        val s = ViewState(mode = ViewMode.COMPARISON, deficiency = VisionDeficiency.DEUTAN)
        assertEquals(
            "RoseLens_20261204_171503_comparison_deuteranopia.mp4",
            CaptureNaming.fileName(MediaKind.VIDEO, at, s, utc),
        )
    }

    @Test
    fun `partial severity is part of the name`() {
        val s = ViewState(mode = ViewMode.CORRECTION, deficiency = VisionDeficiency.DEUTAN, colorSeverity = 0.6)
        assertEquals(
            "RoseLens_20261204_171503_correction_deuteranomaly60.jpg",
            CaptureNaming.fileName(MediaKind.PHOTO, at, s, utc),
        )
    }

    @Test
    fun `focus only name has no color part`() {
        val s = ViewState(mode = ViewMode.SIMULATION, deficiency = null, focus = FocusDeficiency.HYPEROPIA)
        assertEquals(
            "RoseLens_20261204_171503_simulation_hyperopia.jpg",
            CaptureNaming.fileName(MediaKind.PHOTO, at, s, utc),
        )
    }

    @Test
    fun `combined conditions are both in the name`() {
        val s = ViewState(
            mode = ViewMode.SIMULATION,
            deficiency = VisionDeficiency.DEUTAN,
            focus = FocusDeficiency.HYPEROPIA,
        )
        assertEquals(
            "RoseLens_20261204_171503_simulation_deuteranopia_hyperopia.jpg",
            CaptureNaming.fileName(MediaKind.PHOTO, at, s, utc),
        )
    }

    @Test
    fun `a mode with no condition has no condition part`() {
        val s = ViewState(mode = ViewMode.CORRECTION, deficiency = null)
        assertEquals(
            "RoseLens_20261204_171503_correction.jpg",
            CaptureNaming.fileName(MediaKind.PHOTO, at, s, utc),
        )
    }

    @Test
    fun `time zone shifts the stamp`() {
        val tokyo = ZoneId.of("Asia/Tokyo")
        assertEquals(
            "RoseLens_20261205_021503_normal.jpg",
            CaptureNaming.fileName(MediaKind.PHOTO, at, ViewState(), tokyo),
        )
    }

    @Test
    fun `elapsed time formats as minutes and seconds`() {
        assertEquals("0:00", CaptureNaming.formatElapsed(0))
        assertEquals("0:09", CaptureNaming.formatElapsed(9_999))
        assertEquals("1:05", CaptureNaming.formatElapsed(65_000))
        assertEquals("12:00", CaptureNaming.formatElapsed(720_000))
        assertEquals("0:00", CaptureNaming.formatElapsed(-5))
    }

    @Test
    fun `media kinds map to extensions and mime types`() {
        assertEquals("jpg", MediaKind.PHOTO.extension)
        assertEquals("video/mp4", MediaKind.VIDEO.mimeType)
    }
}
