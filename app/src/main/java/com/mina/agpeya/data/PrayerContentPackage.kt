package com.mina.agpeya.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import org.json.JSONObject

internal class RemotePrayerContent(
    val version: Long,
    val schema: Int,
    val sha256: String,
    val compressed: ByteArray,
)

internal object PrayerContentPackage {
    const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024
    const val MAX_DATABASE_BYTES = 16 * 1024 * 1024
    private val SHA256 = Regex("[0-9a-f]{64}")
    private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    /** Parses a Firestore REST document (`prayer_content/v<schema>`). */
    fun parseDocument(json: String, decodeBase64: (String) -> ByteArray): RemotePrayerContent {
        val fields = JSONObject(json).getJSONObject("fields")
        fun integer(name: String) = fields.getJSONObject(name).getString("integerValue").toLong()
        val sha = fields.getJSONObject("sha256").getString("stringValue").lowercase()
        require(SHA256.matches(sha)) { "Invalid prayer content checksum" }
        val version = integer("version")
        require(version > 0) { "Invalid prayer content version" }
        return RemotePrayerContent(
            version = version,
            schema = integer("schema").toInt(),
            sha256 = sha,
            compressed = decodeBase64(fields.getJSONObject("data").getString("bytesValue")),
        )
    }

    fun inflate(content: RemotePrayerContent): ByteArray {
        val output = ByteArrayOutputStream()
        GZIPInputStream(ByteArrayInputStream(content.compressed)).use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= MAX_DATABASE_BYTES) { "Prayer content is too large" }
                output.write(buffer, 0, count)
            }
        }
        val bytes = output.toByteArray()
        require(sha256(bytes) == content.sha256) { "Prayer content checksum mismatch" }
        require(bytes.size > SQLITE_HEADER.size &&
            bytes.copyOfRange(0, SQLITE_HEADER.size).contentEquals(SQLITE_HEADER)) {
            "Prayer content is not a SQLite database"
        }
        return bytes
    }

    fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
