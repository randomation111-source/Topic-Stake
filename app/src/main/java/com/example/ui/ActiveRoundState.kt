package com.example.ui

import com.example.data.ListeningQuestion
import com.example.data.OutcomeResult
import com.example.data.PersistedArcadeState
import com.example.data.RoundModifier
import com.example.data.RoundType
import com.example.data.SpeakingTopic
import com.example.data.WritingParagraph
import com.example.data.WritingTaskMode

sealed interface ActiveRoundUiState {

    data class ListeningRoundState(
        val questions: List<ListeningQuestion>,
        val currentIndex: Int,
        val isPromptVisible: Boolean,
        val promptProgress: Float,
        val answerTimeLeftSec: Float,
        val answerMaxSec: Float,
        val correctCount: Int,
        val isAllIn: Boolean,
        val modifier: RoundModifier,
        val ttsUsingVoice: Boolean
    ) : ActiveRoundUiState

    enum class SpeakingPhase {
        WAITING_PERMISSION,
        CALIBRATING,
        SPEAKING
    }

    data class SpeakingRoundState(
        val topic: SpeakingTopic,
        val phase: SpeakingPhase,
        val calibrationLeftSec: Float,
        val elapsedSec: Float,
        val targetDurationSec: Float,
        val silenceFuseSec: Float,
        val maxFuseSec: Float,
        val currentRms: Float,
        val voiceThreshold: Float,
        val continuousVoiceMs: Long,
        val isVoiceActive: Boolean,
        val isHoldPressed: Boolean,
        val hasMicHardware: Boolean,
        val isAllIn: Boolean,
        val modifier: RoundModifier,
        val thesisHidden: Boolean
    ) : ActiveRoundUiState

    enum class WritingPhase {
        MEMORIZING,
        SOLVING
    }

    data class WritingRoundState(
        val paragraph: WritingParagraph,
        val mode: WritingTaskMode,
        val phase: WritingPhase,
        val memorizeLeftSec: Float,
        val solveLeftSec: Float,
        val solveMaxSec: Float,
        // Cloze state
        val activeBlankCount: Int,
        val selectedClozeAnswers: List<String?>,
        val clozeChipPool: List<String>,
        val focusedBlankIndex: Int,
        // Assembly state
        val shuffledFragments: List<String>,
        val selectedFragmentOrder: List<Int>,
        val isAllIn: Boolean,
        val modifier: RoundModifier
    ) : ActiveRoundUiState
}

data class TopikStakeUiState(
    val isLoaded: Boolean = false,
    val persisted: PersistedArcadeState = PersistedArcadeState(),
    val screenState: com.example.data.AppScreenState = com.example.data.AppScreenState.ARENA,
    val currentRoundType: RoundType = RoundType.LISTENING,
    val activeRoundType: RoundType = RoundType.LISTENING,
    val arenaModifier: RoundModifier = RoundModifier.NONE,
    val activeModifier: RoundModifier = RoundModifier.NONE,
    val activeRound: ActiveRoundUiState? = null,
    val outcome: OutcomeResult? = null,
    val cooldownRemainingMs: Long = 0L,
    val isPlayingBackRecording: Boolean = false,
    val hasLastRecording: Boolean = false,
    val showGoldenHourFlash: Boolean = false
) {
    val isGrayscale: Boolean
        get() = when (screenState) {
            com.example.data.AppScreenState.COOLDOWN -> true
            com.example.data.AppScreenState.OUTCOME ->
                outcome?.kind != com.example.data.OutcomeKind.WIN
            else -> false
        }
}
