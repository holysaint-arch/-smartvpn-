package app.smartvpn.vpn

import java.util.Locale

object Format {
    fun bytes(n: Long): String {
        val v = n.toDouble()
        return when {
            n < 1024 -> "$n B"
            n < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", v / 1024)
            n < 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f MB", v / (1024 * 1024))
            else -> String.format(Locale.US, "%.2f GB", v / (1024.0 * 1024 * 1024))
        }
    }

    fun speed(bytesPerSecond: Long): String = bytes(bytesPerSecond) + "/s"
}
