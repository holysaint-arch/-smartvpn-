package app.smartvpn.vpn

import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import app.smartvpn.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The Smart VPN button in the Android quick-settings panel (swipe down). Tap = Smart Connect / Disconnect. */
class VpnTileService : TileService() {

    private val scope = CoroutineScope(Dispatchers.Main)
    private var job: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        job = scope.launch {
            VpnStatus.state.collect { render(it) }
        }
    }

    override fun onStopListening() {
        job?.cancel()
        super.onStopListening()
    }

    private fun render(state: VpnState) {
        val tile = qsTile ?: return
        when (state) {
            is VpnState.Connected -> {
                tile.state = Tile.STATE_ACTIVE
                tile.label = "Smart VPN"
                if (Build.VERSION.SDK_INT >= 29) tile.subtitle = state.profileName
            }
            is VpnState.Connecting -> {
                tile.state = Tile.STATE_ACTIVE
                tile.label = "Smart VPN"
                if (Build.VERSION.SDK_INT >= 29) tile.subtitle = "Connecting..."
            }
            VpnState.Paused -> {
                tile.state = Tile.STATE_INACTIVE
                tile.label = "Smart VPN"
                if (Build.VERSION.SDK_INT >= 29) tile.subtitle = "Paused - tap to resume"
            }
            else -> {
                tile.state = Tile.STATE_INACTIVE
                tile.label = "Smart VPN"
                if (Build.VERSION.SDK_INT >= 29) tile.subtitle = "Tap to connect"
            }
        }
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        val state = VpnStatus.state.value
        if (state is VpnState.Connected || state is VpnState.Connecting) {
            startService(Intent(this, SmartVpnService::class.java).setAction(SmartVpnService.ACTION_DISCONNECT))
            return
        }
        if (state == VpnState.Paused) {
            ContextCompat.startForegroundService(
                this,
                Intent(this, SmartVpnService::class.java).setAction(SmartVpnService.ACTION_RESUME),
            )
            return
        }
        if (VpnService.prepare(this) != null) {
            // Android still needs the user to allow the VPN once: open the app for that.
            openApp()
            return
        }
        ContextCompat.startForegroundService(
            this,
            Intent(this, SmartVpnService::class.java).setAction(SmartVpnService.ACTION_CONNECT),
        )
    }

    @Suppress("DEPRECATION")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE),
            )
        } else {
            startActivityAndCollapse(intent)
        }
    }
}
