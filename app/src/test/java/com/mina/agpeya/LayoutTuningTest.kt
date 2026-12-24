package com.mina.agpeya

import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.LayoutTuning
import com.mina.agpeya.data.LayoutTunings
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LayoutTuningTest {
    private val bundle = File("src/main/assets/${LayoutTunings.FILE}").readText()

    @Test
    fun everyBundledNumberIsAcceptedAndBelongsToADesign() {
        val raw = JSONObject(bundle)
        val parsed = LayoutTunings.parse(bundle)
        val designs = AppLayoutStyle.entries.map { it.name }.toSet()
        assertEquals(raw.keys().asSequence().toSet(), parsed.keys)
        parsed.forEach { (design, tuning) ->
            assertTrue(design, design in designs)
            assertEquals(design, raw.getJSONObject(design).getJSONObject("values").keys().asSequence().toSet(), tuning.values.keys)
        }
    }

    /** A number nobody reads would look adjustable and change nothing. */
    @Test
    fun everyBundledNumberIsReadByTheCode() {
        val code = File("src/main/java/com/mina/agpeya").listFiles { file -> file.extension == "kt" }!!
            .joinToString("\n") { it.readText() }
        LayoutTunings.parse(bundle).forEach { (design, tuning) ->
            tuning.values.keys.forEach { key ->
                assertTrue("$design $key", Regex("tune(Dp|Count)?\\(\"${Regex.escape(key)}\"").containsMatchIn(code))
            }
        }
    }

    @Test
    fun aBadNumberIsSkippedAndTheRestKept() {
        val parsed = LayoutTunings.parse(
            """{"GRID":{"version":1,"values":{"image.maxSize":80,"huge":99999,"text":"12","Bad Key":3}},
               "TODAY":{"version":0,"values":{"a":1}},"MINIMAL":5}""",
        )
        assertEquals(mapOf("GRID" to LayoutTuning(1, mapOf("image.maxSize" to 80f))), parsed)
    }

    @Test
    fun anOverrideReplacesOnlyItsOwnNumbers() {
        val merged = LayoutTunings.merge(
            mapOf("GRID" to LayoutTuning(1, mapOf("a" to 1f, "b" to 2f)), "TODAY" to LayoutTuning(1, mapOf("c" to 3f))),
            mapOf("GRID" to LayoutTuning(2, mapOf("b" to 9f))),
        )
        assertEquals(LayoutTuning(2, mapOf("a" to 1f, "b" to 9f)), merged["GRID"])
        assertEquals(LayoutTuning(1, mapOf("c" to 3f)), merged["TODAY"])
    }
}
