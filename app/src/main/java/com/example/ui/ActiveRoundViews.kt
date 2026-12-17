package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.RoundModifier
import com.example.data.RoundType
import com.example.data.WritingTaskMode
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.FuseCrimson
import com.example.ui.theme.FuseCrimsonDim
import com.example.ui.theme.GoldenHourYellow
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StakeAmber
import com.example.ui.theme.StakeAmberDim
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WinEmerald
import java.util.Locale

@Composable
fun ActiveRoundScreen(
    roundType: RoundType,
    activeRound: ActiveRoundUiState?,
    modifier: RoundModifier,
    showGoldenHourFlash: Boolean,
    onAbort: () -> Unit,
    onSubmitListening: (Int) -> Unit,
    onMicPermissionResolved: (Boolean) -> Unit,
    onHoldToSpeakChanged: (Boolean) -> Unit,
    onSkipWritingMemorize: () -> Unit,
    onFocusWritingBlank: (Int) -> Unit,
    onSelectClozeChip: (String) -> Unit,
    onToggleAssemblyFragment: (Int) -> Unit,
    onRemoveAssemblySlot: (Int) -> Unit,
    onSubmitWriting: () -> Unit
) {
    // Exiting/backing out during an active round is an instant loss
    BackHandler {
        onAbort()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Top minimal status header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = roundType.titleKorean,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                if (modifier != RoundModifier.NONE) {
                    Text(
                        text = modifier.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (modifier == RoundModifier.GOLDEN_HOUR) GoldenHourYellow else FuseCrimson
                    )
                }
            }

            TextButton(
                onClick = onAbort,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("abort_round_button")
            ) {
                Text(
                    text = stringResource(R.string.abort_round),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMuted
                )
            }
        }

        AnimatedVisibility(
            visible = showGoldenHourFlash,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                shape = MaterialTheme.shapes.small,
                color = StakeAmberDim,
                border = BorderStroke(1.dp, GoldenHourYellow)
            ) {
                Text(
                    text = "ЗОЛОТОЙ ЧАС · НАГРАДА ×2",
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldenHourYellow,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when (activeRound) {
            is ActiveRoundUiState.ListeningRoundState -> ListeningRoundView(
                state = activeRound,
                onSelectOption = onSubmitListening
            )
            is ActiveRoundUiState.SpeakingRoundState -> SpeakingRoundView(
                state = activeRound,
                onPermissionResolved = onMicPermissionResolved,
                onHoldChanged = onHoldToSpeakChanged
            )
            is ActiveRoundUiState.WritingRoundState -> WritingRoundView(
                state = activeRound,
                onSkipMemorize = onSkipWritingMemorize,
                onFocusBlank = onFocusWritingBlank,
                onSelectClozeChip = onSelectClozeChip,
                onToggleAssemblyFragment = onToggleAssemblyFragment,
                onRemoveAssemblySlot = onRemoveAssemblySlot,
                onSubmit = onSubmitWriting
            )
            null -> Unit
        }
    }
}

@Composable
private fun ListeningRoundView(
    state: ActiveRoundUiState.ListeningRoundState,
    onSelectOption: (Int) -> Unit
) {
    val question = state.questions.getOrNull(state.currentIndex) ?: return

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (state.isAllIn) {
                        "ВА-БАНК · ${state.currentIndex + 1} / ${state.questions.size}"
                    } else {
                        "ВОПРОС ${state.currentIndex + 1} / ${state.questions.size}"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary
                )
                Text(
                    text = "Верно: ${state.correctCount}",
                    style = MaterialTheme.typography.labelMedium,
                    color = StakeAmber
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (state.isPromptVisible) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = SurfaceDark,
                    border = BorderStroke(1.dp, StakeAmber.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = "Воспроизведение корейской реплики",
                                tint = StakeAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (state.ttsUsingVoice) {
                                    "АУДИО ko-KR · 1 ПРОИГРЫВАНИЕ"
                                } else {
                                    "РЕПЛИКА · ИСЧЕЗНЕТ АВТОМАТИЧЕСКИ"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = StakeAmber
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = question.promptKorean,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 17.sp,
                                lineHeight = 26.sp
                            ),
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        LinearProgressIndicator(
                            progress = { state.promptProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = StakeAmber,
                            trackColor = SurfaceElevated
                        )
                    }
                }
            } else {
                // Answer phase with 5s timer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = question.questionKorean,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = String.format(Locale.US, "%.1f с", state.answerTimeLeftSec),
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (state.answerTimeLeftSec <= 2.0f) FuseCrimson else StakeAmber
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                LinearProgressIndicator(
                    progress = { (state.answerTimeLeftSec / state.answerMaxSec).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = if (state.answerTimeLeftSec <= 2.0f) FuseCrimson else StakeAmber,
                    trackColor = SurfaceElevated
                )
            }
        }

        // 4 large answer buttons
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            question.options.forEachIndexed { idx, optionText ->
                val enabled = !state.isPromptVisible
                Surface(
                    onClick = { if (enabled) onSelectOption(idx) },
                    enabled = enabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .alpha(if (enabled) 1f else 0.35f)
                        .testTag("listening_option_${idx + 1}"),
                    shape = MaterialTheme.shapes.medium,
                    color = SurfaceDark,
                    border = BorderStroke(1.dp, if (enabled) BorderHairline else SurfaceElevated)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(SurfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = StakeAmber
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = optionText,
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                            color = TextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeakingRoundView(
    state: ActiveRoundUiState.SpeakingRoundState,
    onPermissionResolved: (Boolean) -> Unit,
    onHoldChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onPermissionResolved(granted)
    }

    LaunchedEffect(state.phase) {
        if (state.phase == ActiveRoundUiState.SpeakingPhase.WAITING_PERMISSION) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                onPermissionResolved(true)
            } else {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Topic Thesis Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = SurfaceDark,
            border = BorderStroke(1.dp, BorderHairline)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = state.topic.categoryRu.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = StakeAmber
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (state.thesisHidden) {
                    Text(
                        text = "[ BLIND SPEAKING · ТЕЗИС СКРЫТ ]",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextMuted,
                        modifier = Modifier.padding(vertical = 18.dp)
                    )
                } else {
                    Text(
                        text = state.topic.thesisKorean,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 17.sp,
                            lineHeight = 26.sp
                        ),
                        color = TextPrimary
                    )
                }
            }
        }

        // Center Telemetry: Calibration OR Horizontal Red Pause Fuse
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (state.phase) {
                ActiveRoundUiState.SpeakingPhase.WAITING_PERMISSION -> {
                    Text(
                        text = "Инициализация микрофона...",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextSecondary
                    )
                }
                ActiveRoundUiState.SpeakingPhase.CALIBRATING -> {
                    Text(
                        text = "КАЛИБРОВКА ШУМА КОМНАТЫ",
                        style = MaterialTheme.typography.labelLarge,
                        color = StakeAmber
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = String.format(Locale.US, "%.1f с", state.calibrationLeftSec),
                        style = MaterialTheme.typography.displayLarge,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { (1f - state.calibrationLeftSec).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = StakeAmber,
                        trackColor = SurfaceElevated
                    )
                }
                ActiveRoundUiState.SpeakingPhase.SPEAKING -> {
                    // Elapsed vs Target
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.1f / %.0f с",
                            state.elapsedSec,
                            state.targetDurationSec
                        ),
                        style = MaterialTheme.typography.displayLarge,
                        color = TextPrimary,
                        modifier = Modifier.testTag("speaking_elapsed_timer")
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    // Horizontal RED Silence Fuse
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ФИТИЛЬ ТИШИНЫ",
                            style = MaterialTheme.typography.labelMedium,
                            color = FuseCrimson
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f с", state.silenceFuseSec),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (state.silenceFuseSec <= 1.0f) FuseCrimson else TextPrimary,
                            modifier = Modifier.testTag("silence_fuse_text")
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(18.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(FuseCrimsonDim)
                            .border(1.dp, FuseCrimson.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                    ) {
                        val fuseFrac = (state.silenceFuseSec / state.maxFuseSec).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fuseFrac)
                                .height(18.dp)
                                .background(FuseCrimson)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Voice detection indicator + RMS meter
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (state.hasMicHardware) Icons.Default.Mic else Icons.Default.MicOff,
                            contentDescription = "Статус микрофона",
                            tint = if (state.isVoiceActive) WinEmerald else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        LinearProgressIndicator(
                            progress = { (state.currentRms * 5f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = if (state.isVoiceActive) WinEmerald else TextMuted,
                            trackColor = SurfaceElevated
                        )
                        Text(
                            text = if (state.isVoiceActive) {
                                "${state.continuousVoiceMs.coerceAtMost(300)}/300мс"
                            } else {
                                "ТИШИНА"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.isVoiceActive) WinEmerald else TextMuted
                        )
                    }
                }
            }
        }

        // Hold-to-speak fallback button (always usable if mic denied or emulator has no mic)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!state.hasMicHardware && state.phase == ActiveRoundUiState.SpeakingPhase.SPEAKING) {
                Text(
                    text = "Микрофон недоступен — удерживайте кнопку ниже",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(if (state.isHoldPressed) WinEmerald else SurfaceElevated)
                    .border(
                        width = 1.dp,
                        color = if (state.isHoldPressed) WinEmerald else BorderHairline,
                        shape = MaterialTheme.shapes.medium
                    )
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onHoldChanged(true)
                                tryAwaitRelease()
                                onHoldChanged(false)
                            }
                        )
                    }
                    .testTag("hold_to_speak_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.hold_to_speak),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (state.isHoldPressed) ObsidianBg else TextPrimary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WritingRoundView(
    state: ActiveRoundUiState.WritingRoundState,
    onSkipMemorize: () -> Unit,
    onFocusBlank: (Int) -> Unit,
    onSelectClozeChip: (String) -> Unit,
    onToggleAssemblyFragment: (Int) -> Unit,
    onRemoveAssemblySlot: (Int) -> Unit,
    onSubmit: () -> Unit
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        if (state.phase == ActiveRoundUiState.WritingPhase.MEMORIZING) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ЗАПОМИНАНИЕ ЭТАЛОНА",
                        style = MaterialTheme.typography.labelLarge,
                        color = StakeAmber
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f с", state.memorizeLeftSec),
                        style = MaterialTheme.typography.headlineMedium,
                        color = StakeAmber
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { (state.memorizeLeftSec / 15f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = StakeAmber,
                    trackColor = SurfaceElevated
                )

                Spacer(modifier = Modifier.height(18.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = SurfaceDark,
                    border = BorderStroke(1.dp, BorderHairline)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = state.paragraph.topicRu.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = state.paragraph.fullTextKorean,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 17.sp,
                                lineHeight = 28.sp
                            ),
                            color = TextPrimary
                        )
                    }
                }
            }

            Button(
                onClick = onSkipMemorize,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("writing_skip_memorize_button"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SurfaceElevated,
                    contentColor = TextPrimary
                )
            ) {
                Text(
                    text = "К ЗАДАНИЮ СЕЙЧАС",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        } else {
            // SOLVING PHASE
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (state.mode == WritingTaskMode.CLOZE) {
                            "ЗАПОЛНИТЕ ПРОПУСКИ (${state.activeBlankCount})"
                        } else {
                            "СОБЕРИТЕ ПОРЯДОК (1 → 4)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    Text(
                        text = String.format(Locale.US, "%.0f с", state.solveLeftSec),
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (state.solveLeftSec <= 15f) FuseCrimson else StakeAmber
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (state.solveLeftSec / state.solveMaxSec).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = if (state.solveLeftSec <= 15f) FuseCrimson else StakeAmber,
                    trackColor = SurfaceElevated
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (state.mode == WritingTaskMode.CLOZE) {
                    // Paragraph with interactive blank chips
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = SurfaceDark,
                        border = BorderStroke(1.dp, BorderHairline)
                    ) {
                        FlowRow(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val segments = state.paragraph.clozeSegments
                            segments.forEachIndexed { idx, seg ->
                                if (seg.isNotEmpty()) {
                                    Text(
                                        text = seg,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = 15.sp,
                                            lineHeight = 24.sp
                                        ),
                                        color = TextPrimary,
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                }
                                if (idx < state.activeBlankCount) {
                                    val filled = state.selectedClozeAnswers.getOrNull(idx)
                                    val focused = state.focusedBlankIndex == idx
                                    Surface(
                                        onClick = { onFocusBlank(idx) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("cloze_blank_$idx"),
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (filled != null) StakeAmberDim else SurfaceElevated,
                                        border = BorderStroke(
                                            width = if (focused) 1.5.dp else 1.dp,
                                            color = if (focused) StakeAmber else BorderHairline
                                        )
                                    ) {
                                        Text(
                                            text = filled ?: "[ ${idx + 1} ]",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (filled != null) StakeAmber else TextMuted,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                        )
                                    }
                                } else if (idx < state.paragraph.blanks.size) {
                                    // For 3-blank All-In mode, render 4th blank pre-filled inline
                                    Text(
                                        text = state.paragraph.blanks[idx].answer,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                                        color = TextSecondary,
                                        modifier = Modifier.align(Alignment.CenterVertically)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "СВЯЗКИ TOPIK 5–6",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    val usedChips = state.selectedClozeAnswers.filterNotNull().toSet()
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.clozeChipPool.forEachIndexed { chipIdx, chip ->
                            val isUsed = chip in usedChips
                            Surface(
                                onClick = { if (!isUsed) onSelectClozeChip(chip) },
                                enabled = !isUsed,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .alpha(if (isUsed) 0.3f else 1f)
                                    .testTag("cloze_chip_$chipIdx"),
                                shape = RoundedCornerShape(10.dp),
                                color = SurfaceElevated,
                                border = BorderStroke(1.dp, BorderHairline)
                            ) {
                                Text(
                                    text = chip,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                                )
                            }
                        }
                    }
                } else {
                    // ASSEMBLY MODE: 4 slots + 4 shuffled fragments
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (slot in 0 until 4) {
                            val fragIdx = state.selectedFragmentOrder.getOrNull(slot)
                            val fragText = fragIdx?.let { state.shuffledFragments.getOrNull(it) }
                            Surface(
                                onClick = { if (fragIdx != null) onRemoveAssemblySlot(slot) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("assembly_slot_$slot"),
                                shape = MaterialTheme.shapes.small,
                                color = if (fragText != null) StakeAmberDim else SurfaceDark,
                                border = BorderStroke(
                                    1.dp,
                                    if (fragText != null) StakeAmber else BorderHairline
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${slot + 1}.",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (fragText != null) StakeAmber else TextMuted
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = fragText ?: "—",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (fragText != null) TextPrimary else TextMuted
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "ФРАГМЕНТЫ",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.shuffledFragments.forEachIndexed { idx, frag ->
                            val picked = idx in state.selectedFragmentOrder
                            Surface(
                                onClick = { onToggleAssemblyFragment(idx) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .alpha(if (picked) 0.35f else 1f)
                                    .testTag("assembly_frag_$idx"),
                                shape = MaterialTheme.shapes.small,
                                color = SurfaceElevated,
                                border = BorderStroke(1.dp, BorderHairline)
                            ) {
                                Text(
                                    text = frag,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            val readyToSubmit = if (state.mode == WritingTaskMode.CLOZE) {
                state.selectedClozeAnswers.none { it == null }
            } else {
                state.selectedFragmentOrder.size == 4
            }

            Button(
                onClick = onSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("writing_submit_button"),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (readyToSubmit) StakeAmber else SurfaceElevated,
                    contentColor = if (readyToSubmit) ObsidianBg else TextSecondary
                )
            ) {
                Text(
                    text = "ПРОВЕРИТЬ",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
