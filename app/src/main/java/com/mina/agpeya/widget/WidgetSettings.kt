package com.mina.agpeya.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mina.agpeya.R
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * Settings page for the combined "Agpeyaty" widgets: what each placed one shows, changed right away
 * since the choice lives with the widget, not in the saved app settings.
 */
@Composable
internal fun WidgetsSettingsCard(enabled: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Re-read on every return to the app, so a widget added from the home screen shows up.
    var visits by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) visits++ }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val placed by produceState<List<Pair<GlanceId, Set<WidgetItem>>>?>(null, visits) {
        value = placedCombinedWidgets(context)
    }
    var changed by remember { mutableStateOf(emptyMap<GlanceId, Set<WidgetItem>>()) }
    var transparency by remember { mutableFloatStateOf(widgetTransparency(context)) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // One transparency for every Agpeya widget, saved and drawn when the slider is let go.
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.ui_background_transparency), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.ui_percentage, (transparency * 100).roundToInt()))
                Slider(
                    value = transparency,
                    onValueChange = { transparency = it },
                    onValueChangeFinished = {
                        // Saved in whole percents, the steps the label shows.
                        transparency = (transparency * 100).roundToInt() / 100f
                        scope.launch { saveWidgetTransparency(context, transparency) }
                    },
                    valueRange = 0f..1f,
                    enabled = enabled,
                )
                Text(stringResource(R.string.ui_widget_transparency_help), style = MaterialTheme.typography.bodySmall)
            }
        }
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.widget_combined_name), style = MaterialTheme.typography.titleMedium)
                val widgets = placed ?: return@Column
                if (widgets.isEmpty()) {
                    Text(stringResource(R.string.ui_widgets_none), style = MaterialTheme.typography.bodySmall)
                } else {
                    Text(stringResource(R.string.ui_widgets_help), style = MaterialTheme.typography.bodySmall)
                    widgets.forEachIndexed { index, (id, saved) ->
                        if (widgets.size > 1) {
                            if (index > 0) HorizontalDivider()
                            Text(
                                stringResource(R.string.ui_widget_number, (index + 1).toString()),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        ItemOptionList(
                            selected = changed[id] ?: saved,
                            enabled = enabled,
                            onChange = { items ->
                                changed = changed + (id to items)
                                scope.launch { saveWidgetItems(context, id, items) }
                            },
                        )
                    }
                }
                if (canPinWidgets(context)) {
                    OutlinedButton(onClick = { pinCombinedWidget(context) }, enabled = enabled) {
                        Text(stringResource(R.string.ui_widgets_add))
                    }
                }
            }
        }
    }
}

private suspend fun placedCombinedWidgets(context: Context): List<Pair<GlanceId, Set<WidgetItem>>> =
    GlanceAppWidgetManager(context).getGlanceIds(CombinedWidget::class.java).map { id ->
        id to (widgetItems(getAppWidgetState(context, PreferencesGlanceStateDefinition, id)[WidgetItemsKey]) ?: DEFAULT_WIDGET_ITEMS)
    }

private fun canPinWidgets(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

/** Asks the launcher to place a combined widget; it opens the choice screen once placed. */
private fun pinCombinedWidget(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    AppWidgetManager.getInstance(context)
        .requestPinAppWidget(ComponentName(context, CombinedWidgetReceiver::class.java), null, null)
}
