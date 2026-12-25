package com.mina.agpeya

import android.content.Context
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.mina.agpeya.data.AppLayoutStyle

/**
 * TEMPORARY layout switcher for the review. Shows the current design name and counter with
 * previous/next buttons. Drag the bar to move it. Remove this file (and its call in MainActivity)
 * when the review is finished.
 */
@Composable
internal fun LayoutReviewPanel(
    current: AppLayoutStyle,
    onShow: (AppLayoutStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    val styles = remember { AppLayoutStyle.values().toList() }
    val index = styles.indexOf(current).coerceAtLeast(0)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    // The panel's position is kept in preferences, so it stays where it was dropped after a relaunch.
    val prefs = LocalContext.current.getSharedPreferences("layout_review", Context.MODE_PRIVATE)
    // Hidden until the owner asks for it (preference "hidden"). The preference "goto" opens a design by its number instead.
    LaunchedEffect(Unit) {
        val goto = prefs.getInt("goto", 0)
        if (goto in 1..styles.size) {
            prefs.edit { remove("goto") }
            onShow(styles[goto - 1])
        }
    }
    if (prefs.getBoolean("hidden", true)) return
    var dragX by remember { mutableFloatStateOf(prefs.getFloat("x", 0f)) }
    var dragY by remember { mutableFloatStateOf(prefs.getFloat("y", 0f)) }

    Surface(
        modifier = modifier
            .offset { IntOffset(dragX.toInt(), dragY.toInt()) }
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { prefs.edit { putFloat("x", dragX).putFloat("y", dragY) } },
                ) { change, drag ->
                    change.consume()
                    // In RTL the offset is mirrored, so the horizontal drag must be flipped.
                    dragX += if (rtl) -drag.x else drag.x
                    dragY += drag.y
                }
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // RTL row: the first child sits on the right. Previous (→) is on the right, Next (←) on the left.
            TextButton(
                onClick = { onShow(styles[(index - 1 + styles.size) % styles.size]) },
                modifier = Modifier.semantics { contentDescription = "Previous design" },
            ) { Text("→ السابق") }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(current.name, style = MaterialTheme.typography.titleSmall)
                Text("${index + 1} / ${styles.size}", style = MaterialTheme.typography.labelSmall)
            }
            TextButton(
                onClick = { onShow(styles[(index + 1) % styles.size]) },
                modifier = Modifier.semantics { contentDescription = "Next design" },
            ) { Text("التالي ←") }
        }
    }
}
