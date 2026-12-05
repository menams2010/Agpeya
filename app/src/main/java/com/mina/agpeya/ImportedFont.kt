package com.mina.agpeya

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Typeface as ComposeTypeface
import java.io.File
import java.io.RandomAccessFile
import java.util.UUID

private const val MAX_FONT_BYTES = 16 * 1024 * 1024

internal fun importFont(context: Context, uri: Uri): String {
    val directory = File(context.filesDir, "fonts")
    check(directory.isDirectory || directory.mkdirs()) { "Unable to create font directory" }
    val name = "${UUID.randomUUID()}.font"
    val file = File(directory, name)
    try {
        requireNotNull(context.contentResolver.openInputStream(uri)) { "Unable to open font" }.use { input ->
            file.outputStream().use { output ->
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= MAX_FONT_BYTES) { "Font exceeds size limit" }
                    output.write(buffer, 0, count)
                }
                require(total > 0) { "Font is empty" }
            }
        }
        validateFont(file)
        return name
    } catch (error: Exception) {
        if (!file.delete()) Log.w("ImportedFont", "Unable to remove invalid imported font")
        throw error
    }
}

private fun validateFont(file: File) {
    RandomAccessFile(file, "r").use { input ->
        require(input.length() >= 12) { "Invalid font header" }
        val signature = input.readInt()
        require(signature == 0x00010000 || signature == 0x4F54544F || signature == 0x74727565) {
            "Not a TTF or OTF font"
        }
        val count = input.readUnsignedShort()
        require(count > 0 && 12L + count * 16L <= input.length()) { "Invalid font table directory" }
        input.skipBytes(6)
        val tags = mutableSetOf<Int>()
        repeat(count) {
            tags += input.readInt()
            input.readInt()
            val offset = input.readInt().toLong() and 0xFFFFFFFFL
            val length = input.readInt().toLong() and 0xFFFFFFFFL
            require(offset <= input.length() && length <= input.length() - offset) { "Invalid font table" }
        }
        require(0x68656164 in tags && 0x636D6170 in tags) { "Missing required font tables" }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        android.graphics.fonts.Font.Builder(file).build()
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        requireNotNull(Typeface.Builder(file).build()) { "Unable to load font" }
    } else {
        Typeface.createFromFile(file)
    }
}

/** Deletes imported font files that are no longer referenced by [keep]. */
internal fun pruneImportedFonts(context: Context, keep: Set<String>) {
    File(context.filesDir, "fonts").listFiles()?.forEach { file ->
        if (file.name !in keep && !file.delete()) Log.w("ImportedFont", "Unable to remove unused font")
    }
}

internal fun loadImportedFont(context: Context, name: String?): FontFamily? {
    if (name == null) return null
    return try {
        require(Regex("[0-9a-f-]{36}\\.font").matches(name)) { "Invalid font name" }
        val typeface = Typeface.createFromFile(File(context.filesDir, "fonts/$name"))
        FontFamily(ComposeTypeface(typeface))
    } catch (error: Exception) {
        Log.e("ImportedFont", "Unable to load imported font", error)
        null
    }
}
