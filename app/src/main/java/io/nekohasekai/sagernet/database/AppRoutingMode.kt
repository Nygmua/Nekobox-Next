package io.nekohasekai.sagernet.database

enum class AppRoutingMode {
    META, MANUAL, OFF, AUTO_PROXY, AUTO_BYPASS;

    val isAutomatic get() = this == AUTO_PROXY || this == AUTO_BYPASS
    val isPerApp get() = this == MANUAL || isAutomatic

    companion object {
        fun restore(savedMode: String?, legacyManual: Boolean?): AppRoutingMode =
            entries.firstOrNull { it.name == savedMode } ?: when (legacyManual) {
                true -> MANUAL
                false -> OFF
                null -> META
            }
    }
}
