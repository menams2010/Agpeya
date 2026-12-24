package com.mina.agpeya

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mina.agpeya.data.LayoutTuning
import kotlin.math.roundToInt

/** The numbers of the home design being shown; [LayoutHomeScreen] provides them. */
internal val LocalLayoutTuning = staticCompositionLocalOf { LayoutTuning.EMPTY }

/** A plain number such as a proportion or an offset. [key] names the role, then what it sets: "image.maxSize". */
@Composable
@ReadOnlyComposable
internal fun tune(key: String, fallback: Float): Float = LocalLayoutTuning.current.values[key] ?: fallback

/** A size or gap; never negative, because Compose rejects a negative size or padding. */
@Composable
@ReadOnlyComposable
internal fun tuneDp(key: String, fallback: Dp): Dp = tune(key, fallback.value).coerceAtLeast(0f).dp

/** A count, kept inside [range]. */
@Composable
@ReadOnlyComposable
internal fun tuneCount(key: String, fallback: Int, range: IntRange): Int =
    tune(key, fallback.toFloat()).roundToInt().coerceIn(range)
