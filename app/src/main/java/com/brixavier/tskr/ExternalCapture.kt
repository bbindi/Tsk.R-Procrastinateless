package com.brixavier.tskr

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.AtomicFile
import java.io.File
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.net.toUri
import java.util.UUID

internal const val ACTION_QUICK_CAPTURE = "com.brixavier.tskr.action.QUICK_CAPTURE"
private const val CAPTURE_DATA = "tskr-capture:/open"
private const val REVIEW_DATA = "tskr-commitment:/review"

internal sealed interface CaptureEntry {
    data object Open : CaptureEntry
    data class Share(val text: String) : CaptureEntry
    data object InvalidShare : CaptureEntry
}

internal fun captureEntry(
    action: String?,
    mime: String? = null,
    text: CharSequence? = null,
    hasAttachments: Boolean = false
): CaptureEntry? = when (action) {
    ACTION_QUICK_CAPTURE -> if (mime == null && !hasAttachments) CaptureEntry.Open else null
    Intent.ACTION_SEND -> if (mime == "text/plain" && !hasAttachments && !text.isNullOrBlank())
        CaptureEntry.Share(text.toString()) else CaptureEntry.InvalidShare
    Intent.ACTION_SEND_MULTIPLE -> CaptureEntry.InvalidShare
    else -> null
}

internal fun captureEntry(intent: Intent): CaptureEntry? {
    if (intent.action == ACTION_QUICK_CAPTURE) {
        val hasUnexpectedData = intent.dataString?.let { it != CAPTURE_DATA } ?: false
        return captureEntry(intent.action, intent.type, hasAttachments = hasUnexpectedData || intent.clipData != null)
    }
    if (intent.action != Intent.ACTION_SEND && intent.action != Intent.ACTION_SEND_MULTIPLE) return null
    return runCatching {
        val clip = intent.clipData
        val item = clip?.takeIf { it.itemCount == 1 }?.getItemAt(0)
        val hasAttachments = intent.data != null || intent.hasExtra(Intent.EXTRA_STREAM) ||
            intent.hasExtra(Intent.EXTRA_HTML_TEXT) ||
            (clip != null && (item == null || item.uri != null || item.intent != null || item.htmlText != null))
        captureEntry(intent.action, intent.type,
            intent.getCharSequenceExtra(Intent.EXTRA_TEXT) ?: item?.text, hasAttachments)
    }.getOrDefault(CaptureEntry.InvalidShare)
}

internal fun captureIntent(context: Context) = Intent(context, MainActivity::class.java)
    .setAction(ACTION_QUICK_CAPTURE)
    .setData(CAPTURE_DATA.toUri())
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

class CaptureEntryActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (val entry = captureEntry(intent)) {
            CaptureEntry.Open -> startActivity(captureIntent(this))
            is CaptureEntry.Share -> startActivity(captureIntent(this)
                .setAction(Intent.ACTION_SEND).setDataAndType(null, "text/plain").putExtra(Intent.EXTRA_TEXT, entry.text))
            CaptureEntry.InvalidShare -> android.widget.Toast.makeText(
                this, R.string.quick_capture_invalid_share, android.widget.Toast.LENGTH_SHORT
            ).show()
            null -> Unit
        }
        finish()
    }
}

class QuickCaptureTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // System UI owns keyguard dismissal and the launch as one operation.
            val pending = PendingIntent.getActivity(this, 0, captureIntent(this), PendingIntent.FLAG_IMMUTABLE)
            startActivityAndCollapse(pending)
        } else if (isLocked) {
            unlockAndRun(::launchLegacyCapture)
        } else {
            launchLegacyCapture()
        }
    }

    // API 26-33 only offers the Intent overload.
    @android.annotation.SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun launchLegacyCapture() {
        startActivityAndCollapse(captureIntent(this))
    }
}

internal const val ACTION_WIDGET_HANDOFF = "com.brixavier.tskr.action.WIDGET_HANDOFF"
private const val ACTION_WIDGET_REVIEW = "com.brixavier.tskr.action.WIDGET_REVIEW"
private const val ACTION_WIDGET_OCCURRENCE = "com.brixavier.tskr.action.WIDGET_OCCURRENCE"
private const val HANDOFF_TOKEN = "captureHandoff"

internal fun widgetReviewIntent(context: Context, occurrenceId: String? = null): Intent =
    Intent(context, LooseEndsRouteActivity::class.java)
        .setAction(if (occurrenceId == null) ACTION_WIDGET_REVIEW else ACTION_WIDGET_OCCURRENCE)
        .setData(occurrenceId?.let { Uri.fromParts("tskr-commitment", it, null) } ?: REVIEW_DATA.toUri())
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

internal sealed interface WidgetCommitmentRoute {
    data object Review : WidgetCommitmentRoute
    data class Occurrence(val id: String) : WidgetCommitmentRoute
}

internal fun commitmentOccurrenceId(value: String?): String? =
    value?.takeIf { it.length == 36 && runCatching { UUID.fromString(it).toString() == it }.getOrDefault(false) }

/** Single-use in-process handoff. The exported launcher cannot mint a review or exact-task route. */
internal object WidgetCommitmentHandoff {
    private var pending: Pair<String, WidgetCommitmentRoute>? = null

    @Synchronized fun issue(context: Context, route: WidgetCommitmentRoute): Intent {
        val token = UUID.randomUUID().toString()
        pending = token to route
        return Intent(context, MainActivity::class.java).setAction(ACTION_WIDGET_HANDOFF)
            .putExtra(HANDOFF_TOKEN, token)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }

    @Synchronized fun consume(intent: Intent): WidgetCommitmentRoute? {
        val (token, route) = pending ?: return null
        val received = runCatching { intent.getStringExtra(HANDOFF_TOKEN) }.getOrNull()
        if (intent.action != ACTION_WIDGET_HANDOFF || received != token) return null
        pending = null
        return route
    }
}

class LooseEndsRouteActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val route = when (intent.action) {
            ACTION_WIDGET_REVIEW -> WidgetCommitmentRoute.Review.takeIf { intent.dataString == REVIEW_DATA }
            ACTION_WIDGET_OCCURRENCE -> commitmentOccurrenceId(intent.data?.takeIf {
                it.scheme == "tskr-commitment" && it.fragment == null
            }?.schemeSpecificPart)?.let(WidgetCommitmentRoute::Occurrence)
            else -> null
        }
        if (route != null) startActivity(WidgetCommitmentHandoff.issue(this, route))
        finish()
    }
}

private const val CAPTURE_STATE_PREFIX = "tskr-capture-state-"

internal fun storeCaptureText(context: Context, state: Bundle, field: String, text: String) {
    val key = "capture.saved.$field"
    if (text.length <= 32_768) {
        state.putString(key, text)
        return
    }
    val id = UUID.randomUUID().toString()
    state.putString("$key.file", id)
    val file = AtomicFile(File(context.cacheDir, CAPTURE_STATE_PREFIX + id))
    val output = runCatching { file.startWrite() }.getOrNull() ?: return
    try {
        output.write(text.toByteArray(Charsets.UTF_8))
        file.finishWrite(output)
    } catch (_: java.io.IOException) {
        file.failWrite(output)
    }
}

internal fun restoreCaptureText(context: Context, state: Bundle, field: String): String? {
    val key = "capture.saved.$field"
    state.getString(key)?.let { return it }
    val id = commitmentOccurrenceId(state.getString("$key.file")) ?: return null
    val file = AtomicFile(File(context.cacheDir, CAPTURE_STATE_PREFIX + id))
    return try {
        file.readFully().toString(Charsets.UTF_8)
    } catch (_: java.io.IOException) {
        null
    } finally {
        file.delete()
    }
}
