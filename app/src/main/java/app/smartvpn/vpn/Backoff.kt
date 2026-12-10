package app.smartvpn.vpn

/** Waiting times between reconnect attempts: 2, 4, 8, 16, 32, then 60 seconds. */
object Backoff {
    /** Reconnect attempts in a row before the app stops and asks the user to tap the eye. */
    const val MAX_ATTEMPTS = 6

    fun delayMs(attempt: Int): Long {
        if (attempt <= 0) return 1_500L
        val step = (attempt - 1).coerceIn(0, 5)
        return minOf(60_000L, 2_000L * (1L shl step))
    }
}
