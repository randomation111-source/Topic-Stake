package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.PersistedArcadeState
import com.example.data.RoundModifier
import com.example.data.RoundType
import com.example.ui.theme.BlindCyan
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.FuseCrimson
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OverdriveViolet
import com.example.ui.theme.StakeAmber
import com.example.ui.theme.StakeAmberDim
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs

@Composable
fun ArenaScreen(
    persisted: PersistedArcadeState,
    roundType: RoundType,
    modifier: RoundModifier,
    onToggleGhost: () -> Unit,
    onSetGhostVisible: (Boolean) -> Unit,
    onSelectStake: (Int) -> Unit,
    onToggleSpeakingDemoDuration: () -> Unit,
    onStartRound: () -> Unit,
    onPassToday: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top peripheral Ghost bar (tap or swipe to hide/show)
        GhostPeripheralBar(
            progress = persisted.ghostProgress,
            visible = persisted.ghostVisible,
            onToggle = onToggleGhost,
            onSwipeHide = { onSetGhostVisible(false) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Bank counter
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (persisted.bankCm > 0) StakeAmber else TextMuted)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.bank_label_format, persisted.bankCm),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    modifier = Modifier.testTag("bank_counter")
                )
            }

            if (persisted.lossStreak > 0) {
                Text(
                    text = "Поражений: ${persisted.lossStreak}",
                    style = MaterialTheme.typography.labelSmall,
                    color = FuseCrimson
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Center assigned round card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = SurfaceDark,
            border = BorderStroke(1.dp, BorderHairline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Cycle indicator (strict order, non-selectable)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RoundType.entries.forEachIndexed { idx, type ->
                        val active = type == roundType
                        Text(
                            text = when (type) {
                                RoundType.LISTENING -> "듣기"
                                RoundType.SPEAKING -> "SPEAK"
                                RoundType.WRITING -> "쓰기54"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) StakeAmber else TextMuted,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                        )
                        if (idx < RoundType.entries.lastIndex) {
                            Text(
                                text = "→",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = roundType.titleKorean,
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 34.sp),
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("assigned_round_title")
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = roundType.subtitleRu.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                    letterSpacing = 1.4.sp
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = when (roundType) {
                        RoundType.LISTENING -> "5 вопросов · 1 проигрывание · 5 с на ответ"
                        RoundType.SPEAKING -> "Калибровка 1 с · фитиль пауз 3.0 с · цель ${persisted.speakingDemoDurationSec} с"
                        RoundType.WRITING -> "Эталон 15 с · сборка / клоуз за 90 с"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                if (roundType == RoundType.SPEAKING) {
                    Spacer(modifier = Modifier.height(14.dp))
                    DemoDurationSwitch(
                        durationSec = persisted.speakingDemoDurationSec,
                        onToggle = onToggleSpeakingDemoDuration
                    )
                }

                if (modifier != RoundModifier.NONE) {
                    Spacer(modifier = Modifier.height(18.dp))
                    ModifierBadge(modifier = modifier)
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Stake selector (1 / 2 / 3 min)
        val rewardPreview = when (persisted.selectedStakeMin) {
            1 -> 10
            3 -> 20
            else -> 15
        }
        val finalPreview = kotlin.math.round(rewardPreview * modifier.rewardMultiplier).toInt()
        Text(
            text = "СТАВКА · НАГРАДА +$finalPreview CM",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(1, 2, 3).forEach { mins ->
                val selected = persisted.selectedStakeMin == mins
                Surface(
                    onClick = { onSelectStake(mins) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("stake_${mins}_min"),
                    shape = MaterialTheme.shapes.medium,
                    color = if (selected) StakeAmberDim else SurfaceDark,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) StakeAmber else BorderHairline
                    )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.stake_min_format, mins),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) StakeAmber else TextSecondary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Primary Stake & Start Button
        Button(
            onClick = onStartRound,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .testTag("start_round_button"),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(
                containerColor = StakeAmber,
                contentColor = ObsidianBg
            )
        ) {
            Text(
                text = stringResource(R.string.stake_and_start),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 15.sp,
                    letterSpacing = 1.sp
                )
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Muted one-tap pass button
        TextButton(
            onClick = onPassToday,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("pass_today_button")
        ) {
            Text(
                text = stringResource(R.string.pass_today),
                style = MaterialTheme.typography.labelMedium,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun GhostPeripheralBar(
    progress: Int,
    visible: Boolean,
    onToggle: () -> Unit,
    onSwipeHide: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .pointerInput(visible) {
                detectHorizontalDragGestures { _, dragAmount ->
                    if (abs(dragAmount) > 18f) {
                        if (visible) onSwipeHide() else onToggle()
                    }
                }
            }
            .clickable(onClick = onToggle)
            .testTag("ghost_bar"),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.ghost_label_format, progress),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = "${progress * 10}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (progress / 10f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = TextSecondary,
                    trackColor = SurfaceElevated
                )
            }
        }

        if (!visible) {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(BorderHairline)
            )
        }
    }
}

@Composable
private fun DemoDurationSwitch(
    durationSec: Int,
    onToggle: () -> Unit
) {
    Surface(
        onClick = onToggle,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("speaking_demo_toggle"),
        shape = RoundedCornerShape(999.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, BorderHairline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Демо:",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            Text(
                text = "60с",
                style = MaterialTheme.typography.labelMedium,
                color = if (durationSec == 60) StakeAmber else TextMuted
            )
            Text(
                text = "/",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            Text(
                text = "20с",
                style = MaterialTheme.typography.labelMedium,
                color = if (durationSec == 20) StakeAmber else TextMuted
            )
        }
    }
}

@Composable
fun ModifierBadge(modifier: RoundModifier) {
    val badgeColor = when (modifier) {
        RoundModifier.OVERDRIVE -> OverdriveViolet
        RoundModifier.BLIND_SPEAKING -> BlindCyan
        RoundModifier.SUDDEN_DEATH -> FuseCrimson
        RoundModifier.GOLDEN_HOUR -> StakeAmber
        RoundModifier.NONE -> TextMuted
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(badgeColor.copy(alpha = 0.14f))
            .border(1.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = modifier.label,
            style = MaterialTheme.typography.labelMedium,
            color = badgeColor,
            fontWeight = FontWeight.Bold
        )
        if (modifier.detailRu.isNotEmpty()) {
            Text(
                text = "· ${modifier.detailRu}",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}
