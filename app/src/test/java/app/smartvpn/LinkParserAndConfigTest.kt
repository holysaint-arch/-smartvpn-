package app.smartvpn

import app.smartvpn.core.ConfigBuilder
import app.smartvpn.core.LocalProxy
import app.smartvpn.parse.Importer
import app.smartvpn.parse.LinkParser
import app.smartvpn.parse.ParseException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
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
}
