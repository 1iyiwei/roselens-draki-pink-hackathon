package com.roselens.core

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class MediaKind(val extension: String, val mimeType: String) {
    PHOTO("jpg", "image/jpeg"),
    VIDEO("mp4", "video/mp4"),
}

/** Naming and display helpers for captured media, shared by every frontend. */
object CaptureNaming {
    private val STAMP = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")

    /**
     * File name that says when and how a capture was made, e.g.
     * `RoseLens_20261204_171503_comparison_deuteranopia.jpg`.
     * Normal mode (or no condition selected) has no condition part, so it is just `..._normal.jpg`.
     * Combined conditions are joined with an underscore, e.g. `..._deuteranopia_hyperopia.jpg`.
     */
    fun fileName(
        kind: MediaKind,
        epochMillis: Long,
        state: ViewState,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val stamp = STAMP.format(Instant.ofEpochMilli(epochMillis).atZone(zone))
        val tag = state.conditionTag
        val condition = if (state.mode == ViewMode.NORMAL || tag.isEmpty()) "" else "_$tag"
        return "RoseLens_${stamp}_${state.mode.tag}$condition.${kind.extension}"
    }

    /** `m:ss` for a recording timer. Negative input counts as zero. */
    fun formatElapsed(elapsedMillis: Long): String {
        val totalSeconds = (elapsedMillis.coerceAtLeast(0L)) / 1000
        return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
    }
}
