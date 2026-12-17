package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.OutcomeKind
import com.example.data.OutcomeResult
import com.example.data.PersistedArcadeState
import com.example.data.RoundType
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.FuseCrimson
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StakeAmber
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WinEmerald
import java.util.Locale

@Composable
fun OutcomeScreen(
    outcome: OutcomeResult,
    persisted: PersistedArcadeState,
    cooldownRemainingMs: Long,
    onCollect: () -> Unit,
    onStartAllIn: () -> Unit,
    onReviewMistake: () -> Unit,
    onGoToCooldown: () -> Unit
) {
    var mistakeExpanded by remember(outcome) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top minimal status
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = outcome.roundType.titleKorean,
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary
            )
            Text(
                text = stringResource(R.string.bank_label_format, persisted.bankCm),
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )
        }

        // Center hero metric
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            val statusColor = when (outcome.kind) {
                OutcomeKind.WIN -> WinEmerald
                OutcomeKind.NEAR_MISS -> StakeAmber
                OutcomeKind.LOSS -> FuseCrimson
            }
            val statusLabel = when (outcome.kind) {
                OutcomeKind.WIN -> if (outcome.wasAllIn) "ВА-БАНК ПОБЕДА" else "ПОБЕДА"
                OutcomeKind.NEAR_MISS -> "NEAR-MISS"
                OutcomeKind.LOSS -> if (outcome.wasAllIn) "ВА-БАНК ПРОИГРЫШ" else "ПОРАЖЕНИЕ"
            }

            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.sp),
                color = statusColor,
                modifier = Modifier.testTag("outcome_status_label")
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = outcome.heroMetric,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = if (outcome.heroMetric.length > 10) 32.sp else 50.sp,
                    lineHeight = 54.sp
                ),
                color = TextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("outcome_hero_metric")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = outcome.subMetric,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Dry outcome summary line
            val summaryText = when (outcome.kind) {
                OutcomeKind.WIN -> {
                    val ghostPart = if (outcome.ghostDelta > 0) " · Призрак +${outcome.ghostDelta}" else ""
                    "+${outcome.earnedCm} CM$ghostPart"
                }
                OutcomeKind.NEAR_MISS -> {
                    val formatted = formatDurationMs(cooldownRemainingMs)
                    if (outcome.wasAllIn) {
                        "Банк ополовинен (${persisted.bankCm} CM) · Кулдаун $formatted"
                    } else {
                        "Кулдаун: $formatted"
                    }
                }
                OutcomeKind.LOSS -> {
                    val formatted = formatDurationMs(cooldownRemainingMs)
                    if (outcome.wasAllIn) {
                        "Банк обнулён (0 CM) · Жёсткий ч/б $formatted"
                    } else {
                        "Серия поражений: ${persisted.lossStreak} · Кулдаун $formatted"
                    }
                }
            }

            Text(
                text = summaryText,
                style = MaterialTheme.typography.labelLarge,
                color = if (outcome.kind == OutcomeKind.WIN) WinEmerald else TextPrimary,
                textAlign = TextAlign.Center
            )

            // Near-miss 1-mistake review micro-button
            if (outcome.kind == OutcomeKind.NEAR_MISS && outcome.mistakeDetail != null) {
                Spacer(modifier = Modifier.height(18.dp))
                OutlinedButton(
                    onClick = {
                        mistakeExpanded = !mistakeExpanded
                        if (!outcome.mistakeReviewed) {
                            onReviewMistake()
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("review_mistake_button"),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, BorderHairline)
                ) {
                    Text(
                        text = if (outcome.mistakeReviewed) {
                            "Разбор ошибки (−1 мин применено)"
                        } else {
                            stringResource(R.string.review_one_mistake)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                }

                AnimatedVisibility(visible = mistakeExpanded) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        shape = MaterialTheme.shapes.medium,
                        color = SurfaceDark,
                        border = BorderStroke(1.dp, BorderHairline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = outcome.mistakeDetail.promptSnippet,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Ваш выбор: ${outcome.mistakeDetail.userChoice}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Верно: ${outcome.mistakeDetail.correctChoice}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = outcome.mistakeDetail.explanationRu,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Bottom actions
        when {
            outcome.kind == OutcomeKind.WIN && outcome.allInEligible -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCollect,
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .testTag("collect_cm_button"),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, BorderHairline)
                    ) {
                        Text(
                            text = stringResource(R.string.take_cm_format, outcome.earnedCm),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                    }

                    Button(
                        onClick = onStartAllIn,
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .testTag("all_in_button"),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StakeAmber,
                            contentColor = ObsidianBg
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.double_all_in),
                            style = MaterialTheme.typography.labelMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            outcome.kind == OutcomeKind.WIN -> {
                Button(
                    onClick = onCollect,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .height(56.dp)
                        .testTag("back_to_arena_button"),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StakeAmber,
                        contentColor = ObsidianBg
                    )
                ) {
                    Text(
                        text = stringResource(R.string.back_to_arena),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            else -> {
                Button(
                    onClick = onGoToCooldown,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .height(56.dp)
                        .testTag("to_cooldown_button"),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SurfaceElevated,
                        contentColor = TextPrimary
                    )
                ) {
                    Text(
                        text = stringResource(R.string.to_cooldown),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
fun CooldownScreen(
    persisted: PersistedArcadeState,
    remainingMs: Long,
    hasLastRecording: Boolean,
    isPlayingBack: Boolean,
    onToggleRecordingPlayback: () -> Unit,
    onSkipTimerTest: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        // Top minimal counters
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.ghost_label_format, persisted.ghostProgress),
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Text(
                text = stringResource(R.string.bank_label_format, persisted.bankCm),
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
        }

        // Center dry countdown
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "КУЛДАУН",
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.5.sp),
                color = TextMuted
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = formatDurationMs(remainingMs),
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 54.sp),
                color = TextPrimary,
                modifier = Modifier.testTag("cooldown_timer_text")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Следующая ставка после обнуления таймера",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                textAlign = TextAlign.Center
            )

            if (persisted.lastRoundType == RoundType.SPEAKING && hasLastRecording) {
                Spacer(modifier = Modifier.height(28.dp))
                OutlinedButton(
                    onClick = onToggleRecordingPlayback,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("playback_recording_button"),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, BorderHairline)
                ) {
                    Icon(
                        imageVector = if (isPlayingBack) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = "Воспроизвести последний дубль",
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isPlayingBack) {
                            stringResource(R.string.stop_recording)
                        } else {
                            stringResource(R.string.play_recording)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                }
            }
        }

        // Tiny low-contrast test skip button in bottom corner
        TextButton(
            onClick = onSkipTimerTest,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .minimumInteractiveComponentSize()
                .testTag("skip_timer_test_button")
        ) {
            Text(
                text = stringResource(R.string.skip_timer_test),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}

private fun formatDurationMs(ms: Long): String {
    val totalSec = ((ms + 999L) / 1000L).coerceAtLeast(0L)
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
