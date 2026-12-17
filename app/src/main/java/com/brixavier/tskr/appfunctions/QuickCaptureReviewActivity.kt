package com.brixavier.tskr.appfunctions

import android.app.KeyguardManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.brixavier.tskr.ReminderViewModelFactory
import com.brixavier.tskr.bloc.CaptureDraft
import com.brixavier.tskr.bloc.ReminderBloc
import com.brixavier.tskr.bloc.validTaskTitle
import com.brixavier.tskr.commitmentOccurrenceId
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.scheduler.ReminderScheduler
import com.brixavier.tskr.ui.QuickCaptureSheet
import com.brixavier.tskr.ui.theme.AppThemeMode
import com.brixavier.tskr.ui.theme.ReminderAppTheme
import java.util.UUID

class QuickCaptureReviewActivity : ComponentActivity() {
    private val bloc: ReminderBloc by viewModels {
        ReminderViewModelFactory(
            ReminderDatabase.getDatabase(applicationContext),
            ReminderScheduler(applicationContext),
            applicationContext
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (!deviceIsUnlocked()) {
            finish()
            return
        }
        if (savedInstanceState == null) {
            val id = commitmentOccurrenceId(intent.data?.schemeSpecificPart)
            val title = intent.getStringExtra(EXTRA_TITLE)
            if (intent.data?.scheme != REVIEW_SCHEME || id == null || title == null || !validTaskTitle(title)) {
                finish()
                return
            }
            bloc.restoreCapture(CaptureDraft(id = id, title = title), null)
        } else if (bloc.captureDraft.value == null) {
            // A recreated process has no live review or confirmation to resume.
            finish()
            return
        }

        val theme = getSharedPreferences("tsk_r_prefs", MODE_PRIVATE).getString("theme_mode", null)
        enableEdgeToEdge()
        setContent {
            val dark = when (theme) {
                AppThemeMode.LIGHT.name -> false
                AppThemeMode.DARK.name -> true
                else -> isSystemInDarkTheme()
            }
            ReminderAppTheme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize()) {
                    val draft by bloc.captureDraft.collectAsStateWithLifecycle()
                    LaunchedEffect(draft?.id) {
                        if (draft == null && !isFinishing) {
                            setResult(RESULT_OK)
                            finish()
                        }
                    }
                    draft?.let {
                        QuickCaptureSheet(
                            it,
                            onEdit = bloc::editQuickCaptureTitle,
                            onSubmit = { confirmReview() },
                            onDismiss = { if (bloc.captureDraft.value?.saving != true) finish() },
                            reviewOnly = true
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!deviceIsUnlocked()) finish()
    }

    private fun confirmReview() {
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) || isFinishing) return
        if (!deviceIsUnlocked()) {
            finish()
            return
        }
        val context = applicationContext
        bloc.submitReviewedCapture { context.deviceIsUnlocked() }
    }

    companion object {
        private const val REVIEW_SCHEME = "tskr-appfunction-review"
        private const val EXTRA_TITLE = "reviewTitle"

        internal fun prepare(context: Context, title: String): PendingIntent {
            val intent = Intent(context, QuickCaptureReviewActivity::class.java)
                .setData(Uri.fromParts(REVIEW_SCHEME, UUID.randomUUID().toString(), null))
                .putExtra(EXTRA_TITLE, title)
            return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT)
        }
    }
}

private fun Context.deviceIsUnlocked(): Boolean {
    val keyguard = getSystemService(KeyguardManager::class.java) ?: return false
    return !keyguard.isDeviceLocked && !keyguard.isKeyguardLocked
}
