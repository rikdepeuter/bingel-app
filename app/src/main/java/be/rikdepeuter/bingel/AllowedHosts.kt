package be.rikdepeuter.bingel

import java.net.URI

/**
 * Welke pagina's de app mag openen (enkel voor navigaties van de hoofdpagina; afbeeldingen,
 * scripts en iframes zoals captcha's worden niet gefilterd).
 */
object AllowedHosts {

    const val START_URL = "https://www.bingel.be/pupil/authentication/login"

    /** Domeinen inclusief alle subdomeinen. */
    private val domains = listOf(
        "bingel.be",                    // Bingel zelf (www, prd, assets, leerkracht, ...)
        "login.vanin.be",               // Bingel/Vanin-login (Auth0)
        "authenticatie.vlaanderen.be",  // LeerID
    )

    fun isAllowed(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val uri = try {
            URI(url)
        } catch (_: Exception) {
            return false
        }
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "https" && scheme != "http") return false
        val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
        return domains.any { host == it || host.endsWith(".$it") }
    }
}
