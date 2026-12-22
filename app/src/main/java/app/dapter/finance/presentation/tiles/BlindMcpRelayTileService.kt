package app.dapter.finance.presentation.tiles

import android.service.quicksettings.TileService
import app.dapter.finance.core.ai.mcp.LocalMcpLoopbackServer
import app.dapter.finance.data.security.BiometricAuthManager
import org.koin.core.context.GlobalContext

/**
 * Android Quick Settings Tile for Dapter's Blind Local MCP Bridge (`127.0.0.1:8765`).
 * Tap to toggle a time-limited loopback pairing session or immediately revoke an active session.
 *
 * Security:
 * - Revoking an active session is always allowed immediately.
 * - Starting a new pairing session requires an unlocked device (`unlockAndRun`) and an unlocked Dapter app.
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
            // Instant fail-safe revoke is always permitted
            server.stopAndRevoke()
            server.relayService.refreshStatus().applyToTile(tile)
            return
        }

        val startAction = Runnable {
            val authManager = BiometricAuthManager.getInstance(applicationContext)
            if (authManager.isSecurityEnabled && authManager.isLocked.value) {
                // Refuse to open MCP bridge while Dapter PIN/biometric lock is engaged
                server.relayService.refreshStatus().applyToTile(tile)
                return@Runnable
            }
            server.startPairingSession()
            server.relayService.refreshStatus().applyToTile(tile)
        }

        if (isLocked) {
            unlockAndRun(startAction)
        } else {
            startAction.run()
        }
    }
}
