package app.coon.core.weather.data.datasource.system

data class LocationFix(
    val latitude: Double,
    val longitude: Double,
    val timeMillis: Long,
)

interface LocationFixSource {
    /** Calls [onResult] once on main with the first fix generated after registration, or null on timeout/cancel. Returns cleanup. */
    fun requestFreshFix(
        waitMillis: Long,
        onResult: (LocationFix?) -> Unit,
    ): () -> Unit
}
