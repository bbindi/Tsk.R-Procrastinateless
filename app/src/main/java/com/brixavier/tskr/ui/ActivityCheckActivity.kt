package com.brixavier.tskr.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.lifecycleScope
import com.brixavier.tskr.scheduler.ActivityCheckRequest
import com.brixavier.tskr.scheduler.ReminderScheduler
import com.brixavier.tskr.ui.theme.ReminderAppTheme
import kotlinx.coroutines.launch

class ActivityCheckActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val request = ActivityCheckRequest.read(intent)
        if (request?.route != "extend") {
            finish()
            return
        }
        val scheduler = ReminderScheduler(this)
        lifecycleScope.launch {
            if (scheduler.activityCheckSession(request) == null) {
                finish()
                return@launch
            }
            setContent {
                ReminderAppTheme(darkTheme = isSystemInDarkTheme()) {
                    var minutes by rememberSaveable { mutableStateOf("") }
                    var saving by remember { mutableStateOf(false) }
                    val duration = minutes.toLongOrNull()?.takeIf { it in 1..(Long.MAX_VALUE / 60_000L) }
                    AlertDialog(
                        onDismissRequest = { if (!saving) finish() },
                        title = { Text("Extend Activity Mode") },
                        text = {
                            OutlinedTextField(
                                value = minutes,
                                onValueChange = { minutes = it },
                                label = { Text("Minutes") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        },
                        confirmButton = {
                            TextButton(enabled = duration != null && !saving, onClick = {
                                val durationMs = duration ?: return@TextButton
                                saving = true
                                lifecycleScope.launch {
                                    if (scheduler.actOnActivityCheck(request, durationMs * 60_000L) ||
                                        scheduler.activityCheckSession(request) == null
                                    ) {
                                        finish()
                                    } else {
                                        saving = false
                                    }
                                }
                            }) { Text("Extend") }
                        },
                        dismissButton = { TextButton(onClick = ::finish, enabled = !saving) { Text("Cancel") } }
                    )
                }
            }
        }
    }
}
