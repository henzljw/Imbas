package com.example.qrscanner.scan

import android.net.Uri

enum class ContentType { LINK, WIFI, TEXT, CONTACT }

/** What a QR code contains, worked out from its raw text. */
sealed interface ScanContent {
    val raw: String
    val type: ContentType
    val title: String

    data class Link(override val raw: String, val url: String) : ScanContent {
        override val type = ContentType.LINK
        override val title: String =
            runCatching { Uri.parse(url).host }.getOrNull()?.removePrefix("www.")
                ?.takeIf { it.isNotBlank() } ?: url
    }

    data class Wifi(
        override val raw: String,
        val ssid: String,
        val password: String?,
        /** "WPA", "WEP", "SAE" or null for an open network. */
        val security: String?,
        val hidden: Boolean,
    ) : ScanContent {
        override val type = ContentType.WIFI
        override val title: String = ssid.ifBlank { "Wi-Fi network" }
    }

    data class Contact(
        override val raw: String,
        val name: String?,
        val phones: List<String>,
        val emails: List<String>,
        val organization: String?,
    ) : ScanContent {
        override val type = ContentType.CONTACT
        override val title: String =
            name ?: organization ?: phones.firstOrNull() ?: emails.firstOrNull() ?: "Contact"
    }

    data class Text(override val raw: String) : ScanContent {
        override val type = ContentType.TEXT
        override val title: String = raw.lineSequence().first().take(80)
    }
}

object QrParser {

    private val linkSchemes = setOf("http", "https", "mailto", "tel", "geo")

    fun parse(raw: String): ScanContent {
        val text = raw.trim()
        return when {
            text.startsWith("WIFI:", ignoreCase = true) -> parseWifi(raw, text) ?: ScanContent.Text(raw)
            text.startsWith("MECARD:", ignoreCase = true) -> parseMeCard(raw, text)
            text.startsWith("BEGIN:VCARD", ignoreCase = true) -> parseVCard(raw, text)
            isLink(text) -> ScanContent.Link(raw, normaliseLink(text))
            else -> ScanContent.Text(raw)
        }
    }

    // ---- Links -----------------------------------------------------------------------------

    private fun isLink(text: String): Boolean {
        if (text.any { it.isWhitespace() }) return false
        val scheme = text.substringBefore(':', "").lowercase()
        if (scheme in linkSchemes) return true
        // Bare domains such as "example.com/menu"
        return Regex("""^(www\.)?[a-z0-9-]+(\.[a-z0-9-]+)*\.[a-z]{2,}(/\S*)?$""", RegexOption.IGNORE_CASE)
            .matches(text)
    }

    private fun normaliseLink(text: String): String {
        val scheme = text.substringBefore(':', "").lowercase()
        return if (scheme in linkSchemes) text else "https://$text"
    }

    // ---- Wi-Fi: WIFI:T:WPA;S:name;P:pass;H:false;; ------------------------------------------

    private fun parseWifi(raw: String, text: String): ScanContent.Wifi? {
        val fields = splitFields(text.substring(5)).associate { field ->
            val key = field.substringBefore(':').uppercase()
            key to unescape(field.substringAfter(':', ""))
        }
        val ssid = fields["S"] ?: return null
        val security = fields["T"]?.uppercase()?.takeUnless { it.isBlank() || it == "NOPASS" }
        return ScanContent.Wifi(
            raw = raw,
            ssid = ssid,
            password = fields["P"]?.takeIf { it.isNotEmpty() },
            security = security,
            hidden = fields["H"].equals("true", ignoreCase = true),
        )
    }

    // ---- Contacts --------------------------------------------------------------------------

    private fun parseMeCard(raw: String, text: String): ScanContent.Contact {
        var name: String? = null
        var org: String? = null
        val phones = mutableListOf<String>()
        val emails = mutableListOf<String>()
        splitFields(text.substring(7)).forEach { field ->
            val key = field.substringBefore(':').uppercase()
            val value = unescape(field.substringAfter(':', "")).trim()
            if (value.isEmpty()) return@forEach
            when (key) {
                // MECARD names are "Last,First"
                "N" -> name = value.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                    .reversed().joinToString(" ")
                "TEL" -> phones += value
                "EMAIL" -> emails += value
                "ORG" -> org = value
            }
        }
        return ScanContent.Contact(raw, name, phones, emails, org)
    }

    private fun parseVCard(raw: String, text: String): ScanContent.Contact {
        var fullName: String? = null
        var structuredName: String? = null
        var org: String? = null
        val phones = mutableListOf<String>()
        val emails = mutableListOf<String>()
        text.lines().forEach { line ->
            val key = line.substringBefore(':').substringBefore(';').uppercase().trim()
            val value = line.substringAfter(':', "").trim()
            if (value.isEmpty()) return@forEach
            when (key) {
                "FN" -> fullName = value
                "N" -> structuredName = value.split(';').take(2).reversed()
                    .filter { it.isNotBlank() }.joinToString(" ")
                "TEL" -> phones += value
                "EMAIL" -> emails += value
                "ORG" -> org = value.replace(';', ' ').trim()
            }
        }
        return ScanContent.Contact(raw, fullName ?: structuredName, phones, emails, org)
    }

    // ---- Helpers ---------------------------------------------------------------------------

    /** Splits "A:1;B:2;;" on unescaped semicolons, keeping backslash escapes for [unescape]. */
    private fun splitFields(body: String): List<String> {
        val out = mutableListOf<String>()
        val current = StringBuilder()
        var i = 0
        while (i < body.length) {
            val c = body[i]
            when {
                c == '\\' && i + 1 < body.length -> {
                    current.append(c).append(body[i + 1]); i++
                }
                c == ';' -> {
                    if (current.isNotEmpty()) out += current.toString()
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        if (current.isNotEmpty()) out += current.toString()
        return out
    }

    private fun unescape(value: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '\\' && i + 1 < value.length) {
                sb.append(value[i + 1]); i += 2
            } else {
                sb.append(c); i++
            }
        }
        return sb.toString()
    }
}
