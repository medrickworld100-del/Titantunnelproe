package com.titan.tunnelpro

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.ParcelFileDescriptor
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.flow.MutableStateFlow

enum class VpnState { IDLE, CONNECTING, CONNECTED, ERROR }

class TitanVpnService : VpnService() {

    companion object {
        val state = MutableStateFlow(VpnState.IDLE)
        val lastError = MutableStateFlow("")
        private const val CH = "titan_vpn"

        fun start(ctx: Context, profileId: String) {
            ctx.startForegroundService(
                Intent(ctx, TitanVpnService::class.java).setAction("START").putExtra("id", profileId)
            )
        }

        fun stop(ctx: Context) {
            ctx.startService(Intent(ctx, TitanVpnService::class.java).setAction("STOP"))
        }
    }

    private var tun: ParcelFileDescriptor? = null
    private var ssh: SshSocks? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") { shutdown(false); return START_NOT_STICKY }
        val p = ProfileStore.find(this, intent?.getStringExtra("id").orEmpty())
        if (p == null) { shutdown(false); return START_NOT_STICKY }
        ServiceCompat.startForeground(this, 1, notification(p.name), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        state.value = VpnState.CONNECTING
        lastError.value = ""
        Thread { connect(p) }.start()
        return START_NOT_STICKY
    }

    private fun connect(p: Profile) {
        try {
            var sshPort = 0
            if (p.mode == TunnelMode.SSH) {
                val s = SshSocks(p); s.start(); ssh = s; sshPort = s.port
            }
            val cfg = ConfigBuilder.build(p, sshPort)
            val pfd = Builder()
                .setSession("Titan Tunnel Pro")
                .setMtu(1500)
                .addAddress("10.10.14.2", 30)
                .addRoute("0.0.0.0", 0)
                .addDnsServer("1.1.1.1")
                .addDnsServer("8.8.8.8")
                .addDisallowedApplication(packageName)
                .establish() ?: throw IllegalStateException("Permission VPN refusée")
            tun = pfd
            XrayCore.start(this, cfg, pfd.fd)
            state.value = VpnState.CONNECTED
        } catch (e: Throwable) {
            lastError.value = e.message ?: e.javaClass.simpleName
            shutdown(true)
        }
    }

    private fun shutdown(error: Boolean) {
        XrayCore.stop()
        runCatching { ssh?.stop() }; ssh = null
        runCatching { tun?.close() }; tun = null
        state.value = if (error) VpnState.ERROR else VpnState.IDLE
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() { shutdown(state.value == VpnState.ERROR); super.onDestroy() }
    override fun onRevoke() { shutdown(false) }

    private fun notification(name: String): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Titan Tunnel Pro", NotificationManager.IMPORTANCE_LOW))
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CH)
            .setContentTitle("Titan Tunnel Pro")
            .setContentText("Connecté : $name")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }
}
