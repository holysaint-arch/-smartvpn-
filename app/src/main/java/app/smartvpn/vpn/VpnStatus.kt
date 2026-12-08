package app.smartvpn.vpn

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface VpnState {
    data object Disconnected : VpnState

    data class Connecting(
        val profileName: String,
        val attempt: Int,
        val total: Int,
    ) : VpnState

    data class Connected(
        val profileId: String,
        val profileName: String,
        val latencyMs: Long,
    ) : VpnState

    data class Failed(val message: String) : VpnState
}

/** Shared between the VPN service and the screen (they live in the same process). */
object VpnStatus {
    private val _state = MutableStateFlow<VpnState>(VpnState.Disconnected)
    val state: StateFlow<VpnState> = _state.asStateFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    fun set(newState: VpnState) {
        _state.value = newState
    }

    fun log(message: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val line = "$time  $message"
        _logs.update { (it + line).takeLast(300) }
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }
}
