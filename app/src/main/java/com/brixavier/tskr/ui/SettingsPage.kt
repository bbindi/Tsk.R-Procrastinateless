package com.brixavier.tskr.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PriorityHigh
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.brixavier.tskr.R
import com.brixavier.tskr.sound.SharedPreferencesSoundStore
import com.brixavier.tskr.sound.SoundResolver
import com.brixavier.tskr.sound.SoundSourceCategory
import com.brixavier.tskr.sound.SoundType
import com.brixavier.tskr.ui.theme.AppThemeMode
import com.brixavier.tskr.widget.LooseEndsWidgetReceiver
import com.brixavier.tskr.widget.TskRWidgetReceiver
import kotlinx.coroutines.delay

private data class SoundSettingEntry(
    val type: SoundType,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val recommendAlarms: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPage(
    isExactAlarmAllowed: Boolean,
    isBatteryOptimizationIgnored: Boolean,
    appVersion: String,
    currentThemeMode: AppThemeMode = AppThemeMode.SYSTEM,
    isPrivacyOptionsRequired: Boolean = false,
    onOpenAlarmSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    isFullScreenIntentAllowed: Boolean = true,
    onOpenFullScreenIntentSettings: () -> Unit = {},
    onPickSound: (SoundType, SoundSourceCategory) -> Unit = { _, _ -> },
    onResetSound: (SoundType) -> Unit = {},
    getSoundTitle: (SoundType) -> String = { "System Default" },
    onOpenWhatsNew: () -> Unit = {},
    onOpenPrivacyOptions: () -> Unit = {},
    onRateApp: () -> Unit = {},
    onThemeModeChange: (AppThemeMode) -> Unit = {},
    onOpenBackup: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    bottomClearance: Dp = 24.dp
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f

    var activeSoundSheet by remember { mutableStateOf<SoundSettingEntry?>(null) }
    var showWidgetsSheet by remember { mutableStateOf(false) }
    var showBatteryGuideSheet by remember { mutableStateOf(false) }

    var previewRingtone by remember { mutableStateOf<Ringtone?>(null) }
    var previewingType by remember { mutableStateOf<SoundType?>(null) }

    fun stopPreview() {
        runCatching { previewRingtone?.stop() }
        previewRingtone = null
        previewingType = null
    }

    fun togglePreview(soundType: SoundType) {
        if (previewingType == soundType) {
            stopPreview()
            return
        }
        stopPreview()
        runCatching {
            val store = SharedPreferencesSoundStore(context)
            val uri = SoundResolver.resolveSoundUri(context, store, soundType)
            val usage = when (soundType) {
                SoundType.IMPORTANT, SoundType.MISSION_MODE, SoundType.TIMER_END -> AudioAttributes.USAGE_ALARM
                SoundType.NORMAL -> AudioAttributes.USAGE_NOTIFICATION
            }
            val tone = RingtoneManager.getRingtone(context.applicationContext, uri)?.apply {
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(usage)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    isLooping = false
                }
                play()
            }
            if (tone != null) {
                previewRingtone = tone
                previewingType = soundType
            }
        }
    }

    LaunchedEffect(previewingType) {
        if (previewingType != null) {
            delay(5_000L)
            stopPreview()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                stopPreview()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stopPreview()
        }
    }

    val soundEntries = remember {
        listOf(
            SoundSettingEntry(
                type = SoundType.NORMAL,
                title = "Default Reminders",
                subtitle = "Normal tasks & period check-ins",
                icon = Icons.Outlined.Notifications,
                recommendAlarms = false
            ),
            SoundSettingEntry(
                type = SoundType.TIMER_END,
                title = "Focus & Work Period End",
                subtitle = "Activity timer & period deadlines",
                icon = Icons.Outlined.Timer,
                recommendAlarms = true
            ),
            SoundSettingEntry(
                type = SoundType.IMPORTANT,
                title = "Mission Mode & Important",
                subtitle = "Urgent & full-screen alarms",
                icon = Icons.Outlined.Alarm,
                recommendAlarms = true
            )
        )
    }

    val missingPermissionsCount = remember(
        isExactAlarmAllowed,
        isBatteryOptimizationIgnored,
        isFullScreenIntentAllowed
    ) {
        var count = 0
        if (!isExactAlarmAllowed) count++
        if (!isBatteryOptimizationIgnored) count++
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && !isFullScreenIntentAllowed) count++
        count
    }

    val iconBadgeContainer = remember(colors, isDark) {
        if (isDark) lerp(colors.surfaceContainerHigh, colors.primaryContainer, 0.35f)
        else lerp(colors.surfaceContainerHigh, colors.primaryContainer, 0.50f)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(
                start = TskRSpacing.ScreenMargin,
                end = TskRSpacing.ScreenMargin,
                top = 4.dp,
                bottom = bottomClearance
            )
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Screen Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = {
                        stopPreview()
                        onBack()
                    },
                    modifier = Modifier
                        .size(TskRSpacing.MinTouchTarget)
                        .offset(x = (-12).dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = colors.onSurface
                    )
                }
            }
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onSurface,
                modifier = if (onBack != null) Modifier.offset(x = (-12).dp) else Modifier
            )
        }

        // Compact App Theme Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
            shape = MaterialTheme.shapes.large
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconBadge(
                        icon = Icons.Outlined.Palette,
                        containerColor = iconBadgeContainer,
                        iconTint = colors.primary,
                        size = 36.dp
                    )
                    Text(
                        text = "App Theme",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        val isSelected = currentThemeMode == mode
                        val label = when (mode) {
                            AppThemeMode.SYSTEM -> "System"
                            AppThemeMode.LIGHT -> "Light"
                            AppThemeMode.DARK -> "Dark"
                        }
                        FilterChip(
                            selected = isSelected,
                            onClick = { onThemeModeChange(mode) },
                            label = {
                                Text(
                                    text = label,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center,
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = TskRSpacing.MinTouchTarget),
                            shape = RoundedCornerShape(12.dp),
                            border = null,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = colors.surfaceContainerHigh,
                                labelColor = colors.onSurfaceVariant,
                                selectedContainerColor = colors.primaryContainer,
                                selectedLabelColor = colors.onPrimaryContainer
                            )
                        )
                    }
                }
            }
        }

        // 2-Column Bento Quick Cards: Backup & Home Widgets
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (onOpenBackup != null) {
                SettingsBentoCard(
                    icon = Icons.Outlined.Archive,
                    title = "Backup & recovery",
                    subtitle = "Export or restore",
                    badgeContainer = iconBadgeContainer,
                    onClick = {
                        stopPreview()
                        onOpenBackup()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
            SettingsBentoCard(
                icon = Icons.Outlined.Widgets,
                title = "Home Widgets",
                subtitle = "Dashboard & Loose Ends",
                badgeContainer = iconBadgeContainer,
                onClick = { showWidgetsSheet = true },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        // SOUNDS & ALERTS (Compact Grouped List Card)
        SettingsSection(title = "SOUNDS & ALERTS") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
                shape = MaterialTheme.shapes.large
            ) {
                Column {
                    soundEntries.forEachIndexed { idx, entry ->
                        val currentTitle = getSoundTitle(entry.type)
                        val isPlaying = previewingType == entry.type

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { activeSoundSheet = entry }
                                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SettingsIconBadge(
                                icon = entry.icon,
                                containerColor = iconBadgeContainer,
                                iconTint = colors.primary,
                                size = 40.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = entry.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = currentTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { togglePreview(entry.type) },
                                modifier = Modifier.size(TskRSpacing.MinTouchTarget)
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Outlined.Stop else Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = if (isPlaying) "Stop preview" else "Preview sound",
                                    tint = if (isPlaying) colors.primary else colors.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        if (idx < soundEntries.lastIndex) {
                            HorizontalDivider(
                                color = colors.outlineVariant.copy(alpha = 0.28f),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        }

        // STAYING ON TRACK (Compact Grouped Status List)
        SettingsSection(
            title = "STAYING ON TRACK",
            trailing = {
                TskRStatusIndicator(
                    icon = if (missingPermissionsCount == 0) Icons.Outlined.Check else Icons.Outlined.PriorityHigh,
                    label = if (missingPermissionsCount == 0) "All clear" else "$missingPermissionsCount need attention",
                    tint = if (missingPermissionsCount == 0) colors.primary else colors.error
                )
            }
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
                shape = MaterialTheme.shapes.large
            ) {
                Column {
                    CompactPermissionRow(
                        icon = Icons.Outlined.Alarm,
                        title = "Punctuality Protocol",
                        description = "Ensures I can annoy you exactly when I'm supposed to. Without this, I might be late, and we both know you'll use that as an excuse.",
                        isReady = isExactAlarmAllowed,
                        readyText = "Ready to pounce",
                        missingText = "Timing compromised",
                        badgeContainer = iconBadgeContainer,
                        onAction = onOpenAlarmSettings
                    )

                    HorizontalDivider(
                        color = colors.outlineVariant.copy(alpha = 0.28f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )

                    CompactPermissionRow(
                        icon = Icons.Outlined.BatteryChargingFull,
                        title = "Energy vs. Efficiency",
                        description = "Android likes putting apps to sleep to save battery. Unfortunately, sleeping is not part of my job description.",
                        isReady = isBatteryOptimizationIgnored,
                        readyText = "Always watching",
                        missingText = "Android is suppressing me",
                        badgeContainer = iconBadgeContainer,
                        onAction = { showBatteryGuideSheet = true }
                    )

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        HorizontalDivider(
                            color = colors.outlineVariant.copy(alpha = 0.28f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )

                        CompactPermissionRow(
                            icon = Icons.Outlined.NotificationsActive,
                            title = "Mission Mode Alerts",
                            description = "Lets Important alarms wake your lock screen instead of quietly hiding in the notification shade.",
                            isReady = isFullScreenIntentAllowed,
                            readyText = "Full-screen ready",
                            missingText = "Full-screen alerts off",
                            badgeContainer = iconBadgeContainer,
                            onAction = onOpenFullScreenIntentSettings
                        )
                    }
                }
            }
        }

        // ABOUT & EXTRAS
        SettingsSection(title = "ABOUT & EXTRAS") {
            val whatsNewContainer = if (isDark) {
                lerp(colors.surfaceContainerHigh, colors.primaryContainer, 0.34f)
            } else {
                colors.primaryContainer
            }
            val whatsNewContent = if (isDark) colors.onSurface else colors.onPrimaryContainer
            val whatsNewSubtle = if (isDark) colors.onSurfaceVariant else colors.onPrimaryContainer.copy(alpha = 0.88f)
            val whatsNewIcon = if (isDark) colors.primary else colors.onPrimaryContainer

            Card(
                onClick = onOpenWhatsNew,
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = whatsNewContainer,
                    contentColor = whatsNewContent
                ),
                shape = MaterialTheme.shapes.large
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = whatsNewIcon
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.v3_intro_settings),
                            style = MaterialTheme.typography.titleMedium,
                            color = whatsNewContent
                        )
                        Text(
                            text = "Explore Plans, Calendar 2.0, and home-screen Widgets",
                            style = MaterialTheme.typography.bodySmall,
                            color = whatsNewSubtle
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = whatsNewIcon
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
                shape = MaterialTheme.shapes.large
            ) {
                Column {
                    if (isPrivacyOptionsRequired) {
                        CompactUtilityRow(
                            icon = Icons.Outlined.Security,
                            title = "Privacy Choices",
                            subtitle = "Manage advertising consent and privacy",
                            badgeContainer = iconBadgeContainer,
                            onClick = onOpenPrivacyOptions
                        )
                        HorizontalDivider(
                            color = colors.outlineVariant.copy(alpha = 0.28f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    CompactUtilityRow(
                        icon = Icons.Outlined.StarBorder,
                        title = "Rate Tsk.R",
                        subtitle = "Leave feedback on Google Play",
                        badgeContainer = iconBadgeContainer,
                        onClick = onRateApp
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Tsk.R · Version $appVersion",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant
                )
                Text(
                    text = "The No More Excuses Edition",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary
                )
            }
        }
    }

    // Sound Source Picker Bottom Sheet (Alarms / Ringtones / Notifications + Preview)
    activeSoundSheet?.let { entry ->
        val currentTitle = getSoundTitle(entry.type)
        val isCustom = currentTitle != "System Default"
        val isPlaying = previewingType == entry.type

        ModalBottomSheet(
            onDismissRequest = {
                stopPreview()
                activeSoundSheet = null
            },
            containerColor = colors.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = TskRSpacing.ScreenMargin)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconBadge(
                        icon = entry.icon,
                        containerColor = iconBadgeContainer,
                        iconTint = colors.primary,
                        size = 40.dp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Text(
                            text = entry.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                // Active tone + live preview strip
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Current tone",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                            Text(
                                text = currentTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TskRSecondaryButton(
                            text = if (isPlaying) "Stop" else "Preview",
                            leadingIcon = if (isPlaying) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                            onClick = { togglePreview(entry.type) }
                        )
                    }
                }

                Text(
                    text = "PICK FROM DEVICE LIBRARY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    ),
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )

                SoundCategoryOptionTile(
                    icon = Icons.Outlined.Alarm,
                    title = "Alarm tones",
                    subtitle = if (entry.recommendAlarms) "Recommended · loud & attention-grabbing" else "Bold, attention-grabbing tones",
                    badgeContainer = iconBadgeContainer,
                    onClick = {
                        stopPreview()
                        activeSoundSheet = null
                        onPickSound(entry.type, SoundSourceCategory.ALARM)
                    }
                )
                SoundCategoryOptionTile(
                    icon = Icons.Outlined.MusicNote,
                    title = "Ringtones",
                    subtitle = "Longer melodies you won't miss",
                    badgeContainer = iconBadgeContainer,
                    onClick = {
                        stopPreview()
                        activeSoundSheet = null
                        onPickSound(entry.type, SoundSourceCategory.RINGTONE)
                    }
                )
                SoundCategoryOptionTile(
                    icon = Icons.Outlined.Notifications,
                    title = "Notification tones",
                    subtitle = "Short, quick chimes",
                    badgeContainer = iconBadgeContainer,
                    onClick = {
                        stopPreview()
                        activeSoundSheet = null
                        onPickSound(entry.type, SoundSourceCategory.NOTIFICATION)
                    }
                )

                if (isCustom) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        TskRTextButton(
                            text = "Reset to System Default",
                            leadingIcon = Icons.Outlined.RestartAlt,
                            contentColor = colors.onSurfaceVariant,
                            onClick = {
                                stopPreview()
                                onResetSound(entry.type)
                            }
                        )
                    }
                }
            }
        }
    }

    // 2-Step Background Battery Guide Sheet (Play-policy safe alternative to REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
    if (showBatteryGuideSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBatteryGuideSheet = false },
            containerColor = colors.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = TskRSpacing.ScreenMargin)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconBadge(
                        icon = Icons.Outlined.BatteryChargingFull,
                        containerColor = if (isBatteryOptimizationIgnored) iconBadgeContainer else colors.errorContainer,
                        iconTint = if (isBatteryOptimizationIgnored) colors.primary else colors.onErrorContainer,
                        size = 42.dp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Allow Background Activity",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Text(
                            text = if (isBatteryOptimizationIgnored) {
                                "Tsk.R is already unrestricted for reliable alarms."
                            } else {
                                "Two quick taps in Tsk.R's App Info keep alarms on time."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceContainerHigh
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BatteryGuideStep(
                            stepNumber = "1",
                            text = "Tap \"App battery usage\" (or \"Battery\")",
                            badgeContainer = iconBadgeContainer
                        )
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.25f))
                        BatteryGuideStep(
                            stepNumber = "2",
                            text = "Turn on \"Allow background usage\", then tap it and choose \"Unrestricted\"",
                            badgeContainer = iconBadgeContainer
                        )
                    }
                }

                TskRPrimaryButton(
                    text = "Open Tsk.R App Info",
                    onClick = {
                        showBatteryGuideSheet = false
                        onOpenBatterySettings()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    // Home Screen Widgets Bottom Sheet (Dashboard + Loose Ends)
    if (showWidgetsSheet) {
        val isPinSupported = remember(context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported
            } else {
                false
            }
        }

        fun pinWidget(receiverClass: Class<*>, widgetName: String) {
            if (isPinSupported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = AppWidgetManager.getInstance(context)
                val pinned = manager.requestPinAppWidget(ComponentName(context, receiverClass), null, null)
                if (!pinned) {
                    Toast.makeText(
                        context,
                        "Add $widgetName from your home screen's Widgets menu.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } else {
                Toast.makeText(
                    context,
                    "Add $widgetName from your home screen's Widgets menu.",
                    Toast.LENGTH_LONG
                ).show()
            }
            showWidgetsSheet = false
        }

        ModalBottomSheet(
            onDismissRequest = { showWidgetsSheet = false },
            containerColor = colors.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = TskRSpacing.ScreenMargin)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Home Screen Widgets",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                    Text(
                        text = if (isPinSupported) {
                            "Pin a widget straight to your home screen for one-tap accountability."
                        } else {
                            "Add these widgets from your launcher's Widgets menu."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }

                WidgetOptionCard(
                    title = "Tsk.R Dashboard",
                    description = "Next due tasks, active plan progress, and quick add.",
                    actionLabel = if (isPinSupported) "Pin" else "How to add",
                    onClick = { pinWidget(TskRWidgetReceiver::class.java, "Tsk.R Dashboard") }
                )

                WidgetOptionCard(
                    title = "Loose Ends",
                    description = "Unscheduled captures with privacy toggle and quick inbox.",
                    actionLabel = if (isPinSupported) "Pin" else "How to add",
                    onClick = { pinWidget(LooseEndsWidgetReceiver::class.java, "Loose Ends") }
                )
            }
        }
    }
}

@Composable
private fun BatteryGuideStep(
    stepNumber: String,
    text: String,
    badgeContainer: Color
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(badgeContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stepNumber,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = colors.primary
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SettingsIconBadge(
    icon: ImageVector,
    containerColor: Color,
    iconTint: Color,
    size: Dp = 40.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SettingsBentoCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeContainer: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SettingsIconBadge(
                    icon = icon,
                    containerColor = badgeContainer,
                    iconTint = colors.primary,
                    size = 38.dp
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SoundCategoryOptionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeContainer: Color,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsIconBadge(
                icon = icon,
                containerColor = badgeContainer,
                iconTint = colors.primary,
                size = 36.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun WidgetOptionCard(
    title: String,
    description: String,
    actionLabel: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            TskRSecondaryButton(
                text = actionLabel,
                onClick = onClick
            )
        }
    }
}

@Composable
private fun CompactPermissionRow(
    icon: ImageVector,
    title: String,
    description: String,
    isReady: Boolean,
    readyText: String,
    missingText: String,
    badgeContainer: Color,
    onAction: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var isExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onAction)
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsIconBadge(
                icon = icon,
                containerColor = if (isReady) badgeContainer else colors.errorContainer,
                iconTint = if (isReady) colors.primary else colors.onErrorContainer,
                size = 38.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                TskRStatusIndicator(
                    icon = if (isReady) Icons.Outlined.Check else Icons.Outlined.PriorityHigh,
                    label = if (isReady) readyText else missingText,
                    tint = if (isReady) colors.primary else colors.error
                )
            }
            IconButton(
                onClick = { isExpanded = !isExpanded },
                modifier = Modifier.size(TskRSpacing.MinTouchTarget)
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Outlined.Info,
                    contentDescription = "Details",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
            if (!isReady) {
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .padding(end = 6.dp)
                ) {
                    Text(
                        text = "Fix",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .size(20.dp)
                )
            }
        }

        AnimatedVisibility(visible = isExpanded) {
            Surface(
                color = colors.surfaceContainerHigh,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp, bottom = 2.dp)
            ) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactUtilityRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeContainer: Color,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SettingsIconBadge(
            icon = icon,
            containerColor = badgeContainer,
            iconTint = colors.primary,
            size = 38.dp
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun SettingsSection(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 0.8.sp
                )
            )
            trailing?.invoke()
        }
        content()
    }
}

@Composable
fun StatusBadge(
    isReady: Boolean,
    readyText: String,
    actionText: String? = null
) {
    TskRStatusIndicator(
        icon = if (isReady) Icons.Outlined.Check else Icons.Outlined.PriorityHigh,
        label = if (isReady) readyText else (actionText ?: "Action Needed"),
        tint = if (isReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
    )
}
