package com.mina.agpeya.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.lifecycle.lifecycleScope
import com.mina.agpeya.AgpeyaTheme
import com.mina.agpeya.R
import com.mina.agpeya.data.PrayerSettingsRepository
import com.mina.agpeya.data.ReaderFontSettings
import com.mina.agpeya.data.localizedContext
import kotlinx.coroutines.launch

/** Chooses what one combined widget shows, when it is placed and again from the launcher later. */
class WidgetConfigActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(localizedContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        // Backing out leaves a newly placed widget unplaced, as the launcher expects.
        setResult(RESULT_CANCELED, result)
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        val glanceId = GlanceAppWidgetManager(this).getGlanceIdBy(appWidgetId)
        val repository = PrayerSettingsRepository(this)
        lifecycleScope.launch {
            val saved = widgetStyle(
                getAppWidgetState(this@WidgetConfigActivity, PreferencesGlanceStateDefinition, glanceId)[WidgetStyleKey],
            )
            setContent {
                val font by repository.readerFontSettings.collectAsState(ReaderFontSettings())
                AgpeyaTheme(
                    textColor = Color(font.uiTextColor ?: font.color),
                    accentColor = Color(font.accentColor),
                    surfaceColor = font.surfaceColor?.let(::Color),
                    cardColor = font.cardColor?.let(::Color),
                ) {
                    val scope = rememberCoroutineScope()
                    StylePicker(
                        initial = saved,
                        onCancel = ::finish,
                        onSave = { style ->
                            scope.launch {
                                val app = applicationContext
                                updateAppWidgetState(app, glanceId) { it[WidgetStyleKey] = style.name }
                                CombinedWidget().update(app, glanceId)
                                setResult(RESULT_OK, result)
                                finish()
                            }
                        },
                    )
                }
            }
        }
    }
}

internal val styleOptions = listOf(
    Triple(WidgetStyle.AUTO, R.string.widget_style_auto, R.string.widget_style_auto_description),
    Triple(WidgetStyle.HOUR, R.string.widget_hour_name, R.string.widget_hour_description),
    Triple(WidgetStyle.DAY, R.string.widget_day_name, R.string.widget_day_description),
    Triple(WidgetStyle.REMINDER, R.string.widget_reminder_name, R.string.widget_reminder_description),
    Triple(WidgetStyle.VERSE, R.string.widget_verse_name, R.string.widget_verse_description),
)

@Composable
private fun StylePicker(initial: WidgetStyle, onCancel: () -> Unit, onSave: (WidgetStyle) -> Unit) {
    var selected by remember { mutableStateOf(initial) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.safeDrawingPadding().padding(16.dp)) {
            Text(
                stringResource(R.string.widget_style_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(16.dp))
            Card(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                StyleOptionList(
                    selected = selected,
                    onSelect = { selected = it },
                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                TextButton(onClick = onCancel) { Text(stringResource(R.string.ui_cancel)) }
                Button(onClick = { onSave(selected) }) { Text(stringResource(R.string.ui_save)) }
            }
        }
    }
}

/** The five choices as radio rows; shared by the choice screen and the Widgets settings page. */
@Composable
internal fun StyleOptionList(
    selected: WidgetStyle,
    onSelect: (WidgetStyle) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(modifier.selectableGroup()) {
        styleOptions.forEach { (style, title, description) ->
            Row(
                Modifier.fillMaxWidth()
                    .selectable(selected = selected == style, enabled = enabled, role = Role.RadioButton) { onSelect(style) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = selected == style, onClick = null, enabled = enabled)
                Column(Modifier.padding(start = 12.dp)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
