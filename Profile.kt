package com.titan.tunnelpro

import org.json.JSONObject
import java.util.UUID

enum class TunnelMode(val label: String) {
    VLESS("VLESS"), VMESS("VMess"), TROJAN("Trojan"), SHADOWSOCKS("Shadowsocks"),
    SOCKS("SOCKS5"), HTTP("HTTP Proxy"), SSH("SSH"), WIREGUARD("WireGuard")
}

data class Profile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val mode: TunnelMode,
    val address: String,
    val port: Int,
    val secret: String = "",      // UUID / mot de passe / clé privée WireGuard
    val user: String = "",
    val method: String = "aes-256-gcm",
    val flow: String = "",
    val network: String = "tcp",  // tcp, ws, grpc, httpupgrade, xhttp, h2
    val security: String = "none", // none, tls, reality
    val sni: String = "",
    val host: String = "",
    val path: String = "",
    val fp: String = "chrome",
    val pbk: String = "",
    val sid: String = "",
    val peerKey: String = "",     // WireGuard : clé publique du serveur
    val localAddr: String = "10.0.0.2/32"
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("name", name); put("mode", mode.name); put("address", address)
        put("port", port); put("secret", secret); put("user", user); put("method", method)
        put("flow", flow); put("network", network); put("security", security); put("sni", sni)
        put("host", host); put("path", path); put("fp", fp); put("pbk", pbk); put("sid", sid)
        put("peerKey", peerKey); put("localAddr", localAddr)
    }

    companion object {
        fun fromJson(o: JSONObject) = Profile(
            id = o.optString("id", UUID.randomUUID().toString()),
            name = o.optString("name"),
            mode = runCatching { TunnelMode.valueOf(o.optString("mode")) }.getOrDefault(TunnelMode.VLESS),
            address = o.optString("address"),
            port = o.optInt("port", 443),
            secret = o.optString("secret"), user = o.optString("user"),
            method = o.optString("method", "aes-256-gcm"), flow = o.optString("flow"),
            network = o.optString("network", "tcp"), security = o.optString("security", "none"),
            sni = o.optString("sni"), host = o.optString("host"), path = o.optString("path"),
            fp = o.optString("fp", "chrome"), pbk = o.optString("pbk"), sid = o.optString("sid"),
            peerKey = o.optString("peerKey"), localAddr = o.optString("localAddr", "10.0.0.2/32")
        )
    }
}
