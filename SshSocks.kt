package com.titan.tunnelpro

import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import java.io.DataInputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors

/** Mode SSH : ouvre la session SSH et expose un proxy SOCKS5 local qui passe dedans. */
class SshSocks(private val p: Profile) {
    private var session: Session? = null
    private var server: ServerSocket? = null
    private val pool = Executors.newCachedThreadPool()
    var port = 0
        private set

    fun start() {
        val s = JSch().getSession(p.user, p.address, p.port)
        s.setPassword(p.secret)
        s.setConfig("StrictHostKeyChecking", "no")
        s.setConfig("PreferredAuthentications", "password,keyboard-interactive")
        s.setServerAliveInterval(15000)
        s.connect(15000)
        session = s
        val ss = ServerSocket(0, 64, InetAddress.getByName("127.0.0.1"))
        server = ss
        port = ss.localPort
        pool.execute {
            while (!ss.isClosed) {
                try {
                    val c = ss.accept()
                    pool.execute { handle(c) }
                } catch (_: Exception) { }
            }
        }
    }

    private fun handle(sock: Socket) {
        try {
            val di = DataInputStream(sock.getInputStream())
            val o = sock.getOutputStream()
            if (di.read() != 5) return
            val n = di.read()
            di.readFully(ByteArray(n))
            o.write(byteArrayOf(5, 0)); o.flush()
            val h = ByteArray(4); di.readFully(h)
            if (h[1].toInt() != 1) { o.write(byteArrayOf(5, 7, 0, 1, 0, 0, 0, 0, 0, 0)); return }
            val host = when (h[3].toInt()) {
                1 -> ByteArray(4).also { di.readFully(it) }.joinToString(".") { (it.toInt() and 0xFF).toString() }
                3 -> { val l = di.read(); String(ByteArray(l).also { di.readFully(it) }) }
                4 -> InetAddress.getByAddress(ByteArray(16).also { di.readFully(it) }).hostAddress ?: return
                else -> return
            }
            val port = (di.read() shl 8) or di.read()
            val ch = session!!.getStreamForwarder(host, port)
            val ci = ch.inputStream
            val co = ch.outputStream
            ch.connect(10000)
            o.write(byteArrayOf(5, 0, 0, 1, 0, 0, 0, 0, 0, 0)); o.flush()
            pool.execute { runCatching { ci.copyTo(o) }; runCatching { sock.close() } }
            runCatching { di.copyTo(co) }
            runCatching { ch.disconnect() }
        } catch (_: Exception) {
        } finally {
            runCatching { sock.close() }
        }
    }

    fun stop() {
        runCatching { server?.close() }
        runCatching { session?.disconnect() }
        pool.shutdownNow()
    }
}
