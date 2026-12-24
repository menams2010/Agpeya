package com.mina.agpeya.data

import org.json.JSONObject

/** One look (light or dark) of a catalogue palette. Colors are ARGB ints. */
data class CatalogueScheme(
    val surface: Int,
    val card: Int,
    val accent: Int,
    val text: Int,
)

/**
 * A palette in a design's catalogue. The design's own colors ("original") carry no schemes:
 * they always come from the app's code, so a download can never change a design's original look.
 */
data class CataloguePalette(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val light: CatalogueScheme?,
    val dark: CatalogueScheme?,
) {
    val isOriginal: Boolean get() = id == ORIGINAL_PALETTE

    fun name(arabic: Boolean): String = if (arabic) nameAr else nameEn
}

/** The palettes offered for one design, with the version it was published as. */
data class ColourCatalogue(
    val version: Long,
    val palettes: List<CataloguePalette>,
) {
    fun palette(id: String): CataloguePalette? = palettes.firstOrNull { it.id == id }
}

const val ORIGINAL_PALETTE = "original"
const val BUNDLED_CATALOGUE_VERSION = 1L

/** Minimum contrast every downloaded palette must keep: accent on card and text on surface. */
const val CATALOGUE_MIN_CONTRAST = 4.5

private const val MAX_PALETTES = 8
private const val MAX_NAME_LENGTH = 40
private val PALETTE_ID = Regex("[a-z0-9_-]{1,24}")
private val HEX_COLOR = Regex("#[0-9A-Fa-f]{6}")

object ColourCatalogues {
    /** The catalogue every design starts with; replaced per design by validated downloads. */
    @Volatile
    private var catalogues: Map<String, ColourCatalogue> = emptyMap()

    fun install(values: Map<String, ColourCatalogue>) {
        catalogues = values
    }

    fun update(design: String, catalogue: ColourCatalogue) {
        catalogues = catalogues + (design to catalogue)
    }

    fun get(design: String): ColourCatalogue = catalogues[design] ?: originalOnly

    fun version(design: String): Long = catalogues[design]?.version ?: 0L

    private val originalOnly = ColourCatalogue(
        0L,
        listOf(CataloguePalette(ORIGINAL_PALETTE, "الأصلي", "Original", null, null)),
    )

    /** Parses the bundled asset: `{"DESIGN": {"version": 1, "palettes": [...]}, ...}`. */
    fun parseBundle(json: String): Map<String, ColourCatalogue> {
        val root = JSONObject(json)
        return root.keys().asSequence().mapNotNull { design ->
            runCatching { design to parseCatalogue(root.getJSONObject(design).toString()) }.getOrNull()
        }.toMap()
    }

    /**
     * Parses and validates one design's catalogue. Throws [IllegalArgumentException] for anything
     * malformed, so a bad download is rejected as a whole and the bundled copy stays in use.
     */
    fun parseCatalogue(json: String): ColourCatalogue {
        val root = JSONObject(json)
        val version = root.getLong("version")
        require(version > 0) { "Invalid catalogue version" }
        val list = root.getJSONArray("palettes")
        require(list.length() in 1..MAX_PALETTES) { "A catalogue holds 1 to $MAX_PALETTES palettes" }
        val palettes = (0 until list.length()).map { index ->
            val item = list.getJSONObject(index)
            val id = item.getString("id")
            require(PALETTE_ID.matches(id)) { "Invalid palette id" }
            val nameAr = item.getString("ar").trim()
            val nameEn = item.getString("en").trim()
            require(nameAr.length in 1..MAX_NAME_LENGTH && nameEn.length in 1..MAX_NAME_LENGTH) {
                "Invalid palette name"
            }
            if (id == ORIGINAL_PALETTE) {
                CataloguePalette(id, nameAr, nameEn, null, null)
            } else {
                CataloguePalette(
                    id, nameAr, nameEn,
                    parseScheme(item.getJSONObject("light"), dark = false),
                    parseScheme(item.getJSONObject("dark"), dark = true),
                )
            }
        }
        require(palettes.map { it.id }.toSet().size == palettes.size) { "Duplicate palette ids" }
        require(palettes.first().isOriginal) { "The design's own colors come first" }
        return ColourCatalogue(version, palettes)
    }

    private fun parseScheme(json: JSONObject, dark: Boolean): CatalogueScheme {
        fun color(name: String): Int {
            val value = json.getString(name)
            require(HEX_COLOR.matches(value)) { "Invalid color $name" }
            return (0xFF000000L or value.substring(1).toLong(16)).toInt()
        }
        val scheme = CatalogueScheme(color("surface"), color("card"), color("accent"), color("text"))
        require(isDarkColor(scheme.surface) == dark) { "A ${if (dark) "dark" else "light"} look needs a matching surface" }
        require(contrastRatio(scheme.accent, scheme.card) >= CATALOGUE_MIN_CONTRAST) { "Accent contrast is too low" }
        require(contrastRatio(scheme.text, scheme.surface) >= CATALOGUE_MIN_CONTRAST) { "Text contrast is too low" }
        require(contrastRatio(scheme.text, scheme.card) >= CATALOGUE_MIN_CONTRAST) { "Text contrast on cards is too low" }
        return scheme
    }
}

/** WCAG 2 contrast ratio of two opaque colors, without Android classes so it runs in unit tests. */
fun contrastRatio(first: Int, second: Int): Double {
    fun channel(value: Int): Double {
        val c = value / 255.0
        return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    }
    fun luminance(color: Int): Double =
        0.2126 * channel(color ushr 16 and 0xFF) + 0.7152 * channel(color ushr 8 and 0xFF) + 0.0722 * channel(color and 0xFF)
    val a = luminance(first)
    val b = luminance(second)
    return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
}
