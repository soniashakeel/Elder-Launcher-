package com.elderlauncher.core.runtime

import java.util.Locale

/**
 * Shared log sanitization and launch-overlay formatting helpers.
 * Ensures account tokens, refresh tokens, session secrets, and sensitive environment
 * values never appear in the console drawer, clipboard exports, or logcat/file logs.
 */
object LaunchLogSanitizer {

    const val REDACTED_PLACEHOLDER = "***REDACTED***"

    private val SENSITIVE_CLI_FLAGS = setOf(
        "--accessToken",
        "--refreshToken",
        "--sessionId",
        "--sessionSecret"
    )

    private val SENSITIVE_KV_REGEX = Regex(
        """(?i)(--?(?:access[-_]?token|refresh[-_]?token|session[-_]?secret|session[-_]?id|id[-_]?token|client[-_]?secret|password|api[-_]?key)\s+)(\S+)"""
    )

    private val SENSITIVE_ASSIGN_REGEX = Regex(
        """(?i)("(?:accessToken|access_token|refreshToken|refresh_token|sessionSecret|session_secret|idToken|id_token|clientSecret|client_secret|password|apiKey|api_key)"\s*:\s*")([^"]*)(")"""
    )

    private val SENSITIVE_ENV_REGEX = Regex(
        """(?i)\b([A-Z0-9_]*(?:TOKEN|SECRET|PASSWORD|PASSWD|API_KEY|AUTH)[A-Z0-9_]*)=([^\s"'`,;]+)"""
    )

    private val BEARER_REGEX = Regex(
        """(?i)(Bearer\s+)([A-Za-z0-9\-._~+/]+=*)"""
    )

    /**
     * Returns a copy of [args] safe for console/file logging with `--accessToken` and
     * related credential flags redacted while preserving `"0"` for offline launches.
     */
    fun redactArgs(args: Array<String>): List<String> {
        val out = ArrayList<String>(args.size)
        var maskNext = false
        for (arg in args) {
            if (maskNext) {
                out.add(if (arg == "0") "0" else REDACTED_PLACEHOLDER)
                maskNext = false
            } else {
                out.add(arg)
                if (arg in SENSITIVE_CLI_FLAGS) maskNext = true
            }
        }
        return out
    }

    /**
     * Redacts sensitive tokens, bearer headers, JSON credential fields, and secret
     * environment assignments from arbitrary log text.
     */
    fun redactSensitiveLine(line: String): String {
        if (line.isEmpty()) return line
        var sanitized = redactCliFlags(line)
        sanitized = SENSITIVE_ASSIGN_REGEX.replace(sanitized) { match ->
            val value = match.groupValues[2]
            if (value.isEmpty() || value == "0" || value == REDACTED_PLACEHOLDER) {
                match.value
            } else {
                "${match.groupValues[1]}$REDACTED_PLACEHOLDER${match.groupValues[3]}"
            }
        }
        sanitized = SENSITIVE_ENV_REGEX.replace(sanitized) { match ->
            val value = match.groupValues[2]
            if (value == "0" || value == REDACTED_PLACEHOLDER) {
                match.value
            } else {
                "${match.groupValues[1]}=$REDACTED_PLACEHOLDER"
            }
        }
        sanitized = BEARER_REGEX.replace(sanitized) { match ->
            "${match.groupValues[1]}$REDACTED_PLACEHOLDER"
        }
        return sanitized
    }

    private fun redactCliFlags(input: String): String =
        SENSITIVE_KV_REGEX.replace(input) { match ->
            val value = match.groupValues[2]
            if (value == "0" || value == REDACTED_PLACEHOLDER) {
                match.value
            } else {
                "${match.groupValues[1]}$REDACTED_PLACEHOLDER"
            }
        }

    /**
     * Redacts a single secret string for display without exposing raw contents.
     */
    fun maskSecretValue(value: String): String =
        when {
            value.isBlank() -> ""
            value == "0" -> "0"
            else -> REDACTED_PLACEHOLDER
        }

    /**
     * Summarizes a raw `KEY=VALUE` environment block using keys only for sensitive entries.
     */
    fun sanitizeEnvForLog(rawEnv: String): List<String> =
        rawEnv.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains('=') }
            .map { line -> redactSensitiveLine(line) }
            .toList()

    fun formatMb(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(Locale.ROOT, "%.1f MB", mb)
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return ""
        return if (bytesPerSec >= 1024L * 1024L) {
            String.format(Locale.ROOT, "%.1f MB/s", bytesPerSec / (1024.0 * 1024.0))
        } else {
            String.format(Locale.ROOT, "%d KB/s", (bytesPerSec / 1024L).coerceAtLeast(1L))
        }
    }

    fun formatEta(etaSeconds: Long): String {
        if (etaSeconds < 0L) return ""
        if (etaSeconds == 0L) return "almost done"
        val mins = etaSeconds / 60L
        val secs = etaSeconds % 60L
        return if (mins > 0L) "${mins}m ${secs}s" else "${secs}s"
    }
}
