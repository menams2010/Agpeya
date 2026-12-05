package com.mina.agpeya

import com.mina.agpeya.data.PrayerContentPackage
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPOutputStream
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PrayerContentPackageTest {
    private val database = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII) + ByteArray(512) { it.toByte() }

    private fun gzip(bytes: ByteArray): ByteArray =
        ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(bytes) } }.toByteArray()

    private fun document(
        version: String = "7",
        sha: String = PrayerContentPackage.sha256(database),
        data: ByteArray = gzip(database),
    ): String = JSONObject().put(
        "fields",
        JSONObject()
            .put("version", JSONObject().put("integerValue", version))
            .put("schema", JSONObject().put("integerValue", "3"))
            .put("sha256", JSONObject().put("stringValue", sha))
            .put("data", JSONObject().put("bytesValue", Base64.getEncoder().encodeToString(data))),
    ).toString()

    private fun parse(json: String) = PrayerContentPackage.parseDocument(json) { Base64.getDecoder().decode(it) }

    @Test
    fun parsesAndInflatesVerifiedDocument() {
        val content = parse(document())
        assertEquals(7L, content.version)
        assertEquals(3, content.schema)
        assertArrayEquals(database, PrayerContentPackage.inflate(content))
    }

    @Test
    fun rejectsChecksumMismatch() {
        val content = parse(document(sha = "0".repeat(64)))
        assertThrows(IllegalArgumentException::class.java) { PrayerContentPackage.inflate(content) }
    }

    @Test
    fun rejectsMalformedChecksumAndVersion() {
        assertThrows(IllegalArgumentException::class.java) { parse(document(sha = "abc")) }
        assertThrows(IllegalArgumentException::class.java) { parse(document(version = "0")) }
    }

    @Test
    fun rejectsNonSqlitePayload() {
        val text = "not a database".toByteArray()
        val content = parse(document(sha = PrayerContentPackage.sha256(text), data = gzip(text)))
        assertThrows(IllegalArgumentException::class.java) { PrayerContentPackage.inflate(content) }
    }

    @Test
    fun rejectsOversizedPayload() {
        val huge = ByteArray(PrayerContentPackage.MAX_DATABASE_BYTES + 1)
        val content = parse(document(sha = PrayerContentPackage.sha256(huge), data = gzip(huge)))
        assertThrows(IllegalArgumentException::class.java) { PrayerContentPackage.inflate(content) }
    }
}
