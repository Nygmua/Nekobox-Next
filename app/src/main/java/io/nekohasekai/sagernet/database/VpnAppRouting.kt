package io.nekohasekai.sagernet.database

import org.json.JSONObject

internal enum class VpnAppScope {
    ALL, INCLUDE, BYPASS;

    fun includesApp(selected: Boolean): Boolean = when (this) {
        ALL -> true
        INCLUDE -> selected
        BYPASS -> !selected
    }
}

internal data class VpnAppRouting(
    val scope: VpnAppScope = VpnAppScope.ALL,
    val included: Set<String> = emptySet(),
    val bypassed: Set<String> = emptySet(),
) {
    val selected: Set<String>
        get() = when (scope) {
            VpnAppScope.ALL -> emptySet()
            VpnAppScope.INCLUDE -> included
            VpnAppScope.BYPASS -> bypassed
        }

    fun withSelection(packages: Set<String>): VpnAppRouting = when (scope) {
        VpnAppScope.INCLUDE -> copy(included = packages)
        VpnAppScope.BYPASS -> copy(bypassed = packages)
        VpnAppScope.ALL -> this
    }

    fun encode(): String = JSONObject()
        .put("scope", scope.name)
        .put("include", included.sorted().joinToString("\n"))
        .put("bypass", bypassed.sorted().joinToString("\n"))
        .toString()

    fun exportList(): String {
        val header = when (scope) {
            VpnAppScope.ALL -> "all"
            VpnAppScope.INCLUDE -> "false"
            VpnAppScope.BYPASS -> "true"
        }
        return (listOf(header) + selected.sorted()).joinToString("\n")
    }

    fun importList(text: String): VpnAppRouting? {
        val lines = text.trim().lineSequence().iterator()
        val mode = when (lines.next().trim()) {
            "true" -> VpnAppScope.BYPASS
            "false" -> VpnAppScope.INCLUDE
            "all" -> VpnAppScope.ALL
            else -> return null
        }
        val packages = lines.asSequence().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (packages.any { !packageName.matches(it) }) return null
        if (mode == VpnAppScope.ALL && packages.isNotEmpty()) return null
        return copy(scope = mode).withSelection(packages)
    }

    companion object {
        private val packageName = Regex("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)*")
        private fun packages(text: String?) =
            text.orEmpty().lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toSet()

        fun decode(text: String): VpnAppRouting {
            val data = JSONObject(text)
            return VpnAppRouting(VpnAppScope.valueOf(data.getString("scope")),
                packages(data.getString("include")), packages(data.getString("bypass")))
        }

        fun fromLegacy(
            enabled: Boolean?, bypass: Boolean?, individual: String?, initialized: Boolean, legacyMode: String?,
            autoSelect: (bypass: Boolean, legacyFeeds: Boolean) -> Set<String> = { _, _ -> emptySet() },
        ): VpnAppRouting {
            val oldAuto = !initialized && enabled == null && individual.isNullOrBlank() &&
                legacyMode in setOf("AUTO_PROXY", "AUTO_BYPASS")
            val exclude = if (oldAuto) legacyMode == "AUTO_BYPASS" else bypass ?: (legacyMode != "AUTO_PROXY")
            val listMode = if (exclude) VpnAppScope.BYPASS else VpnAppScope.INCLUDE
            val usedList = initialized || individual != null || bypass != null
            val active = enabled ?: when (legacyMode) {
                "OFF" -> false
                "MANUAL", "AUTO_PROXY", "AUTO_BYPASS" -> true
                else -> usedList
            }
            val names = if (active && !initialized && individual.isNullOrBlank() && (oldAuto || exclude)) {
                autoSelect(exclude, oldAuto)
            } else packages(individual)
            val previous = VpnAppRouting(scope = listMode).withSelection(names)
            return if (active) previous else previous.copy(scope = VpnAppScope.ALL)
        }
    }
}

/** The Android builder accepts either an allowlist or a denylist, and an empty builder captures all apps. */
internal data class VpnAppFilter(val scope: VpnAppScope, val packages: Set<String>)

internal fun VpnAppRouting.androidFilter(
    ownPackage: String,
    bypassRoot: Boolean,
    installed: () -> Map<String, Int>,
): VpnAppFilter {
    if (scope == VpnAppScope.INCLUDE) return VpnAppFilter(scope, selected + ownPackage)
    if (!bypassRoot) return VpnAppFilter(scope, selected - ownPackage)

    // FakeTCP needs root outside the VPN. Android enforces the complement by UID.
    val apps = installed()
    val excludedUids = selected.mapNotNullTo(mutableSetOf()) { apps[it] }
    val allowed = apps.filterValues { it != 0 && it !in excludedUids }.keys + ownPackage
    return VpnAppFilter(VpnAppScope.INCLUDE, allowed)
}
