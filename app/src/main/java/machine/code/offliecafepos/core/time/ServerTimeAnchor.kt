package machine.code.offliecafepos.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class ServerTimeAnchor(
    val serverEpochMillis: Long,
    val elapsedRealtimeMillis: Long,
    val bootId: Long
) {
    fun estimate(
        currentElapsedRealtimeMillis: Long,
        currentBootId: Long
    ): Instant? {
        if (currentBootId != bootId) return null
        if (currentElapsedRealtimeMillis < elapsedRealtimeMillis) return null

        val elapsedSinceSync = currentElapsedRealtimeMillis - elapsedRealtimeMillis
        return Instant.ofEpochMilli(serverEpochMillis + elapsedSinceSync)
    }
}

private val businessZone = ZoneId.of("Asia/Dhaka")

fun businessDateAt(serverTime: Instant): LocalDate =
    serverTime.atZone(businessZone).toLocalDate()