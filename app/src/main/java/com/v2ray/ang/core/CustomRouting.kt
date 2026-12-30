package com.v2ray.ang.core

import com.v2ray.ang.dto.V2rayConfig.RoutingBean.RulesBean

internal object CustomRouting {
    private val ipv4 = Regex("""(?:\d{1,3}\.){3}\d{1,3}""")
    private val ipv6 = Regex("""[a-fA-F0-9:.]+""")
    private val separator = Regex("""[,;\s]+""")

    private fun isIp(rule: String): Boolean {
        if (rule.startsWith("geoip:") || rule.startsWith("ext:geoip") || rule.startsWith("ext-ip:")) return true
        val address = rule.substringBefore('/')
        return ipv4.matches(address) || (address.count { it == ':' } >= 2 && ipv6.matches(address))
    }

    fun rules(raw: String?, tag: String, balancer: String? = null): List<RulesBean> {
        val entries = raw.orEmpty().split(separator).filter { it.isNotBlank() }.distinct()
        val (ips, domains) = entries.partition(::isIp)
        val outbound = tag.takeIf { balancer == null }
        // Xray ANDs different fields of a rule. The input list is a set of alternatives.
        return buildList {
            if (domains.isNotEmpty()) add(RulesBean(domain = domains, outboundTag = outbound, balancerTag = balancer))
            if (ips.isNotEmpty()) add(RulesBean(ip = ips, outboundTag = outbound, balancerTag = balancer))
        }
    }
}
