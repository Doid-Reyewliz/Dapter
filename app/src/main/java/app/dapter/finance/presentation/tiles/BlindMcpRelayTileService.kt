package app.dapter.finance.presentation.tiles

import android.service.quicksettings.TileService
import app.dapter.finance.core.ai.mcp.LocalMcpLoopbackServer
import org.koin.core.context.GlobalContext

/**
 * Android Quick Settings Tile for Dapter's Blind Local MCP Bridge (`127.0.0.1:8765`).
 * Tap to toggle a time-limited loopback pairing session or immediately revoke an active session.
 */
class BlindMcpRelayTileService : TileService() {

    private fun resolveServer(): LocalMcpLoopbackServer? =
        GlobalContext.getOrNull()?.getOrNull<LocalMcpLoopbackServer>()

    override fun onStartListening() {
        super.onStartListening()
        val server = resolveServer() ?: return
        val tile = qsTile ?: return
        val state = server.relayService.refreshStatus()
        state.applyToTile(tile)
    }

    override fun onClick() {
        super.onClick()
        val server = resolveServer() ?: return
        val tile = qsTile ?: return

        val current = server.relayService.refreshStatus()
        if (current.isActive || server.isRunning.value) {
            server.stopAndRevoke()
        } else {
            server.startPairingSession()
        }
        server.relayService.refreshStatus().applyToTile(tile)
    }
}
