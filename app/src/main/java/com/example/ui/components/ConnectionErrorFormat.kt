package com.example.ui.components

/**
 * Shortens verbose raw socket/IO connection exceptions into concise user-facing messages.
 */
fun compactConnectionError(raw: String, transport: String? = null): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) {
        return if (!transport.isNullOrBlank()) "Failed to connect ($transport)" else "Failed to connect"
    }
    val lower = trimmed.lowercase()
    val looksLikeRawSocket = lower.contains("econnrefused") ||
        lower.contains("isconnected failed") ||
        lower.contains("connection refused") ||
        lower.contains("failed to connect to /") ||
        (lower.contains("after ") && lower.contains("ms:")) ||
        lower.contains("sockettimeoutexception") ||
        lower.contains("connectexception") ||
        lower.contains("no route to host") ||
        lower.contains("enetunreach") ||
        lower.contains("ehostunreach") ||
        lower.contains("unable to connect to ")
    if (looksLikeRawSocket) {
        return if (!transport.isNullOrBlank()) "Failed to connect ($transport)" else "Failed to connect"
    }
    return trimmed
}
