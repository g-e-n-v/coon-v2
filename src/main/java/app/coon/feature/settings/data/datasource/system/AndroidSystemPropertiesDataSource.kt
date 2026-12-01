package app.coon.feature.settings.data.datasource.system

import android.util.Log

class AndroidSystemPropertiesDataSource {
    private val methods by lazy {
        val type = Class.forName("android.os.SystemProperties")
        val get =
            type.getMethod("get", String::class.java, String::class.java)
        val set = type.getMethod("set", String::class.java, String::class.java)
        Pair(get, set)
    }

    fun get(key: String): String? {
        val (get, _) = methods
        return runCatching { get.invoke(null, key, "") as String }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    fun set(
        key: String,
        value: String,
    ): Boolean {
        val (_, set) = methods
        return runCatching {
            set.invoke(null, key, value)
            true
        }.getOrElse { error ->
            Log.e(TAG, "set $key failed", error)
            false
        }
    }

    private companion object {
        const val TAG = "CoonSettings"
    }
}
