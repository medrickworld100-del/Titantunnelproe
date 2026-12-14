package com.titan.tunnelpro

import android.content.Context
import libv2ray.CoreCallbackHandler
import libv2ray.CoreController
import libv2ray.Libv2ray

/**
 * Toute l'interface avec le moteur Xray (libv2ray.aar) est isolée ici.
 * Si une version du moteur change son API, seul ce fichier est à adapter.
 */
object XrayCore {
    private var controller: CoreController? = null

    fun start(ctx: Context, config: String, tunFd: Int) {
        Libv2ray.initCoreEnv(ctx.filesDir.absolutePath, "")
        val c = Libv2ray.newCoreController(object : CoreCallbackHandler {
            override fun startup(): Long = 0
            override fun shutdown(): Long = 0
            override fun onEmitStatus(l: Long, s: String?): Long = 0
        })
        controller = c
        c.startLoop(config, tunFd)
    }

    fun stop() {
        runCatching { controller?.stopLoop() }
        controller = null
    }
}
