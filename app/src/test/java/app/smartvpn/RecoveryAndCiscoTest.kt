package app.smartvpn

import app.smartvpn.parse.CiscoParser
import app.smartvpn.parse.Importer
import app.smartvpn.vpn.Backoff
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecoveryAndCiscoTest {
    @Test
    fun backoffGrowsAndStopsAtOneMinute() {
        assertEquals(1_500L, Backoff.delayMs(0))
        assertEquals(listOf(2_000L, 4_000L, 8_000L, 16_000L, 32_000L, 60_000L), (1..6).map { Backoff.delayMs(it) })
        assertEquals(60_000L, Backoff.delayMs(20))
        assertEquals(6, Backoff.MAX_ATTEMPTS)
    }

    @Test
    fun ciscoLinkBecomesAHandoffEntryWithoutSecrets() {
        val r = CiscoParser.parseAll("anyconnect://connect?name=Work&host=vpn.example.com&password=hunter2&token=abc")!!
        assertEquals(1, r.links.size)
        val link = r.links.first()
        assertEquals("cisco", link.engine)
        assertEquals("Work", link.name)
        val text = link.outbound.toString()
        assertTrue(text.contains("vpn.example.com"))
        assertTrue(!text.contains("hunter2") && !text.contains("abc"))
    }

    @Test
    fun ciscoXmlProfileListsEveryHost() {
        val xml = "<AnyConnectProfile><ServerList>" +
            "<HostEntry><HostName>Office</HostName><HostAddress>vpn.office.example</HostAddress></HostEntry>" +
            "<HostEntry><HostName>Lab</HostName><HostAddress>lab.example.org</HostAddress></HostEntry>" +
            "</ServerList></AnyConnectProfile>"
        val r = CiscoParser.parseAll(xml)!!
        assertEquals(listOf("Office", "Lab"), r.links.map { it.name })
    }

    @Test
    fun badCiscoLinkGivesAClearError() {
        val r = CiscoParser.parseAll("anyconnect://connect?name=NoHost")!!
        assertTrue(r.links.isEmpty())
        assertTrue(r.errors.first().contains("no server address"))
    }

    @Test
    fun nonCiscoTextIsLeftToOtherParsers() {
        assertNull(CiscoParser.parseAll("vless://abc@host:443?security=tls#x"))
        val out = Importer.fromText("anyconnect://connect?host=vpn.example.com")
        assertEquals(1, out.profiles.size)
        assertEquals("cisco", out.profiles.first().engine)
    }
}
