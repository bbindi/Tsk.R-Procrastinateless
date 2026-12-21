package com.brixavier.tskr.ui

import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.brixavier.tskr.R
import kotlinx.coroutines.launch

private const val V3_INTRO_OUTCOME_KEY = "whats_new_v3_outcome"

internal enum class V3IntroductionOutcome { COMPLETED, SKIPPED }

internal enum class OnboardingDestination { WELCOME, INTRODUCTION, HOME }

internal fun onboardingDestination(
    isFirstRun: Boolean,
    v3Seen: Boolean,
    replay: Boolean
): OnboardingDestination = when {
    isFirstRun -> OnboardingDestination.WELCOME
    !v3Seen || replay -> OnboardingDestination.INTRODUCTION
    else -> OnboardingDestination.HOME
}

internal fun hasSeenV3Introduction(preferences: SharedPreferences): Boolean =
    V3IntroductionOutcome.entries.any { it.name == preferences.getString(V3_INTRO_OUTCOME_KEY, null) }

internal fun saveV3Introduction(preferences: SharedPreferences, outcome: V3IntroductionOutcome): Boolean =
    preferences.edit().putString(V3_INTRO_OUTCOME_KEY, outcome.name).commit()

internal data class WalkthroughSlide(
    val icon: ImageVector,
    @StringRes val title: Int,
    @StringRes val subtitle: Int,
    @StringRes val body: Int
)

internal val v3WalkthroughSlides = listOf(
    WalkthroughSlide(Icons.Default.AutoAwesome, R.string.v3_intro_1_title, R.string.v3_intro_1_subtitle, R.string.v3_intro_1_body),
    WalkthroughSlide(Icons.Default.Bolt, R.string.v3_intro_2_title, R.string.v3_intro_2_subtitle, R.string.v3_intro_2_body),
    WalkthroughSlide(Icons.Default.DateRange, R.string.v3_intro_3_title, R.string.v3_intro_3_subtitle, R.string.v3_intro_3_body),
    WalkthroughSlide(Icons.Default.Timer, R.string.v3_intro_4_title, R.string.v3_intro_4_subtitle, R.string.v3_intro_4_body),
    WalkthroughSlide(Icons.Default.Description, R.string.v3_intro_5_title, R.string.v3_intro_5_subtitle, R.string.v3_intro_5_body),
    WalkthroughSlide(Icons.Default.BarChart, R.string.v3_intro_6_title, R.string.v3_intro_6_subtitle, R.string.v3_intro_6_body)
)

@Composable
internal fun WhatsNewWalkthrough(
    isSettingsReplay: Boolean,
    onDismiss: () -> Unit,
    onFinish: suspend (V3IntroductionOutcome) -> Boolean
) {
    var currentSlide by rememberSaveable { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val slides = v3WalkthroughSlides

    fun finish(outcome: V3IntroductionOutcome) {
        if (saving) return
        saving = true
        saveFailed = false
        scope.launch {
            try {
                saveFailed = !onFinish(outcome)
            } finally {
                saving = false
            }
        }
    }

    BackHandler(enabled = saving || currentSlide > 0 || isSettingsReplay) {
        if (!saving) {
            if (currentSlide > 0) currentSlide-- else onDismiss()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (isSettingsReplay) {
                IconButton(onClick = onDismiss, enabled = !saving) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.v3_intro_settings_back))
                }
            }
            Text(
                stringResource(R.string.v3_intro_header),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            TextButton(onClick = { finish(V3IntroductionOutcome.SKIPPED) }, enabled = !saving) {
                Text(stringResource(R.string.v3_intro_skip))
            }
        }

        AnimatedContent(
            targetState = currentSlide,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "WalkthroughSlideTransition",
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { page ->
            val slide = slides[page]
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val contentHeight = maxHeight
                Column(
                    Modifier.fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = contentHeight)
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = CircleShape,
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(slide.icon, contentDescription = null, modifier = Modifier.size(36.dp))
                        }
                    }
                    Text(
                        stringResource(slide.title),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        stringResource(slide.subtitle),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Card(
                        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Text(
                            stringResource(slide.body),
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(16.dp)
                        )
                    }
                }
            }
        }

        val position = stringResource(R.string.v3_intro_position, currentSlide + 1, slides.size)
        Row(
            Modifier.padding(vertical = 6.dp).semantics { contentDescription = position },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            slides.indices.forEach { index ->
                Box(
                    Modifier.size(if (index == currentSlide) 10.dp else 8.dp).background(
                        if (index == currentSlide) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                        CircleShape
                    )
                )
            }
        }
        if (saveFailed) {
            Text(
                stringResource(R.string.v3_intro_save_error),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (currentSlide > 0) {
                OutlinedButton(
                    onClick = { if (currentSlide > 0) currentSlide-- },
                    enabled = !saving,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.v3_intro_back))
                }
            }
            Button(
                onClick = {
                    if (currentSlide < slides.lastIndex) currentSlide++
                    else finish(V3IntroductionOutcome.COMPLETED)
                },
                enabled = !saving,
                shape = RoundedCornerShape(12.dp)
            ) {
                if (currentSlide < slides.lastIndex) {
                    Text(stringResource(R.string.v3_intro_next))
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(16.dp))
                } else {
                    Text(stringResource(R.string.v3_intro_finish), textAlign = TextAlign.Center)
                }
            }
        }
    }
}
