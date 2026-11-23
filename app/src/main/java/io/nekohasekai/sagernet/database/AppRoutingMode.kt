package io.nekohasekai.sagernet.database

enum class AppRoutingMode {
    META, MANUAL, OFF;

    companion object {
        fun restore(savedMode: String?, legacyManual: Boolean?): AppRoutingMode =
            entries.firstOrNull { it.name == savedMode } ?: when (legacyManual) {
                true -> MANUAL
                false -> OFF
                null -> META
            }
    }
}
