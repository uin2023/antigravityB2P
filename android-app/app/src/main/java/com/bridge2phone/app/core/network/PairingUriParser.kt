package com.bridge2phone.app.core.network

import android.net.Uri

data class PairingQrPayload(
    val version: Int,
    val host: String,
    val port: Int,
    val code: String,
)

object PairingUriParser {
    fun parse(raw: String): PairingQrPayload? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("bridge2phone://", ignoreCase = true)) return null
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
        if (uri.scheme?.lowercase() != "bridge2phone" || uri.host?.lowercase() != "pair") {
            return null
        }

        val version = uri.getQueryParameter("v")?.toIntOrNull() ?: 1
        val host = uri.getQueryParameter("host")?.trim().orEmpty()
        val port = uri.getQueryParameter("port")?.toIntOrNull() ?: return null
        val code = uri.getQueryParameter("code")?.trim().orEmpty()

        if (version < 1 || host.isEmpty() || code.isEmpty() || port !in 1..65535) {
            return null
        }
        return PairingQrPayload(version, host, port, code)
    }
}
