package com.titan.tunnelpro

import org.json.JSONArray
import org.json.JSONObject

/** Génère la configuration Xray à partir d'un profil. */
object ConfigBuilder {

    fun build(p: Profile, sshLocalPort: Int = 0): String {
        val root = JSONObject()
        root.put("log", JSONObject().put("loglevel", "warning"))

        val dnsServers = if (p.mode == TunnelMode.SSH) listOf("tcp://1.1.1.1", "tcp://8.8.8.8") else listOf("1.1.1.1", "8.8.8.8")
        root.put("dns", JSONObject().put("servers", JSONArray(dnsServers)))

        val sniff = JSONObject().put("enabled", true)
            .put("destOverride", JSONArray(listOf("http", "tls", "quic")))
        val inbounds = JSONArray()
        inbounds.put(
            JSONObject().put("tag", "tun").put("protocol", "tun")
                .put("settings", JSONObject().put("name", "xray0").put("MTU", 1500).put("userLevel", 8))
                .put("sniffing", sniff)
        )
        inbounds.put(
            JSONObject().put("tag", "socks-in").put("listen", "127.0.0.1").put("port", 10808)
                .put("protocol", "socks")
                .put("settings", JSONObject().put("auth", "noauth").put("udp", true))
                .put("sniffing", sniff)
        )
        root.put("inbounds", inbounds)

        val outbounds = JSONArray()
        outbounds.put(proxyOutbound(p, sshLocalPort))
        outbounds.put(JSONObject().put("tag", "direct").put("protocol", "freedom"))
        outbounds.put(JSONObject().put("tag", "block").put("protocol", "blackhole"))
        root.put("outbounds", outbounds)

        val rules = JSONArray().put(
            JSONObject().put("type", "field").put("outboundTag", "direct")
                .put("ip", JSONArray(listOf("10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16", "127.0.0.0/8")))
        )
        root.put("routing", JSONObject().put("domainStrategy", "IPIfNonMatch").put("rules", rules))
        return root.toString()
    }

    private fun proxyOutbound(p: Profile, sshPort: Int): JSONObject {
        val o = JSONObject().put("tag", "proxy")
        when (p.mode) {
            TunnelMode.VLESS -> {
                val user = JSONObject().put("id", p.secret).put("encryption", "none")
                if (p.flow.isNotEmpty()) user.put("flow", p.flow)
                o.put("protocol", "vless").put("settings", JSONObject().put("vnext", JSONArray().put(
                    JSONObject().put("address", p.address).put("port", p.port).put("users", JSONArray().put(user)))))
                o.put("streamSettings", stream(p))
            }
            TunnelMode.VMESS -> {
                val user = JSONObject().put("id", p.secret).put("alterId", 0).put("security", "auto")
                o.put("protocol", "vmess").put("settings", JSONObject().put("vnext", JSONArray().put(
                    JSONObject().put("address", p.address).put("port", p.port).put("users", JSONArray().put(user)))))
                o.put("streamSettings", stream(p))
            }
            TunnelMode.TROJAN -> {
                o.put("protocol", "trojan").put("settings", JSONObject().put("servers", JSONArray().put(
                    JSONObject().put("address", p.address).put("port", p.port).put("password", p.secret))))
                o.put("streamSettings", stream(p))
            }
            TunnelMode.SHADOWSOCKS -> {
                o.put("protocol", "shadowsocks").put("settings", JSONObject().put("servers", JSONArray().put(
                    JSONObject().put("address", p.address).put("port", p.port)
                        .put("method", p.method).put("password", p.secret))))
            }
            TunnelMode.SOCKS, TunnelMode.HTTP -> {
                val srv = JSONObject().put("address", p.address).put("port", p.port)
                if (p.user.isNotEmpty()) srv.put("users", JSONArray().put(JSONObject().put("user", p.user).put("pass", p.secret)))
                o.put("protocol", if (p.mode == TunnelMode.SOCKS) "socks" else "http")
                    .put("settings", JSONObject().put("servers", JSONArray().put(srv)))
            }
            TunnelMode.SSH -> {
                // Le tunnel SSH expose un SOCKS5 local (voir SshSocks), Xray s'y connecte.
                o.put("protocol", "socks").put("settings", JSONObject().put("servers", JSONArray().put(
                    JSONObject().put("address", "127.0.0.1").put("port", sshPort))))
            }
            TunnelMode.WIREGUARD -> {
                o.put("protocol", "wireguard").put("settings", JSONObject()
                    .put("secretKey", p.secret)
                    .put("address", JSONArray(p.localAddr.split(",").map { it.trim() }))
                    .put("peers", JSONArray().put(JSONObject().put("publicKey", p.peerKey)
                        .put("endpoint", "${p.address}:${p.port}")))
                    .put("mtu", 1280))
            }
        }
        return o
    }

    private fun stream(p: Profile): JSONObject {
        val s = JSONObject().put("network", p.network).put("security", p.security)
        when (p.security) {
            "tls" -> s.put("tlsSettings", JSONObject()
                .put("serverName", p.sni.ifEmpty { p.address }).put("fingerprint", p.fp))
            "reality" -> s.put("realitySettings", JSONObject()
                .put("serverName", p.sni).put("fingerprint", p.fp)
                .put("publicKey", p.pbk).put("shortId", p.sid).put("spiderX", ""))
        }
        val hostHeader = p.host.ifEmpty { p.sni }
        when (p.network) {
            "ws" -> s.put("wsSettings", JSONObject().put("path", p.path.ifEmpty { "/" })
                .put("headers", JSONObject().put("Host", hostHeader)))
            "grpc" -> s.put("grpcSettings", JSONObject().put("serviceName", p.path))
            "httpupgrade" -> s.put("httpupgradeSettings", JSONObject().put("path", p.path.ifEmpty { "/" }).put("host", hostHeader))
            "xhttp" -> s.put("xhttpSettings", JSONObject().put("path", p.path.ifEmpty { "/" }).put("host", hostHeader))
            "h2" -> s.put("httpSettings", JSONObject().put("path", p.path.ifEmpty { "/" })
                .put("host", JSONArray().put(hostHeader)))
        }
        return s
    }
}
