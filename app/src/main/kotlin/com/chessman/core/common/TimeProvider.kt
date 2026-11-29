package com.chessman.core.common

import android.os.SystemClock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Time abstraction providing both wall-clock epoch time for persistence timestamps
 * and monotonic elapsed time for drift-free chess clocks.
 */
interface TimeProvider {
    fun currentTimeMillis(): Long
    fun elapsedRealtimeMillis(): Long
}

@Singleton
class SystemTimeProvider @Inject constructor() : TimeProvider {
    override fun currentTimeMillis(): Long = System.currentTimeMillis()
    override fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()
}
