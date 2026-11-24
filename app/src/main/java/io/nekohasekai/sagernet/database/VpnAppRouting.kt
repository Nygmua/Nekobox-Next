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

/** Per-app routing override inside Per-App Proxy. */
internal enum class AppRouteAction {
    /** Enters VPN and follows custom Route rules + Meta auto routing. */
    DEFAULT,
    /** Bypassed directly outside VPN (lowest latency, local network). */
    BYPASS,
    /** Enters VPN and forces traffic through the selected proxy node (after custom Route rules). */
    FORCE_PROXY,
}

internal data class VpnAppRouting(
    val scope: VpnAppScope = VpnAppScope.ALL,
    val included: Set<String> = emptySet(),
    val bypassed: Set<String> = emptySet(),
    val forcedProxy: Set<String> = emptySet(),
) {
    val selected: Set<String>
        get() = when (scope) {
            VpnAppScope.ALL -> emptySet()
            VpnAppScope.INCLUDE -> included
            VpnAppScope.BYPASS -> bypassed
        }

    /** Packages that should bypass Meta direct routing and go straight through the proxy node. */
    val activeForcedProxy: Set<String>
        get() = when (scope) {
            VpnAppScope.ALL -> forcedProxy
            VpnAppScope.BYPASS -> forcedProxy - bypassed
            VpnAppScope.INCLUDE -> forcedProxy.intersect(included)
        }

    /** Packages currently excluded from VPN (only meaningful in ALL/BYPASS smart mode). */
    val activeBypassed: Set<String>
        get() = when (scope) {
            VpnAppScope.BYPASS -> bypassed
            else -> emptySet()
        }

    fun actionFor(packageName: String): AppRouteAction = when (scope) {
        VpnAppScope.INCLUDE -> when {
            packageName !in included -> AppRouteAction.BYPASS
            packageName in forcedProxy -> AppRouteAction.FORCE_PROXY
            else -> AppRouteAction.DEFAULT
        }
        VpnAppScope.BYPASS -> when {
            packageName in bypassed -> AppRouteAction.BYPASS
            packageName in forcedProxy -> AppRouteAction.FORCE_PROXY
            else -> AppRouteAction.DEFAULT
        }
        VpnAppScope.ALL -> when {
            packageName in forcedProxy -> AppRouteAction.FORCE_PROXY
            else -> AppRouteAction.DEFAULT
        }
    }

    fun withAppAction(packages: Set<String>, action: AppRouteAction): VpnAppRouting {
        if (packages.isEmpty()) return this
        return when (scope) {
            VpnAppScope.INCLUDE -> when (action) {
                AppRouteAction.BYPASS -> copy(
                    included = included - packages,
                    forcedProxy = forcedProxy - packages,
                )
                AppRouteAction.DEFAULT -> copy(
                    included = included + packages,
                    forcedProxy = forcedProxy - packages,
                )
                AppRouteAction.FORCE_PROXY -> copy(
                    included = included + packages,
                    forcedProxy = forcedProxy + packages,
                )
            }
            VpnAppScope.ALL, VpnAppScope.BYPASS -> {
                val baseBypassed = if (scope == VpnAppScope.BYPASS) bypassed else emptySet()
                val nextBypassed = when (action) {
                    AppRouteAction.BYPASS -> baseBypassed + packages
                    AppRouteAction.DEFAULT, AppRouteAction.FORCE_PROXY -> baseBypassed - packages
                }
                val nextForced = when (action) {
                    AppRouteAction.FORCE_PROXY -> forcedProxy + packages
                    AppRouteAction.DEFAULT, AppRouteAction.BYPASS -> forcedProxy - packages
                }
                val nextScope = if (nextBypassed.isEmpty()) VpnAppScope.ALL else VpnAppScope.BYPASS
                copy(scope = nextScope, bypassed = nextBypassed, forcedProxy = nextForced)
            }
        }
    }

    fun clearAllOverrides(): VpnAppRouting = when (scope) {
        VpnAppScope.INCLUDE -> copy(included = emptySet(), forcedProxy = emptySet())
        VpnAppScope.ALL, VpnAppScope.BYPASS -> copy(
            scope = VpnAppScope.ALL,
            bypassed = emptySet(),
            forcedProxy = emptySet(),
        )
    }

    fun withSelection(packages: Set<String>): VpnAppRouting = when (scope) {
        VpnAppScope.INCLUDE -> copy(included = packages)
        VpnAppScope.BYPASS -> copy(bypassed = packages, forcedProxy = forcedProxy - packages)
        VpnAppScope.ALL -> this
    }

    fun encode(): String = JSONObject()
        .put("scope", scope.name)
        .put("include", included.sorted().joinToString("\n"))
        .put("bypass", bypassed.sorted().joinToString("\n"))
        .apply {
            if (forcedProxy.isNotEmpty()) {
                put("force_proxy", forcedProxy.sorted().joinToString("\n"))
            }
        }
        .toString()

    fun exportList(): String {
        val header = when (scope) {
            VpnAppScope.ALL -> "all"
            VpnAppScope.INCLUDE -> "false"
            VpnAppScope.BYPASS -> "true"
        }
        val lines = mutableListOf(header)
        lines.addAll(selected.sorted())
        activeForcedProxy.sorted().forEach { lines.add("force:$it") }
        return lines.joinToString("\n")
    }

    fun importList(text: String): VpnAppRouting? {
        val rawLines = text.trim().lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (rawLines.isEmpty()) return null
        val mode = when (rawLines.first()) {
            "true" -> VpnAppScope.BYPASS
            "false" -> VpnAppScope.INCLUDE
            "all" -> VpnAppScope.ALL
            else -> return null
        }
        val regular = mutableSetOf<String>()
        val forced = mutableSetOf<String>()
        for (line in rawLines.drop(1)) {
            if (line.startsWith("force:")) {
                val pkg = line.removePrefix("force:").trim()
                if (!packageName.matches(pkg)) return null
                forced.add(pkg)
            } else {
                if (!packageName.matches(line)) return null
                regular.add(line)
            }
        }
        if (mode == VpnAppScope.ALL && regular.isNotEmpty()) return null
        val base = copy(scope = mode).withSelection(if (mode == VpnAppScope.INCLUDE) regular + forced else regular)
        return base.copy(forcedProxy = if (mode == VpnAppScope.BYPASS) forced - regular else forced)
    }

    companion object {
        private val packageName = Regex("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)*")
        private fun packages(text: String?) =
            text.orEmpty().lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toSet()

        fun decode(text: String): VpnAppRouting {
            val data = JSONObject(text)
            return VpnAppRouting(
                scope = VpnAppScope.valueOf(data.getString("scope")),
                included = packages(data.optString("include")),
                bypassed = packages(data.optString("bypass")),
                forcedProxy = packages(data.optString("force_proxy")),
            )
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
