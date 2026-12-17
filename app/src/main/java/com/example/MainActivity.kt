package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppScreenState
import com.example.ui.ActiveRoundScreen
import com.example.ui.ArenaScreen
import com.example.ui.CooldownScreen
import com.example.ui.OutcomeScreen
import com.example.ui.TopikStakeUiState
import com.example.ui.TopikStakeViewModel
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TopikStakeTheme
import com.example.ui.theme.grayscaleContainer

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb())
        )
        setContent {
            TopikStakeTheme {
                val vm: TopikStakeViewModel = viewModel()
                val uiState by vm.uiState.collectAsStateWithLifecycle()

                TopikStakeRoot(
                    uiState = uiState,
                    onToggleGhost = vm::toggleGhostVisible,
                    onSetGhostVisible = vm::setGhostVisible,
                    onSelectStake = vm::selectStakeMinutes,
                    onToggleSpeakingDemoDuration = vm::toggleSpeakingDemoDuration,
                    onStartRound = vm::startArenaRound,
                    onPassToday = vm::passToday,
                    onAbortRound = vm::abortActiveRound,
                    onSubmitListening = vm::submitListeningAnswer,
                    onMicPermissionResolved = vm::onMicPermissionResolved,
                    onHoldToSpeakChanged = vm::setHoldToSpeakPressed,
                    onSkipWritingMemorize = vm::skipWritingMemorization,
                    onFocusWritingBlank = vm::focusWritingBlank,
                    onSelectClozeChip = vm::selectClozeChip,
                    onToggleAssemblyFragment = vm::toggleAssemblyFragment,
                    onRemoveAssemblySlot = vm::removeAssemblySlot,
                    onSubmitWriting = vm::submitWritingRound,
                    onCollectOutcome = vm::collectAndReturnToArena,
                    onStartAllIn = vm::startAllInRound,
                    onReviewMistake = vm::reviewOneMistake,
                    onGoToCooldown = vm::proceedToCooldownScreen,
                    onToggleRecordingPlayback = vm::toggleLastRecordingPlayback,
                    onSkipTimerTest = vm::skipCooldownForTest
                )
            }
        }
    }
}

@Composable
fun TopikStakeRoot(
    uiState: TopikStakeUiState,
    onToggleGhost: () -> Unit,
    onSetGhostVisible: (Boolean) -> Unit,
    onSelectStake: (Int) -> Unit,
    onToggleSpeakingDemoDuration: () -> Unit,
    onStartRound: () -> Unit,
    onPassToday: () -> Unit,
    onAbortRound: () -> Unit,
    onSubmitListening: (Int) -> Unit,
    onMicPermissionResolved: (Boolean) -> Unit,
    onHoldToSpeakChanged: (Boolean) -> Unit,
    onSkipWritingMemorize: () -> Unit,
    onFocusWritingBlank: (Int) -> Unit,
    onSelectClozeChip: (String) -> Unit,
    onToggleAssemblyFragment: (Int) -> Unit,
    onRemoveAssemblySlot: (Int) -> Unit,
    onSubmitWriting: () -> Unit,
    onCollectOutcome: () -> Unit,
    onStartAllIn: () -> Unit,
    onReviewMistake: () -> Unit,
    onGoToCooldown: () -> Unit,
    onToggleRecordingPlayback: () -> Unit,
    onSkipTimerTest: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .grayscaleContainer(uiState.isGrayscale)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        if (!uiState.isLoaded) return@Box

        Box(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
        ) {
            when (uiState.screenState) {
                AppScreenState.ARENA -> ArenaScreen(
                    persisted = uiState.persisted,
                    roundType = uiState.currentRoundType,
                    modifier = uiState.arenaModifier,
                    onToggleGhost = onToggleGhost,
                    onSetGhostVisible = onSetGhostVisible,
                    onSelectStake = onSelectStake,
                    onToggleSpeakingDemoDuration = onToggleSpeakingDemoDuration,
                    onStartRound = onStartRound,
                    onPassToday = onPassToday
                )

                AppScreenState.ACTIVE_ROUND -> ActiveRoundScreen(
                    roundType = uiState.activeRoundType,
                    activeRound = uiState.activeRound,
                    modifier = uiState.activeModifier,
                    showGoldenHourFlash = uiState.showGoldenHourFlash,
                    onAbort = onAbortRound,
                    onSubmitListening = onSubmitListening,
                    onMicPermissionResolved = onMicPermissionResolved,
                    onHoldToSpeakChanged = onHoldToSpeakChanged,
                    onSkipWritingMemorize = onSkipWritingMemorize,
                    onFocusWritingBlank = onFocusWritingBlank,
                    onSelectClozeChip = onSelectClozeChip,
                    onToggleAssemblyFragment = onToggleAssemblyFragment,
                    onRemoveAssemblySlot = onRemoveAssemblySlot,
                    onSubmitWriting = onSubmitWriting
                )

                AppScreenState.OUTCOME -> {
                    val outcome = uiState.outcome
                    if (outcome != null) {
                        OutcomeScreen(
                            outcome = outcome,
                            persisted = uiState.persisted,
                            cooldownRemainingMs = uiState.cooldownRemainingMs,
                            onCollect = onCollectOutcome,
                            onStartAllIn = onStartAllIn,
                            onReviewMistake = onReviewMistake,
                            onGoToCooldown = onGoToCooldown
                        )
                    }
                }

                AppScreenState.COOLDOWN -> CooldownScreen(
                    persisted = uiState.persisted,
                    remainingMs = uiState.cooldownRemainingMs,
                    hasLastRecording = uiState.hasLastRecording,
                    isPlayingBack = uiState.isPlayingBackRecording,
                    onToggleRecordingPlayback = onToggleRecordingPlayback,
                    onSkipTimerTest = onSkipTimerTest
                )
            }
        }
    }
}
