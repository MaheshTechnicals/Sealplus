package com.junkfood.seal.ui.page.settings.network

import android.net.Uri

data class Cookie(
    val domain: String = "",
    val name: String = "",
    val value: String = "",
    val includeSubdomains: Boolean = false,
    val path: String = "/",
    val secure: Boolean = true,
    val expiry: Long = 0L,
    val isHttpOnly: Boolean = false,
) {
    constructor(
        url: String,
        name: String,
        value: String,
    ) : this(domain = url.toDomain(), name = name, value = value)

    fun toNetscapeCookieString(): String {
        // Netscape HTTP Cookie File format: exactly 7 tab-delimited fields.
        return buildString {
            append(domain); append('\t')
            append(includeSubdomains.toNetscapeFlag()); append('\t')
            append(path); append('\t')
            append(secure.toNetscapeFlag()); append('\t')
            append(if (expiry > 0L) expiry.toString() else "0"); append('\t')
            append(name); append('\t')
            append(value) // preserved even when empty — empty value is valid
        }
    }

    fun isExpired(): Boolean = expiry > 0L && expiry < System.currentTimeMillis() / 1000L
}

private fun Boolean.toNetscapeFlag(): String = if (this) "TRUE" else "FALSE"

private fun String.toDomain(): String {
    val candidate = if (this.contains("://")) this else "https://$this"
    return runCatching { Uri.parse(candidate).host }.getOrNull()
        ?: this.substringAfter("://").substringBefore("/")
}
