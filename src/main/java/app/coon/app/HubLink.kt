package app.coon.app

import java.net.URI
import java.net.URLDecoder

private const val MAX_HUB_PACKAGE_LENGTH = 255

internal fun hubPackageFromLink(link: String?): String? {
    if (link == null) return null
    return try {
        val uri = URI(link)
        if (!uri.scheme.equals("coon", true) || !uri.host.equals("hub", true) || !uri.path.isNullOrEmpty()) return null
        val value =
            uri.rawQuery
                ?.split('&')
                ?.firstOrNull { it.substringBefore('=') == "package" }
                ?.substringAfter('=', "")
                ?.let { URLDecoder.decode(it, "UTF-8") }
        value?.takeIf { it.length <= MAX_HUB_PACKAGE_LENGTH && it.matches(Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")) }
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: java.net.URISyntaxException) {
        null
    }
}
