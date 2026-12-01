@file:Suppress("MagicNumber", "CyclomaticComplexMethod")

package app.coon.feature.hub.data

import app.coon.feature.hub.domain.HubApp
import app.coon.feature.hub.domain.HubArtifact
import app.coon.feature.hub.domain.HubFactory
import app.coon.feature.hub.domain.HubRelease
import app.coon.feature.hub.domain.HubRules
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.time.LocalDate

class HubCatalogParser {
    fun parse(
        text: String,
        base: String,
    ): List<HubApp> = parseObject(decode(JSONObject(text)) as Map<*, *>, base)

    fun parseObject(
        root: Map<*, *>,
        base: String,
    ): List<HubApp> {
        root.keysOnly("schemaVersion", "apps")
        require(root.number("schemaVersion") == 2L) { "Unsupported catalog schema" }
        require(HubRules.https(base))
        val apps =
            root.list("apps").map { raw ->
                val obj = raw.obj()
                obj.keysOnly(*APP_KEYS)
                val pkg = obj.text("package").also { require(HubRules.packagePattern.matches(it)) }
                val icon =
                    obj["icon"]?.let {
                        val path = it as? String ?: error("Invalid icon")
                        require(Regex("icons/[A-Za-z0-9_.-]+\\.(webp|png)").matches(path))
                        URI(base).resolve(path).toString().also { url -> require(HubRules.https(url)) }
                    }
                val releases =
                    obj.list("releases").map { release ->
                        val r = release.obj()
                        r.keysOnly("releaseAt", "versionCode", "status", "apk", "sha256", "size", "notes")
                        val date =
                            r.text("releaseAt").also {
                                require(Regex("\\d{4}-\\d{2}-\\d{2}").matches(it))
                                LocalDate.parse(it)
                            }
                        val status = r.text("status").also { require(it == "stable" || it == "beta") }
                        HubRelease(
                            artifact(r),
                            date,
                            status,
                            r.strings("notes", optional = true).also { require(it.all(String::isNotBlank)) },
                        )
                    }
                require(releases.map { it.artifact.versionCode }.distinct().size == releases.size)
                require(releases.map { it.releaseAt }.distinct().size == releases.size)
                require(releases.isNotEmpty()) { "Missing releases" }
                val requires =
                    obj.strings("requires", optional = true).also { list ->
                        require(list.distinct().size == list.size && list.all { HubRules.packagePattern.matches(it) && it != pkg })
                    }
                HubApp(
                    pkg,
                    obj.text("name").also { require(it.isNotBlank()) },
                    obj.text("summary"),
                    obj.strings("tags").also { require(it.all(String::isNotBlank) && it.distinct().size == it.size) },
                    icon,
                    requires,
                    releases,
                    factories(obj),
                    hooks(obj, "postInstall", pkg),
                    hooks(obj, "postRollback", pkg),
                )
            }
        require(apps.map { it.packageName }.distinct().size == apps.size)
        require(apps.size <= 500)
        return apps
    }

    private fun factories(obj: Map<*, *>): List<HubFactory> {
        val raw = if (obj.containsKey("factories")) obj.list("factories") else emptyList<Any>()
        val entries =
            raw.map { fac ->
                val item = fac.obj()
                item.keysOnly("versionCode", "sha256", "apk", "size")
                val sha = item.optional("sha256") { it as? String ?: error("Invalid string: sha256") }
                val apk = item.optional("apk") { it as? String ?: error("Invalid string: apk") }
                val size = item.optional("size") { (it as? Number)?.toLong() ?: error("Invalid integer: size") }
                sha?.also { require(Regex("[0-9a-f]{64}").matches(it)) }
                apk?.also { require(HubRules.https(it)) }
                size?.also { require(it in 1..MAX_APK_SIZE) }
                HubFactory(item.number("versionCode").also { require(it > 0) }, sha, apk, size)
            }
        require(entries.map { it.versionCode }.distinct().size == entries.size)
        return entries
    }

    private fun artifact(obj: Map<*, *>): HubArtifact =
        HubArtifact(
            obj.number("versionCode").also { require(it > 0) },
            obj.text("sha256").also { require(Regex("[0-9a-f]{64}").matches(it)) },
            obj.text("apk").also { require(HubRules.https(it)) },
            obj.number("size").also { require(it in 1..MAX_APK_SIZE) },
        )

    private fun hooks(
        obj: Map<*, *>,
        key: String,
        pkg: String,
    ): List<String> =
        obj.strings(key, optional = true).also { hooks ->
            require(hooks.size <= 16 && hooks.distinct().size == hooks.size)
            require(hooks.all { it == "reboot" || Regex("start-service:${Regex.escape(pkg)}/[A-Za-z0-9_.$]+").matches(it) })
        }

    companion object {
        const val MAX_APK_SIZE = 1_073_741_824L
    }
}

private val APP_KEYS =
    arrayOf("package", "name", "summary", "tags", "icon", "requires", "releases", "factories", "postInstall", "postRollback")

private fun decode(value: Any?): Any? =
    when (value) {
        is JSONObject -> value.keys().asSequence().associateWith { decode(value.get(it)) }
        is JSONArray -> (0 until value.length()).map { decode(value.get(it)) }
        JSONObject.NULL -> null
        else -> value
    }

private fun Any?.obj(): Map<*, *> = this as? Map<*, *> ?: error("Expected object")

private fun Map<*, *>.keysOnly(vararg allowed: String) = require(keys.all { it in allowed }) { "Unknown catalog field" }

private fun Map<*, *>.text(key: String): String = this[key] as? String ?: error("Missing string: $key")

private fun Map<*, *>.number(key: String): Long {
    val value = this[key]
    require(value is Int || value is Long) { "Invalid integer: $key" }
    return (value as Number).toLong()
}

private fun Map<*, *>.list(key: String): List<*> = this[key] as? List<*> ?: error("Missing array: $key")

private fun Map<*, *>.strings(
    key: String,
    optional: Boolean = false,
): List<String> =
    (if (optional && !containsKey(key)) emptyList<Any>() else list(key)).map { it as? String ?: error("Expected string: $key") }

private fun <T> Map<*, *>.optional(
    key: String,
    cast: (Any) -> T,
): T? = this[key]?.let(cast)
