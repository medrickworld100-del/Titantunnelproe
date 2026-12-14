package com.titan.tunnelpro

import android.net.Uri
import android.util.Base64
import org.json.JSONObject

/** Importe vless://, vmess://, trojan://, ss://, socks5://, ssh:// */
object LinkParser {
    fun parse(raw: String): Profile? = try {
        val s = raw.trim()
        when {
            s.startsWith("vless://") -> uriProfile(s, TunnelMode.VLESS)
            s.startsWith("trojan://") -> uriProfile(s, TunnelMode.TROJAN)
            s.startsWith("vmess://") -> vmess(s)
            s.startsWith("ss://") -> ss(s)
            s.startsWith("socks5://") || s.startsWith("socks://") -> basic(s, TunnelMode.SOCKS)
            s.startsWith("ssh://") -> basic(s, TunnelMode.SSH)
            else -> null
        }
    } catch (e: Exception) { null }

    private fun b64(s: String): String {
        val fixed = s.trim()
        return String(Base64.decode(fixed, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP))
    }

    private fun uriProfile(s: String, mode: TunnelMode): Profile {
        val u = Uri.parse(s)
        val sec = u.getQueryParameter("security") ?: if (mode == TunnelMode.TROJAN) "tls" else "none"
        val net = u.getQueryParameter("type") ?: "tcp"
        return Profile(
            name = u.fragment ?: u.host.orEmpty(), mode = mode, address = u.host.orEmpty(),
            port = if (u.port > 0) u.port else 443, secret = Uri.decode(u.userInfo.orEmpty()),
            network = net, security = sec,
            sni = u.getQueryParameter("sni") ?: u.getQueryParameter("peer").orEmpty(),
            host = u.getQueryParameter("host").orEmpty(),
            path = u.getQueryParameter("path") ?: u.getQueryParameter("serviceName").orEmpty(),
            flow = u.getQueryParameter("flow").orEmpty(),
            fp = u.getQueryParameter("fp") ?: "chrome",
            pbk = u.getQueryParameter("pbk").orEmpty(), sid = u.getQueryParameter("sid").orEmpty()
        )
    }

    private fun vmess(s: String): Profile {
        val j = JSONObject(b64(s.removePrefix("vmess://")))
        val tls = j.optString("tls")
        return Profile(
            name = j.optString("ps", j.optString("add")), mode = TunnelMode.VMESS,
            address = j.getString("add"), port = j.optString("port", "443").toInt(),
            secret = j.getString("id"), network = j.optString("net", "tcp"),
            security = if (tls == "tls") "tls" else "none",
            sni = j.optString("sni"), host = j.optString("host"), path = j.optString("path")
        )
    }

    private fun ss(s: String): Profile {
        var body = s.removePrefix("ss://")
        var name = ""
        if (body.contains("#")) { name = Uri.decode(body.substringAfter("#")); body = body.substringBefore("#") }
        body = body.substringBefore("?")
        val userInfo: String
        val hostPort: String
        if (body.contains("@")) {
            val ui = body.substringBeforeLast("@")
            userInfo = if (ui.contains(":")) ui else b64(ui)
            hostPort = body.substringAfterLast("@")
        } else {
            val d = b64(body)
            userInfo = d.substringBeforeLast("@"); hostPort = d.substringAfterLast("@")
        }
        return Profile(
            name = name.ifEmpty { hostPort }, mode = TunnelMode.SHADOWSOCKS,
            address = hostPort.substringBeforeLast(":"), port = hostPort.substringAfterLast(":").toInt(),
            method = userInfo.substringBefore(":"), secret = userInfo.substringAfter(":")
        )
    }

    private fun basic(s: String, mode: TunnelMode): Profile {
        val u = Uri.parse(s)
        val ui = Uri.decode(u.userInfo.orEmpty())
        return Profile(
            name = u.fragment ?: u.host.orEmpty(), mode = mode, address = u.host.orEmpty(),
            port = if (u.port > 0) u.port else if (mode == TunnelMode.SSH) 22 else 1080,
            user = ui.substringBefore(":"), secret = ui.substringAfter(":", "")
        )
    }
}
