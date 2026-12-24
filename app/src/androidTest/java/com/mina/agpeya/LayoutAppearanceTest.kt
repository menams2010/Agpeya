package com.mina.agpeya

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mina.agpeya.data.AppLayoutStyle
import com.mina.agpeya.data.PrayerLanguage
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.contextForLanguage
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Renders every home layout in light and dark, in Arabic and English, saves a screenshot of each, and checks
 * every piece of text: not cut off or ellipsized, and readable against the pixels actually behind it.
 * Screenshots and the report go to the app's external files, folder layout-check.
 */
@RunWith(AndroidJUnit4::class)
class LayoutAppearanceTest {
    @get:Rule
    val compose = createComposeRule()

    private data class Case(val style: AppLayoutStyle, val dark: Boolean, val language: PrayerLanguage) {
        val name get() = "${style.name}_${if (dark) "dark" else "light"}_${language.name.lowercase()}"
    }

    @Test
    fun everyLayoutShowsReadableUncutText() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val folder = File(app.getExternalFilesDir(null), "layout-check").apply { deleteRecursively(); mkdirs() }
        val cases = AppLayoutStyle.entries.flatMap { style ->
            listOf(false, true).flatMap { dark -> PrayerLanguage.entries.map { Case(style, dark, it) } }
        }
        var case by mutableStateOf(cases.first())
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val current = case
            val context = contextForLanguage(LocalContext.current, current.language)
            val palette = layoutPalette(current.style, current.dark)
            val scheme = appColorScheme(Color(palette.text), Color(palette.accent), Color(palette.surface), Color(palette.card))
            CompositionLocalProvider(
                LocalContext provides context,
                LocalConfiguration provides context.resources.configuration,
                LocalLayoutDirection provides if (current.language == PrayerLanguage.ARABIC) LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                MaterialTheme(colorScheme = scheme) {
                    CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
                        Box(Modifier.fillMaxSize().background(scheme.surface)) {
                            LayoutHomeScreen(
                                layout = current.style,
                                prayers = emptyList(),
                                fontSettings = ReaderFontSettings(layoutStyle = current.style),
                                onOpenPrayer = {},
                                onPrayerSettings = {},
                                onOpenEvents = {},
                            )
                        }
                    }
                }
            }
        }
        val report = StringBuilder()
        var problems = 0
        cases.forEach { next ->
            case = next
            compose.mainClock.advanceTimeBy(1_500)
            compose.waitForIdle()
            val bitmap = (1..3).firstNotNullOfOrNull {
                runCatching { compose.onRoot().captureToImage().asAndroidBitmap() }.getOrElse { compose.mainClock.advanceTimeBy(500); null }
            }
            if (bitmap == null) {
                problems++
                report.appendLine("${next.name}	NO SCREENSHOT	")
                return@forEach
            }
            File(folder, "${next.name}.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 90, it) }
            compose.onRoot(useUnmergedTree = true).fetchSemanticsNode().allNodes().forEach { node ->
                val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") ?: return@forEach
                val layouts = mutableListOf<TextLayoutResult>()
                val _ = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts)
                val layout = layouts.firstOrNull() ?: return@forEach
                val bounds = node.boundsInRoot
                if (bounds.width < 1f || bounds.height < 1f || bounds.right <= 0f || bounds.bottom <= 0f ||
                    bounds.left >= bitmap.width || bounds.top >= bitmap.height
                ) return@forEach
                val short = text.replace('\n', ' ').take(40)
                val ellipsized = (0 until layout.lineCount).any { layout.isLineEllipsized(it) }
                if (ellipsized || layout.multiParagraph.didExceedMaxLines) {
                    problems++
                    report.appendLine("${next.name}\tCUT\t$short")
                }
                val style = layout.layoutInput.style
                if (!style.color.isSpecified) return@forEach
                val background = backgroundBehind(bitmap, bounds, style.color) ?: return@forEach
                val ink = style.color.compositeOver(background)
                val ratio = colorContrast(ink.toArgb(), background.toArgb())
                val large = style.fontSize.value >= 18f || (style.fontSize.value >= 14f && (style.fontWeight?.weight ?: 400) >= 700)
                // A symbol with no letters or digits (a star, footprints) is a graphic: 3:1, as for other non-text graphics.
                val symbolOnly = text.none { it.isLetterOrDigit() }
                val needed = if (large || symbolOnly) 3f else 4.5f
                if (ratio < needed) {
                    problems++
                    report.appendLine("${next.name}\tCONTRAST ${"%.2f".format(ratio)} < $needed\t$short\t#${Integer.toHexString(ink.toArgb())} on #${Integer.toHexString(background.toArgb())}")
                }
            }
            File(folder, "report.tsv").writeText(report.toString())
        }
        assertTrue("$problems text problems; see ${folder.absolutePath}/report.tsv\n" + report.lines().take(40).joinToString("\n"), problems == 0)
    }

    private fun SemanticsNode.allNodes(): List<SemanticsNode> = listOf(this) + children.flatMap { it.allNodes() }

    /** The most common colour in the text's box that is not the text colour itself. */
    private fun backgroundBehind(bitmap: Bitmap, bounds: Rect, ink: Color): Color? {
        val left = bounds.left.toInt().coerceIn(0, bitmap.width - 1)
        val right = bounds.right.toInt().coerceIn(left + 1, bitmap.width)
        val top = bounds.top.toInt().coerceIn(0, bitmap.height - 1)
        val bottom = bounds.bottom.toInt().coerceIn(top + 1, bitmap.height)
        val inkArgb = ink.copy(alpha = 1f).toArgb()
        val counts = HashMap<Int, IntArray>()
        val step = maxOf(1, ((right - left) * (bottom - top) / 4000))
        var i = 0
        for (y in top until bottom) for (x in left until right) {
            if (i++ % step != 0) continue
            val pixel = bitmap.getPixel(x, y)
            if (distance(pixel, inkArgb) < 60) continue
            val key = (pixel shr 4) and 0x0F0F0F
            val entry = counts.getOrPut(key) { IntArray(4) }
            entry[0]++; entry[1] += (pixel shr 16) and 0xFF; entry[2] += (pixel shr 8) and 0xFF; entry[3] += pixel and 0xFF
        }
        val best = counts.values.maxByOrNull { it[0] } ?: return null
        return Color(best[1] / best[0], best[2] / best[0], best[3] / best[0])
    }

    private fun distance(a: Int, b: Int): Int =
        kotlin.math.abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)) +
            kotlin.math.abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)) +
            kotlin.math.abs((a and 0xFF) - (b and 0xFF))
}
