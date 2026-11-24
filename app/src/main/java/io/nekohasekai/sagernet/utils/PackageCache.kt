package io.nekohasekai.sagernet.utils

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import io.nekohasekai.sagernet.ktx.app
import io.nekohasekai.sagernet.ktx.listenForPackageChanges

import moe.matsuri.nb4a.plugin.Plugins


object PackageCache {

    @Volatile var installedPackages: Map<String, PackageInfo> = emptyMap()
        private set
    @Volatile var installedPluginPackages: Map<String, PackageInfo> = emptyMap()
        private set
    @Volatile var installedApps: Map<String, ApplicationInfo> = emptyMap()
        private set
    @Volatile var packageMap: Map<String, Int> = emptyMap()
        private set
    @Volatile var uidMap: Map<Int, List<String>> = emptyMap()
        private set
    @Volatile private var registered = false

    @Synchronized
    fun register() {
        if (registered) return
        reload()
        app.listenForPackageChanges(false) { reload() }
        registered = true
    }

    @Synchronized
    @SuppressLint("InlinedApi")
    fun reload() {
        val rawPackageInfo = app.packageManager.getInstalledPackages(
            PackageManager.MATCH_UNINSTALLED_PACKAGES
                    or PackageManager.GET_PERMISSIONS
                    or PackageManager.GET_PROVIDERS
                    or PackageManager.GET_META_DATA
        )

        installedPackages = rawPackageInfo.filter {
            if (it.applicationInfo?.flags?.and(ApplicationInfo.FLAG_INSTALLED) != ApplicationInfo.FLAG_INSTALLED) return@filter false
            when (it.packageName) {
                "android" -> true
                else -> it.requestedPermissions?.contains(Manifest.permission.INTERNET) == true
            }
        }.associateBy { it.packageName }

        installedPluginPackages = rawPackageInfo.filter {
            Plugins.isExe(it)
        }.associateBy { it.packageName }

        val installed = app.packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
        installedApps = installed.associateBy { it.packageName }
        packageMap = installed.associate { it.packageName to it.uid }
        uidMap = installed.groupBy({ it.uid }, { it.packageName })
        labelMap.clear()
    }

    operator fun get(uid: Int) = uidMap[uid]
    operator fun get(packageName: String) = packageMap[packageName]

    fun awaitLoadSync() {
        if (!registered) register()
    }

    private val labelMap = mutableMapOf<String, String>()
    @Synchronized
    fun loadLabel(packageName: String): String {
        var label = labelMap[packageName]
        if (label != null) return label
        val info = installedApps[packageName] ?: return packageName
        label = info.loadLabel(app.packageManager).toString()
        labelMap[packageName] = label
        return label
    }

}
