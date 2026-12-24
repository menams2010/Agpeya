package com.mina.agpeya

import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.CATALOGUE_MIN_CONTRAST
import com.mina.agpeya.data.ColourCatalogueSync
import com.mina.agpeya.data.ColourCatalogues
import com.mina.agpeya.data.DesignColours
import com.mina.agpeya.data.ORIGINAL_PALETTE
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.SettingsBackup
import com.mina.agpeya.data.contrastRatio
import com.mina.agpeya.data.decodeDesignColours
import com.mina.agpeya.data.encodeDesignColours
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File

class ColourCatalogueTest {
    private val bundle = File("src/main/assets/colour_catalogues.json").readText()

    @Before
    fun installBundle() {
        ColourCatalogues.install(ColourCatalogues.parseBundle(bundle))
    }

    @Test
    fun everyDesignShipsAValidCatalogueStartingWithItsOriginal() {
        val raw = JSONObject(bundle)
        AppLayoutStyle.entries.forEach { style ->
            val catalogue = ColourCatalogues.get(style.name)
            assertEquals(style.name, 1L, catalogue.version)
            assertEquals(style.name, raw.getJSONObject(style.name).getJSONArray("palettes").length(), catalogue.palettes.size)
            assertEquals(style.name, ORIGINAL_PALETTE, catalogue.palettes.first().id)
            assertTrue(style.name, catalogue.palettes.size > 1)
        }
    }

    @Test
    fun everyPaletteStaysReadableAtEveryAdjustment() {
        val adjustments = listOf(
            DesignColours(),
            DesignColours(tone = -1f, strength = DesignColours.MAX_STRENGTH),
            DesignColours(tone = 1f, strength = DesignColours.MIN_STRENGTH),
            DesignColours(accent = 0xFFFFFF00.toInt()),
            DesignColours(accent = 0xFF101010.toInt(), tone = 1f),
        )
        AppLayoutStyle.entries.forEach { style ->
            ColourCatalogues.get(style.name).palettes.forEach { palette ->
                listOf(false, true).forEach { dark ->
                    adjustments.forEach { adjustment ->
                        val colours = designPalette(style, dark, adjustment.copy(paletteId = palette.id))
                        val name = "${style.name}/${palette.id} dark=$dark $adjustment"
                        assertTrue(name, contrastRatio(colours.text, colours.surface) >= CATALOGUE_MIN_CONTRAST)
                        assertTrue(name, contrastRatio(colours.text, colours.card) >= CATALOGUE_MIN_CONTRAST)
                        if (!palette.isOriginal || !adjustment.isDefault) {
                            assertTrue(name, contrastRatio(colours.accent, colours.card) >= CATALOGUE_MIN_CONTRAST - 0.05)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun choosingAPaletteChangesOnlyThatDesign() {
        val style = AppLayoutStyle.ICONOSTASIS
        val other = ColourCatalogues.get(style.name).palettes[1]
        val settings = ReaderFontSettings(designColours = mapOf(style.name to DesignColours(paletteId = other.id)))
        val applied = applyLayoutPalette(settings, style, dark = false)
        assertEquals(other.light!!.accent, applied.accentColor)
        assertEquals(other.light!!.surface, applied.surfaceColor)
        val elsewhere = applyLayoutPalette(settings, AppLayoutStyle.GRID, dark = false)
        assertEquals(layoutPalette(AppLayoutStyle.GRID, false).accent, elsewhere.accentColor)
    }

    @Test
    fun aDownloadedUpdateReachesThePaletteInUseOnly() {
        val style = AppLayoutStyle.ICONOSTASIS
        val palette = ColourCatalogues.get(style.name).palettes[1]
        val chosen = applyLayoutPalette(
            ReaderFontSettings(designColours = mapOf(style.name to DesignColours(paletteId = palette.id))), style, dark = false,
        )
        assertEquals(null, withDownloadedPalette(chosen, style.name))
        val newer = palette.light!!.copy(accent = 0xFF7A2E1F.toInt())
        ColourCatalogues.update(style.name, ColourCatalogues.get(style.name).let { catalogue ->
            catalogue.copy(version = 2, palettes = catalogue.palettes.map { if (it.id == palette.id) it.copy(light = newer) else it })
        })
        assertEquals(0xFF7A2E1F.toInt(), withDownloadedPalette(chosen, style.name)!!.accentColor)
        assertEquals(null, withDownloadedPalette(chosen, AppLayoutStyle.GRID.name))
        assertEquals(null, withDownloadedPalette(applyLayoutPalette(ReaderFontSettings(), style, dark = false), style.name))
    }

    @Test
    fun originalColoursAlwaysComeFromTheApp() {
        val catalogue = ColourCatalogues.parseCatalogue(
            """{"version":2,"palettes":[{"id":"original","ar":"الأصلي","en":"Original",
               "light":{"surface":"#000000","card":"#000000","accent":"#000000","text":"#000000"}}]}""",
        )
        ColourCatalogues.update(AppLayoutStyle.GRID.name, catalogue)
        assertEquals(layoutPalette(AppLayoutStyle.GRID, false), designPalette(AppLayoutStyle.GRID, false, DesignColours()))
    }

    @Test
    fun badDownloadsAreRejected() {
        val good = """{"id":"teal","ar":"فيروزي","en":"Teal",
            "light":{"surface":"#E6F8F7","card":"#CCEAE8","accent":"#147170","text":"#0E2625"},
            "dark":{"surface":"#011817","card":"#042827","accent":"#20C3C0","text":"#E1EEEE"}}"""
        val original = """{"id":"original","ar":"الأصلي","en":"Original"}"""
        fun catalogue(vararg palettes: String, version: Int = 2) =
            """{"version":$version,"palettes":[${palettes.joinToString(",")}]}"""
        ColourCatalogues.parseCatalogue(catalogue(original, good))
        listOf(
            catalogue(good, original),
            catalogue(original, good, good),
            catalogue(original, good, version = 0),
            catalogue(original, good.replace("#147170", "#CCEAE9")),
            catalogue(original, good.replace("#147170", "red")),
            catalogue(original, good.replace("#011817", "#FFFFFF")),
            catalogue(original, good.replace("Teal", "x".repeat(41))),
            catalogue(),
        ).forEach { json ->
            try {
                ColourCatalogues.parseCatalogue(json)
                fail("Accepted $json")
            } catch (expected: Exception) {
            }
        }
    }

    @Test
    fun choicesRoundTripThroughPreferencesAndBackups() {
        val choices = mapOf(
            "ICONOSTASIS" to DesignColours("teal", 0xFF123456.toInt(), -0.5f, 1.2f),
            "GRID" to DesignColours("rose"),
            "TODAY" to DesignColours(),
        )
        val decoded = decodeDesignColours(encodeDesignColours(choices))
        assertEquals(choices - "TODAY", decoded)
        assertEquals(mapOf("GRID" to DesignColours("rose")), decodeDesignColours("GRID:rose:-:0.00:1.00;bad;x:y:z:1:1;GRID2:ok:ZZZZZZ:0:1"))
        assertEquals(DesignColours.MAX_STRENGTH, decodeDesignColours("GRID:a:-:5:9")["GRID"]!!.strength)

        val draft = SettingsDraft(emptyList(), ReaderFontSettings(designColours = decoded), false)
        val restored = SettingsBackup.decode(SettingsBackup.encode(draft), draft)
        assertEquals(decoded, restored.font.designColours)
        val old = JSONObject(SettingsBackup.encode(draft)).apply { getJSONObject("font").remove("designColours") }
        assertTrue(SettingsBackup.decode(old.toString(), draft).font.designColours.isEmpty())
    }

    @Test
    fun publishedVersionsIgnoreAnythingUnexpected() {
        assertEquals(
            mapOf("ICONOSTASIS" to 2L),
            ColourCatalogueSync.parseVersions("""{"ICONOSTASIS":2,"bad key":3,"GRID":0,"TODAY":"x"}"""),
        )
        assertTrue(ColourCatalogueSync.parseVersions("not json").isEmpty())
        assertTrue(ColourCatalogueSync.parseVersions(null).isEmpty())
    }

    @Test
    fun strengthKeepsHueAndScalesSaturation() {
        val accent = 0xFF235E91.toInt()
        assertEquals(accent, withStrength(accent, 1f) or (0xFF shl 24))
        val muted = withStrength(accent, 0.4f)
        assertNotEquals(accent, muted)
        assertFalse(muted == withStrength(accent, 1.4f))
    }
}
