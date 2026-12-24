package com.mina.agpeya.events

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.icu.text.TimeZoneNames
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.mina.agpeya.R
import com.mina.agpeya.prayerImage
import java.io.File
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val INVITATION_PATH = "/join"
private val CODE_IN_TEXT = Regex("(?<![a-z0-9])[a-f0-9]{32}(?![a-z0-9])")

/** The code follows «#», the part of an address that is never sent to the website. */
internal fun invitationLink(host: String, code: String): String =
    "https://$host$INVITATION_PATH#${PrayerEvent.invitationCode(code)}"

/** The invitation code in [text]: the code alone, the link, or the whole message that carried them. */
internal fun invitationCodeIn(text: String): String =
    CODE_IN_TEXT.findAll(text.lowercase(Locale.ROOT)).map { it.value }.distinct().singleOrNull()
        ?: throw EventValidationException(R.string.events_invalid_invitation)

/** What follows «#» in an invitation link that opened the app, or null when the app was opened another way. */
internal fun Intent.invitationText(host: String): String? {
    if (action != Intent.ACTION_VIEW || flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
    val link = data ?: return null
    if (link.scheme != "https" || link.host != host || link.path?.trimEnd('/') != INVITATION_PATH) return null
    return link.fragment.orEmpty()
}

/** The QR picture of [text], one pixel for each of its squares, always black on white. */
internal fun qrBitmap(text: String): Bitmap {
    val matrix = QRCodeWriter().encode(
        text, BarcodeFormat.QR_CODE, 0, 0,
        mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 4),
    )
    val pixels = IntArray(matrix.width * matrix.height) { index ->
        if (matrix[index % matrix.width, index / matrix.width]) Color.BLACK else Color.WHITE
    }
    return createBitmap(matrix.width, matrix.height).apply { setPixels(pixels, 0, width, 0, 0, width, height) }
}

/** The code on two lines, so that it can be read and typed. */
internal fun invitationCodeLines(code: String): String = code.chunked(16).joinToString("\n")

private fun whenText(event: PrayerEvent, context: Context): String {
    val zone = TimeZone.getDefault().id
    val place = TimeZoneNames.getInstance(context.resources.configuration.locales[0]).getExemplarLocationName(zone) ?: zone
    return context.getString(
        R.string.events_when_zone, formatEventDay(event.startsAt, context), formatEventClock(event.startsAt, context), place,
    )
}

internal fun invitationMessage(event: PrayerEvent, context: Context): String = context.getString(
    R.string.events_share_template, event.title, whenText(event, context),
    invitationLink(context.getString(R.string.invitation_host), event.id), event.id,
)

internal fun shareInvitationLink(event: PrayerEvent, context: Context) = context.startActivity(
    Intent.createChooser(
        Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, event.title)
            .putExtra(Intent.EXTRA_TEXT, invitationMessage(event, context)),
        context.getString(R.string.events_share_chooser),
    ),
)

/** Shares the picture with the message beside it, for the apps that keep both. */
internal suspend fun shareInvitationPicture(event: PrayerEvent, context: Context) {
    val uri = withContext(Dispatchers.IO) {
        val file = File(File(context.cacheDir, "invitations").apply { mkdirs() }, "invitation-${event.id.take(8)}.png")
        val picture = invitationPicture(event, context)
        try {
            file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } finally {
            picture.recycle()
        }
        FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }
    context.startActivity(Intent.createChooser(pictureIntent(uri, event, context), context.getString(R.string.events_share_chooser)))
}

private fun pictureIntent(uri: Uri, event: PrayerEvent, context: Context) = Intent(Intent.ACTION_SEND).setType("image/png")
    .putExtra(Intent.EXTRA_STREAM, uri)
    .putExtra(Intent.EXTRA_SUBJECT, event.title)
    .putExtra(Intent.EXTRA_TEXT, invitationMessage(event, context))
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    .apply { clipData = ClipData.newRawUri(null, uri) }

private const val PICTURE_WIDTH = 1080
private const val PICTURE_ART = 700
private const val PICTURE_MARGIN = 64
private const val PICTURE_GAP = 32
private const val PICTURE_QR = 620

/** The picture that is sent: the same light colours in every theme, so that it always scans and prints. */
internal fun invitationPicture(event: PrayerEvent, context: Context): Bitmap {
    val width = PICTURE_WIDTH - 2 * PICTURE_MARGIN
    fun line(text: String, size: Float, face: Typeface = Typeface.DEFAULT): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0x14, 0x20, 0x1E)
            textSize = size
            typeface = face
        }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER).build()
    }
    val above = listOf(
        line(context.getString(R.string.events_picture_heading), 42f),
        line(event.title, 64f, Typeface.DEFAULT_BOLD),
        line(whenText(event, context), 42f),
    )
    val below = listOf(
        line(context.getString(R.string.events_picture_info), 36f),
        line(invitationCodeLines(event.id), 38f, Typeface.MONOSPACE),
    )
    val height = PICTURE_ART + PICTURE_QR + 2 * PICTURE_MARGIN + (above + below).sumOf { it.height + PICTURE_GAP }
    val picture = createBitmap(PICTURE_WIDTH, height)
    val canvas = Canvas(picture)
    canvas.drawColor(Color.rgb(0xF2, 0xF6, 0xF5))

    val art = BitmapFactory.decodeResource(
        context.resources, prayerImage(event.prayers.first().key), BitmapFactory.Options().apply { inScaled = false },
    )
    // Cut inside the picture's own rounded frame.
    val inset = (art.width * 0.06f).toInt()
    val cutWidth = art.width - 2 * inset
    val cutHeight = (cutWidth * PICTURE_ART / PICTURE_WIDTH).coerceAtMost(art.height - 2 * inset)
    val top = ((art.height - cutHeight) * 0.45f).toInt()
    canvas.drawBitmap(
        art, Rect(inset, top, inset + cutWidth, top + cutHeight), Rect(0, 0, PICTURE_WIDTH, PICTURE_ART),
        Paint(Paint.FILTER_BITMAP_FLAG),
    )
    art.recycle()

    var y = PICTURE_ART + PICTURE_MARGIN
    fun draw(layout: StaticLayout) {
        canvas.withTranslation(PICTURE_MARGIN.toFloat(), y.toFloat()) { layout.draw(this) }
        y += layout.height + PICTURE_GAP
    }
    above.forEach(::draw)
    val qr = qrBitmap(invitationLink(context.getString(R.string.invitation_host), event.id))
    val left = (PICTURE_WIDTH - PICTURE_QR) / 2
    val box = RectF(left.toFloat(), y.toFloat(), (left + PICTURE_QR).toFloat(), (y + PICTURE_QR).toFloat())
    canvas.drawRoundRect(box, 48f, 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    // A whole number of pixels for each square keeps the edges sharp.
    val side = PICTURE_QR / qr.width * qr.width
    val start = left + (PICTURE_QR - side) / 2
    val qrTop = y + (PICTURE_QR - side) / 2
    canvas.drawBitmap(qr, null, Rect(start, qrTop, start + side, qrTop + side), Paint().apply { isFilterBitmap = false })
    qr.recycle()
    y += PICTURE_QR + PICTURE_GAP
    below.forEach(::draw)
    return picture
}
