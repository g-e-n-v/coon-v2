package app.coon.feature.settings.data

class WifiBootEnabler(
    private val enabled: () -> Boolean,
    private val wifiEnabled: () -> Boolean,
    private val enableWifi: () -> Boolean,
    private val elapsedRealtime: () -> Long,
    private val bootReceivedElapsedMs: Long,
    private val schedule: (delayMs: Long, action: () -> Unit) -> Unit,
    private val onSettled: () -> Unit,
) {
    private var started = false
    private var settled = false
    private var generation = 0L
    private var requests = 0
    private var nextRequestElapsedMs = bootReceivedElapsedMs
    private var stableSinceElapsedMs: Long? = null
    private var lastSampleElapsedMs: Long? = null
    private var confirmationDeadlineElapsedMs: Long? = null

    fun start() {
        if (started) return
        started = true
        sample()
    }

    private fun sample() {
        if (!active()) return
        val actualEnabled = readWifi() ?: return
        val now = elapsedRealtime()
        if (confirmed(actualEnabled, now)) settle() else scheduleSample(now)
    }

    private fun readWifi(): Boolean? {
        val actualEnabled = wifiEnabled()
        if (!active()) return null
        if (!actualEnabled) stableSinceElapsedMs = null
        return if (!actualEnabled && requests <= RETRY_DELAYS_MS.size && elapsedRealtime() >= nextRequestElapsedMs) {
            requestWifi()
        } else {
            actualEnabled
        }
    }

    private fun requestWifi(): Boolean? {
        val now = elapsedRealtime()
        if (expired(now)) {
            settle()
            return null
        }
        requests++
        nextRequestElapsedMs = now + RETRY_DELAYS_MS.getOrElse(requests - 1) { FINAL_CONFIRMATION_GRACE_MS }
        if (requests > RETRY_DELAYS_MS.size) confirmationDeadlineElapsedMs = nextRequestElapsedMs
        enableWifi()
        if (!active()) return null
        val actualEnabled = wifiEnabled()
        return if (active()) actualEnabled else null
    }

    private fun confirmed(
        actualEnabled: Boolean,
        now: Long,
    ): Boolean {
        if (lastSampleElapsedMs?.let { now - it > MAX_STABLE_SAMPLE_GAP_MS } == true) stableSinceElapsedMs = null
        lastSampleElapsedMs = now
        if (!actualEnabled) return false
        val since = stableSinceElapsedMs ?: now.also { stableSinceElapsedMs = it }
        return now - since >= STABLE_ENABLED_MS
    }

    private fun scheduleSample(now: Long) {
        val remaining = BOOT_WINDOW_MS - (now - bootReceivedElapsedMs)
        val graceRemaining = confirmationDeadlineElapsedMs?.minus(now) ?: Long.MAX_VALUE
        val delay = minOf(SAMPLE_INTERVAL_MS, remaining, graceRemaining)
        val token = ++generation
        schedule(delay) {
            if (!settled && generation == token) {
                generation++
                sample()
            }
        }
    }

    private fun active(): Boolean {
        if (settled) return false
        val age = elapsedRealtime() - bootReceivedElapsedMs
        if (age !in 0 until BOOT_WINDOW_MS || !enabled() || expired()) {
            settle()
            return false
        }
        return true
    }

    private fun expired(now: Long = elapsedRealtime()): Boolean =
        now - bootReceivedElapsedMs !in 0 until BOOT_WINDOW_MS ||
            confirmationDeadlineElapsedMs?.let { now >= it } == true

    private fun settle() {
        if (settled) return
        settled = true
        generation++
        onSettled()
    }

    companion object {
        const val BOOT_WINDOW_MS = 5 * 60 * 1000L
        const val STABLE_ENABLED_MS = 10_000L
        const val SAMPLE_INTERVAL_MS = 500L
        const val MAX_STABLE_SAMPLE_GAP_MS = 2 * SAMPLE_INTERVAL_MS
        const val FINAL_CONFIRMATION_GRACE_MS = 15_000L
        val RETRY_DELAYS_MS = longArrayOf(2000L, 4500L, 9000L, 18000L)
    }
}
