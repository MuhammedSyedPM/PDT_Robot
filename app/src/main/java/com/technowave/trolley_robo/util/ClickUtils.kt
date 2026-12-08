package com.technowave.trolley_robo.util

import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed

/**
 * Leading-edge monotonic click throttle shared across UI controls.
 * - First tap fires immediately (0 ms delay).
 * - Duplicate taps on the same button or rapid taps across different buttons
 *   within [debounceTime] ms are dropped.
 * - Uses [SystemClock.elapsedRealtime] so system clock changes cannot break throttling.
 */
object ClickThrottle {
    @Volatile
    private var lastGlobalClickTime: Long = 0L

    fun tryAcquire(debounceTime: Long = 500L): Boolean {
        val now = SystemClock.elapsedRealtime()
        val elapsed = now - lastGlobalClickTime
        if (elapsed >= debounceTime || elapsed < 0L) {
            lastGlobalClickTime = now
            return true
        }
        return false
    }

    inline fun run(debounceTime: Long = 500L, action: () -> Unit) {
        if (tryAcquire(debounceTime)) {
            action()
        }
    }
}

fun Modifier.debouncedClickable(
    enabled: Boolean = true,
    debounceTime: Long = 500L,
    useGlobalLock: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val debouncedClick = rememberDebouncedClick(
        debounceTime = debounceTime,
        useGlobalLock = useGlobalLock,
        onClick = onClick
    )
    this.clickable(enabled = enabled, onClick = debouncedClick)
}

@Composable
fun rememberDebouncedClick(
    debounceTime: Long = 500L,
    useGlobalLock: Boolean = true,
    onClick: () -> Unit
): () -> Unit {
    val latestOnClick by rememberUpdatedState(onClick)
    var lastLocalClickTime by remember { mutableLongStateOf(0L) }
    return remember(debounceTime, useGlobalLock) {
        {
            if (useGlobalLock) {
                if (ClickThrottle.tryAcquire(debounceTime)) {
                    latestOnClick()
                }
            } else {
                val now = SystemClock.elapsedRealtime()
                val elapsed = now - lastLocalClickTime
                if (elapsed >= debounceTime || elapsed < 0L) {
                    lastLocalClickTime = now
                    latestOnClick()
                }
            }
        }
    }
}
