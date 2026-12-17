package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.arcadeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "topik_stake_prefs"
)

class TopikStakeRepository(private val context: Context) {

    private object Keys {
        val GHOST_PROGRESS = intPreferencesKey("ghost_progress")
        val GHOST_VISIBLE = booleanPreferencesKey("ghost_visible")
        val BANK_CM = intPreferencesKey("bank_cm")
        val LOSS_STREAK = intPreferencesKey("loss_streak")
        val ROUND_INDEX = intPreferencesKey("round_index")
        val SELECTED_STAKE_MIN = intPreferencesKey("selected_stake_min")
        val COOLDOWN_UNTIL = longPreferencesKey("cooldown_until_millis")
        val ALL_IN_USED_DATE = stringPreferencesKey("all_in_used_date")
        val LAST_ROUND_TYPE = stringPreferencesKey("last_round_type")
        val SPEAKING_DEMO_SEC = intPreferencesKey("speaking_demo_sec")
        val LISTENING_CURSOR = intPreferencesKey("listening_cursor")
        val SPEAKING_CURSOR = intPreferencesKey("speaking_cursor")
        val WRITING_CURSOR = intPreferencesKey("writing_cursor")
    }

    val stateFlow: Flow<PersistedArcadeState> = context.arcadeDataStore.data.map { prefs ->
        PersistedArcadeState(
            ghostProgress = (prefs[Keys.GHOST_PROGRESS] ?: 0).coerceIn(0, 10),
            ghostVisible = prefs[Keys.GHOST_VISIBLE] ?: true,
            bankCm = (prefs[Keys.BANK_CM] ?: 0).coerceIn(0, 60),
            lossStreak = (prefs[Keys.LOSS_STREAK] ?: 0).coerceAtLeast(0),
            roundIndex = (prefs[Keys.ROUND_INDEX] ?: 0).coerceAtLeast(0),
            selectedStakeMin = (prefs[Keys.SELECTED_STAKE_MIN] ?: 2).coerceIn(1, 3),
            cooldownUntilMillis = prefs[Keys.COOLDOWN_UNTIL] ?: 0L,
            allInUsedDate = prefs[Keys.ALL_IN_USED_DATE] ?: "",
            lastRoundType = prefs[Keys.LAST_ROUND_TYPE]?.let { name ->
                RoundType.entries.firstOrNull { it.name == name }
            },
            speakingDemoDurationSec = if ((prefs[Keys.SPEAKING_DEMO_SEC] ?: 60) == 20) 20 else 60,
            listeningSetCursor = prefs[Keys.LISTENING_CURSOR] ?: 0,
            speakingTopicCursor = prefs[Keys.SPEAKING_CURSOR] ?: 0,
            writingSetCursor = prefs[Keys.WRITING_CURSOR] ?: 0
        )
    }

    suspend fun loadOnce(): PersistedArcadeState = stateFlow.first()

    suspend fun update(transform: (PersistedArcadeState) -> PersistedArcadeState) {
        context.arcadeDataStore.edit { prefs ->
            val current = PersistedArcadeState(
                ghostProgress = (prefs[Keys.GHOST_PROGRESS] ?: 0).coerceIn(0, 10),
                ghostVisible = prefs[Keys.GHOST_VISIBLE] ?: true,
                bankCm = (prefs[Keys.BANK_CM] ?: 0).coerceIn(0, 60),
                lossStreak = (prefs[Keys.LOSS_STREAK] ?: 0).coerceAtLeast(0),
                roundIndex = (prefs[Keys.ROUND_INDEX] ?: 0).coerceAtLeast(0),
                selectedStakeMin = (prefs[Keys.SELECTED_STAKE_MIN] ?: 2).coerceIn(1, 3),
                cooldownUntilMillis = prefs[Keys.COOLDOWN_UNTIL] ?: 0L,
                allInUsedDate = prefs[Keys.ALL_IN_USED_DATE] ?: "",
                lastRoundType = prefs[Keys.LAST_ROUND_TYPE]?.let { name ->
                    RoundType.entries.firstOrNull { it.name == name }
                },
                speakingDemoDurationSec = if ((prefs[Keys.SPEAKING_DEMO_SEC] ?: 60) == 20) 20 else 60,
                listeningSetCursor = prefs[Keys.LISTENING_CURSOR] ?: 0,
                speakingTopicCursor = prefs[Keys.SPEAKING_CURSOR] ?: 0,
                writingSetCursor = prefs[Keys.WRITING_CURSOR] ?: 0
            )
            val next = transform(current)
            prefs[Keys.GHOST_PROGRESS] = next.ghostProgress.coerceIn(0, 10)
            prefs[Keys.GHOST_VISIBLE] = next.ghostVisible
            prefs[Keys.BANK_CM] = next.bankCm.coerceIn(0, 60)
            prefs[Keys.LOSS_STREAK] = next.lossStreak.coerceAtLeast(0)
            prefs[Keys.ROUND_INDEX] = next.roundIndex.coerceAtLeast(0)
            prefs[Keys.SELECTED_STAKE_MIN] = next.selectedStakeMin.coerceIn(1, 3)
            prefs[Keys.COOLDOWN_UNTIL] = next.cooldownUntilMillis
            prefs[Keys.ALL_IN_USED_DATE] = next.allInUsedDate
            if (next.lastRoundType != null) {
                prefs[Keys.LAST_ROUND_TYPE] = next.lastRoundType.name
            } else {
                prefs.remove(Keys.LAST_ROUND_TYPE)
            }
            prefs[Keys.SPEAKING_DEMO_SEC] = next.speakingDemoDurationSec
            prefs[Keys.LISTENING_CURSOR] = next.listeningSetCursor
            prefs[Keys.SPEAKING_CURSOR] = next.speakingTopicCursor
            prefs[Keys.WRITING_CURSOR] = next.writingSetCursor
        }
    }
}
