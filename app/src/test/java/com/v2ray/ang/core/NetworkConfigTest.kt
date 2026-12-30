package com.v2ray.ang.core

import com.google.gson.JsonParser
import com.v2ray.ang.dto.OutboundTrafficStat
import com.v2ray.ang.dto.entities.ServerAffiliationInfo
import com.v2ray.ang.enums.RoutingType
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class NetworkConfigTest {
    @get:Rule val folder = TemporaryFolder()
    private fun json(raw: String) = JsonParser.parseString(raw).asJsonObject

    @Test fun automaticProfileRequiresFreshOutboundEvidence() {
        val record = ServerAffiliationInfo(testDelayMillis = 2)
        assertNull(record.recentOutboundDelay(1000L))
        record.outboundCheckedAt = 1000L
        record.outboundDelayMillis = 1200L
        assertEquals(1200L, record.recentOutboundDelay(1001L))
        assertNull(record.recentOutboundDelay(999L))
        assertNull(record.recentOutboundDelay(301001L))
    }

    @Test fun presetNamesLoadTheExpectedAssets() {
        for ((key, expected) in mapOf("BYPASS_LAN_CN_RU" to RoutingType.WHITE_RUSSIA,
            "PROXY_ALL" to RoutingType.GLOBAL, "DIRECT" to RoutingType.DIRECT)) {
            assertEquals(expected, RoutingType.fromIndex(RoutingType.forProfile(key).ordinal))
            val rules = JsonParser.parseString(File("src/main/assets/" + expected.fileName).readText()).asJsonArray
            if (key == "DIRECT") assertEquals("direct", rules.single().asJsonObject["outboundTag"].asString)
        }
    }

    @Test fun domainAndIpAreIndependentAlternatives() {
        val rules = CustomRouting.rules(
            "domain:example.org,2gis.ru;geosite:ru-blocked 192.0.2.0/24\n2001:db8::1 geoip:ru 2gis.ru",
            "proxy", "pool"
        )
        assertEquals(2, rules.size)
        assertEquals(listOf("domain:example.org", "2gis.ru", "geosite:ru-blocked"), rules[0].domain)
        assertNull(rules[0].ip)
        assertNull(rules[1].domain)
        assertEquals(listOf("192.0.2.0/24", "2001:db8::1", "geoip:ru"), rules[1].ip)
        assertTrue(rules.all { it.balancerTag == "pool" && it.outboundTag == null })
    }

    @Test fun externalGroupsAndRegexKeepTheirType() {
        val rules = CustomRouting.rules("regexp:^x.+$ ext:geosite.dat:private ext:geoip.dat:private ::/0", "direct")
        assertEquals(listOf("regexp:^x.+$", "ext:geosite.dat:private"), rules[0].domain)
        assertEquals(listOf("ext:geoip.dat:private", "::/0"), rules[1].ip)
        assertTrue(rules.all { it.outboundTag == "direct" })
        assertTrue(CustomRouting.rules(" , ; ", "proxy").isEmpty())
    }

    @Test fun russiaPresetChecksBlocklistsBeforeRegionalBypass() {
        val rules = JsonParser.parseString(File("src/main/assets/custom_routing_white_russia").readText()).asJsonArray
            .map { it.asJsonObject }
        for ((key, group, region) in listOf(
            Triple("domain", "geosite:ru-blocked", "geosite:category-ru"),
            Triple("ip", "geoip:ru-blocked", "geoip:ru")
        )) {
            fun index(name: String) = rules.indexOfFirst { it.getAsJsonArray(key)?.firstOrNull()?.asString == name }
            val blocked = index(group)
            assertTrue(blocked >= 0 && blocked < index(region))
            assertEquals("proxy", rules[blocked]["outboundTag"].asString)
            assertEquals("direct", rules[index(region)]["outboundTag"].asString)
        }
    }

    @Test fun migrationOnlyRetiresExactBundledCopies() {
        val file = folder.newFile("geoip.dat")
        val digest = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        file.writeText("xyz")
        BundledGeoData.retireCopy(file, 3, digest)
        assertEquals("xyz", file.readText())
        file.writeText("abc")
        BundledGeoData.retireCopy(file, 3, digest)
        assertFalse(file.exists())
        assertEquals("abc", File(file.parentFile, "geoip.dat.bundled.bak").readText())
        BundledGeoData.retireCopy(file, 3, digest)
    }

    @Test fun probeSkipsDirectEvenIfItsTagIsProxy() {
        val root = json("""{"inbounds":[{"protocol":"tun"}],"routing":{"rules":[]},"dns":{},
            "outbounds":[{"tag":"proxy","protocol":"freedom"},{"protocol":"dns"},
            {"tag":"fr","protocol":"vless","proxySettings":{"tag":"bridge"}},
            {"tag":"bridge","protocol":"socks"}]}""")
        val probe = json(requireNotNull(CustomProfile.probeConfig(root)))
        assertEquals(setOf("outbounds", "log"), probe.keySet())
        assertEquals("fr", probe.getAsJsonArray("outbounds")[0].asJsonObject["tag"].asString)
        assertTrue(CustomProfile.proxyTags(probe).contains("bridge"))
        assertEquals("proxy", root.getAsJsonArray("outbounds")[0].asJsonObject["tag"].asString)
        assertNull(CustomProfile.probeConfig(json("""{"outbounds":[{"protocol":"freedom"}]}""")))
    }

    @Test fun countersUseProtocolAndDoNotLoseTagsContainingCommas() {
        val root = json("""{"outbounds":[{"tag":"direct","protocol":"vless"},
            {"tag":"byebox-out-0","protocol":"freedom"},{"tag":"city, eu","protocol":"trojan"},
            {"protocol":"vmess"},{"tag":"garbage","protocol":"blackhole"}]}""")
        CustomProfile.tagAnonymousProxies(root)
        assertEquals(setOf("direct", "city, eu", "byebox-out-1"), CustomProfile.proxyTags(root))
        assertEquals(
            listOf(OutboundTrafficStat("city, eu", "downlink", 2048), OutboundTrafficStat("direct", "uplink", 42)),
            parseTrafficStats("city, eu,downlink,2048;bad;empty,unknown,12;tag,uplink,-1;direct,uplink,42;")
        )
    }

    @Test fun existingTunRetainsItsSettingsAndGetsAndroidMtu() {
        val root = json("""{"inbounds":[{"protocol":"tun","tag":"tun-in","settings":{"MTU":9000,"name":"tun0"}}]}""")
        CustomProfile.configureTun(root, 1400) { error("must reuse existing TUN") }
        val settings = root.getAsJsonArray("inbounds").single().asJsonObject.getAsJsonObject("settings")
        assertEquals(1400, settings["mtu"].asInt)
        assertFalse(settings.has("MTU"))
        assertEquals("tun0", settings["name"].asString)
    }

    @Test fun desktopRoutesCanReachTunWithoutStealingApiOrSocksTag() {
        val root = json("""{"inbounds":[{"protocol":"socks","tag":"socks-in"},{"protocol":"dokodemo-door","tag":"api"}],
            "routing":{"rules":[{"inboundTag":["api"]},{"inboundTag":["socks-in"]}]}}""")
        repeat(2) { CustomProfile.configureTun(root, 1500) { json("""{"protocol":"tun"}""") } }
        assertEquals(listOf("socks-in","api","tun"), root.getAsJsonArray("inbounds").map { it.asJsonObject["tag"].asString })
        val rules = root.getAsJsonObject("routing").getAsJsonArray("rules")
        assertEquals(listOf("api"), rules[0].asJsonObject.getAsJsonArray("inboundTag").map { it.asString })
        assertEquals(listOf("socks-in", "tun"), rules[1].asJsonObject.getAsJsonArray("inboundTag").map { it.asString })
    }

    @Test fun tunUsesMissingTagFromProviderRules() {
        val root = json("""{"routing":{"rules":[{"inboundTag":["api"]},{"inboundTag":["tun-in"]}]}}""")
        CustomProfile.configureTun(root, 1500) { json("""{"protocol":"tun"}""") }
        assertEquals("tun-in", root.getAsJsonArray("inbounds").single().asJsonObject["tag"].asString)
    }
}
