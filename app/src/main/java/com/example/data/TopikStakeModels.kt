package com.example.data

enum class AppScreenState {
    ARENA,
    ACTIVE_ROUND,
    OUTCOME,
    COOLDOWN
}

enum class RoundType(val titleKorean: String, val subtitleRu: String) {
    LISTENING("듣기 №1–20", "Слепой блиц"),
    SPEAKING("Speaking", "Фитиль пауз"),
    WRITING("쓰기 54", "Клоуз + сборка");

    fun next(): RoundType = when (this) {
        LISTENING -> SPEAKING
        SPEAKING -> WRITING
        WRITING -> LISTENING
    }
}

enum class RoundModifier(
    val label: String,
    val detailRu: String,
    val rewardMultiplier: Float
) {
    NONE("", "", 1.0f),
    OVERDRIVE("Overdrive (+15%)", "Темп +15% · Награда ×1.5", 1.5f),
    BLIND_SPEAKING("Blind Speaking", "Тезис скроется через 4 с", 1.0f),
    SUDDEN_DEATH("Sudden Death", "Без права на ошибку", 1.0f),
    GOLDEN_HOUR("Золотой час", "Внезапный бонус · Награда ×2", 2.0f)
}

enum class OutcomeKind {
    WIN,
    NEAR_MISS,
    LOSS
}

data class MistakeDetail(
    val promptSnippet: String,
    val userChoice: String,
    val correctChoice: String,
    val explanationRu: String
)

data class OutcomeResult(
    val kind: OutcomeKind,
    val roundType: RoundType,
    val heroMetric: String,
    val subMetric: String,
    val earnedCm: Int,
    val ghostDelta: Int,
    val wasAllIn: Boolean,
    val allInEligible: Boolean,
    val cooldownMinutesLabel: String,
    val mistakeDetail: MistakeDetail? = null,
    val mistakeReviewed: Boolean = false
)

data class ListeningQuestion(
    val id: String,
    val promptKorean: String,
    val questionKorean: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanationRu: String
)

data class ListeningSet(
    val id: Int,
    val titleRu: String,
    val questions: List<ListeningQuestion>
)

data class SpeakingTopic(
    val id: Int,
    val categoryRu: String,
    val thesisKorean: String
)

enum class WritingTaskMode {
    CLOZE,
    ASSEMBLY
}

data class ClozeBlank(
    val index: Int,
    val answer: String,
    val distractors: List<String>
)

data class WritingParagraph(
    val id: Int,
    val topicRu: String,
    val fullTextKorean: String,
    // Segments interleaved with blanks: segments.size == blanks.size + 1
    val clozeSegments: List<String>,
    val blanks: List<ClozeBlank>,
    // Ordered 4 fragments for assembly mode
    val assemblyFragments: List<String>,
    val preferredMode: WritingTaskMode
)

data class PersistedArcadeState(
    val ghostProgress: Int = 0,
    val ghostVisible: Boolean = true,
    val bankCm: Int = 0,
    val lossStreak: Int = 0,
    val roundIndex: Int = 0,
    val selectedStakeMin: Int = 2,
    val cooldownUntilMillis: Long = 0L,
    val allInUsedDate: String = "",
    val lastRoundType: RoundType? = null,
    val speakingDemoDurationSec: Int = 60,
    val listeningSetCursor: Int = 0,
    val speakingTopicCursor: Int = 0,
    val writingSetCursor: Int = 0
)
