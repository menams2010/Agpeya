package com.mina.agpeya.data

/**
 * What the person chose on the Colours page for one design. Each design keeps its own choice,
 * so switching designs and back restores it.
 *
 * @property paletteId a palette of the design's catalogue; [ORIGINAL_PALETTE] is the design's own look.
 * @property accent a custom accent color, or null for the palette's own.
 * @property tone background tone from -1 (lighter) to 1 (darker); 0 keeps the palette's.
 * @property strength accent color strength from [MIN_STRENGTH] to [MAX_STRENGTH]; 1 keeps the palette's.
 */
data class DesignColours(
    val paletteId: String = ORIGINAL_PALETTE,
    val accent: Int? = null,
    val tone: Float = 0f,
    val strength: Float = 1f,
) {
    val isDefault: Boolean get() = this == DesignColours()

    companion object {
        const val MIN_STRENGTH = 0.4f
        const val MAX_STRENGTH = 1.4f
    }
}

private val SAFE_ID = Regex("[a-z0-9_-]{1,24}")
private val DESIGN_KEY = Regex("[A-Z0-9_]{1,40}")

/** Compact text form for preferences and backups: `DESIGN:palette:accent:tone:strength;...`. */
fun encodeDesignColours(values: Map<String, DesignColours>): String =
    values.filterValues { !it.isDefault }.toSortedMap().entries.joinToString(";") { (design, choice) ->
        listOf(
            design,
            choice.paletteId,
            choice.accent?.let { "%06X".format(it and 0xFFFFFF) } ?: "-",
            "%.2f".format(java.util.Locale.ROOT, choice.tone),
            "%.2f".format(java.util.Locale.ROOT, choice.strength),
        ).joinToString(":")
    }

/** Reads [encodeDesignColours] output; malformed entries are dropped, values are clamped. */
fun decodeDesignColours(text: String?): Map<String, DesignColours> {
    if (text.isNullOrBlank()) return emptyMap()
    return text.split(';').mapNotNull { entry ->
        val parts = entry.split(':')
        if (parts.size != 5 || !DESIGN_KEY.matches(parts[0]) || !SAFE_ID.matches(parts[1])) return@mapNotNull null
        val accent = if (parts[2] == "-") null
            else parts[2].takeIf { it.length == 6 }?.toLongOrNull(16)?.let { (0xFF000000L or it).toInt() }
                ?: return@mapNotNull null
        val tone = parts[3].toFloatOrNull()?.coerceIn(-1f, 1f) ?: return@mapNotNull null
        val strength = parts[4].toFloatOrNull()
            ?.coerceIn(DesignColours.MIN_STRENGTH, DesignColours.MAX_STRENGTH) ?: return@mapNotNull null
        parts[0] to DesignColours(parts[1], accent, tone, strength)
    }.toMap()
}
