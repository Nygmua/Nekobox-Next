package io.nekohasekai.sagernet.fmt

import okhttp3.HttpUrl
import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.decodeHex

internal fun HttpUrl.option(vararg names: String): String? =
    names.firstNotNullOfOrNull { queryParameter(it) }

internal fun String?.proxyBoolean(): Boolean? = when (this?.trim()?.lowercase()) {
    "1", "true" -> true
    "0", "false" -> false
    else -> null
}

internal fun String.proxyDuration(numericUnit: String): String =
    trim().let { if (it.isNotEmpty() && it.all(Char::isDigit)) "$it$numericUnit" else it }

internal fun String.spkiPins(): List<String> = split(',', '\n').mapNotNull { input ->
    val pin = input.trim().removePrefix("sha256/")
    if (pin.isEmpty()) return@mapNotNull null
    val hex = pin.replace(":", "")
    val hash = if (hex.length == 64 && hex.all { it in '0'..'9' || it.lowercaseChar() in 'a'..'f' }) {
        hex.decodeHex()
    } else {
        pin.decodeBase64()
    }
    require(hash?.size == 32) { "A SHA-256 public key pin must contain 32 bytes" }
    hash.base64()
}

internal fun String.echConfigBase64(): String {
    val payload = trim().removePrefix("-----BEGIN ECH CONFIGS-----")
        .removeSuffix("-----END ECH CONFIGS-----").filterNot(Char::isWhitespace)
    val decoded = payload.decodeBase64()?.takeIf { it.size > 0 } ?: error("Invalid base64 ECH configuration")
    return decoded.base64()
}
