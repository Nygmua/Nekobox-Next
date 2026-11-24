package io.nekohasekai.sagernet.fmt

import android.os.Build
import android.widget.Toast
import io.nekohasekai.sagernet.*
import io.nekohasekai.sagernet.bg.VpnService
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.ProxyEntity
import io.nekohasekai.sagernet.database.ProxyEntity.Companion.TYPE_CONFIG
import io.nekohasekai.sagernet.database.SagerDatabase
import io.nekohasekai.sagernet.database.VpnAppRouting
import io.nekohasekai.sagernet.fmt.ConfigBuildResult.IndexEntity
import io.nekohasekai.sagernet.fmt.hysteria.HysteriaBean
import io.nekohasekai.sagernet.fmt.hysteria.buildSingBoxOutboundHysteriaBean
import io.nekohasekai.sagernet.fmt.internal.ChainBean
import io.nekohasekai.sagernet.fmt.mieru.MieruBean
import io.nekohasekai.sagernet.fmt.mieru.buildSingBoxOutboundMieruBean
import io.nekohasekai.sagernet.fmt.naive.NaiveBean
import io.nekohasekai.sagernet.fmt.naive.buildSingBoxOutboundNaiveBean
import io.nekohasekai.sagernet.fmt.shadowsocks.ShadowsocksBean
import io.nekohasekai.sagernet.fmt.shadowsocks.buildSingBoxOutboundShadowsocksBean
import io.nekohasekai.sagernet.fmt.socks.SOCKSBean
import io.nekohasekai.sagernet.fmt.socks.buildSingBoxOutboundSocksBean
import io.nekohasekai.sagernet.fmt.ssh.SSHBean
import io.nekohasekai.sagernet.fmt.ssh.buildSingBoxOutboundSSHBean
import io.nekohasekai.sagernet.fmt.tuic.TuicBean
import io.nekohasekai.sagernet.fmt.tuic.buildSingBoxOutboundTuicBean
import io.nekohasekai.sagernet.fmt.v2ray.StandardV2RayBean
import io.nekohasekai.sagernet.fmt.v2ray.buildSingBoxOutboundStandardV2RayBean
import io.nekohasekai.sagernet.fmt.wireguard.WireGuardBean
import io.nekohasekai.sagernet.fmt.wireguard.buildSingBoxOutboundWireguardBean
import io.nekohasekai.sagernet.ktx.isIpAddress
import io.nekohasekai.sagernet.ktx.mkPort
import io.nekohasekai.sagernet.utils.PackageCache
import moe.matsuri.nb4a.*
import moe.matsuri.nb4a.SingBoxOptions.*
import moe.matsuri.nb4a.plugin.Plugins
import moe.matsuri.nb4a.proxy.anytls.AnyTLSBean
import moe.matsuri.nb4a.proxy.anytls.buildSingBoxOutboundAnyTLSBean
import moe.matsuri.nb4a.proxy.config.ConfigBean
import moe.matsuri.nb4a.proxy.shadowtls.ShadowTLSBean
import moe.matsuri.nb4a.proxy.shadowtls.buildSingBoxOutboundShadowTLSBean
import moe.matsuri.nb4a.utils.JavaUtil.gson
import moe.matsuri.nb4a.utils.Util
import moe.matsuri.nb4a.utils.listByLineOrComma
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject

const val TAG_MIXED = "mixed-in"

internal fun resolveRuleUids(packages: Collection<String>, vpn: Boolean, lookup: (String) -> Int?): List<Int>? {
    if (packages.isEmpty()) return emptyList()
    if (!vpn) return null
    return packages.mapNotNull(lookup).filter { it >= 1000 }.distinct().ifEmpty { null }
}

const val TAG_PROXY = "proxy"
const val TAG_DIRECT = "direct"
const val TAG_BYPASS = "bypass"
const val TAG_BLOCK = "block"

const val LOCALHOST = "127.0.0.1"

internal fun MyOptions.addForceProxyAppRules(
    forceProxyPackages: Collection<String>,
    defaultProxyTag: String,
    isVPN: Boolean,
    useFakeDns: Boolean,
    lookupUid: (String) -> Int? = { PackageCache[it] },
) {
    if (!isVPN || forceProxyPackages.isEmpty()) return
    val uids = resolveRuleUids(forceProxyPackages, vpn = true, lookup = lookupUid)
    if (uids.isNullOrEmpty()) return
    route.find_process = true
    route.rules.add(Rule_DefaultOptions().apply {
        user_id = uids
        outbound = defaultProxyTag
    })
    if (useFakeDns) {
        dns.rules.add(DNSRule_DefaultOptions().apply {
            user_id = uids
            inbound = listOf("tun-in")
            query_type = listOf("A", "AAAA")
            server = "dns-fake"
            disable_cache = true
        })
    }
    dns.rules.add(DNSRule_DefaultOptions().apply {
        user_id = uids
        server = "dns-remote"
    })
}

internal fun MyOptions.addMetaRouting(
    defaultProxyTag: String,
    useHttpProxy: Boolean,
    useFakeDns: Boolean,
    ruleSource: String = "metacubex",
    mode: String = "bypass_cn",
    blockAds: Boolean = false,
) {
    val metaTag = "meta-auto"
    val inboundsWithMeta = if (useHttpProxy) listOf("tun-in", TAG_MIXED) else listOf("tun-in")
    outbounds.add(Outbound_MihomoRoutingOptions().apply {
        type = "mihomo-routing"
        tag = metaTag
        this.proxy = defaultProxyTag
        direct = TAG_BYPASS
        this.rule_source = ruleSource
        this.mode = mode
        this.block_ads = blockAds
    })
    route.rules.add(Rule_DefaultOptions().apply {
        inbound = inboundsWithMeta
        outbound = metaTag
    })
    dns.servers.add(DNSServer_MihomoOptions().apply {
        type = "mihomo-dns"
        tag = "dns-meta"
        direct = "dns-direct"
        remote = "dns-remote"
        routing = metaTag
    })

    if (useFakeDns) {
        dns.servers.add(DNSServer_MihomoOptions().apply {
            type = "mihomo-dns"
            tag = "dns-meta-tun"
            direct = "dns-direct"
            remote = "dns-fake"
            routing = metaTag
        })
        dns.rules.add(DNSRule_DefaultOptions().apply {
            inbound = listOf("tun-in")
            query_type = listOf("A", "AAAA")
            server = "dns-meta-tun"
            disable_cache = true
        })
    }
    dns.rules.add(DNSRule_DefaultOptions().apply {
        inbound = inboundsWithMeta
        server = "dns-meta"
    })
}

private val processRuleFields = setOf(
    "user", "user_id", "package_name", "package_name_regex",
    "process_name", "process_path", "process_path_regex",
)

// Inspect the effective rules after custom JSON has been merged.
internal fun enableProcessLookupForRules(
    config: Map<*, *>,
    metaRouting: Boolean = false,
    smartFindProcess: Boolean = true,
) {
    @Suppress("UNCHECKED_CAST")
    val route = config["route"] as? MutableMap<String, Any?> ?: return
    if (route["find_process"] == true) return
    val dns = config["dns"] as? Map<*, *>
    if ((metaRouting && !smartFindProcess) || rulesNeedProcess(route["rules"]) ||
        rulesNeedProcess(dns?.get("rules")) || rulesNeedProcess(route["rule_set"])
    ) {
        route["find_process"] = true
    }
}

private fun rulesNeedProcess(rules: Any?): Boolean = (rules as? List<*>)?.any { entry ->
    val rule = entry as? Map<*, *> ?: return@any false
    rule.any { (field, value) ->
        field in processRuleFields && when (value) {
            is Collection<*> -> value.isNotEmpty()
            is String -> value.isNotBlank()
            else -> value != null
        }
    } || rulesNeedProcess(rule["rules"])
} == true

internal fun sanitizeFullConfigForTest(raw: String): String = runCatching {
    val root = JSONObject(raw)
    root.put("inbounds", JSONArray())
    root.optJSONObject("experimental")?.let { exp ->
        exp.remove("clash_api")
        exp.remove("cache_file")
    }
    root.optJSONObject("route")?.let { route ->
        route.remove("rules")
        val tags = mutableSetOf<String>()
        collectDnsRuleSetTags(root.optJSONObject("dns")?.optJSONArray("rules"), tags)
        val ruleSets = route.remove("rule_set") as? JSONArray
        val retained = JSONArray()
        if (ruleSets != null) {
            for (i in 0 until ruleSets.length()) {
                val ruleSet = ruleSets.optJSONObject(i) ?: continue
                if (ruleSet.optString("tag") in tags) retained.put(ruleSet)
            }
        }
        if (retained.length() > 0) route.put("rule_set", retained)
    }
    root.toString()
}.getOrDefault(raw)

private fun collectDnsRuleSetTags(rules: JSONArray?, tags: MutableSet<String>) {
    if (rules == null) return
    for (i in 0 until rules.length()) {
        val rule = rules.optJSONObject(i) ?: continue
        for ((key, prefix) in listOf("rule_set" to "", "geosite" to "geosite:", "geoip" to "geoip:", "source_geoip" to "geoip:")) {
            val references = when (val value = rule.opt(key)) {
                is String -> listOf(value)
                is JSONArray -> (0 until value.length()).mapNotNull { value.opt(it) as? String }
                else -> emptyList()
            }
            if (prefix.isEmpty()) {
                tags.addAll(references)
            } else {
                references.mapTo(tags) { prefix + it.trim().lowercase() }
            }
        }
        collectDnsRuleSetTags(rule.optJSONArray("rules"), tags)
    }
}

class ConfigBuildResult(
    var config: String,
    var externalIndex: List<IndexEntity>,
    var mainEntId: Long,
    var trafficMap: Map<String, List<ProxyEntity>>,
    var profileTagMap: Map<Long, String>,
    val selectorGroupId: Long,
) {
    data class IndexEntity(var chain: LinkedHashMap<Int, ProxyEntity>)
}

internal fun buildConfig(
    proxy: ProxyEntity,
    forTest: Boolean = false,
    forExport: Boolean = false,
    metaAutoRouting: Boolean? = null,
    vpnAppRouting: VpnAppRouting? = null,
    metaRuleSource: String? = null,
    metaRoutingMode: String? = null,
    metaBlockAds: Boolean? = null,
): ConfigBuildResult {

    if (proxy.type == TYPE_CONFIG) {
        val bean = proxy.requireBean() as ConfigBean
        if (bean.type == 0) {
            val rawConfig = if (forTest) sanitizeFullConfigForTest(bean.config) else bean.config
            return ConfigBuildResult(
                rawConfig,
                listOf(),
                proxy.id, //
                mapOf(TAG_PROXY to listOf(proxy)), //
                mapOf(proxy.id to TAG_PROXY), //
                -1L
            )
        }
    }

    val trafficMap = HashMap<String, List<ProxyEntity>>()
    val tagMap = HashMap<Long, String>()
    val globalOutbounds = HashMap<Long, String>()
    val selectorNames = ArrayList<String>()
    val group = SagerDatabase.groupDao.getById(proxy.groupId)

    fun ProxyEntity.resolveChainInternal(): MutableList<ProxyEntity> {
        val bean = requireBean()
        if (bean is ChainBean) {
            val beans = SagerDatabase.proxyDao.getEntities(bean.proxies)
            val beansMap = beans.associateBy { it.id }
            val beanList = ArrayList<ProxyEntity>()
            for (proxyId in bean.proxies) {
                val item = beansMap[proxyId] ?: continue
                beanList.addAll(item.resolveChainInternal())
            }
            return beanList.asReversed()
        }
        return mutableListOf(this)
    }

    fun selectorName(name_: String): String {
        var name = name_
        var count = 0
        while (selectorNames.contains(name)) {
            count++
            name = "$name_-$count"
        }
        selectorNames.add(name)
        return name
    }

    fun ProxyEntity.resolveChain(): MutableList<ProxyEntity> {
        val thisGroup = SagerDatabase.groupDao.getById(groupId)
        val frontProxy = thisGroup?.frontProxy?.let { SagerDatabase.proxyDao.getById(it) }
        val landingProxy = thisGroup?.landingProxy?.let { SagerDatabase.proxyDao.getById(it) }
        val list = resolveChainInternal()
        if (frontProxy != null) {
            list.add(frontProxy)
        }
        if (landingProxy != null) {
            list.add(0, landingProxy)
        }
        return list
    }

    val extraRules = if (forTest) listOf() else SagerDatabase.rulesDao.enabledRules()
    val extraProxies =
        if (forTest) mapOf() else SagerDatabase.proxyDao.getEntities(extraRules.mapNotNull { rule ->
            rule.outbound.takeIf { it > 0 && it != proxy.id }
        }.toHashSet().toList()).associateBy { it.id }
    val buildSelector = !forTest && group?.isSelector == true && !forExport
    val userDNSRuleList = mutableListOf<DNSRule_DefaultOptions>()
    val domainListDNSDirectForce = mutableListOf<String>()
    val bypassDNSBeans = hashSetOf<AbstractBean>()
    val isVPN = DataStore.serviceMode == Key.MODE_VPN
    val useMetaRouting = isVPN && !forTest && !forExport && (metaAutoRouting ?: DataStore.metaAutoRouting)
    val bind = if (!forTest && DataStore.allowAccess) "0.0.0.0" else LOCALHOST
    val remoteDns = DataStore.remoteDns.split("\n")
        .mapNotNull { dns -> dns.trim().takeIf { it.isNotBlank() && !it.startsWith("#") } }
    val directDNS = DataStore.directDns.split("\n")
        .mapNotNull { dns -> dns.trim().takeIf { it.isNotBlank() && !it.startsWith("#") } }
    val enableDnsRouting = DataStore.enableDnsRouting
    val useFakeDns = DataStore.enableFakeDns && !forTest
    val needSniff = DataStore.trafficSniffing > 0
    val needSniffOverride = DataStore.trafficSniffing == 2
    val externalIndexMap = ArrayList<IndexEntity>()
    val ipv6Mode = if (forTest) IPv6Mode.ENABLE else DataStore.ipv6Mode

    fun genDomainStrategy(noAsIs: Boolean): String {
        return when {
            !noAsIs -> ""
            ipv6Mode == IPv6Mode.DISABLE -> "ipv4_only"
            ipv6Mode == IPv6Mode.PREFER -> "prefer_ipv6"
            ipv6Mode == IPv6Mode.ONLY -> "ipv6_only"
            else -> "prefer_ipv4"
        }
    }

    return MyOptions().apply {
        if (!forTest && DataStore.enableClashAPI) experimental = ExperimentalOptions().apply {
            clash_api = ClashAPIOptions().apply {
                external_controller = "127.0.0.1:9090"
                external_ui = "../files/yacd"
            }
        }

        log = LogOptions().apply {
            level = when (DataStore.logLevel) {
                0 -> "panic"
                1 -> "warn"
                2 -> "info"
                3 -> "debug"
                4 -> "trace"
                else -> "info"
            }
        }

        dns = DNSOptions().apply {
            servers = mutableListOf()
            rules = mutableListOf()
            independent_cache = true
        }

        fun autoDnsDomainStrategy(s: String): String? {
            if (s.isNotEmpty()) {
                return s
            }
            return when (ipv6Mode) {
                IPv6Mode.DISABLE -> "ipv4_only"
                IPv6Mode.ENABLE -> "prefer_ipv4"
                IPv6Mode.PREFER -> "prefer_ipv6"
                IPv6Mode.ONLY -> "ipv6_only"
                else -> null
            }
        }

        inbounds = mutableListOf()

        if (!forTest) {
            if (isVPN) inbounds.add(Inbound_TunOptions().apply {
                type = "tun"
                tag = "tun-in"
                stack = when (DataStore.tunImplementation) {
                    TunImplementation.GVISOR -> "gvisor"
                    TunImplementation.SYSTEM -> "system"
                    else -> "mixed"
                }
                endpoint_independent_nat = true
                mtu = DataStore.mtu
                domain_strategy = genDomainStrategy(DataStore.resolveDestination)
                sniff = useMetaRouting || needSniff
                sniff_override_destination = needSniffOverride
                inet4_address = listOf(VpnService.PRIVATE_VLAN4_CLIENT + "/28")
                if (ipv6Mode != IPv6Mode.DISABLE) {
                    inet6_address = listOf(VpnService.PRIVATE_VLAN6_CLIENT + "/126")
                }
            })
            inbounds.add(Inbound_MixedOptions().apply {
                type = "mixed"
                tag = TAG_MIXED
                listen = bind
                listen_port = DataStore.mixedPort
                domain_strategy = genDomainStrategy(DataStore.resolveDestination)
                sniff = needSniff
                sniff_override_destination = needSniffOverride
            })
        }

        outbounds = mutableListOf()

        // init routing object
        route = RouteOptions().apply {
            auto_detect_interface = true
            rules = mutableListOf()
            rule_set = mutableListOf()
        }

        // returns outbound tag
        fun buildChain(
            chainId: Long, entity: ProxyEntity
        ): String {
            val profileList = entity.resolveChain()
            val chainTrafficSet = HashSet<ProxyEntity>().apply {
                plusAssign(profileList)
                add(entity)
            }

            var currentOutbound: SingBoxOption
            lateinit var pastOutbound: SingBoxOption
            lateinit var pastInboundTag: String
            var pastEntity: ProxyEntity? = null
            val externalChainMap = LinkedHashMap<Int, ProxyEntity>()
            externalIndexMap.add(IndexEntity(externalChainMap))
            val chainOutbounds = ArrayList<SingBoxOption>()

            // chainTagOut: v2ray outbound tag for this chain
            var chainTagOut = ""
            val chainTag = "c-$chainId"
            var muxApplied = false

            val defaultServerDomainStrategy =
                autoDnsDomainStrategy(SingBoxOptionsUtil.domainStrategy("server")) ?: ""

            profileList.forEachIndexed { index, proxyEntity ->
                val bean = proxyEntity.requireBean()

                // tagOut: v2ray outbound tag for a profile
                // profile2 (in) (global)   tag g-(id)
                // profile1                 tag (chainTag)-(id)
                // profile0 (out)           tag (chainTag)-(id) / single: "proxy"
                var tagOut = "$chainTag-${proxyEntity.id}"

                // needGlobal: can only contain one?
                var needGlobal = false

                // first profile set as global
                if (index == profileList.lastIndex) {
                    needGlobal = true
                    tagOut = "g-" + proxyEntity.id
                    bypassDNSBeans += proxyEntity.requireBean()
                }

                // last profile set as "proxy"
                if (chainId == 0L && index == 0) {
                    tagOut = TAG_PROXY
                }

                // selector human readable name
                if (buildSelector && index == 0) {
                    tagOut = selectorName(bean.displayName())
                }


                // chain rules
                if (index > 0) {
                    // chain route/proxy rules
                    if (pastEntity!!.needExternal()) {
                        route.rules.add(Rule_DefaultOptions().apply {
                            inbound = listOf(pastInboundTag)
                            outbound = tagOut
                        })
                    } else {
                        pastOutbound._hack_config_map["detour"] = tagOut
                    }
                } else {
                    // index == 0 means last profile in chain / not chain
                    chainTagOut = tagOut
                }

                // now tagOut is determined
                if (needGlobal) {
                    globalOutbounds[proxyEntity.id]?.let {
                        if (index == 0) chainTagOut = it // single, duplicate chain
                        return@forEachIndexed
                    }
                    globalOutbounds[proxyEntity.id] = tagOut
                }

                if (proxyEntity.needExternal()) { // externel outbound
                    val localPort = mkPort()
                    externalChainMap[localPort] = proxyEntity
                    currentOutbound = Outbound_SocksOptions().apply {
                        type = "socks"
                        server = LOCALHOST
                        server_port = localPort
                    }
                } else {
                    // internal outbound

                    currentOutbound = when (bean) {
                        is ConfigBean -> CustomSingBoxOption(bean.config)

                        is ShadowTLSBean -> // before StandardV2RayBean
                            buildSingBoxOutboundShadowTLSBean(bean)

                        is StandardV2RayBean -> // http/trojan/vmess/vless
                            buildSingBoxOutboundStandardV2RayBean(bean)

                        is HysteriaBean ->
                            buildSingBoxOutboundHysteriaBean(bean)

                        is TuicBean ->
                            buildSingBoxOutboundTuicBean(bean)

                        is MieruBean ->
                            buildSingBoxOutboundMieruBean(bean)

                        is NaiveBean ->
                            buildSingBoxOutboundNaiveBean(bean)

                        is SOCKSBean ->
                            buildSingBoxOutboundSocksBean(bean)

                        is ShadowsocksBean ->
                            buildSingBoxOutboundShadowsocksBean(bean)

                        is WireGuardBean ->
                            buildSingBoxOutboundWireguardBean(bean)

                        is SSHBean ->
                            buildSingBoxOutboundSSHBean(bean)

                        is AnyTLSBean ->
                            buildSingBoxOutboundAnyTLSBean(bean)

                        else -> throw IllegalStateException("can't reach")
                    }

                    // internal mux
                    if (!muxApplied) {
                        val muxObj = proxyEntity.singMux()
                        if (muxObj != null && muxObj.enabled) {
                            muxApplied = true
                            currentOutbound._hack_config_map["multiplex"] = muxObj.asMap()
                        }
                    }
                }

                // internal & external
                currentOutbound.apply {
                    // udp over tcp
                    try {
                        val sUoT = bean.javaClass.getField("sUoT").get(bean)
                        if (sUoT is Boolean && sUoT) {
                            _hack_config_map["udp_over_tcp"] = true
                        }
                    } catch (_: Exception) {
                    }

                    // domain_strategy
                    pastEntity?.requireBean()?.apply {
                        // don't loopback
                        if (defaultServerDomainStrategy != "" && serverAddress.isNotBlank() && !serverAddress.isIpAddress()) {
                            domainListDNSDirectForce.add("full:$serverAddress")
                        }
                    }
                    _hack_config_map["domain_strategy"] =
                        if (forTest) "" else defaultServerDomainStrategy

                    _hack_config_map["tag"] = tagOut

                    _hack_custom_config = bean.customOutboundJson
                }

                // External proxy need a dokodemo-door inbound to forward the traffic
                // For external proxy software, their traffic must goes to v2ray-core to use protected fd.
                bean.finalAddress = bean.serverAddress
                bean.finalPort = bean.serverPort
                if (bean.canMapping() && proxyEntity.needExternal()) {
                    // With ss protect, don't use mapping
                    var needExternal = true
                    if (index == profileList.lastIndex) {
                        val pluginId = when (bean) {
                            is HysteriaBean -> if (bean.protocolVersion == 1) "hysteria-plugin" else "hysteria2-plugin"
                            else -> ""
                        }
                        if (Plugins.isUsingMatsuriExe(pluginId)) {
                            needExternal = false
                        } else if (Plugins.getPluginExternal(pluginId) != null) {
                            throw Exception("You are using an unsupported $pluginId, please download the correct plugin.")
                        }
                    }
                    if (needExternal) {
                        val mappingPort = mkPort()
                        bean.finalAddress = LOCALHOST
                        bean.finalPort = mappingPort

                        inbounds.add(Inbound_DirectOptions().apply {
                            type = "direct"
                            listen = LOCALHOST
                            listen_port = mappingPort
                            tag = "$chainTag-mapping-${proxyEntity.id}"

                            override_address = bean.serverAddress
                            override_port = bean.serverPort

                            pastInboundTag = tag

                            // no chain rule and not outbound, so need to set to direct
                            if (index == profileList.lastIndex) {
                                route.rules.add(Rule_DefaultOptions().apply {
                                    inbound = listOf(tag)
                                    outbound = TAG_DIRECT
                                })
                            }
                        })
                    }
                }

                outbounds.add(currentOutbound)
                chainOutbounds.add(currentOutbound)
                pastOutbound = currentOutbound
                pastEntity = proxyEntity
            }

            trafficMap[chainTagOut] = chainTrafficSet.toList()
            return chainTagOut
        }

        // build outbounds
        val defaultProxyTag = if (buildSelector) {
            val list = group.id.let { SagerDatabase.proxyDao.getByGroup(it) }
            list.forEach {
                tagMap[it.id] = buildChain(it.id, it)
            }
            outbounds.add(0, Outbound_SelectorOptions().apply {
                type = "selector"
                tag = TAG_PROXY
                default_ = tagMap[proxy.id]
                outbounds = tagMap.values.toList()
            })
            TAG_PROXY
        } else {
            buildChain(0, proxy)
        }
        // build outbounds from route item
        extraProxies.forEach { (key, p) ->
            tagMap[key] = buildChain(key, p)
        }

        // apply user rules
        for (rule in extraRules) {
            if (rule.packages.isNotEmpty()) {
                PackageCache.awaitLoadSync()
            }
            val uidList = resolveRuleUids(rule.packages, isVPN) { PackageCache[it] } ?: continue
            val ruleSets = mutableListOf<RuleSet>()

            val ruleObj = Rule_DefaultOptions().apply {
                if (uidList.isNotEmpty()) {
                    user_id = uidList
                }
                var domainList: List<String>? = null
                if (rule.domains.isNotBlank()) {
                    domainList = rule.domains.listByLineOrComma()
                    makeSingBoxRule(domainList, false)
                }
                if (rule.ip.isNotBlank()) {
                    makeSingBoxRule(rule.ip.listByLineOrComma(), true)
                }

                if (rule_set != null) generateRuleSet(rule_set, ruleSets)

                if (rule.port.isNotBlank()) {
                    port = mutableListOf<Int>()
                    port_range = mutableListOf<String>()
                    rule.port.listByLineOrComma().map {
                        if (it.contains(":")) {
                            port_range.add(it)
                        } else {
                            it.toIntOrNull()?.apply { port.add(this) }
                        }
                    }
                }
                if (rule.sourcePort.isNotBlank()) {
                    source_port = mutableListOf<Int>()
                    source_port_range = mutableListOf<String>()
                    rule.sourcePort.listByLineOrComma().map {
                        if (it.contains(":")) {
                            source_port_range.add(it)
                        } else {
                            it.toIntOrNull()?.apply { source_port.add(this) }
                        }
                    }
                }
                if (rule.network.isNotBlank()) {
                    network = listOf(rule.network)
                }
                if (rule.source.isNotBlank()) {
                    source_ip_cidr = rule.source.listByLineOrComma()
                }
                if (rule.protocol.isNotBlank()) {
                    protocol = rule.protocol.listByLineOrComma()
                }

                fun makeDnsRuleObj(): DNSRule_DefaultOptions {
                    return DNSRule_DefaultOptions().apply {
                        if (uidList.isNotEmpty()) user_id = uidList
                        domainList?.let { makeSingBoxRule(it) }
                    }
                }

                when (rule.outbound) {
                    -1L -> {
                        userDNSRuleList += makeDnsRuleObj().apply { server = "dns-direct" }
                    }

                    0L -> {
                        if (useFakeDns) userDNSRuleList += makeDnsRuleObj().apply {
                            server = "dns-fake"
                            query_type = listOf("A", "AAAA")
                            inbound = listOf("tun-in")
                        }
                        userDNSRuleList += makeDnsRuleObj().apply {
                            server = "dns-remote"
                        }
                    }

                    -2L -> {
                        userDNSRuleList += makeDnsRuleObj().apply {
                            server = "dns-block"
                            disable_cache = true
                        }
                    }
                }

                outbound = when (val outId = rule.outbound) {
                    0L -> TAG_PROXY
                    -1L -> TAG_BYPASS
                    -2L -> TAG_BLOCK
                    else -> if (outId == proxy.id) TAG_PROXY else tagMap[outId] ?: ""
                }

                _hack_custom_config = rule.config
            }

            if (!ruleObj.checkEmpty()) {
                if (ruleObj.outbound.isNullOrBlank()) {
                    Toast.makeText(
                        SagerNet.application,
                        "Warning: " + rule.displayName() + ": A non-existent outbound was specified.",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    // block 改用新的写法
                    if (ruleObj.outbound == TAG_BLOCK) {
                        ruleObj.outbound = null
                        ruleObj.action = "reject"
                    }
                    route.rules.add(ruleObj)
                    route.rule_set.addAll(ruleSets)
                }
            }
        }

        // 对 rule_set tag 去重
        if (route.rule_set != null) {
            route.rule_set = route.rule_set.distinctBy { it.tag }
        }

        for (freedom in arrayOf(TAG_DIRECT, TAG_BYPASS)) outbounds.add(Outbound().apply {
            tag = freedom
            type = "direct"
        })

        // Bypass Lookup for the first profile
        bypassDNSBeans.forEach {
            var serverAddr = it.serverAddress.orEmpty().trim()

            if (it is ConfigBean && it.config.isNotBlank()) {
                runCatching {
                    val obj = org.json.JSONObject(it.config)
                    val extracted = obj.optString("server").ifBlank {
                        when (obj.optString("type")) {
                            "mihomo" -> obj.optJSONObject("proxy")?.let { p ->
                                p.optString("server").ifBlank { p.optString("endpoint") }
                            }.orEmpty()
                            "wireguard" -> obj.optJSONArray("peers")?.optJSONObject(0)
                                ?.optString("address").orEmpty()
                            "xray" -> {
                                val settings = obj.optJSONObject("outbound")?.optJSONObject("settings")
                                val node = settings?.optJSONArray("vnext")?.optJSONObject(0)
                                    ?: settings?.optJSONArray("servers")?.optJSONObject(0)
                                    ?: settings
                                node?.optString("address").orEmpty()
                            }
                            else -> ""
                        }
                    }
                    if (extracted.isNotBlank()) {
                        serverAddr = extracted.trim()
                    }
                }
            }

            if (serverAddr.isNotBlank() && !serverAddr.isIpAddress()) {
                domainListDNSDirectForce.add("full:${serverAddr}")
            }
        }

        remoteDns.forEach {
            var address = it
            if (address.contains("://")) {
                address = address.substringAfter("://")
            }
            "https://$address".toHttpUrlOrNull()?.apply {
                if (!host.isIpAddress()) {
                    domainListDNSDirectForce.add("full:$host")
                }
            }
        }

        dns.servers.add(DNSServerOptions().apply {
            address = "rcode://success"
            tag = "dns-block"
        })

        dns.servers.add(DNSServerOptions().apply {
            address = "local"
            tag = "dns-local"
            detour = TAG_DIRECT
        })

        val effectiveDirectDns = directDNS.firstOrNull()
        if (effectiveDirectDns != null) {
            dns.servers.add(DNSServerOptions().apply {
                address = effectiveDirectDns
                tag = "dns-direct"
                detour = TAG_DIRECT
                address_resolver = "dns-local"
                strategy = autoDnsDomainStrategy(SingBoxOptionsUtil.domainStrategy(tag))
            })
        } else if (!forTest) {
            throw Exception("No direct DNS, check your settings!")
        }

        val effectiveRemoteDns = remoteDns.firstOrNull()
        if (effectiveRemoteDns != null) {
            dns.servers.add(DNSServerOptions().apply {
                address = effectiveRemoteDns
                tag = "dns-remote"
                detour = defaultProxyTag
                address_resolver = if (effectiveDirectDns != null) "dns-direct" else "dns-local"
                strategy = autoDnsDomainStrategy(SingBoxOptionsUtil.domainStrategy(tag))
            })
        } else if (!forTest) {
            throw Exception("No remote DNS, check your settings!")
        }

        dns.final_ = when {
            effectiveRemoteDns != null -> "dns-remote"
            effectiveDirectDns != null -> "dns-direct"
            else -> "dns-local"
        }

        // dns object user rules
        if (enableDnsRouting) {
            userDNSRuleList.forEach {
                if (!it.checkEmpty()) dns.rules.add(it)
            }
        }

        if (forTest) {
            dns.rules = mutableListOf()
            if (domainListDNSDirectForce.isNotEmpty()) {
                dns.rules.add(DNSRule_DefaultOptions().apply {
                    makeSingBoxRule(domainListDNSDirectForce.toHashSet().toList())
                    server = if (effectiveDirectDns != null) "dns-direct" else "dns-local"
                })
            }
        } else {
            // built-in DNS rules
            route.rules.add(0, Rule_DefaultOptions().apply {
                protocol = listOf("dns")
                action = "hijack-dns"
            })
            route.rules.add(0, Rule_DefaultOptions().apply {
                port = listOf(53)
                action = "hijack-dns"
            })
            if (DataStore.bypassLanInCore) {
                route.rules.add(Rule_DefaultOptions().apply {
                    outbound = TAG_BYPASS
                    ip_is_private = true
                })
            }
            // block mcast
            route.rules.add(Rule_DefaultOptions().apply {
                ip_cidr = listOf("224.0.0.0/3", "ff00::/8")
                source_ip_cidr = listOf("224.0.0.0/3", "ff00::/8")
                action = "reject"
            })
            // FakeDNS obj
            if (useFakeDns) {
                dns.fakeip = DNSFakeIPOptions().apply {
                    enabled = true
                    if (ipv6Mode != IPv6Mode.ONLY) {
                        inet4_range = "198.18.0.0/15"
                    }
                    if (ipv6Mode != IPv6Mode.DISABLE) {
                        inet6_range = VpnService.FAKEDNS_VLAN6_RANGE
                    }
                }
                dns.servers.add(DNSServerOptions().apply {
                    address = "fakeip"
                    tag = "dns-fake"
                })
                if (!useMetaRouting) {
                    dns.rules.add(DNSRule_DefaultOptions().apply {
                        inbound = listOf("tun-in")
                        query_type = listOf("A", "AAAA")
                        server = "dns-fake"
                        disable_cache = true
                    })
                }
            }
            // avoid loopback
            dns.rules.add(0, DNSRule_DefaultOptions().apply {
                outbound = mutableListOf("any")
                server = "dns-direct"
            })
            // force bypass (always top DNS rule)
            if (domainListDNSDirectForce.isNotEmpty()) {
                dns.rules.add(0, DNSRule_DefaultOptions().apply {
                    makeSingBoxRule(domainListDNSDirectForce.toHashSet().toList())
                    server = "dns-direct"
                })
            }
        }

        dns.strategy = autoDnsDomainStrategy(
            SingBoxOptionsUtil.domainStrategy(if (forTest) "dns-direct" else "dns-remote")
        )
        if (!forTest && !forExport && isVPN) {
            val activeForced = (vpnAppRouting ?: DataStore.vpnAppRouting).activeForcedProxy
            if (activeForced.isNotEmpty()) {
                PackageCache.awaitLoadSync()
                addForceProxyAppRules(activeForced, defaultProxyTag, isVPN = true, useFakeDns = useFakeDns)
            }
        }
        if (useMetaRouting) {
            val useHttpProxy = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && DataStore.appendHttpProxy
            addMetaRouting(
                defaultProxyTag = defaultProxyTag,
                useHttpProxy = useHttpProxy,
                useFakeDns = useFakeDns,
                ruleSource = metaRuleSource ?: DataStore.metaRuleSource,
                mode = metaRoutingMode ?: DataStore.metaRoutingMode,
                blockAds = metaBlockAds ?: DataStore.metaBlockAds,
            )
        }
        if (!forTest) _hack_custom_config = DataStore.globalCustomConfig
    }.let {
        val configMap = it.asMap()
        Util.mergeJSON(configMap, proxy.requireBean().customConfigJson)
        if (isVPN && !forTest) {
            enableProcessLookupForRules(configMap, useMetaRouting, DataStore.powerSmartFindProcess)
        }
        ConfigBuildResult(
            gson.toJson(configMap),
            externalIndexMap,
            proxy.id,
            trafficMap,
            tagMap,
            if (buildSelector) group.id else -1L
        )
    }

}
