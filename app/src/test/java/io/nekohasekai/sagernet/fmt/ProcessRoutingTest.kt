package io.nekohasekai.sagernet.fmt

import moe.matsuri.nb4a.*
import moe.matsuri.nb4a.SingBoxOptions.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ProcessRoutingTest {
    @Test
    fun pureMetaSkipsProcessLookupAndUidRulesEnableIt() {
        val options = MyOptions().apply {
            route = RouteOptions().apply { rules = mutableListOf() }
            dns = DNSOptions().apply {
                rules = mutableListOf()
                servers = mutableListOf()
            }
            outbounds = mutableListOf()
        }
        options.addMetaRouting(TAG_PROXY, useHttpProxy = false, useFakeDns = false)
        fun processFlag(metaRouting: Boolean = true, smartFindProcess: Boolean = true): Any? {
            val result = options.asMap()
            enableProcessLookupForRules(result, metaRouting, smartFindProcess)
            return (result["route"] as Map<*, *>)["find_process"]
        }
        assertNotEquals(true, processFlag())
        assertEquals(true, processFlag(smartFindProcess = false))
        assertNotEquals(true, processFlag(metaRouting = false, smartFindProcess = false))
        options.route.rules.add(Rule_DefaultOptions().apply { user_id = listOf(10001) })
        assertEquals(true, processFlag())
        assertEquals(true, processFlag(metaRouting = false, smartFindProcess = false))
    }

    @Test
    fun nestedDnsPackageRuleEnablesLookup() {
        val route = mutableMapOf<String, Any?>()
        val children = listOf(mapOf("package_name" to "example.app"))
        val dns = mapOf("rules" to listOf(mapOf("type" to "logical", "rules" to children)))
        enableProcessLookupForRules(mapOf("route" to route, "dns" to dns), metaRouting = true, smartFindProcess = true)
        assertEquals(true, route["find_process"])
    }
}
