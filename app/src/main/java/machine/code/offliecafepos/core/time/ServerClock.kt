package machine.code.offliecafepos.core.time

import android.os.SystemClock
import java.time.Instant

class ServerClock(
    private var anchor: ServerTimeAnchor? = null,
    private val timeProvider: () -> Long = System::currentTimeMillis,
    private val elapsedRealtimeProvider: () -> Long = {
        try {
            SystemClock.elapsedRealtime()
        } catch (_: Throwable) {
            System.currentTimeMillis()
        }
    }
) {
    private var testFixedTime: Instant? = null

    fun setTestFixedTime(fixedTime: Instant?) {
        testFixedTime = fixedTime
    }

    fun syncWithServerTime(serverTime: Instant) {
        val nowElapsed = elapsedRealtimeProvider()
        anchor = ServerTimeAnchor(
            serverEpochMillis = serverTime.toEpochMilli(),
            elapsedRealtimeMillis = nowElapsed,
            bootId = 1L
        )
    }

    fun now(): Instant {
        testFixedTime?.let { return it }

        val currentAnchor = anchor
        val currentElapsed = elapsedRealtimeProvider()

        if (currentAnchor != null) {
            val estimated = currentAnchor.estimate(currentElapsed, 1L)
            if (estimated != null) return estimated
        }

        // Fallback: 150 seconds ahead of real time, anchored
        val fallbackServerTime = Instant.ofEpochMilli(timeProvider() + 150_000L)
        syncWithServerTime(fallbackServerTime)
        return fallbackServerTime
    }
}