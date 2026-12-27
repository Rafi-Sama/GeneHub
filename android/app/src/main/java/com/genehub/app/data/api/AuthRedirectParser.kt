package com.genehub.app.data.api

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

object AuthRedirectParser {
    fun extractSessionToken(setCookieHeaders: List<String>, cookieName: String = ApiConfig.SESSION_COOKIE_NAME): String? {
        val prefix = "$cookieName="
        for (header in setCookieHeaders) {
            val firstPart = header.substringBefore(';').trim()
            if (firstPart.startsWith(prefix)) {
                val value = firstPart.removePrefix(prefix).trim()
                if (value.isNotEmpty() && !value.equals("deleted", ignoreCase = true)) {
                    return value
                }
            }
        }
        return null
    }

    fun parseRedirectQuery(locationHeader: String?): Map<String, String> {
        if (locationHeader.isNullOrBlank()) return emptyMap()
        val query = runCatching { URI(locationHeader).rawQuery }.getOrNull()
            ?: locationHeader.substringAfter('?', missingDelimiterValue = "")
        if (query.isBlank()) return emptyMap()
        return query.split('&')
            .mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) null
                else {
                    val k = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8.name())
                    val v = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8.name())
                    k to v
                }
            }
            .toMap()
    }

    fun friendlyAuthError(params: Map<String, String>): String? {
        val message = params["message"]?.takeIf { it.isNotBlank() }
        val error = params["error"]?.takeIf { it.isNotBlank() }
        return when {
            message != null -> message
            error == "invalid_credentials" -> "Invalid email or password."
            error == "account_locked" -> "Account temporarily locked. Try again later."
            error == "email_exists" -> "An account with this email already exists."
            error == "service_unavailable" -> "Service temporarily unavailable. Please retry."
            error != null -> error.replace('_', ' ').replaceFirstChar { it.uppercase() }
            else -> null
        }
    }
}
