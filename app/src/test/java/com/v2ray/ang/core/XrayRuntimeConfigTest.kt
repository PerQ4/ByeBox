package com.v2ray.ang.core

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.v2ray.ang.dto.V2rayConfig
import com.v2ray.ang.fmt.CustomFmt
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class XrayRuntimeConfigTest {
    private val id = "8977ee71-5881-4add-a0ff-2df599d89833"
    private val legacy = """{"inbounds":[{"protocol":"socks","listen":"127.0.0.1","port":19830}],
        "outbounds":[
        {"protocol":"vless","tag":"provider-1","settings":{"vnext":[{"address":"127.0.0.1","port":443,
            "users":[{"id":"$id","encryption":"none","level":8}]}]},"streamSettings":{"network":"tcp"}},
        {"protocol":"vmess","tag":"vm","settings":{"vnext":[{"address":"127.0.0.1","port":443,
            "users":[{"id":"$id","security":"auto","alterId":0}]}]}},
        {"protocol":"shadowsocks","tag":"ss","settings":{"servers":[{"address":"127.0.0.1","port":443,
            "method":"aes-128-gcm","password":"test"}]}},
        {"protocol":"trojan","tag":"tr","settings":{"servers":[{"address":"127.0.0.1","port":443,"password":"test"}]}},
        {"protocol":"socks","tag":"so","settings":{"servers":[{"address":"127.0.0.1","port":1080,
            "users":[{"user":"example","pass":"test"}]}]}},
        {"protocol":"http","tag":"ht","settings":{"servers":[{"address":"127.0.0.1","port":8080}]}},
        {"protocol":"freedom","tag":"direct"}],
        "dns":{"servers":["localhost"]},"routing":{"rules":[{"type":"field","network":"tcp","outboundTag":"provider-1"}]}}"""

    private fun parse(json: String) = JsonParser.parseString(json).asJsonObject
    private fun settings(root: JsonObject, index: Int) =
        root.getAsJsonArray("outbounds")[index].asJsonObject.getAsJsonObject("settings")

    @Test fun allLegacyOutboundsBecomeFlatWithoutTouchingOtherSections() {
        val original = parse(legacy)
        val root = XrayRuntimeConfig.normalize(original.deepCopy())
        for (index in 0..5) {
            val result = settings(root, index)
            assertFalse(result.has("vnext") || result.has("users") || result.has("servers"))
            assertEquals("127.0.0.1", result["address"].asString)
        }
        assertEquals(id, settings(root, 0)["id"].asString)
        assertEquals(8, settings(root, 0)["level"].asInt)
        assertEquals("auto", settings(root, 1)["security"].asString)
        assertEquals("aes-128-gcm", settings(root, 2)["method"].asString)
        assertEquals("test", settings(root, 3)["password"].asString)
        assertEquals("example", settings(root, 4)["user"].asString)
        assertEquals("test", settings(root, 4)["pass"].asString)
        for (key in listOf("routing", "dns", "inbounds")) assertEquals(original[key], root[key])
        assertEquals(root, XrayRuntimeConfig.normalize(root.deepCopy()))
    }

    @Test fun probeUsesSameFormatWithoutEditingStoredCopy() {
        val original = parse(legacy)
        val probe = parse(requireNotNull(CustomProfile.probeConfig(original)))
        assertEquals(XrayRuntimeConfig.normalize(parse(legacy))["outbounds"], probe["outbounds"])
        assertEquals(parse(legacy), original)
    }

    @Test fun generatedTemplateAndModernImportsKeepCredentials() {
        val typed = Gson().fromJson(legacy, V2rayConfig::class.java)
        val root = parse(XrayRuntimeConfig.generated(typed))
        assertEquals(id, settings(root, 0)["id"].asString)
        assertEquals("none", settings(root, 0)["encryption"].asString)
        val profile = requireNotNull(CustomFmt.parseFull(root.toString()))
        assertEquals(id, profile.password)
        assertEquals("none", profile.method)
        assertEquals("443", profile.serverPort)
        assertEquals("127.0.0.1", profile.server)
    }

    @Test fun vlessPreservesFlowAndOtherTransportFields() {
        val raw = parse(legacy)
        val outbound = raw.getAsJsonArray("outbounds")[0].asJsonObject
        val user = settings(raw, 0).getAsJsonArray("vnext")[0].asJsonObject.getAsJsonArray("users")[0].asJsonObject
        user.addProperty("flow", "xtls-rprx-vision")
        user.addProperty("encryption", "custom-value")
        outbound.add("streamSettings", parse("""{"network":"tcp","security":"reality","realitySettings":{"shortId":"ab"}}"""))
        val before = outbound.deepCopy()
        val result = settings(XrayRuntimeConfig.normalize(raw), 0)
        assertEquals("xtls-rprx-vision", result["flow"].asString)
        assertEquals("custom-value", result["encryption"].asString)
        assertEquals(before["streamSettings"], outbound["streamSettings"])
    }

    @Test fun doesNotSilentlyChooseOneOfMultipleServers() {
        val input = parse(legacy)
        settings(input, 3).getAsJsonArray("servers").add(JsonObject())
        assertThrows(IllegalArgumentException::class.java) { XrayRuntimeConfig.normalize(input) }
    }

    @Test fun legacyProxyChainRetainsNextHopAndSocketSettings() {
        val root = parse(legacy)
        val outbound = root.getAsJsonArray("outbounds")[0].asJsonObject
        outbound.add("proxySettings", parse("""{"tag":"so","transportLayer":true}"""))
        outbound.getAsJsonObject("streamSettings").add("sockopt", parse("""{"tcpFastOpen":true}"""))
        XrayRuntimeConfig.normalize(root)
        assertFalse(outbound.has("proxySettings"))
        val socket = outbound.getAsJsonObject("streamSettings").getAsJsonObject("sockopt")
        assertTrue(socket["tcpFastOpen"].asBoolean)
        assertEquals("so", socket["dialerProxy"].asString)
    }

    @Test fun missingEncryptionUsesTheVlessProtocolDefault() {
        val root = parse(legacy.replace(",\"encryption\":\"none\"", ""))
        assertEquals("none", settings(XrayRuntimeConfig.normalize(root), 0)["encryption"].asString)
    }

    @Test fun realXrayAcceptsConvertedProfilesWhenAvailable() {
        val xray = File("../build/network/xray").canonicalFile
        org.junit.Assume.assumeTrue("Place Xray 26.12.22 in build/network for native checks", xray.canExecute())
        val typed = Gson().fromJson(legacy, V2rayConfig::class.java)
        val android = XrayRuntimeConfig.normalize(parse(legacy))
        val tun = parse(File("src/main/assets/v2ray_config_with_tun.json").readText()).getAsJsonArray("inbounds")[1]
        CustomProfile.configureTun(android, 1500) { tun.asJsonObject }
        val primary = android.getAsJsonArray("outbounds")[0].asJsonObject
        primary.add("streamSettings", parse("""{"network":"tcp","security":"reality","realitySettings":{
            "fingerprint":"chrome","serverName":"example.com","shortId":"ab12",
            "publicKey":"AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8"}}"""))
        primary.add("proxySettings", parse("""{"tag":"so","transportLayer":true}"""))
        val configs = listOf(
            XrayRuntimeConfig.normalize(android).toString(),
            XrayRuntimeConfig.normalize(parse(legacy)).toString(),
            XrayRuntimeConfig.generated(typed),
            requireNotNull(CustomProfile.probeConfig(parse(legacy)))
        )
        val input = File.createTempFile("byebox-test", ".json")
        try {
            for (config in configs) {
                input.writeText(config)
                val proc = ProcessBuilder(xray.path, "run", "-test", "-config", input.path)
                    .redirectErrorStream(true).start()
                val output = proc.inputStream.bufferedReader().use { it.readText() }
                assertEquals(output, 0, proc.waitFor())
            }
        } finally {
            input.delete()
        }
    }
}
