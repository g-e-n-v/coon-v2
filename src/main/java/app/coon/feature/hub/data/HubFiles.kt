@file:Suppress("MagicNumber")

package app.coon.feature.hub.data

import app.coon.core.data.ForegroundWork
import app.coon.feature.hub.domain.HubRules
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

internal object HubFiles {
    fun cleanOrphans(directory: File) {
        check(directory.mkdirs() || directory.isDirectory)
        directory.listFiles()?.forEach { check(it.deleteRecursively()) { "Cannot clean orphan download" } }
    }

    fun digest(
        file: File,
        work: ForegroundWork,
    ): String = file.inputStream().use { copyAndDigest(it, null, Long.MAX_VALUE, work).second }

    fun copy(
        input: InputStream,
        output: OutputStream,
        limit: Long,
        work: ForegroundWork,
        progress: (Long) -> Unit = {},
    ): Long = transfer(input, output, limit, work, progress, null)

    fun copyAndDigest(
        input: InputStream,
        output: OutputStream?,
        limit: Long,
        work: ForegroundWork,
        progress: (Long) -> Unit = {},
    ): Pair<Long, String> {
        val digest = MessageDigest.getInstance("SHA-256")
        val count = transfer(input, output, limit, work, progress, digest)
        return count to digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
    }

    private fun transfer(
        input: InputStream,
        output: OutputStream?,
        limit: Long,
        work: ForegroundWork,
        progress: (Long) -> Unit,
        digest: MessageDigest?,
    ): Long {
        val buffer = ByteArray(64 * 1024)
        var count = 0L
        while (true) {
            work.check()
            val read = input.read(buffer)
            if (read < 0) break
            count += read
            require(count <= limit) { "Response exceeds size limit" }
            output?.write(buffer, 0, read)
            digest?.update(buffer, 0, read)
            progress(count)
        }
        work.check()
        return count
    }

    fun <T> get(
        url: String,
        work: ForegroundWork,
        read: (HttpURLConnection) -> T,
    ): T {
        var target = url
        repeat(6) { redirects ->
            require(HubRules.https(target)) { "HTTPS required" }
            work.check()
            val connection = URL(target).openConnection() as HttpURLConnection
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            connection.setRequestProperty("Accept-Encoding", "identity")
            try {
                work.connection { connection.disconnect() }
                when (val code = connection.responseCode) {
                    301, 302, 303, 307, 308 -> {
                        require(redirects < 5) { "Too many redirects" }
                        target = URL(URL(target), connection.getHeaderField("Location") ?: error("Missing redirect location")).toString()
                    }
                    HttpURLConnection.HTTP_OK -> return read(connection)
                    else -> error("HTTP $code")
                }
            } finally {
                connection.disconnect()
                runCatching { work.connection(null) }
            }
        }
        error("Too many redirects")
    }

    fun download(
        url: String,
        destination: File,
        limit: Long,
        work: ForegroundWork,
        progress: (Long) -> Unit = {},
    ): Pair<Long, String> =
        get(url, work) { connection ->
            require(connection.contentLengthLong <= limit) { "Response exceeds size limit" }
            connection.inputStream.use { input ->
                destination.outputStream().use { output -> copyAndDigest(input, output, limit, work, progress) }
            }
        }
}
