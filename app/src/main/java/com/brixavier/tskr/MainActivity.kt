package com.brixavier.tskr

import android.Manifest
import android.app.AlarmManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.StrokeCap
import com.brixavier.tskr.ui.TskRSpacing
import com.brixavier.tskr.ui.TskRTextButton
import com.brixavier.tskr.update.InAppUpdateManager
import com.brixavier.tskr.update.InAppUpdateStatus
import com.brixavier.tskr.update.PlayInAppUpdateManager
import androidx.compose.foundation.BorderStroke
 import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.brixavier.tskr.model.CalendarViewMode
import androidx.compose.foundation.ScrollState
import java.time.LocalDate
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import com.brixavier.tskr.ui.theme.TskRMotion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.brixavier.tskr.model.Plan
import com.brixavier.tskr.ui.AddPlanBottomSheet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.core.content.edit
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.*
import com.brixavier.tskr.ad.AdConsentManager
import com.brixavier.tskr.ad.AdManager
import com.brixavier.tskr.ad.AdMobManager
import com.brixavier.tskr.ad.UmpConsentManager
import com.brixavier.tskr.review.InAppReviewManager
import com.brixavier.tskr.review.PlayInAppReviewManager
import com.brixavier.tskr.bloc.ReminderBloc
import com.brixavier.tskr.bloc.ReminderEvent
import com.brixavier.tskr.data.SkipTarget
import com.brixavier.tskr.ui.SkipAction
import com.brixavier.tskr.bloc.ReminderState
import com.brixavier.tskr.data.ReminderDatabase
import com.brixavier.tskr.data.readPersonalInsights
import com.brixavier.tskr.bloc.workPeriodClockChanges
import com.brixavier.tskr.model.ReminderOccurrence
import com.brixavier.tskr.personality.ActionType
import com.brixavier.tskr.personality.BehavioralContextResolver
import com.brixavier.tskr.personality.PersonalityContext
import com.brixavier.tskr.personality.PersonalityEngine
import com.brixavier.tskr.personality.PersonalityIntensity
import androidx.lifecycle.lifecycleScope
import com.brixavier.tskr.scheduler.AlarmDelivery
import com.brixavier.tskr.scheduler.ReminderScheduler
import com.brixavier.tskr.sound.NotificationChannelManager
import com.brixavier.tskr.sound.SharedPreferencesSoundStore
import com.brixavier.tskr.sound.SoundResolver
import com.brixavier.tskr.sound.SoundSourceCategory
import com.brixavier.tskr.sound.SoundType
import com.brixavier.tskr.ui.BackupRecoveryScreen
import com.brixavier.tskr.ui.BackupScreenModel
import com.brixavier.tskr.ui.PersonalInsightsScreen
import com.brixavier.tskr.ui.PlanDetailScreen
import com.brixavier.tskr.ui.PlanFilter
import com.brixavier.tskr.scheduler.ActivityStatusNotification
import com.brixavier.tskr.ui.ActivityModeControls
import com.brixavier.tskr.ui.OccurrenceScheduleControls
import com.brixavier.tskr.ui.ReminderDetailScreen
import com.brixavier.tskr.ui.QuickCaptureSheet
import com.brixavier.tskr.bloc.CaptureDraft
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.conflate
import android.widget.Toast
import com.brixavier.tskr.ui.ReminderScreen
import com.brixavier.tskr.ui.Screen
import com.brixavier.tskr.ui.TaskFilter
import com.brixavier.tskr.ui.WelcomeScreen
import com.brixavier.tskr.ui.WhatsNewWalkthrough
import com.brixavier.tskr.ui.OnboardingDestination
import com.brixavier.tskr.ui.hasSeenV3Introduction
import com.brixavier.tskr.ui.onboardingDestination
import com.brixavier.tskr.ui.saveV3Introduction
import com.brixavier.tskr.ui.theme.AppThemeMode
import com.brixavier.tskr.ui.theme.ReminderAppTheme
import com.brixavier.tskr.widget.WidgetUpdateWorker
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Main Android Entry point of the application.
 * Hooks up the [ReminderBloc] to the Composable UI [ReminderScreen].
 */
class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_ADD_SHEET = "EXTRA_OPEN_ADD_SHEET"
        const val SCHEDULE_OPTIONS_ROUTE = "schedule-options"
        const val ACTIVITY_START_ROUTE = "start-task"
        const val EXTRA_OPEN_REMINDER_ID = "EXTRA_OPEN_REMINDER_ID"
    }

    private val backupScreenModel: BackupScreenModel by viewModels()

    private val reminderBloc: ReminderBloc by viewModels {
        ReminderViewModelFactory(
            ReminderDatabase.getDatabase(applicationContext),
            ReminderScheduler(applicationContext),
            applicationContext
        )
    }

    private val requestNotificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> updatePermissionStates() }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!routeCaptureIntent(intent)) {
            setIntent(intent)
            navigationIntent = intent
        }
    }

    private var navigationIntent by mutableStateOf<Intent?>(null)
    private var widgetCommitmentRoute by mutableStateOf<WidgetCommitmentRoute?>(null)

    private fun routeCaptureIntent(request: Intent): Boolean {
        val entry = captureEntry(request)
        when (entry) {
            CaptureEntry.Open -> reminderBloc.openQuickCapture()
            is CaptureEntry.Share -> reminderBloc.offerSharedCapture(entry.text)
            CaptureEntry.InvalidShare -> Toast.makeText(this, R.string.quick_capture_invalid_share, Toast.LENGTH_SHORT).show()
            null -> if (request.action == ACTION_WIDGET_HANDOFF) {
                WidgetCommitmentHandoff.consume(request)?.let { widgetCommitmentRoute = it }
            } else if (request.action != ACTION_QUICK_CAPTURE) return false
        }
        return true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        reminderBloc.captureDraft.value?.let { draft ->
            outState.putString("capture.saved.id", draft.id)
            storeCaptureText(this, outState, "title", draft.title)
        }
        reminderBloc.captureSharedConflict.value?.let { storeCaptureText(this, outState, "shared", it) }
        when (val route = widgetCommitmentRoute) {
            WidgetCommitmentRoute.Review -> outState.putBoolean("capture.saved.review", true)
            is WidgetCommitmentRoute.Occurrence -> outState.putString("capture.saved.occurrence", route.id)
            null -> Unit
        }
        pendingSoundPickerType?.let { outState.putString("sound.pending.picker.type", it.name) }
        super.onSaveInstanceState(outState)
    }

    private val isExactAlarmAllowed = mutableStateOf(true)
    private val isBatteryOptimizationIgnored = mutableStateOf(true)
    private val isFullScreenIntentAllowed = mutableStateOf(true)

    private var pendingSoundPickerType: SoundType? = null

    private var soundStateVersion by mutableStateOf(0)

    private val soundPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            val type = pendingSoundPickerType ?: return@registerForActivityResult
            val store = SharedPreferencesSoundStore(this)
            if (uri != null && !RingtoneManager.isDefault(uri)) {
                store.setSoundUri(type, uri.toString())
            } else {
                store.resetSoundUri(type)
            }
            NotificationChannelManager.getOrCreateNotificationChannel(this, type, store)
            soundStateVersion++
        }
    }

    private fun launchSoundPicker(type: SoundType, category: SoundSourceCategory) {
        val store = SharedPreferencesSoundStore(this)
        val currentUri = SoundResolver.resolveSoundUri(this, store, type)
        val pickerType = SoundResolver.ringtoneManagerType(category)
        val categoryLabel = when (category) {
            SoundSourceCategory.ALARM -> "Alarms"
            SoundSourceCategory.RINGTONE -> "Ringtones"
            SoundSourceCategory.NOTIFICATION -> "Notifications"
        }

        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, pickerType)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, when (type) {
                SoundType.NORMAL -> "Default Reminders · $categoryLabel"
                SoundType.TIMER_END -> "Focus & Work Period End · $categoryLabel"
                SoundType.IMPORTANT, SoundType.MISSION_MODE -> "Mission Mode & Important · $categoryLabel"
            })
            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, currentUri)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, SoundResolver.getDefaultSystemUri(type))
        }

        pendingSoundPickerType = type
        try {
            soundPickerLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            pendingSoundPickerType = null
            Toast.makeText(this, "No sound picker available on this device.", Toast.LENGTH_SHORT).show()
        }
    }

    private val updateLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        inAppUpdateManager.onUpdateFlowResult(result.resultCode)
    }

    private val inAppUpdateManager: InAppUpdateManager by lazy {
        PlayInAppUpdateManager(this)
    }

    private val adConsentManager: AdConsentManager by lazy {
        UmpConsentManager(this)
    }

    private val adManager: AdManager by lazy {
        AdMobManager(adConsentManager)
    }

    private val inAppReviewManager: InAppReviewManager by lazy {
        PlayInAppReviewManager(this)
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) { ReminderScheduler(this@MainActivity).recoverOnForeground() }
        updatePermissionStates()
        inAppUpdateManager.checkForUpdate()
        val prefs = getSharedPreferences("tsk_r_prefs", MODE_PRIVATE)
        val onboardingComplete = !prefs.getBoolean("isFirstRun", true) && hasSeenV3Introduction(prefs)
        if (onboardingComplete) {
            inAppReviewManager.requestReviewIfEligible(this)
        }
        if (adManager.canRequestAds.value) {
            adManager.initializeSdk(this)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        inAppUpdateManager.unregisterListener()
    }

    private fun updatePermissionStates() {
        isExactAlarmAllowed.value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()
        } else {
            true
        }
        isBatteryOptimizationIgnored.value = (getSystemService(POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(packageName)
        isFullScreenIntentAllowed.value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            getSystemService(android.app.NotificationManager::class.java).canUseFullScreenIntent()
        } else {
            true
        }
    }

    private fun getAppVersion(): String {
        return try {
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                packageManager.getPackageInfo(packageName, 0)
            }
            packageInfo.versionName ?: BuildConfig.VERSION_NAME
        } catch (_: Exception) {
            BuildConfig.VERSION_NAME
        }
    }

    private fun openBatterySettings() {
        // Jump straight to Tsk.R's own App Info screen (Play-policy compliant; avoids scrolling
        // through the full installed-apps list to locate Tsk.R).
        val appDetailsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
        }
        try {
            startActivity(appDetailsIntent)
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: Exception) {
                runCatching { startActivity(Intent(Settings.ACTION_SETTINGS)) }
            }
        }
    }

    private fun openFullScreenIntentSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                val intent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                    data = Uri.fromParts("package", packageName, null)
                }
                startActivity(intent)
            } catch (_: Exception) {
                val fallback = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                }
                runCatching { startActivity(fallback) }
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            pendingSoundPickerType = savedInstanceState.getString("sound.pending.picker.type")?.let { name ->
                runCatching { SoundType.valueOf(name) }.getOrNull()
            }
            widgetCommitmentRoute = when {
                savedInstanceState.getBoolean("capture.saved.review") -> WidgetCommitmentRoute.Review
                else -> commitmentOccurrenceId(savedInstanceState.getString("capture.saved.occurrence"))
                    ?.let(WidgetCommitmentRoute::Occurrence)
            }
            val title = restoreCaptureText(this, savedInstanceState, "title")
            val shared = restoreCaptureText(this, savedInstanceState, "shared")
            val id = savedInstanceState.getString("capture.saved.id")
            val restored = if (id != null && title != null) CaptureDraft(id, title) else null
            val lost = (id != null && title == null && reminderBloc.captureDraft.value == null) ||
                (savedInstanceState.containsKey("capture.saved.shared.file") && shared == null &&
                    reminderBloc.captureSharedConflict.value == null)
            reminderBloc.restoreCapture(restored, shared)
            if (lost) Toast.makeText(this, R.string.quick_capture_restore_large, Toast.LENGTH_LONG).show()
        }
        if (routeCaptureIntent(intent)) setIntent(Intent(this, MainActivity::class.java))
        else navigationIntent = intent
        WindowCompat.enableEdgeToEdge(window)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = true
        }
        
        val sharedPref = getSharedPreferences("tsk_r_prefs", MODE_PRIVATE)
        enqueueWidgetUpdate()
        if (savedInstanceState == null) {
            inAppReviewManager.eligibilityEngine.recordSessionLaunch()
        }
        adManager.gatherConsentAndInitialize(this)
        
        setContent {
            val themeModeStr = sharedPref.getString("theme_mode", AppThemeMode.SYSTEM.name) ?: AppThemeMode.SYSTEM.name
            var currentThemeMode by remember {
                mutableStateOf(
                    try {
                        AppThemeMode.valueOf(themeModeStr)
                    } catch (_: Exception) {
                        AppThemeMode.SYSTEM
                    }
                )
            }

            val isSystemDark = isSystemInDarkTheme()
            val isDark = when (currentThemeMode) {
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
                AppThemeMode.SYSTEM -> isSystemDark
            }

            SideEffect {
                WindowInsetsControllerCompat(window, window.decorView).run {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }

            ReminderAppTheme(darkTheme = isDark) {
                var isFirstRun by remember { 
                    mutableStateOf(sharedPref.getBoolean("isFirstRun", true)) 
                }
                var v3Seen by remember { mutableStateOf(hasSeenV3Introduction(sharedPref)) }
                var showWhatsNewReplay by rememberSaveable { mutableStateOf(false) }
                var activeTab by rememberSaveable { mutableStateOf(Screen.Home) }
                val onboarding = onboardingDestination(isFirstRun, v3Seen, showWhatsNewReplay)

                val personalityEngine = remember { PersonalityEngine() }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (onboarding == OnboardingDestination.WELCOME) {
                        WelcomeScreen(
                            personalityEngine = personalityEngine,
                            onAlarmPermissionRequest = { checkAndRequestExactAlarmPermission() },
                            onNotificationPermissionRequest = { checkAndRequestNotificationsPermission() },
                            onBatteryOptimizationRequest = { openBatterySettings() },
                            onProceed = {
                                sharedPref.edit {
                                    putBoolean("isFirstRun", false)
                                }
                                isFirstRun = false
                            }
                        )
                    } else if (onboarding == OnboardingDestination.INTRODUCTION) {
                        WhatsNewWalkthrough(
                            isSettingsReplay = showWhatsNewReplay,
                            onDismiss = { showWhatsNewReplay = false },
                            onFinish = { outcome ->
                                if (showWhatsNewReplay) {
                                    showWhatsNewReplay = false
                                    true
                                } else {
                                    val saved = withContext(Dispatchers.IO) { saveV3Introduction(sharedPref, outcome) }
                                    if (saved) v3Seen = true
                                    saved
                                }
                            }
                        )
                    } else {
                        val state by reminderBloc.state.collectAsStateWithLifecycle()
                        val captureDraft by reminderBloc.captureDraft.collectAsStateWithLifecycle()
                        val sharedConflict by reminderBloc.captureSharedConflict.collectAsStateWithLifecycle()
                        val firstSchedule by reminderBloc.firstScheduleState.collectAsStateWithLifecycle()
                        val unscheduled by reminderBloc.pendingUnscheduledTasks.collectAsStateWithLifecycle(emptyList())
                        val updateStatus by inAppUpdateManager.updateStatus.collectAsStateWithLifecycle()
                        val isPrivacyRequired by adManager.isPrivacyOptionsRequired.collectAsStateWithLifecycle()
                        val shouldOpenSheet = intent.getBooleanExtra(EXTRA_OPEN_ADD_SHEET, false)
                        var initialSheetShow by rememberSaveable { mutableStateOf(shouldOpenSheet) }
                        
                        var selectedReminderId by rememberSaveable {
                            val id = intent.getStringExtra(EXTRA_OPEN_REMINDER_ID)
                            if (id != null) {
                                intent.removeExtra(EXTRA_OPEN_REMINDER_ID)
                            }
                            mutableStateOf(id)
                        }

                        var scheduleAlert by remember { mutableStateOf<AlarmDelivery?>(null) }
                        var startPromptId by remember { mutableStateOf<String?>(null) }
                        var activityManagementId by rememberSaveable { mutableStateOf<String?>(null) }
                        var showBackup by rememberSaveable { mutableStateOf(false) }
                        var selectedPlanId by rememberSaveable { mutableStateOf<String?>(null) }
                        var returnToPlanIdAfterTaskSheet by rememberSaveable { mutableStateOf<String?>(null) }
                        var editingPlan by remember { mutableStateOf<Plan?>(null) }
                        var showPlanSheet by remember { mutableStateOf(false) }
                        var taskPreselectedPlanId by rememberSaveable { mutableStateOf<String?>(null) }
                        var taskPreselectedReminderId by rememberSaveable { mutableStateOf<String?>(null) }
                        var taskPreselectedOccurrenceId by rememberSaveable { mutableStateOf<String?>(null) }
                        var strictOccurrenceId by rememberSaveable { mutableStateOf<String?>(null) }
                        var taskFilter by rememberSaveable { mutableStateOf(TaskFilter.ALL) }
                        var taskSearch by rememberSaveable { mutableStateOf("") }
                        val taskListState = rememberLazyListState()
                        var libraryDetails by rememberSaveable { mutableStateOf(false) }
                        var returnToLibraryTaskId by rememberSaveable { mutableStateOf<String?>(null) }

                        fun openTaskDetails(id: String?, fromLibrary: Boolean = false) {
                            selectedReminderId = id
                            libraryDetails = fromLibrary
                        }
                        val calendarDate = rememberSaveable { mutableStateOf(LocalDate.now()) }
                        val calendarMode = rememberSaveable { mutableStateOf(CalendarViewMode.MONTH) }
                        val calendarScroll = rememberSaveable(
                            calendarDate.value, calendarMode.value, saver = ScrollState.Saver
                        ) { ScrollState(0) }
                        var selectedPlanFilter by rememberSaveable { mutableStateOf(PlanFilter.ACTIVE) }
                        val planEntryStates = rememberSaveableStateHolder()
                        val activePlansState = rememberLazyListState()
                        val completedPlansState = rememberLazyListState()

                        val snackbarHostState = remember { SnackbarHostState() }

                        LaunchedEffect(state?.activeNotification?.eventId) {
                            val notification = state?.activeNotification ?: return@LaunchedEffect

                            // Replacement policy: newest notification immediately replaces any previous snackbar
                            snackbarHostState.currentSnackbarData?.dismiss()

                            val fullMessage = if (!notification.isError && notification.personalityAction != null) {
                                val action = notification.personalityAction
                                val streak = state?.streak ?: 0
                                val isRecurring = state?.uiItems?.find { it.occurrenceId == selectedReminderId || it.templateId == selectedReminderId }?.isRecurring() ?: false

                                val intensity = when (action) {
                                    ActionType.TASK_CREATED,
                                    ActionType.TASK_CAPTURED,
                                    ActionType.TASK_FIRST_SCHEDULED,
                                    ActionType.TASK_RESTORED -> PersonalityIntensity.FRIENDLY
                                    ActionType.COMPLETION -> {
                                        if (streak >= 3) PersonalityIntensity.ACCOUNTABILITY
                                        else PersonalityIntensity.PLAYFUL
                                    }
                                    else -> PersonalityIntensity.PLAYFUL
                                }

                                val targetItem = state?.uiItems?.find { it.occurrenceId == selectedReminderId || it.templateId == selectedReminderId }
                                val isEarly = if (action == ActionType.COMPLETION && targetItem != null) {
                                    targetItem.completedAtMs != null &&
                                    BehavioralContextResolver.isEarlyCompletion(
                                        ReminderOccurrence(
                                            id = targetItem.occurrenceId,
                                            title = targetItem.title,
                                            date = targetItem.date,
                                            time = targetItem.time,
                                            status = targetItem.status,
                                            completedAtMs = targetItem.completedAtMs,
                                            snoozeCount = targetItem.snoozeCount
                                        )
                                    )
                                } else false

                                val ctx = PersonalityContext(
                                    actionType = action,
                                    intensity = intensity,
                                    isRecurring = isRecurring,
                                    streak = streak,
                                    snoozeCount = notification.snoozeCount,
                                    timeOfDayHour = LocalTime.now().hour,
                                    isEarlyCompletion = isEarly
                                )
                                val personalitySuffix = personalityEngine.getMessage(ctx).text
                                "${notification.message}\n$personalitySuffix"
                            } else {
                                notification.message
                            }

                            val timeoutJob = launch {
                                delay(4500)
                                snackbarHostState.currentSnackbarData?.dismiss()
                            }
                            val result = try {
                                snackbarHostState.showSnackbar(
                                    message = fullMessage,
                                    actionLabel = notification.actionLabel,
                                    duration = SnackbarDuration.Indefinite
                                )
                            } finally {
                                timeoutJob.cancel()
                            }

                            reminderBloc.onEvent(ReminderEvent.ConsumeUserNotification(notification.eventId))
                            if (result == SnackbarResult.ActionPerformed && notification.action != null) {
                                reminderBloc.onEvent(
                                    ReminderEvent.ExecuteNotificationAction(
                                        eventId = notification.eventId,
                                        action = notification.action
                                    )
                                )
                            } else if (!notification.isError && notification.personalityAction == ActionType.COMPLETION) {
                                // Positive completion moment: evaluate Play In-App Review if now eligible.
                                inAppReviewManager.requestReviewIfEligible(this@MainActivity)
                            }
                        }

                        LaunchedEffect(navigationIntent) {
                            val request = navigationIntent ?: return@LaunchedEffect
                            val route = request.data?.getQueryParameter("route")
                            if (request.action == ActivityStatusNotification.MANAGE_ACTION) {
                                val identity = ActivityStatusNotification.manageIdentity(request)
                                val current = identity != null && try {
                                    ActivityStatusNotification.isCurrent(this@MainActivity, identity)
                                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                    throw cancelled
                                } catch (_: Exception) {
                                    false
                                }
                                if (current) activityManagementId = identity.sessionId
                                request.data = null
                                request.action = null
                                navigationIntent = null
                            } else if (route == "open-period" || route == "snooze-period") {
                                val delivery = AlarmDelivery.read(request)
                                if (delivery?.identity?.purpose?.period != null &&
                                    ReminderScheduler(this@MainActivity).isCurrent(delivery)
                                ) {
                                    if (activeTab == Screen.Insights) activeTab = Screen.Home
                                    openTaskDetails(delivery.identity.ownerId)
                                    scheduleAlert = delivery.takeIf { route == "snooze-period" }
                                    startPromptId = null
                                }
                                request.data = null
                                request.removeExtra(EXTRA_OPEN_REMINDER_ID)
                            } else if (route == ACTIVITY_START_ROUTE || route == SCHEDULE_OPTIONS_ROUTE) {
                                val delivery = AlarmDelivery.read(request)
                                if (delivery?.identity?.kind == "occurrence" &&
                                    ReminderScheduler(this@MainActivity).isCurrent(delivery)
                                ) {
                                    if (activeTab == Screen.Insights) activeTab = Screen.Home
                                    openTaskDetails(delivery.identity.ownerId)
                                    if (route == ACTIVITY_START_ROUTE) {
                                        startPromptId = delivery.identity.ownerId
                                        scheduleAlert = null
                                    } else {
                                        startPromptId = null
                                        scheduleAlert = delivery
                                    }
                                }
                                request.data = null
                            } else {
                                request.getStringExtra(EXTRA_OPEN_REMINDER_ID)?.let {
                                    if (activeTab == Screen.Insights) activeTab = Screen.Home
                                    openTaskDetails(it)
                                    request.removeExtra(EXTRA_OPEN_REMINDER_ID)
                                }
                            }
                        }
                        LaunchedEffect(widgetCommitmentRoute) {
                            val route = widgetCommitmentRoute ?: return@LaunchedEffect
                            val exact = (route as? WidgetCommitmentRoute.Occurrence)?.id?.takeIf { id ->
                                reminderBloc.pendingUnscheduledTasks.first().any { it.occurrenceId == id }
                            }
                            if (activeTab == Screen.Insights) activeTab = Screen.Home
                            strictOccurrenceId = exact
                            openTaskDetails(exact)
                            selectedPlanId = null
                            startPromptId = null
                            scheduleAlert = null
                            taskFilter = TaskFilter.UNSCHEDULED
                            activeTab = Screen.Tasks
                            widgetCommitmentRoute = null
                        }
                        val activeSession = state?.activeSession
                        val activityTitle = state?.uiItems?.firstOrNull { it.occurrenceId == activeSession?.occurrenceId }?.title

                        ActivityModeControls(
                            lifecycle = reminderBloc.activityLifecycle,
                            active = activeSession,
                            activeTitle = activityTitle,
                            showEntryControls = false,
                            requestedManagementId = activityManagementId,
                            onManagementRequestShown = { activityManagementId = null }
                        )

                        // Preferred exact occurrence match -> fallback to template match for legacy intents
                        val selectedUiItem = remember(selectedReminderId, strictOccurrenceId, state?.uiItems) {
                            state?.uiItems?.let { uiItems ->
                                if (selectedReminderId.isNullOrBlank()) {
                                    null
                                } else {
                                    uiItems.find { it.occurrenceId == selectedReminderId }
                                        ?: uiItems.find { it.templateId == selectedReminderId && selectedReminderId != strictOccurrenceId }
                                }
                            }
                        }

                        Scaffold(
                            snackbarHost = {
                                SnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier.padding(bottom = 100.dp, start = 16.dp, end = 16.dp)
                                ) { snackbarData ->
                                    val message = snackbarData.visuals.message
                                    val parts = message.split("\n", limit = 2)
                                    val primaryText = parts.getOrNull(0) ?: ""
                                    val personalityText = parts.getOrNull(1)
                                    val density = LocalDensity.current

                                    AnimatedVisibility(
                                        visible = true,
                                        enter = fadeIn(animationSpec = tween(durationMillis = TskRMotion.DURATION_STANDARD, easing = TskRMotion.EasingStandard)) +
                                                slideInVertically(
                                                    animationSpec = tween(durationMillis = TskRMotion.DURATION_STANDARD, easing = TskRMotion.EasingStandard),
                                                    initialOffsetY = { with(density) { 12.dp.roundToPx() } }
                                                ),
                                        exit = fadeOut(animationSpec = tween(durationMillis = TskRMotion.DURATION_MICRO)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            tonalElevation = 6.dp,
                                            shadowElevation = 8.dp,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(
                                                        text = primaryText,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    if (!personalityText.isNullOrBlank()) {
                                                        Text(
                                                            text = personalityText,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                val snackActionLabel = snackbarData.visuals.actionLabel
                                                if (!snackActionLabel.isNullOrBlank()) {
                                                    TextButton(onClick = { snackbarData.performAction() }) {
                                                        Text(
                                                            text = snackActionLabel,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            containerColor = Color.Transparent,
                            contentWindowInsets = WindowInsets(0, 0, 0, 0)
                        ) { paddingValues ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(paddingValues)
                            ) {
                                val density = LocalDensity.current
                                val mainDestinationKey = remember(selectedUiItem, selectedPlanId, showBackup) {
                                    when {
                                        selectedUiItem != null -> "reminder_detail_${selectedUiItem.occurrenceId}"
                                        selectedPlanId != null -> "plan_detail_${selectedPlanId}"
                                        showBackup -> "backup_recovery"
                                        else -> "main"
                                    }
                                }

                                AnimatedContent(
                                    targetState = mainDestinationKey,
                                    transitionSpec = {
                                        if (targetState == "main") {
                                            TskRMotion.popEnterTransition(density) togetherWith TskRMotion.popExitTransition(density)
                                        } else {
                                            TskRMotion.enterTransition(density) togetherWith TskRMotion.exitTransition(density)
                                        }
                                    },
                                    label = "MainDestinationTransition",
                                    modifier = Modifier.fillMaxSize()
                                ) { targetKey ->
                                    if (targetKey.startsWith("reminder_detail_") && selectedUiItem != null) {
                                        val periodSchedule by produceState<com.brixavier.tskr.model.WorkPeriodSchedule?>(
                                            null, selectedUiItem.occurrenceId, selectedUiItem.workPeriod
                                        ) {
                                            value = selectedUiItem.workPeriod?.let {
                                                reminderBloc.workPeriods.schedule(selectedUiItem.occurrenceId)
                                            }
                                        }
                                        ReminderDetailScreen(
                                            item = selectedUiItem,
                                            skipControls = {
                                                val template = selectedUiItem.templateId
                                                if (template != null && selectedUiItem.isRecurring() && selectedUiItem.workPeriod == null) {
                                                    SkipAction(
                                                        SkipTarget(selectedUiItem.occurrenceId, template),
                                                        reminderBloc.skips
                                                    ) { review ->
                                                        // Pin legacy template routes before Room replaces the pending row.
                                                        strictOccurrenceId = review.target.occurrenceId
                                                        selectedReminderId = review.target.occurrenceId
                                                        reminderBloc.onEvent(ReminderEvent.ConfirmSkip(review))
                                                    }
                                                }
                                            },
                                            periodState = state?.workPeriods?.get(selectedUiItem.occurrenceId),
                                            periodSchedule = periodSchedule,
                                            deliveryLimited = !isExactAlarmAllowed.value ||
                                                !getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled(),
                                            personalityEngine = personalityEngine,
                                            onEvent = { reminderBloc.onEvent(it) },
                                            plans = state?.plans.orEmpty(),
                                            onEditTask = { templateId ->
                                                returnToPlanIdAfterTaskSheet = selectedPlanId
                                                returnToLibraryTaskId = templateId.takeIf { libraryDetails }
                                                selectedPlanId = null
                                                openTaskDetails(null)
                                                taskPreselectedReminderId = templateId
                                                taskPreselectedOccurrenceId = selectedUiItem.occurrenceId
                                                initialSheetShow = true
                                            },
                                            schedulingControls = {
                                                val alert = scheduleAlert?.takeIf { it.identity.ownerId == selectedUiItem.occurrenceId }
                                                if (selectedUiItem.workPeriod == null || alert?.identity?.purpose?.period != null) OccurrenceScheduleControls(
                                                    task = selectedUiItem,
                                                    openFromAlert = alert != null,
                                                    onCloseAlert = { scheduleAlert = null },
                                                    onSnooze = { reminderBloc.snoozeOccurrence(selectedUiItem.occurrenceId, it, alert) },
                                                    firstScheduleState = firstSchedule,
                                                    onClearFirstSchedule = reminderBloc::clearFirstScheduleResult,
                                                    onFirstSchedule = reminderBloc::scheduleCapturedTask,
                                                    onMove = { date, time ->
                                                        reminderBloc.rescheduleOccurrence(selectedUiItem.occurrenceId, date, time, alert)
                                                    }
                                                )
                                            },
                                            activityControls = {
                                                ActivityModeControls(
                                                    lifecycle = reminderBloc.activityLifecycle,
                                                    active = activeSession,
                                                    activeTitle = activityTitle,
                                                    task = selectedUiItem,
                                                    autoStart = startPromptId == selectedUiItem.occurrenceId,
                                                    onStartPromptShown = { startPromptId = null },
                                                    onManageSession = { activityManagementId = it }
                                                )
                                            },
                                            onBack = {
                                                startPromptId = null
                                                scheduleAlert = null
                                                openTaskDetails(null)
                                            }
                                        )
                                    } else if (targetKey.startsWith("plan_detail_") && selectedPlanId != null) {
                                        val entryPlanId = targetKey.removePrefix("plan_detail_")
                                        planEntryStates.SaveableStateProvider(entryPlanId) {
                                            PlanDetailScreen(
                                                planId = entryPlanId,
                                                personalityEngine = personalityEngine,
                                                state = state ?: ReminderState(),
                                                onEvent = { reminderBloc.onEvent(it) },
                                                onEditPlan = { plan ->
                                                    editingPlan = plan
                                                    showPlanSheet = true
                                                },
                                                onCreateTaskForPlan = { planId ->
                                                    returnToPlanIdAfterTaskSheet = planId
                                                    selectedPlanId = null
                                                    taskPreselectedPlanId = planId
                                                    initialSheetShow = true
                                                },
                                                onReminderClick = { openTaskDetails(it.id) },
                                                onOpenOccurrence = { openTaskDetails(it) },
                                                onBack = { selectedPlanId = null }
                                            )
                                        }
                                    } else if (targetKey == "backup_recovery") {
                                        BackupRecoveryScreen(
                                            model = backupScreenModel,
                                            onBack = { showBackup = false },
                                            onHome = {
                                                activeTab = Screen.Home
                                                showBackup = false
                                            }
                                        )
                                    } else if (targetKey == "main") {
                                        ReminderScreen(
                                            state = state,
                                            personalityEngine = personalityEngine,
                                            unscheduledTasks = unscheduled,
                                            insightsContent = { showBack, onBack, onSubDestinationChanged ->
                                                val database = remember { ReminderDatabase.getDatabase(applicationContext) }
                                                val insightsChanges = remember(database) {
                                                    merge(
                                                        database.invalidationTracker.createFlow(
                                                            "reminders", "reminder_occurrences", "work_periods",
                                                            "plans", "plan_steps", "activity_sessions"
                                                        ).map { Unit },
                                                        reminderBloc.workPeriods.observe(
                                                            workPeriodClockChanges(this@MainActivity, includeMinuteTicks = true)
                                                        ).map { Unit }
                                                    ).conflate()
                                                }
                                                PersonalInsightsScreen(
                                                    changes = insightsChanges,
                                                    loadReport = { period -> database.readPersonalInsights(period) },
                                                    showBack = showBack,
                                                    onSubDestinationChanged = onSubDestinationChanged,
                                                    onBack = onBack
                                                )
                                            },
                                            onOpenBackup = {
                                                activeTab = Screen.Settings
                                                showBackup = true
                                            },
                                            taskFilter = taskFilter,
                                            onTaskFilterSelected = {
                                                if (taskFilter != it) {
                                                    taskFilter = it
                                                    taskListState.requestScrollToItem(0)
                                                }
                                            },
                                            taskSearch = taskSearch,
                                            onTaskSearchChange = {
                                                taskSearch = it
                                                taskListState.requestScrollToItem(0)
                                            },
                                            taskListState = taskListState,
                                            onOpenLibraryTask = {
                                                strictOccurrenceId = null
                                                openTaskDetails(it, fromLibrary = true)
                                            },
                                            onQuickCapture = reminderBloc::openQuickCapture,
                                            adManager = adManager,
                                            initialScreen = activeTab,
                                            initialShowBottomSheet = initialSheetShow,
                                            preselectedPlanId = taskPreselectedPlanId,
                                            initialEditingReminderId = taskPreselectedReminderId,
                                            initialEditingOccurrenceId = taskPreselectedOccurrenceId,
                                            loadEditorTarget = reminderBloc::loadTaskEditor,
                                            saveEditorTask = reminderBloc::saveTaskEditor,
                                            isExactAlarmAllowed = isExactAlarmAllowed.value,
                                            isBatteryOptimizationIgnored = isBatteryOptimizationIgnored.value,
                                            isFullScreenIntentAllowed = isFullScreenIntentAllowed.value,
                                            appVersion = getAppVersion(),
                                            onOpenAlarmSettings = { checkAndRequestExactAlarmPermission() },
                                            onOpenBatterySettings = { openBatterySettings() },
                                            onOpenFullScreenIntentSettings = { openFullScreenIntentSettings() },
                                            onPickSound = { soundType, category -> launchSoundPicker(soundType, category) },
                                            onResetSound = { soundType ->
                                                val store = SharedPreferencesSoundStore(this@MainActivity)
                                                store.resetSoundUri(soundType)
                                                NotificationChannelManager.getOrCreateNotificationChannel(
                                                    this@MainActivity,
                                                    soundType,
                                                    store
                                                )
                                                soundStateVersion++
                                            },
                                            getSoundTitle = { soundType ->
                                                @Suppress("UNUSED_VARIABLE")
                                                val v = soundStateVersion
                                                val store = SharedPreferencesSoundStore(this@MainActivity)
                                                val storedUri = store.getSoundUri(soundType)
                                                if (storedUri.isNullOrBlank()) {
                                                    "System Default"
                                                } else {
                                                    SoundResolver.getSoundTitle(this@MainActivity, Uri.parse(storedUri))
                                                }
                                            },
                                            onOpenWhatsNew = { showWhatsNewReplay = true },
                                            currentThemeMode = currentThemeMode,
                                            isPrivacyOptionsRequired = isPrivacyRequired,
                                            onOpenPrivacyOptions = { adManager.showPrivacyOptionsForm(this@MainActivity) },
                                            onRateApp = { inAppReviewManager.launchPlayStoreListing(this@MainActivity) },
                                            onThemeModeChange = { newMode ->
                                                sharedPref.edit { putString("theme_mode", newMode.name) }
                                                currentThemeMode = newMode
                                            },
                                            onReminderClick = { reminder -> openTaskDetails(reminder.id) },
                                            onOpenOccurrence = { openTaskDetails(it) },
                                            observeCalendarPeriods = reminderBloc::observeCalendarPeriods,
                                            calendarDate = calendarDate,
                                            calendarMode = calendarMode,
                                            calendarScroll = calendarScroll,
                                            activeActivity = {
                                                ActivityModeControls(
                                                    reminderBloc.activityLifecycle, activeSession, activityTitle,
                                                    dashboard = true, onManageSession = { activityManagementId = it }
                                                )
                                            },
                                            onPlanClick = { planId -> selectedPlanId = planId },
                                            selectedPlanFilter = selectedPlanFilter,
                                            plansListState = if (selectedPlanFilter == PlanFilter.ACTIVE) activePlansState else completedPlansState,
                                            onPlanFilterSelected = { filter -> selectedPlanFilter = filter },
                                            onTabSelected = { screen ->
                                                if (activeTab == Screen.Tasks && screen != Screen.Tasks) {
                                                    taskSearch = ""
                                                    taskListState.requestScrollToItem(0)
                                                }
                                                activeTab = screen
                                            },
                                            onEvent = { event ->
                                                reminderBloc.onEvent(event)
                                            },
                                            onSheetClosed = {
                                                val libraryTask = returnToLibraryTaskId
                                                val editedOccurrence = taskPreselectedOccurrenceId
                                                initialSheetShow = false
                                                taskPreselectedPlanId = null
                                                taskPreselectedReminderId = null
                                                taskPreselectedOccurrenceId = null
                                                selectedPlanId = returnToPlanIdAfterTaskSheet
                                                returnToPlanIdAfterTaskSheet = null
                                                returnToLibraryTaskId = null
                                                if (libraryTask != null && selectedReminderId == null) {
                                                    val items = state?.uiItems.orEmpty()
                                                    val origin = items.firstOrNull { it.occurrenceId == editedOccurrence }
                                                        ?: items.firstOrNull { it.templateId == libraryTask }
                                                    if (origin != null) openTaskDetails(origin.occurrenceId, fromLibrary = true)
                                                }
                                            }
                                        )
                                    }
                                }

                                val isOnSubScreen = selectedUiItem != null || selectedPlanId != null ||
                                    showBackup || activeTab == Screen.Settings
                                val showUpdateBanner = !isOnSubScreen && (
                                    updateStatus is InAppUpdateStatus.UpdateAvailable ||
                                        updateStatus is InAppUpdateStatus.Downloading ||
                                        updateStatus is InAppUpdateStatus.Downloaded
                                    )
                                val bannerBottomPadding = 88.dp

                                AnimatedVisibility(
                                    visible = showUpdateBanner,
                                    enter = fadeIn(tween(TskRMotion.DURATION_STANDARD)) +
                                        slideInVertically(tween(TskRMotion.DURATION_STANDARD)) { it / 2 },
                                    exit = fadeOut(tween(TskRMotion.DURATION_MICRO)),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .navigationBarsPadding()
                                        .padding(
                                            start = TskRSpacing.ScreenMargin,
                                            end = TskRSpacing.ScreenMargin,
                                            bottom = bannerBottomPadding
                                        )
                                ) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        tonalElevation = 4.dp,
                                        shadowElevation = 6.dp,
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                        )
                                    ) {
                                        when (val status = updateStatus) {
                                            is InAppUpdateStatus.UpdateAvailable -> {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.SystemUpdate,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                    Column(
                                                        modifier = Modifier.weight(1f),
                                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                                    ) {
                                                        Text(
                                                            text = "Update available",
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Text(
                                                            text = "A newer version of Tsk.R is ready.",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    TskRTextButton(
                                                        text = "Update",
                                                        onClick = {
                                                            inAppUpdateManager.startFlexibleUpdate(
                                                                this@MainActivity,
                                                                updateLauncher
                                                            )
                                                        }
                                                    )
                                                    IconButton(
                                                        onClick = { inAppUpdateManager.dismissUpdatePrompt() },
                                                        modifier = Modifier.size(48.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Close,
                                                            contentDescription = "Dismiss",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                            is InAppUpdateStatus.Downloading -> {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.SystemUpdate,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                        Text(
                                                            text = "Downloading Tsk.R update…",
                                                            style = MaterialTheme.typography.titleSmall,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                    if (status.totalBytesToDownload > 0L) {
                                                        val progress = (status.bytesDownloaded.toFloat() /
                                                            status.totalBytesToDownload.toFloat()).coerceIn(0f, 1f)
                                                        LinearProgressIndicator(
                                                            progress = { progress },
                                                            modifier = Modifier.fillMaxWidth().height(4.dp),
                                                            strokeCap = StrokeCap.Round
                                                        )
                                                    } else {
                                                        LinearProgressIndicator(
                                                            modifier = Modifier.fillMaxWidth().height(4.dp),
                                                            strokeCap = StrokeCap.Round
                                                        )
                                                    }
                                                }
                                            }
                                            is InAppUpdateStatus.Downloaded -> {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.SystemUpdate,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                    Column(
                                                        modifier = Modifier.weight(1f),
                                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                                    ) {
                                                        Text(
                                                            text = "Update ready",
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Text(
                                                            text = "Restart Tsk.R to finish installing.",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    TskRTextButton(
                                                        text = "Restart",
                                                        onClick = { inAppUpdateManager.completeUpdate() }
                                                    )
                                                }
                                            }
                                            else -> Unit
                                        }
                                    }
                                }
                            }

                            captureDraft?.let { draft ->
                                QuickCaptureSheet(draft, reminderBloc::editQuickCaptureTitle,
                                    reminderBloc::submitQuickCapture, reminderBloc::dismissQuickCapture)
                            }

                            if (sharedConflict != null && captureDraft?.saving != true) {
                                androidx.compose.material3.AlertDialog(
                                    onDismissRequest = { reminderBloc.resolveSharedCapture(false) },
                                    title = { Text(getString(R.string.quick_capture_share_conflict)) },
                                    text = { Text(getString(R.string.quick_capture_share_conflict_body)) },
                                    confirmButton = {
                                        TextButton(onClick = { reminderBloc.resolveSharedCapture(true) }) {
                                            Text(getString(R.string.quick_capture_use_shared))
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { reminderBloc.resolveSharedCapture(false) }) {
                                            Text(getString(R.string.quick_capture_keep_draft))
                                        }
                                    }
                                )
                            }

                            if (showPlanSheet) {
                                AddPlanBottomSheet(
                                    planToEdit = editingPlan,
                                    personalityEngine = personalityEngine,
                                    onDismiss = {
                                        showPlanSheet = false
                                        editingPlan = null
                                    },
                                    onSave = { name, description, icon, deadline, category, categorySource, color, colorSource ->
                                        val editPln = editingPlan
                                        if (editPln != null) {
                                            reminderBloc.onEvent(
                                                ReminderEvent.UpdatePlan(
                                                    editPln.copy(
                                                        name = name,
                                                        description = description,
                                                        icon = icon,
                                                        deadline = deadline,
                                                        category = category,
                                                        categorySource = categorySource,
                                                        color = color,
                                                        colorSource = colorSource
                                                    )
                                                )
                                            )
                                        } else {
                                            reminderBloc.onEvent(
                                                ReminderEvent.AddPlan(
                                                    name = name,
                                                    description = description,
                                                    icon = icon,
                                                    deadline = deadline,
                                                    category = category,
                                                    categorySource = categorySource,
                                                    color = color,
                                                    colorSource = colorSource
                                                )
                                            )
                                        }
                                        showPlanSheet = false
                                        editingPlan = null
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun enqueueWidgetUpdate() {
        val workRequest = PeriodicWorkRequestBuilder<WidgetUpdateWorker>(1, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "WidgetHourlyUpdate",
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
        WidgetUpdateWorker.enqueueMidnightRefresh(this)
    }

    private fun checkAndRequestNotificationsPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun checkAndRequestExactAlarmPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                    data = Uri.fromParts("package", packageName, null)
                }
                startActivity(intent)
            }
        }
    }
}

class ReminderViewModelFactory(
    private val database: ReminderDatabase,
    private val scheduler: ReminderScheduler,
    private val context: Context
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ReminderBloc::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ReminderBloc(database, scheduler, context) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
