package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.KoreanTtsEngine
import com.example.audio.SpeakingAudioEngine
import com.example.data.AppScreenState
import com.example.data.ListeningQuestion
import com.example.data.MistakeDetail
import com.example.data.OutcomeKind
import com.example.data.OutcomeResult
import com.example.data.PersistedArcadeState
import com.example.data.RoundModifier
import com.example.data.RoundType
import com.example.data.TopikContentBank
import com.example.data.TopikStakeRepository
import com.example.data.WritingTaskMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

class TopikStakeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TopikStakeRepository(application.applicationContext)
    private val ttsEngine = KoreanTtsEngine(application.applicationContext)
    private val speakingAudio = SpeakingAudioEngine(viewModelScope)

    private val _uiState = MutableStateFlow(TopikStakeUiState())
    val uiState: StateFlow<TopikStakeUiState> = _uiState.asStateFlow()

    private var roundLoopJob: Job? = null
    private var cooldownTickJob: Job? = null

    // Listening runtime tracking
    private var listeningMistakeDetail: MistakeDetail? = null
    private var listeningQuestionSettled = false

    // Speaking runtime tracking
    private var hasMicPermission = false
    private var speakingHoldPressed = false

    init {
        viewModelScope.launch {
            val initial = repository.loadOnce()
            val now = System.currentTimeMillis()
            val roundType = RoundType.entries[initial.roundIndex % RoundType.entries.size]
            val inCooldown = initial.cooldownUntilMillis > now

            _uiState.update {
                it.copy(
                    isLoaded = true,
                    persisted = initial,
                    screenState = if (inCooldown) AppScreenState.COOLDOWN else AppScreenState.ARENA,
                    currentRoundType = roundType,
                    arenaModifier = if (inCooldown) RoundModifier.NONE else rollArenaModifier(roundType),
                    cooldownRemainingMs = (initial.cooldownUntilMillis - now).coerceAtLeast(0L)
                )
            }

            if (inCooldown) {
                startCooldownTicker()
            }
        }

        viewModelScope.launch {
            repository.stateFlow.collect { persisted ->
                _uiState.update { state ->
                    state.copy(
                        persisted = persisted,
                        currentRoundType = RoundType.entries[persisted.roundIndex % RoundType.entries.size]
                    )
                }
            }
        }

        viewModelScope.launch {
            speakingAudio.isPlayingBack.collect { playing ->
                _uiState.update { it.copy(isPlayingBackRecording = playing) }
            }
        }

        viewModelScope.launch {
            speakingAudio.hasRecording.collect { hasRec ->
                _uiState.update { it.copy(hasLastRecording = hasRec) }
            }
        }
    }

    fun toggleGhostVisible() {
        val nextVisible = !_uiState.value.persisted.ghostVisible
        viewModelScope.launch {
            repository.update { it.copy(ghostVisible = nextVisible) }
        }
    }

    fun setGhostVisible(visible: Boolean) {
        if (_uiState.value.persisted.ghostVisible == visible) return
        viewModelScope.launch {
            repository.update { it.copy(ghostVisible = visible) }
        }
    }

    fun selectStakeMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(1, 3)
        viewModelScope.launch {
            repository.update { it.copy(selectedStakeMin = clamped) }
        }
    }

    fun toggleSpeakingDemoDuration() {
        val current = _uiState.value.persisted.speakingDemoDurationSec
        val next = if (current == 60) 20 else 60
        viewModelScope.launch {
            repository.update { it.copy(speakingDemoDurationSec = next) }
        }
    }

    fun passToday() {
        if (_uiState.value.screenState != AppScreenState.ARENA) return
        speakingAudio.clearRecording()
        val cooldownUntil = System.currentTimeMillis() + 15 * 60_000L
        viewModelScope.launch {
            repository.update {
                it.copy(
                    cooldownUntilMillis = cooldownUntil,
                    lastRoundType = null
                )
            }
            _uiState.update {
                it.copy(
                    screenState = AppScreenState.COOLDOWN,
                    outcome = null,
                    activeRound = null,
                    cooldownRemainingMs = 15 * 60_000L
                )
            }
            startCooldownTicker()
        }
    }

    fun startArenaRound() {
        val state = _uiState.value
        if (state.screenState != AppScreenState.ARENA) return

        var appliedModifier = state.arenaModifier
        var goldenHourTriggered = false
        if (appliedModifier == RoundModifier.NONE && Random.nextFloat() < 0.10f) {
            appliedModifier = RoundModifier.GOLDEN_HOUR
            goldenHourTriggered = true
        }

        launchRound(
            roundType = state.currentRoundType,
            modifier = appliedModifier,
            isAllIn = false,
            goldenHourFlash = goldenHourTriggered
        )
    }

    fun startAllInRound() {
        val state = _uiState.value
        if (state.screenState != AppScreenState.OUTCOME) return
        val roundType = state.outcome?.roundType ?: state.currentRoundType
        launchRound(
            roundType = roundType,
            modifier = RoundModifier.NONE,
            isAllIn = true,
            goldenHourFlash = false
        )
    }

    private fun launchRound(
        roundType: RoundType,
        modifier: RoundModifier,
        isAllIn: Boolean,
        goldenHourFlash: Boolean
    ) {
        roundLoopJob?.cancel()
        cooldownTickJob?.cancel()
        ttsEngine.stop()
        speakingAudio.stopCapture()
        speakingAudio.stopPlayback()
        speakingHoldPressed = false

        _uiState.update {
            it.copy(
                screenState = AppScreenState.ACTIVE_ROUND,
                activeRoundType = roundType,
                activeModifier = modifier,
                outcome = null,
                showGoldenHourFlash = goldenHourFlash
            )
        }

        if (goldenHourFlash) {
            viewModelScope.launch {
                delay(2200L)
                _uiState.update { it.copy(showGoldenHourFlash = false) }
            }
        }

        when (roundType) {
            RoundType.LISTENING -> startListeningRound(modifier, isAllIn)
            RoundType.SPEAKING -> startSpeakingRound(modifier, isAllIn)
            RoundType.WRITING -> startWritingRound(modifier, isAllIn)
        }
    }

    // region LISTENING ROUND
    private fun startListeningRound(modifier: RoundModifier, isAllIn: Boolean) {
        listeningMistakeDetail = null
        val persisted = _uiState.value.persisted
        val sets = TopikContentBank.listeningSets
        val set = sets[persisted.listeningSetCursor % sets.size]
        val questions = if (isAllIn) set.questions.take(2) else set.questions
        val answerMax = if (modifier == RoundModifier.OVERDRIVE) 5.0f / 1.15f else 5.0f

        viewModelScope.launch {
            repository.update { it.copy(listeningSetCursor = it.listeningSetCursor + 1) }
        }

        val initialState = ActiveRoundUiState.ListeningRoundState(
            questions = questions,
            currentIndex = 0,
            isPromptVisible = true,
            promptProgress = 0f,
            answerTimeLeftSec = answerMax,
            answerMaxSec = answerMax,
            correctCount = 0,
            isAllIn = isAllIn,
            modifier = modifier,
            ttsUsingVoice = ttsEngine.isKoreanAvailable.value
        )
        _uiState.update { it.copy(activeRound = initialState) }
        runListeningLoop()
    }

    private fun runListeningLoop() {
        roundLoopJob?.cancel()
        roundLoopJob = viewModelScope.launch {
            while (true) {
                val state = _uiState.value.activeRound as? ActiveRoundUiState.ListeningRoundState ?: break
                val question = state.questions.getOrNull(state.currentIndex) ?: break
                listeningQuestionSettled = false

                // Phase 1: Single playback (TTS if available + timed auto-hide display)
                val readingWindowMs = (question.promptKorean.length * 52L).coerceIn(3200L, 5600L)
                var ttsDone = false
                val startedTts = ttsEngine.speakOnce(
                    text = question.promptKorean,
                    utteranceId = "q_${question.id}_${System.currentTimeMillis()}"
                ) {
                    ttsDone = true
                }

                var elapsedPromptMs = 0L
                val maxPromptMs = if (startedTts) 9000L else readingWindowMs
                while (elapsedPromptMs < maxPromptMs) {
                    if (startedTts && ttsDone && elapsedPromptMs >= 1600L) {
                        break
                    }
                    delay(50L)
                    elapsedPromptMs += 50L
                    val denom = if (startedTts) maxPromptMs else readingWindowMs
                    val progress = (elapsedPromptMs.toFloat() / denom.toFloat()).coerceIn(0f, 1f)
                    _uiState.update { ui ->
                        val curr = ui.activeRound as? ActiveRoundUiState.ListeningRoundState ?: return@update ui
                        ui.copy(activeRound = curr.copy(promptProgress = progress, ttsUsingVoice = startedTts))
                    }
                }
                ttsEngine.stop()

                // Phase 2: Hide prompt, start 5s answer timer
                _uiState.update { ui ->
                    val curr = ui.activeRound as? ActiveRoundUiState.ListeningRoundState ?: return@update ui
                    ui.copy(
                        activeRound = curr.copy(
                            isPromptVisible = false,
                            promptProgress = 1f,
                            answerTimeLeftSec = curr.answerMaxSec
                        )
                    )
                }

                while (!listeningQuestionSettled) {
                    delay(50L)
                    val curr = _uiState.value.activeRound as? ActiveRoundUiState.ListeningRoundState ?: return@launch
                    val nextTime = (curr.answerTimeLeftSec - 0.05f).coerceAtLeast(0f)
                    if (nextTime <= 0f) {
                        settleListeningAnswer(selectedOptionIndex = -1)
                        break
                    } else {
                        _uiState.update { ui ->
                            val c = ui.activeRound as? ActiveRoundUiState.ListeningRoundState ?: return@update ui
                            ui.copy(activeRound = c.copy(answerTimeLeftSec = nextTime))
                        }
                    }
                }

                // Wait briefly if answer just settled before moving on
                val after = _uiState.value.activeRound as? ActiveRoundUiState.ListeningRoundState ?: break
                if (_uiState.value.screenState != AppScreenState.ACTIVE_ROUND) break
                val nextIndex = after.currentIndex + 1
                if (nextIndex >= after.questions.size) {
                    finishListeningRound(after)
                    break
                } else {
                    _uiState.update { ui ->
                        val c = ui.activeRound as? ActiveRoundUiState.ListeningRoundState ?: return@update ui
                        ui.copy(
                            activeRound = c.copy(
                                currentIndex = nextIndex,
                                isPromptVisible = true,
                                promptProgress = 0f,
                                answerTimeLeftSec = c.answerMaxSec
                            )
                        )
                    }
                }
            }
        }
    }

    fun submitListeningAnswer(optionIndex: Int) {
        val curr = _uiState.value.activeRound as? ActiveRoundUiState.ListeningRoundState ?: return
        if (curr.isPromptVisible || listeningQuestionSettled) return
        settleListeningAnswer(optionIndex)
    }

    private fun settleListeningAnswer(selectedOptionIndex: Int) {
        if (listeningQuestionSettled) return
        listeningQuestionSettled = true

        val curr = _uiState.value.activeRound as? ActiveRoundUiState.ListeningRoundState ?: return
        val q = curr.questions[curr.currentIndex]
        val isCorrect = selectedOptionIndex == q.correctIndex

        if (!isCorrect && listeningMistakeDetail == null) {
            val userText = if (selectedOptionIndex in q.options.indices) {
                "${selectedOptionIndex + 1}. ${q.options[selectedOptionIndex]}"
            } else {
                "Время вышло"
            }
            listeningMistakeDetail = MistakeDetail(
                promptSnippet = q.promptKorean,
                userChoice = userText,
                correctChoice = "${q.correctIndex + 1}. ${q.options[q.correctIndex]}",
                explanationRu = q.explanationRu
            )
        }

        val updatedCorrect = if (isCorrect) curr.correctCount + 1 else curr.correctCount
        val updatedState = curr.copy(correctCount = updatedCorrect)
        _uiState.update { it.copy(activeRound = updatedState) }

        if (!isCorrect && curr.modifier == RoundModifier.SUDDEN_DEATH) {
            roundLoopJob?.cancel()
            completeRound(
                roundType = RoundType.LISTENING,
                kind = OutcomeKind.LOSS,
                heroMetric = "${updatedCorrect} / ${curr.questions.size}",
                subMetric = "Sudden Death · ошибка",
                isAllIn = curr.isAllIn,
                modifier = curr.modifier,
                mistakeDetail = listeningMistakeDetail
            )
        }
    }

    private fun finishListeningRound(state: ActiveRoundUiState.ListeningRoundState) {
        val total = state.questions.size
        val correct = state.correctCount
        val ghostProgress = _uiState.value.persisted.ghostProgress

        val required = when {
            state.isAllIn -> 2
            state.modifier == RoundModifier.SUDDEN_DEATH -> total
            ghostProgress == 0 -> 4
            else -> total
        }

        val kind = when {
            correct >= required -> OutcomeKind.WIN
            correct == required - 1 && state.modifier != RoundModifier.SUDDEN_DEATH -> OutcomeKind.NEAR_MISS
            else -> OutcomeKind.LOSS
        }

        val heroMetric = when (kind) {
            OutcomeKind.WIN -> "$correct / $total"
            OutcomeKind.NEAR_MISS -> "$correct / $total · −1 до победы"
            OutcomeKind.LOSS -> "$correct / $total"
        }

        val subMetric = when (kind) {
            OutcomeKind.WIN -> if (state.isAllIn) "Ва-банк пройден" else "Слепой блиц пройден"
            OutcomeKind.NEAR_MISS -> "Не хватило 1 точного ответа"
            OutcomeKind.LOSS -> "Ошибок: ${total - correct}"
        }

        completeRound(
            roundType = RoundType.LISTENING,
            kind = kind,
            heroMetric = heroMetric,
            subMetric = subMetric,
            isAllIn = state.isAllIn,
            modifier = state.modifier,
            mistakeDetail = if (kind == OutcomeKind.NEAR_MISS) listeningMistakeDetail else null
        )
    }
    // endregion

    // region SPEAKING ROUND
    private fun startSpeakingRound(modifier: RoundModifier, isAllIn: Boolean) {
        val persisted = _uiState.value.persisted
        val topics = TopikContentBank.speakingTopics
        val topic = topics[persisted.speakingTopicCursor % topics.size]

        viewModelScope.launch {
            repository.update { it.copy(speakingTopicCursor = it.speakingTopicCursor + 1) }
        }

        val targetSec = persisted.speakingDemoDurationSec.toFloat()
        val maxFuse = when {
            isAllIn -> 2.5f
            modifier == RoundModifier.SUDDEN_DEATH -> 2.2f
            modifier == RoundModifier.OVERDRIVE -> 3.0f / 1.15f
            else -> 3.0f
        }

        val state = ActiveRoundUiState.SpeakingRoundState(
            topic = topic,
            phase = ActiveRoundUiState.SpeakingPhase.WAITING_PERMISSION,
            calibrationLeftSec = 1.0f,
            elapsedSec = 0f,
            targetDurationSec = targetSec,
            silenceFuseSec = maxFuse,
            maxFuseSec = maxFuse,
            currentRms = 0f,
            voiceThreshold = 0.03f,
            continuousVoiceMs = 0L,
            isVoiceActive = false,
            isHoldPressed = false,
            hasMicHardware = false,
            isAllIn = isAllIn,
            modifier = modifier,
            thesisHidden = false
        )
        _uiState.update { it.copy(activeRound = state) }
    }

    fun onMicPermissionResolved(granted: Boolean) {
        hasMicPermission = granted
        val curr = _uiState.value.activeRound as? ActiveRoundUiState.SpeakingRoundState ?: return
        if (curr.phase != ActiveRoundUiState.SpeakingPhase.WAITING_PERMISSION) return

        speakingAudio.startCapture(granted)
        _uiState.update { ui ->
            val c = ui.activeRound as? ActiveRoundUiState.SpeakingRoundState ?: return@update ui
            ui.copy(
                activeRound = c.copy(
                    phase = ActiveRoundUiState.SpeakingPhase.CALIBRATING,
                    hasMicHardware = granted
                )
            )
        }
        runSpeakingLoop()
    }

    fun setHoldToSpeakPressed(pressed: Boolean) {
        speakingHoldPressed = pressed
        _uiState.update { ui ->
            val c = ui.activeRound as? ActiveRoundUiState.SpeakingRoundState ?: return@update ui
            ui.copy(activeRound = c.copy(isHoldPressed = pressed))
        }
    }

    private fun runSpeakingLoop() {
        roundLoopJob?.cancel()
        roundLoopJob = viewModelScope.launch {
            val rmsSamples = mutableListOf<Float>()
            var calibMs = 0L

            while (calibMs < 1000L) {
                delay(50L)
                calibMs += 50L
                val rms = speakingAudio.rmsLevel.value
                rmsSamples.add(rms)
                val left = ((1000L - calibMs) / 1000f).coerceAtLeast(0f)
                _uiState.update { ui ->
                    val c = ui.activeRound as? ActiveRoundUiState.SpeakingRoundState ?: return@update ui
                    ui.copy(
                        activeRound = c.copy(
                            calibrationLeftSec = left,
                            currentRms = rms,
                            hasMicHardware = speakingAudio.micAvailable.value
                        )
                    )
                }
            }

            val ambient = if (rmsSamples.isNotEmpty()) rmsSamples.average().toFloat() else 0f
            val threshold = maxOf(ambient * 2.2f, 0.025f)

            _uiState.update { ui ->
                val c = ui.activeRound as? ActiveRoundUiState.SpeakingRoundState ?: return@update ui
                ui.copy(
                    activeRound = c.copy(
                        phase = ActiveRoundUiState.SpeakingPhase.SPEAKING,
                        calibrationLeftSec = 0f,
                        voiceThreshold = threshold,
                        hasMicHardware = speakingAudio.micAvailable.value
                    )
                )
            }

            while (true) {
                delay(50L)
                val c = _uiState.value.activeRound as? ActiveRoundUiState.SpeakingRoundState ?: break
                if (_uiState.value.screenState != AppScreenState.ACTIVE_ROUND) break

                val rms = speakingAudio.rmsLevel.value
                val micHasHardware = speakingAudio.micAvailable.value
                val voiceDetectedNow = (micHasHardware && rms >= threshold) || speakingHoldPressed

                val nextContinuousMs = if (voiceDetectedNow) {
                    c.continuousVoiceMs + 50L
                } else {
                    0L
                }

                val nextFuse = if (nextContinuousMs >= 300L) {
                    c.maxFuseSec
                } else if (voiceDetectedNow) {
                    c.silenceFuseSec
                } else {
                    (c.silenceFuseSec - 0.05f).coerceAtLeast(0f)
                }

                val nextElapsed = (c.elapsedSec + 0.05f).coerceAtMost(c.targetDurationSec)
                val hideThesis = c.modifier == RoundModifier.BLIND_SPEAKING && nextElapsed >= 4.0f

                if (nextFuse <= 0f) {
                    speakingAudio.stopCapture()
                    val isNearMiss = nextElapsed >= c.targetDurationSec * 0.90f
                    val kind = if (isNearMiss) OutcomeKind.NEAR_MISS else OutcomeKind.LOSS
                    val elapsedFmt = String.format(Locale.US, "%.1f", nextElapsed)
                    val targetFmt = String.format(Locale.US, "%.1f", c.targetDurationSec)
                    val fuseFmt = String.format(Locale.US, "%.1f", c.maxFuseSec)

                    completeRound(
                        roundType = RoundType.SPEAKING,
                        kind = kind,
                        heroMetric = "$elapsedFmt / $targetFmt с · пауза $fuseFmt с",
                        subMetric = if (isNearMiss) "Вылет на последних 10%" else "Фитиль тишины догорел",
                        isAllIn = c.isAllIn,
                        modifier = c.modifier,
                        mistakeDetail = if (isNearMiss) {
                            MistakeDetail(
                                promptSnippet = c.topic.thesisKorean,
                                userChoice = "Пауза ${fuseFmt} с на отметке $elapsedFmt с",
                                correctChoice = "Поддерживайте связки-заполнители: 그러니까 / 음 / 사실은",
                                explanationRu = "Чтобы не сжигать фитиль пауз между мыслями, используйте академические связки «따라서», «반면에», «다시 말해»."
                            )
                        } else null
                    )
                    break
                }

                if (nextElapsed >= c.targetDurationSec) {
                    speakingAudio.stopCapture()
                    val targetFmt = String.format(Locale.US, "%.1f", c.targetDurationSec)
                    completeRound(
                        roundType = RoundType.SPEAKING,
                        kind = OutcomeKind.WIN,
                        heroMetric = "$targetFmt / $targetFmt с",
                        subMetric = if (c.isAllIn) "Ва-банк · поток удержан" else "Фитиль удержан до конца",
                        isAllIn = c.isAllIn,
                        modifier = c.modifier,
                        mistakeDetail = null
                    )
                    break
                }

                _uiState.update { ui ->
                    val cur = ui.activeRound as? ActiveRoundUiState.SpeakingRoundState ?: return@update ui
                    ui.copy(
                        activeRound = cur.copy(
                            elapsedSec = nextElapsed,
                            silenceFuseSec = nextFuse,
                            currentRms = rms,
                            continuousVoiceMs = nextContinuousMs,
                            isVoiceActive = voiceDetectedNow,
                            hasMicHardware = micHasHardware,
                            thesisHidden = hideThesis
                        )
                    )
                }
            }
        }
    }
    // endregion

    // region WRITING 54 ROUND
    private fun startWritingRound(modifier: RoundModifier, isAllIn: Boolean) {
        val persisted = _uiState.value.persisted
        val paragraphs = TopikContentBank.writingParagraphs
        val paragraph = paragraphs[persisted.writingSetCursor % paragraphs.size]

        viewModelScope.launch {
            repository.update { it.copy(writingSetCursor = it.writingSetCursor + 1) }
        }

        val mode = if (isAllIn) WritingTaskMode.CLOZE else paragraph.preferredMode
        val activeBlankCount = if (isAllIn) 3 else paragraph.blanks.size
        val solveMax = when {
            isAllIn -> 45.0f
            modifier == RoundModifier.OVERDRIVE -> 90.0f / 1.15f
            else -> 90.0f
        }

        val targetBlanks = paragraph.blanks.take(activeBlankCount)
        val clozeChips = buildList {
            targetBlanks.forEach { blank ->
                add(blank.answer)
                add(blank.distractors.first())
            }
        }.distinct().shuffled()

        val initialState = ActiveRoundUiState.WritingRoundState(
            paragraph = paragraph,
            mode = mode,
            phase = ActiveRoundUiState.WritingPhase.MEMORIZING,
            memorizeLeftSec = 15.0f,
            solveLeftSec = solveMax,
            solveMaxSec = solveMax,
            activeBlankCount = activeBlankCount,
            selectedClozeAnswers = List(activeBlankCount) { null },
            clozeChipPool = clozeChips,
            focusedBlankIndex = 0,
            shuffledFragments = paragraph.assemblyFragments.shuffled(),
            selectedFragmentOrder = emptyList(),
            isAllIn = isAllIn,
            modifier = modifier
        )
        _uiState.update { it.copy(activeRound = initialState) }
        runWritingLoop()
    }

    fun skipWritingMemorization() {
        _uiState.update { ui ->
            val w = ui.activeRound as? ActiveRoundUiState.WritingRoundState ?: return@update ui
            if (w.phase != ActiveRoundUiState.WritingPhase.MEMORIZING) return@update ui
            ui.copy(activeRound = w.copy(phase = ActiveRoundUiState.WritingPhase.SOLVING, memorizeLeftSec = 0f))
        }
    }

    fun focusWritingBlank(blankIndex: Int) {
        _uiState.update { ui ->
            val w = ui.activeRound as? ActiveRoundUiState.WritingRoundState ?: return@update ui
            val updated = w.selectedClozeAnswers.toMutableList()
            if (updated[blankIndex] != null) {
                updated[blankIndex] = null
            }
            ui.copy(activeRound = w.copy(selectedClozeAnswers = updated, focusedBlankIndex = blankIndex))
        }
    }

    fun selectClozeChip(chip: String) {
        _uiState.update { ui ->
            val w = ui.activeRound as? ActiveRoundUiState.WritingRoundState ?: return@update ui
            if (w.phase != ActiveRoundUiState.WritingPhase.SOLVING) return@update ui
            val updated = w.selectedClozeAnswers.toMutableList()
            val targetIdx = if (updated.getOrNull(w.focusedBlankIndex) == null) {
                w.focusedBlankIndex
            } else {
                updated.indexOfFirst { it == null }.takeIf { it >= 0 } ?: w.focusedBlankIndex
            }
            updated[targetIdx] = chip
            val nextFocus = updated.indexOfFirst { it == null }.takeIf { it >= 0 } ?: targetIdx
            ui.copy(
                activeRound = w.copy(
                    selectedClozeAnswers = updated,
                    focusedBlankIndex = nextFocus
                )
            )
        }
    }

    fun toggleAssemblyFragment(shuffledIndex: Int) {
        _uiState.update { ui ->
            val w = ui.activeRound as? ActiveRoundUiState.WritingRoundState ?: return@update ui
            if (w.phase != ActiveRoundUiState.WritingPhase.SOLVING) return@update ui
            val current = w.selectedFragmentOrder.toMutableList()
            if (shuffledIndex in current) {
                current.remove(shuffledIndex)
            } else if (current.size < 4) {
                current.add(shuffledIndex)
            }
            ui.copy(activeRound = w.copy(selectedFragmentOrder = current))
        }
    }

    fun removeAssemblySlot(slotPosition: Int) {
        _uiState.update { ui ->
            val w = ui.activeRound as? ActiveRoundUiState.WritingRoundState ?: return@update ui
            val current = w.selectedFragmentOrder.toMutableList()
            if (slotPosition in current.indices) {
                current.removeAt(slotPosition)
            }
            ui.copy(activeRound = w.copy(selectedFragmentOrder = current))
        }
    }

    fun submitWritingRound() {
        val w = _uiState.value.activeRound as? ActiveRoundUiState.WritingRoundState ?: return
        if (w.phase != ActiveRoundUiState.WritingPhase.SOLVING) return
        roundLoopJob?.cancel()
        evaluateWritingResult(w, timedOut = false)
    }

    private fun runWritingLoop() {
        roundLoopJob?.cancel()
        roundLoopJob = viewModelScope.launch {
            while (true) {
                delay(100L)
                val w = _uiState.value.activeRound as? ActiveRoundUiState.WritingRoundState ?: break
                if (_uiState.value.screenState != AppScreenState.ACTIVE_ROUND) break

                if (w.phase == ActiveRoundUiState.WritingPhase.MEMORIZING) {
                    val left = (w.memorizeLeftSec - 0.1f).coerceAtLeast(0f)
                    if (left <= 0f) {
                        _uiState.update { ui ->
                            val cur = ui.activeRound as? ActiveRoundUiState.WritingRoundState ?: return@update ui
                            ui.copy(
                                activeRound = cur.copy(
                                    phase = ActiveRoundUiState.WritingPhase.SOLVING,
                                    memorizeLeftSec = 0f
                                )
                            )
                        }
                    } else {
                        _uiState.update { ui ->
                            val cur = ui.activeRound as? ActiveRoundUiState.WritingRoundState ?: return@update ui
                            ui.copy(activeRound = cur.copy(memorizeLeftSec = left))
                        }
                    }
                } else {
                    val left = (w.solveLeftSec - 0.1f).coerceAtLeast(0f)
                    if (left <= 0f) {
                        evaluateWritingResult(w.copy(solveLeftSec = 0f), timedOut = true)
                        break
                    } else {
                        _uiState.update { ui ->
                            val cur = ui.activeRound as? ActiveRoundUiState.WritingRoundState ?: return@update ui
                            ui.copy(activeRound = cur.copy(solveLeftSec = left))
                        }
                    }
                }
            }
        }
    }

    private fun evaluateWritingResult(w: ActiveRoundUiState.WritingRoundState, timedOut: Boolean) {
        if (w.mode == WritingTaskMode.CLOZE) {
            val targetBlanks = w.paragraph.blanks.take(w.activeBlankCount)
            var correctCount = 0
            var firstMistake: MistakeDetail? = null

            targetBlanks.forEachIndexed { idx, blank ->
                val userAns = w.selectedClozeAnswers.getOrNull(idx)
                if (userAns == blank.answer) {
                    correctCount++
                } else if (firstMistake == null) {
                    firstMistake = MistakeDetail(
                        promptSnippet = w.paragraph.fullTextKorean,
                        userChoice = userAns ?: "Пропуск не заполнен",
                        correctChoice = blank.answer,
                        explanationRu = "В контексте TOPIK 54 здесь требуется точная академическая связка «${blank.answer}»."
                    )
                }
            }

            val total = targetBlanks.size
            val kind = when {
                correctCount == total -> OutcomeKind.WIN
                !timedOut && correctCount == total - 1 && w.modifier != RoundModifier.SUDDEN_DEATH -> OutcomeKind.NEAR_MISS
                else -> OutcomeKind.LOSS
            }

            val hero = when (kind) {
                OutcomeKind.WIN -> "$correctCount / $total"
                OutcomeKind.NEAR_MISS -> "$correctCount / $total · −1 до победы"
                OutcomeKind.LOSS -> "$correctCount / $total"
            }

            completeRound(
                roundType = RoundType.WRITING,
                kind = kind,
                heroMetric = hero,
                subMetric = if (timedOut) "Время вышло" else "Клоуз TOPIK 54",
                isAllIn = w.isAllIn,
                modifier = w.modifier,
                mistakeDetail = if (kind == OutcomeKind.NEAR_MISS) firstMistake else null
            )
        } else {
            val expected = w.paragraph.assemblyFragments
            val assembled = w.selectedFragmentOrder.mapNotNull { w.shuffledFragments.getOrNull(it) }
            var matchedPositions = 0
            var firstMistake: MistakeDetail? = null

            for (i in expected.indices) {
                val got = assembled.getOrNull(i)
                if (got == expected[i]) {
                    matchedPositions++
                } else if (firstMistake == null) {
                    firstMistake = MistakeDetail(
                        promptSnippet = w.paragraph.fullTextKorean,
                        userChoice = "Позиция ${i + 1}: ${got ?: "пусто"}",
                        correctChoice = "Позиция ${i + 1}: ${expected[i]}",
                        explanationRu = "Логическая последовательность абзаца TOPIK 54 строится от тезиса к связке и выводу."
                    )
                }
            }

            val kind = when {
                matchedPositions == expected.size -> OutcomeKind.WIN
                !timedOut && matchedPositions >= 2 && w.modifier != RoundModifier.SUDDEN_DEATH &&
                    assembled.size == expected.size -> OutcomeKind.NEAR_MISS
                else -> OutcomeKind.LOSS
            }

            val hero = when (kind) {
                OutcomeKind.WIN -> "4 / 4"
                OutcomeKind.NEAR_MISS -> "$matchedPositions / 4 · −1 шаг"
                OutcomeKind.LOSS -> "$matchedPositions / 4"
            }

            completeRound(
                roundType = RoundType.WRITING,
                kind = kind,
                heroMetric = hero,
                subMetric = if (timedOut) "Время вышло" else "Сборка абзаца",
                isAllIn = w.isAllIn,
                modifier = w.modifier,
                mistakeDetail = if (kind == OutcomeKind.NEAR_MISS) firstMistake else null
            )
        }
    }
    // endregion

    fun abortActiveRound() {
        if (_uiState.value.screenState != AppScreenState.ACTIVE_ROUND) return
        roundLoopJob?.cancel()
        ttsEngine.stop()
        speakingAudio.stopCapture()
        val roundType = _uiState.value.activeRoundType
        val wasAllIn = when (val r = _uiState.value.activeRound) {
            is ActiveRoundUiState.ListeningRoundState -> r.isAllIn
            is ActiveRoundUiState.SpeakingRoundState -> r.isAllIn
            is ActiveRoundUiState.WritingRoundState -> r.isAllIn
            null -> false
        }
        completeRound(
            roundType = roundType,
            kind = OutcomeKind.LOSS,
            heroMetric = "0 · СДАЧА",
            subMetric = "Выход во время раунда",
            isAllIn = wasAllIn,
            modifier = _uiState.value.activeModifier,
            mistakeDetail = null
        )
    }

    private fun completeRound(
        roundType: RoundType,
        kind: OutcomeKind,
        heroMetric: String,
        subMetric: String,
        isAllIn: Boolean,
        modifier: RoundModifier,
        mistakeDetail: MistakeDetail?
    ) {
        roundLoopJob?.cancel()
        ttsEngine.stop()
        speakingAudio.stopCapture()

        val now = System.currentTimeMillis()
        val today = todayDateKey()
        val current = _uiState.value.persisted

        val baseReward = when (current.selectedStakeMin) {
            1 -> 10
            3 -> 20
            else -> 15
        }
        val multipliedReward = (baseReward * modifier.rewardMultiplier).roundToInt()

        var nextBank = current.bankCm
        var nextGhost = current.ghostProgress
        var nextLossStreak = current.lossStreak
        var nextAllInDate = current.allInUsedDate
        var nextCooldownUntil = 0L
        var cooldownLabel = ""
        var earnedCm = 0
        var ghostDelta = 0
        var allInEligible = false

        when (kind) {
            OutcomeKind.WIN -> {
                nextLossStreak = 0
                if (isAllIn) {
                    val doubled = (current.bankCm * 2).coerceAtMost(60)
                    earnedCm = (doubled - current.bankCm).coerceAtLeast(0)
                    nextBank = doubled
                    ghostDelta = (10 - current.ghostProgress).coerceAtMost(2)
                    nextGhost = (current.ghostProgress + 2).coerceAtMost(10)
                    nextAllInDate = today
                    allInEligible = false
                } else {
                    val newBank = (current.bankCm + multipliedReward).coerceAtMost(60)
                    earnedCm = newBank - current.bankCm
                    nextBank = newBank
                    ghostDelta = if (current.ghostProgress < 10) 1 else 0
                    nextGhost = (current.ghostProgress + 1).coerceAtMost(10)
                    allInEligible = nextBank in 15..30 && current.allInUsedDate != today
                }
            }

            OutcomeKind.NEAR_MISS -> {
                if (isAllIn) {
                    nextBank = current.bankCm / 2
                    nextAllInDate = today
                    nextCooldownUntil = now + 20 * 60_000L
                    cooldownLabel = "20 мин"
                } else {
                    nextCooldownUntil = now + 3 * 60_000L
                    cooldownLabel = "3 мин"
                }
            }

            OutcomeKind.LOSS -> {
                nextLossStreak = current.lossStreak + 1
                if (isAllIn) {
                    nextBank = 0
                    nextAllInDate = today
                    nextCooldownUntil = now + 120 * 60_000L
                    cooldownLabel = "2 часа"
                } else {
                    nextBank = (current.bankCm - current.selectedStakeMin).coerceAtLeast(0)
                    when {
                        nextLossStreak == 1 -> {
                            nextCooldownUntil = now + 10 * 60_000L
                            cooldownLabel = "10 мин"
                        }
                        nextLossStreak == 2 -> {
                            nextCooldownUntil = now + 25 * 60_000L
                            cooldownLabel = "25 мин"
                        }
                        else -> {
                            nextCooldownUntil = computeNext4AmMillis(now)
                            cooldownLabel = "до 04:00"
                        }
                    }
                }
            }
        }

        val outcome = OutcomeResult(
            kind = kind,
            roundType = roundType,
            heroMetric = heroMetric,
            subMetric = subMetric,
            earnedCm = if (kind == OutcomeKind.WIN && !isAllIn) multipliedReward else earnedCm,
            ghostDelta = ghostDelta,
            wasAllIn = isAllIn,
            allInEligible = allInEligible,
            cooldownMinutesLabel = cooldownLabel,
            mistakeDetail = mistakeDetail,
            mistakeReviewed = false
        )

        viewModelScope.launch {
            repository.update {
                it.copy(
                    bankCm = nextBank,
                    ghostProgress = nextGhost,
                    lossStreak = nextLossStreak,
                    roundIndex = it.roundIndex + 1,
                    cooldownUntilMillis = nextCooldownUntil,
                    allInUsedDate = nextAllInDate,
                    lastRoundType = roundType
                )
            }
            _uiState.update {
                it.copy(
                    screenState = AppScreenState.OUTCOME,
                    activeRound = null,
                    outcome = outcome,
                    cooldownRemainingMs = (nextCooldownUntil - now).coerceAtLeast(0L)
                )
            }
            if (nextCooldownUntil > now) {
                startCooldownTicker()
            }
        }
    }

    fun reviewOneMistake() {
        val currentOutcome = _uiState.value.outcome ?: return
        if (currentOutcome.kind != OutcomeKind.NEAR_MISS || currentOutcome.mistakeReviewed) return

        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val currentUntil = _uiState.value.persisted.cooldownUntilMillis
            val reducedUntil = (currentUntil - 60_000L).coerceAtLeast(now)
            repository.update { it.copy(cooldownUntilMillis = reducedUntil) }
            _uiState.update {
                it.copy(
                    outcome = currentOutcome.copy(mistakeReviewed = true),
                    cooldownRemainingMs = (reducedUntil - now).coerceAtLeast(0L)
                )
            }
        }
    }

    fun collectAndReturnToArena() {
        speakingAudio.clearRecording()
        val nextType = _uiState.value.currentRoundType
        _uiState.update {
            it.copy(
                screenState = AppScreenState.ARENA,
                outcome = null,
                activeRound = null,
                arenaModifier = rollArenaModifier(nextType)
            )
        }
    }

    fun proceedToCooldownScreen() {
        val now = System.currentTimeMillis()
        val until = _uiState.value.persisted.cooldownUntilMillis
        if (until <= now) {
            collectAndReturnToArena()
            return
        }
        _uiState.update {
            it.copy(
                screenState = AppScreenState.COOLDOWN,
                cooldownRemainingMs = (until - now).coerceAtLeast(0L)
            )
        }
        startCooldownTicker()
    }

    fun toggleLastRecordingPlayback() {
        speakingAudio.togglePlayback()
    }

    fun skipCooldownForTest() {
        cooldownTickJob?.cancel()
        speakingAudio.stopPlayback()
        speakingAudio.clearRecording()
        viewModelScope.launch {
            repository.update { it.copy(cooldownUntilMillis = 0L) }
            val nextType = _uiState.value.currentRoundType
            _uiState.update {
                it.copy(
                    screenState = AppScreenState.ARENA,
                    outcome = null,
                    cooldownRemainingMs = 0L,
                    arenaModifier = rollArenaModifier(nextType)
                )
            }
        }
    }

    private fun startCooldownTicker() {
        cooldownTickJob?.cancel()
        cooldownTickJob = viewModelScope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                val until = _uiState.value.persisted.cooldownUntilMillis
                val remaining = (until - now).coerceAtLeast(0L)
                _uiState.update { it.copy(cooldownRemainingMs = remaining) }

                if (remaining <= 0L) {
                    if (_uiState.value.screenState == AppScreenState.COOLDOWN) {
                        val nextType = _uiState.value.currentRoundType
                        _uiState.update {
                            it.copy(
                                screenState = AppScreenState.ARENA,
                                outcome = null,
                                arenaModifier = rollArenaModifier(nextType)
                            )
                        }
                    }
                    break
                }
                delay(250L)
            }
        }
    }

    private fun rollArenaModifier(roundType: RoundType): RoundModifier {
        val roll = Random.nextFloat()
        return when {
            roll < 0.20f -> RoundModifier.OVERDRIVE
            roll < 0.35f -> if (roundType == RoundType.SPEAKING) RoundModifier.BLIND_SPEAKING else RoundModifier.NONE
            roll < 0.47f -> RoundModifier.SUDDEN_DEATH
            else -> RoundModifier.NONE
        }
    }

    private fun todayDateKey(): String {
        val cal = Calendar.getInstance()
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    private fun computeNext4AmMillis(nowMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 4)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    override fun onCleared() {
        super.onCleared()
        roundLoopJob?.cancel()
        cooldownTickJob?.cancel()
        ttsEngine.release()
        speakingAudio.release()
    }
}
