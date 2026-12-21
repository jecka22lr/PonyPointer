package com.austinauyeung.nyuma.c9.cursor.domain

import androidx.compose.ui.geometry.Offset

/**
 * Represents the standard cursor's state.
 */
data class CursorState(
    val position: Offset,
    val isVisible: Boolean = true,
    val inScrollMode: Boolean = false,
    val isHoldActive: Boolean = false,
    val clickable: Boolean = false,
    /** PonyDroidOS: uptimeMillis of the last move (idle hide, "only while moving" ring). */
    val lastMoveTime: Long = android.os.SystemClock.uptimeMillis(),
    /** PonyDroidOS: uptimeMillis of the last click, 0 = none yet (click flash). */
    val clickTime: Long = 0L
)
