package com.brixavier.tskr.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.brixavier.tskr.model.HabitAnalytics
import com.brixavier.tskr.model.ProductiveWindow
import com.brixavier.tskr.model.focusMicroLabel
import com.brixavier.tskr.model.habitSnapshotQuip
import com.brixavier.tskr.model.looseEndNudge
import com.brixavier.tskr.model.mostSnoozedQuip
import com.brixavier.tskr.model.onTimeMicroLabel
import com.brixavier.tskr.model.snoozeMicroLabel
import com.brixavier.tskr.model.stalledPlanNudge
import com.brixavier.tskr.model.windowQuip
import com.brixavier.tskr.ui.theme.getStatusCompletedColor
import com.brixavier.tskr.ui.theme.getStatusOverdueColor
import com.brixavier.tskr.ui.theme.getStatusUpcomingColor

@Composable
internal fun PersonalHabitHighlights(habits: HabitAnalytics, seedKey: String) {
    val colors = MaterialTheme.colorScheme
    val isDark = colors.surface.luminance() < 0.5f
    val onTimeValue = habits.punctuality.onTimeRatePercent?.let { "$it%" } ?: "—"
    val snoozeValue = habits.snoozes.totalSnoozes.toString()
    val focusValue = if (habits.focus.totalFocusedMinutes > 0) "${habits.focus.totalFocusedMinutes}m" else "0m"

    val onTimeTint = when (val rate = habits.punctuality.onTimeRatePercent) {
        null, 0 -> colors.onSurfaceVariant
        in 80..100 -> getStatusCompletedColor(colors, isDark)
        in 40..79 -> getStatusUpcomingColor(colors, isDark)
        else -> colors.error.copy(alpha = 0.85f)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = insightsCardShape,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.AutoAwesome, null, Modifier.size(20.dp), tint = colors.primary)
                InsightsText(
                    "Habit snapshot",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HabitStatTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.Schedule,
                    metricTitle = "On time",
                    value = onTimeValue,
                    microSubtitle = onTimeMicroLabel(habits.punctuality),
                    valueColor = onTimeTint
                )
                HabitStatTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.Snooze,
                    metricTitle = "Snoozes",
                    value = snoozeValue,
                    microSubtitle = snoozeMicroLabel(habits.snoozes),
                    valueColor = colors.onSurface
                )
                HabitStatTile(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.Timer,
                    metricTitle = "Elapsed",
                    value = focusValue,
                    microSubtitle = focusMicroLabel(habits.focus),
                    valueColor = colors.primary
                )
            }
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.28f))
            InsightsText(
                habitSnapshotQuip(habits, seedKey),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HabitStatTile(
    modifier: Modifier,
    icon: ImageVector,
    metricTitle: String,
    value: String,
    microSubtitle: String,
    valueColor: androidx.compose.ui.graphics.Color
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .background(colors.surfaceContainerHigh, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, null, Modifier.size(14.dp), tint = colors.onSurfaceVariant)
            Text(
                metricTitle,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        InsightsText(
            value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
        Text(
            microSubtitle,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant.copy(alpha = 0.82f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun ProductiveWindowCard(habits: HabitAnalytics, seedKey: String) {
    val colors = MaterialTheme.colorScheme
    val counts = habits.punctuality.windowCounts
    val maxCount = (counts.values.maxOrNull() ?: 0).coerceAtLeast(1)
    val best = habits.punctuality.bestWindow

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = insightsCardShape,
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.WbTwilight, null, Modifier.size(20.dp), tint = colors.primary)
                InsightsText(
                    "Most productive window",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (best != null) {
                    InsightsText(
                        best.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primary
                    )
                }
            }
            if (counts.isEmpty()) {
                InsightsText(
                    "Complete a few tasks and your strongest time of day will appear here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProductiveWindow.entries.forEach { window ->
                        val count = counts[window] ?: 0
                        val fraction = count.toFloat() / maxCount
                        val isZero = count == 0
                        val textColor = if (isZero) colors.onSurfaceVariant.copy(alpha = 0.55f) else colors.onSurface
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            InsightsText(
                                window.label,
                                Modifier.weight(0.32f),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (window == best) FontWeight.Bold else FontWeight.Normal,
                                color = textColor
                            )
                            Box(
                                modifier = Modifier
                                    .weight(0.56f)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (isZero) colors.surfaceVariant.copy(alpha = 0.42f) else colors.surfaceVariant)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction)
                                        .height(7.dp)
                                        .background(if (window == best) colors.primary else colors.secondary)
                                )
                            }
                            InsightsText(
                                count.toString(),
                                Modifier.weight(0.12f),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = textColor
                            )
                        }
                    }
                }
                if (best != null) {
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.28f))
                    InsightsText(
                        windowQuip(best, seedKey),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun SnoozeAndAgingCards(habits: HabitAnalytics, seedKey: String) {
    val colors = MaterialTheme.colorScheme
    val topSnooze = habits.snoozes.mostSnoozedTask
    val oldestLoose = habits.aging.oldestLooseEnd
    val stalledPlan = habits.aging.stalledPlan

    if (topSnooze == null && oldestLoose == null && stalledPlan == null) return

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (topSnooze != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = insightsCardShape,
                colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.Snooze, null, Modifier.size(20.dp), tint = colors.primary)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            InsightsText("Most-snoozed task", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                            Text(
                                topSnooze.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        InsightsText(
                            "${topSnooze.count}×",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary
                        )
                    }
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.28f))
                    InsightsText(
                        mostSnoozedQuip(topSnooze, seedKey),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }

        if (oldestLoose != null || stalledPlan != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = insightsCardShape,
                colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.HourglassBottom, null, Modifier.size(20.dp), tint = colors.primary)
                        InsightsText(
                            "Needs a gentle nudge",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (oldestLoose != null) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Schedule, null, Modifier.padding(top = 2.dp).size(16.dp), tint = colors.onSurfaceVariant)
                            InsightsText(
                                looseEndNudge(oldestLoose, seedKey),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurface
                            )
                        }
                    }
                    if (stalledPlan != null) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Flag, null, Modifier.padding(top = 2.dp).size(16.dp), tint = colors.onSurfaceVariant)
                            InsightsText(
                                stalledPlanNudge(stalledPlan, seedKey),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
