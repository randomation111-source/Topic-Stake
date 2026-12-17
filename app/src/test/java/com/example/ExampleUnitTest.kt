package com.example

import com.example.data.AppScreenState
import com.example.data.OutcomeKind
import com.example.data.OutcomeResult
import com.example.data.RoundType
import com.example.data.TopikContentBank
import com.example.ui.TopikStakeUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun contentBankMeetsMinimumCountsAndStructure() {
        assertTrue(TopikContentBank.listeningSets.size >= 5)
        TopikContentBank.listeningSets.forEach { set ->
            assertEquals(5, set.questions.size)
            set.questions.forEach { q ->
                assertEquals(4, q.options.size)
                assertTrue(q.correctIndex in 0..3)
                assertTrue(q.promptKorean.isNotBlank())
                assertTrue(q.explanationRu.isNotBlank())
            }
        }

        assertTrue(TopikContentBank.speakingTopics.size >= 5)
        TopikContentBank.speakingTopics.forEach { topic ->
            assertTrue(topic.thesisKorean.isNotBlank())
        }

        assertTrue(TopikContentBank.writingParagraphs.size >= 4)
        TopikContentBank.writingParagraphs.forEach { p ->
            assertEquals(p.blanks.size + 1, p.clozeSegments.size)
            assertTrue(p.blanks.size >= 4)
            assertEquals(4, p.assemblyFragments.size)
            assertTrue(p.fullTextKorean.length in 100..250)
        }
    }

    @Test
    fun roundTypeCyclesStrictlyInOrder() {
        assertEquals(RoundType.SPEAKING, RoundType.LISTENING.next())
        assertEquals(RoundType.WRITING, RoundType.SPEAKING.next())
        assertEquals(RoundType.LISTENING, RoundType.WRITING.next())
    }

    @Test
    fun grayscaleAppliesOnlyOnCooldownAndLossOrNearMiss() {
        assertFalse(TopikStakeUiState(screenState = AppScreenState.ARENA).isGrayscale)
        assertFalse(TopikStakeUiState(screenState = AppScreenState.ACTIVE_ROUND).isGrayscale)
        assertTrue(TopikStakeUiState(screenState = AppScreenState.COOLDOWN).isGrayscale)

        val winOutcome = OutcomeResult(
            kind = OutcomeKind.WIN,
            roundType = RoundType.LISTENING,
            heroMetric = "5 / 5",
            subMetric = "OK",
            earnedCm = 15,
            ghostDelta = 1,
            wasAllIn = false,
            allInEligible = false,
            cooldownMinutesLabel = ""
        )
        assertFalse(
            TopikStakeUiState(
                screenState = AppScreenState.OUTCOME,
                outcome = winOutcome
            ).isGrayscale
        )
        assertTrue(
            TopikStakeUiState(
                screenState = AppScreenState.OUTCOME,
                outcome = winOutcome.copy(kind = OutcomeKind.NEAR_MISS)
            ).isGrayscale
        )
        assertTrue(
            TopikStakeUiState(
                screenState = AppScreenState.OUTCOME,
                outcome = winOutcome.copy(kind = OutcomeKind.LOSS)
            ).isGrayscale
        )
    }
}
