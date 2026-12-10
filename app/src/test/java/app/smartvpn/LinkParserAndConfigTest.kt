package app.smartvpn

import app.smartvpn.core.ClashApi
import app.smartvpn.data.Profile
import app.smartvpn.data.Settings
import app.smartvpn.data.TransportMode
import app.smartvpn.data.usableProfiles
import app.smartvpn.parse.OvpnParser
import app.smartvpn.core.ConfigBuilder
import app.smartvpn.core.EngineServer
import app.smartvpn.core.LocalProxy
import app.smartvpn.core.ShareProxy
import app.smartvpn.parse.Importer
import app.smartvpn.parse.LinkParser
import app.smartvpn.parse.ParseException
import app.smartvpn.parse.WireGuardParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.util.Base64

class LinkParserAndConfigTest {

    private val uuid = "11111111-1111-1111-1111-111111111111"
    private val pbk = "Zy9rmGKLm1MuGXuqiUpb6SzbnNBmSa5-Sjo8uV9X6jA"

    private fun str(o: JsonObject, key: String) = o[key]!!.jsonPrimitive.content

    private val vlessReality =
        "vless://$uuid@203.0.113.10:443?type=tcp&security=reality&sni=www.microsoft.com&fp=chrome" +
            "&pbk=$pbk&sid=6ba85179e30d4fc2&flow=xtls-rprx-vision#My%20Reality"

    private val vlessWs =
        "vless://$uuid@example.com:443?type=ws&security=tls&sni=example.com&host=example.com" +
            "&path=%2Fws%3Fed%3D2048&fp=chrome&alpn=h2,http/1.1#ws-tls"

    private val vmessJson = """{"v":"2","ps":"vmess-ws","add":"example.com","port":"443","id":"$uuid",
        "aid":"0","scy":"auto","net":"ws","type":"none","host":"example.com","path":"/vm","tls":"tls","sni":"example.com"}"""
    private val vmessLink = "vmess://" + Base64.getEncoder().encodeToString(vmessJson.toByteArray())

    private val trojan = "trojan://secret@example.com:443?sni=example.com&type=grpc&serviceName=tr#trojan-grpc"

    private val ss = "ss://" +
        Base64.getUrlEncoder().withoutPadding().encodeToString("chacha20-ietf-poly1305:pass123".toByteArray()) +
        "@203.0.113.11:8388#ss-test"

    private val hy2 = "hysteria2://pw123@example.com:443?sni=example.com&obfs=salamander&obfs-password=xx#hy2-test"

    @Test
    fun parsesVlessReality() {
        val p = LinkParser.parse(vlessReality)
        assertEquals("My Reality", p.name)
        assertEquals("vless", p.protocol)
        assertEquals("xtls-rprx-vision", str(p.outbound, "flow"))
        val tls = p.outbound["tls"]!!.jsonObject
        assertEquals(pbk, str(tls["reality"]!!.jsonObject, "public_key"))
        assertEquals("chrome", str(tls["utls"]!!.jsonObject, "fingerprint"))
    }

    @Test
    fun parsesVlessWebSocketWithEarlyData() {
        val p = LinkParser.parse(vlessWs)
        val transport = p.outbound["transport"]!!.jsonObject
        assertEquals("ws", str(transport, "type"))
        assertEquals("/ws", str(transport, "path"))
        assertEquals("2048", str(transport, "max_early_data"))
    }

    @Test
    fun parsesVmessTrojanShadowsocksHysteria2() {
        assertEquals("vmess-ws", LinkParser.parse(vmessLink).name)
        assertEquals("trojan", LinkParser.parse(trojan).protocol)
        val s = LinkParser.parse(ss)
        assertEquals("chacha20-ietf-poly1305", str(s.outbound, "method"))
        assertEquals("pass123", str(s.outbound, "password"))
        assertEquals("salamander", str(LinkParser.parse(hy2).outbound["obfs"]!!.jsonObject, "type"))
    }

    @Test
    fun rejectsUnsupportedThings() {
        try {
            LinkParser.parse("vless://$uuid@example.com:443?type=xhttp&security=tls#x")
            fail("xhttp should be rejected")
        } catch (e: ParseException) {
            assertTrue(e.message!!.contains("not supported"))
        }
    }

    @Test
    fun importsBase64Subscription() {
        val body = listOf(vlessReality, trojan, "tuic://abc@example.com:443#nope").joinToString("\n")
        val encoded = Base64.getEncoder().encodeToString(body.toByteArray())
        val outcome = Importer.fromText(encoded)
        assertEquals(2, outcome.profiles.size)
        assertEquals(1, outcome.errors.size)
    }

    /** Writes real configs to app/build/test-configs so the workflow can run `sing-box check` on them. */
    @Test
    fun writesSampleConfigs() {
        val dir = File("build/test-configs").apply { mkdirs() }
        val proxy = LocalProxy(port = 20808, user = "u", pass = "p")
        val samples = mapOf(
            "vless-reality" to vlessReality,
            "vless-ws-tls" to vlessWs,
            "vmess-ws-tls" to vmessLink,
            "trojan-grpc" to trojan,
            "shadowsocks" to ss,
            "hysteria2" to hy2,
        )
        for ((name, link) in samples) {
            val config = ConfigBuilder.build(LinkParser.parse(link).outbound, proxy)
            // must be valid JSON
            Json.parseToJsonElement(config)
            File(dir, "$name.json").writeText(config)
        }
    }

    // ------------------------------------------------------------ WireGuard

    private val wgConf = """
        [Interface]
        PrivateKey = 4GgxRCm2D0bQmnKYC4EzTrvwXrTV8AdctVB5BoSDYWM=
        Address = 10.8.0.2/32, fd00::2/128
        DNS = 1.1.1.1
        MTU = 1280

        [Peer]
        PublicKey = Zf1Uyq0JU8JrSGEn3+eHmwY4LSvBN6U3HRvB6Y0ElEk=
        PresharedKey = 5RMTv2c9Sk7Pq1mGg1wN4V0xqDk7e6rMiZ3k1b3oH2E=
        AllowedIPs = 0.0.0.0/0, ::/0
        Endpoint = vpn.example.com:51820
        PersistentKeepalive = 25
    """.trimIndent()

    @Test
    fun parsesWireGuardConfig() {
        val p = WireGuardParser.parseConfig(wgConf, "home")
        assertEquals("home", p.name)
        assertEquals("wireguard", p.protocol)
        assertEquals("wireguard", str(p.outbound, "type"))
        val peer = p.outbound["peers"]!!.jsonArray[0].jsonObject
        assertEquals("vpn.example.com", str(peer, "address"))
        assertEquals("51820", str(peer, "port"))
        assertEquals(2, p.outbound["address"]!!.jsonArray.size)
    }

    @Test
    fun parsesWireGuardLink() {
        val link = "wireguard://4GgxRCm2D0bQmnKYC4EzTrvwXrTV8AdctVB5BoSDYWM%3D@1.2.3.4:51820" +
            "?publickey=Zf1Uyq0JU8JrSGEn3%2BeHmwY4LSvBN6U3HRvB6Y0ElEk%3D&address=10.8.0.2%2F32&mtu=1280&reserved=1,2,3#wg-link"
        val p = LinkParser.parse(link)
        assertEquals("wg-link", p.name)
        val peer = p.outbound["peers"]!!.jsonArray[0].jsonObject
        assertEquals(3, peer["reserved"]!!.jsonArray.size)
    }

    @Test
    fun importsWireGuardFileText() {
        val outcome = Importer.fromText(wgConf)
        assertEquals(1, outcome.profiles.size)
        assertEquals(0, outcome.errors.size)
    }

    @Test
    fun multiConfigPutsWireGuardInEndpoints() {
        val servers = listOf(
            EngineServer("s0", LinkParser.parse(vlessReality).outbound),
            EngineServer("s1", WireGuardParser.parseConfig(wgConf).outbound),
        )
        val config = ConfigBuilder.buildMulti(servers, "s1", LocalProxy(20808, "u", "p"), ClashApi(20809, "sec"))
        val root = Json.parseToJsonElement(config).jsonObject
        assertEquals(1, root["endpoints"]!!.jsonArray.size)
        val selector = root["outbounds"]!!.jsonArray.map { it.jsonObject }.first { str(it, "type") == "selector" }
        assertEquals("s1", str(selector, "default"))
        assertEquals(2, selector["outbounds"]!!.jsonArray.size)
        assertTrue(root["experimental"]!!.jsonObject["clash_api"] != null)
    }

    /** The multi-server engine config, for the real `sing-box check` in the workflow. */
    @Test
    fun writesMultiSampleConfigs() {
        val dir = File("build/test-configs").apply { mkdirs() }
        val links = listOf(vlessReality, vlessWs, vmessLink, trojan, ss, hy2)
        val servers = links.mapIndexed { i, l -> EngineServer("s$i", LinkParser.parse(l).outbound) } +
            EngineServer("s${links.size}", WireGuardParser.parseConfig(wgConf).outbound)
        val proxy = LocalProxy(20808, "u", "p")
        val api = ClashApi(20809, "sec")
        File(dir, "multi-all.json").writeText(
            ConfigBuilder.buildMulti(servers, "s0", proxy, api, share = ShareProxy(8282, "vpn", "abcd2345")),
        )
        File(dir, "multi-headless.json").writeText(ConfigBuilder.buildMulti(servers, "s2", proxy, api, withTun = false))
        File(dir, "wireguard-only.json").writeText(ConfigBuilder.buildMulti(servers.takeLast(1), "s6", proxy, api))
    }

    // -------------------------------------------------------------- OpenVPN

    private val ovpn = """
        client
        dev tun
        proto tcp
        remote vpn.example.com 443
        management 127.0.0.1 7505
        auth-user-pass
        <ca>
        -----BEGIN CERTIFICATE-----
        MIIB
        -----END CERTIFICATE-----
        </ca>
    """.trimIndent()

    @Test
    fun parsesOvpnFile() {
        assertTrue(OvpnParser.looksLikeOvpn(ovpn))
        val p = OvpnParser.parse(ovpn, "my-server")
        assertEquals("openvpn", p.protocol)
        assertEquals("openvpn", p.engine)
        assertEquals("tcp", str(p.outbound, "proto"))
        assertEquals("443", str(p.outbound, "server_port"))
        assertEquals("true", str(p.outbound, "needs_auth"))
        val config = str(p.outbound, "config")
        assertTrue(!config.contains("management"))
        assertTrue(!config.contains("dev tun"))
        assertTrue(config.contains("-----BEGIN CERTIFICATE-----"))
    }

    @Test
    fun transportFilterWorks() {
        fun profile(link: String) = Profile("id", "n", "p", outbound = LinkParser.parse(link).outbound)
        val vless = profile(vlessWs)
        val hy = profile(hy2)
        val s = Settings(transport = TransportMode.UDP)
        assertEquals(listOf(hy.id), usableProfiles(listOf(vless, hy), s).map { it.id })
        assertEquals(2, usableProfiles(listOf(vless, hy), Settings()).size)
        assertEquals(0, usableProfiles(listOf(vless), s).size)
    }

    @Test
    fun dnsChoiceFollowsSettings() {
        val base = app.smartvpn.data.Prefs()
        assertEquals("https://1.1.1.1/dns-query", base.dnsAddress())
        assertEquals("tcp://94.140.14.14", base.copy(blockAds = true).dnsAddress())
        assertEquals("tcp://94.140.14.15", base.copy(blockAds = true, blockAdult = true).dnsAddress())
        assertEquals("tcp://1.1.1.2", base.copy(blockMalicious = true).dnsAddress())
        assertEquals("tcp://8.8.8.8", base.copy(customDns = "8.8.8.8", blockAdult = true).dnsAddress())
        assertEquals("https://dns.google/dns-query", base.copy(customDns = "https://dns.google/dns-query").dnsAddress())
        assertTrue(app.smartvpn.data.looksLikeDns("1.1.1.1"))
        assertTrue(app.smartvpn.data.looksLikeDns("tls://dns.example"))
        assertTrue(!app.smartvpn.data.looksLikeDns("hello world"))
    }
}
