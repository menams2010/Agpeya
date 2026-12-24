package com.mina.agpeya.events

import android.content.ClipData
import android.content.ClipboardManager
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.mina.agpeya.HourArt
import com.mina.agpeya.LayoutSpacing
import com.mina.agpeya.MessageDialog
import com.mina.agpeya.R
import com.mina.agpeya.data.ReaderFontSettings
import java.io.IOException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventSheet(onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = LayoutSpacing.Screen).padding(bottom = LayoutSpacing.Section),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            content = content,
        )
    }
}

/** One invitation in its three forms: the QR picture, the link and the code. */
@Composable
internal fun InviteSheet(event: PrayerEvent, now: Long, fontSettings: ReaderFontSettings, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val host = stringResource(R.string.invitation_host)
    val qr = remember(event.id, host) { qrBitmap(invitationLink(host, event.id)).asImageBitmap() }
    var sharing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    val centered = MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.Center)
    val title = @Composable {
        EventReadingText(
            stringResource(R.string.events_invite_title), fontSettings, heading = true, onCard = true,
            style = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
        )
        EventReadingText(
            event.title + " · " + eventDayText(event.startsAt, now) + " " + formatEventClock(event.startsAt, context),
            fontSettings, onCard = true, style = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Center),
        )
    }
    val picture = @Composable {
        Image(
            qr, contentDescription = stringResource(R.string.events_qr_description), filterQuality = FilterQuality.None,
            modifier = Modifier.clip(MaterialTheme.shapes.medium).background(Color.White).size(232.dp),
        )
    }
    val scanInfo = @Composable {
        EventReadingText(stringResource(R.string.events_qr_info), fontSettings, onCard = true, style = centered)
    }
    val shareButtons = @Composable {
        EventPrimaryButton(onClick = { shareInvitationLink(event, context) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.events_share_link))
        }
        EventOutlinedButton(
            enabled = !sharing,
            onClick = {
                sharing = true
                failed = false
                scope.launch {
                    try {
                        shareInvitationPicture(event, context)
                    } catch (error: IOException) {
                        Log.e("PrayerEvents", "Unable to write the invitation picture", error)
                        failed = true
                    } finally {
                        sharing = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.events_share_qr)) }
    }
    EventSheet(onClose) {
        // On its side the phone shows the buttons beside the QR picture, so sharing needs no scrolling.
        if (isLandscape()) Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Section),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            picture()
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item),
            ) {
                title()
                shareButtons()
                scanInfo()
            }
        } else {
            title()
            picture()
            scanInfo()
            shareButtons()
        }
        if (failed) EventReadingText(stringResource(R.string.events_share_qr_error), fontSettings, onCard = true, style = centered)
        Card(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = LayoutSpacing.CardPadding, vertical = LayoutSpacing.Item),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    EventReadingText(
                        stringResource(R.string.events_invitation_code), fontSettings, onCard = true,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        invitationCodeLines(event.id),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace, textDirection = TextDirection.Ltr,
                        ),
                    )
                }
                TextButton(onClick = {
                    context.getSystemService(ClipboardManager::class.java)
                        .setPrimaryClip(ClipData.newPlainText(event.title, event.id))
                    copied = true
                }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(if (copied) R.string.events_copied else R.string.events_copy))
                }
            }
        }
        EventReadingText(stringResource(R.string.events_invite_info), fontSettings, onCard = true, style = centered)
    }
}

/** Joining: first the link or code, then the gathering itself to look at before saying yes. */
@Composable
internal fun JoinInvitation(join: JoinState, now: Long, busy: Boolean, fontSettings: ReaderFontSettings, viewModel: EventsViewModel) {
    val event = join.event
    if (event == null) MessageDialog(
        onDismissRequest = { if (!busy) viewModel.closeJoin() },
        title = { Text(stringResource(R.string.events_join_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                Text(stringResource(R.string.events_join_info))
                OutlinedTextField(
                    value = join.text, onValueChange = viewModel::editInvitation, singleLine = true,
                    enabled = !busy, label = { Text(stringResource(R.string.events_invitation)) },
                    isError = join.error != null,
                    supportingText = join.error?.let { { Text(it) } },
                    textStyle = MaterialTheme.typography.bodyLarge,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && join.text.isNotBlank(), onClick = viewModel::findInvitation) {
                Text(stringResource(if (busy) R.string.events_finding else R.string.events_find))
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = viewModel::closeJoin) { Text(stringResource(R.string.events_back)) }
        },
    ) else EventSheet(viewModel::closeJoin) {
        val context = LocalContext.current
        val centered = MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.Center)
        EventReadingText(
            stringResource(R.string.events_join_title), fontSettings, heading = true, onCard = true,
            style = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
        )
        EventActionCard {
            Row(horizontalArrangement = Arrangement.spacedBy(LayoutSpacing.Item)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LayoutSpacing.Text)) {
                    EventBadge(eventStartsIn(event.startsAt, now) ?: stringResource(R.string.events_live), filled = event.startsAt <= now)
                    EventReadingText(event.title, fontSettings, heading = true, onCard = true, style = MaterialTheme.typography.titleLarge)
                    EventReadingText(eventRangeText(event, now), fontSettings, onCard = true)
                    EventReadingText(
                        stringResource(R.string.events_your_time), fontSettings, onCard = true,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                HourArt(event.prayers.first().key, Modifier.size(96.dp), MaterialTheme.shapes.medium)
            }
            EventPrayerSteps(event, event.prayers, fontSettings, context)
        }
        EventReadingText(join.error ?: stringResource(R.string.events_join_saved_info), fontSettings, onCard = true, style = centered)
        EventPrimaryButton(onClick = viewModel::joinFound, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.events_join))
        }
        TextButton(onClick = viewModel::closeJoin, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.events_back))
        }
    }
}
