package com.javacombat.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.javacombat.app.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.profileDataStore: DataStore<Preferences> by preferencesDataStore(name = "javacombat_profile")

class ProfilePreferences(private val context: Context) {
    private object Keys {
        val XP = intPreferencesKey("xp")
        val LEVEL = intPreferencesKey("level")
        val STREAK = intPreferencesKey("streak")
        val BEST_STREAK = intPreferencesKey("best_streak")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val LAST_UNIT_ID = intPreferencesKey("last_unit_id")
        val LAST_ARENA_ID = stringPreferencesKey("last_arena_id")
        val LAST_CARD_ID = stringPreferencesKey("last_card_id")
    }

    val profileFlow: Flow<UserProfile> = context.profileDataStore.data.map { prefs ->
        val xp = prefs[Keys.XP] ?: 0
        UserProfile(
            xp = xp,
            level = prefs[Keys.LEVEL] ?: FsrsEngine.levelFromXp(xp),
            streak = prefs[Keys.STREAK] ?: 0,
            bestStreak = prefs[Keys.BEST_STREAK] ?: 0,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            lastUnitId = prefs[Keys.LAST_UNIT_ID] ?: 1,
            lastArenaId = prefs[Keys.LAST_ARENA_ID] ?: "arena-1-1",
            lastCardId = prefs[Keys.LAST_CARD_ID] ?: "u1-c1",
        )
    }

    suspend fun awardXp(amount: Int): Pair<Int, Boolean> {
        var newLevel = 1
        var leveledUp = false
        context.profileDataStore.edit { prefs ->
            val oldXp = prefs[Keys.XP] ?: 0
            val oldLevel = prefs[Keys.LEVEL] ?: FsrsEngine.levelFromXp(oldXp)
            val newXp = oldXp + amount.coerceAtLeast(0)
            newLevel = FsrsEngine.levelFromXp(newXp)
            leveledUp = newLevel > oldLevel
            prefs[Keys.XP] = newXp
            prefs[Keys.LEVEL] = newLevel
        }
        return newLevel to leveledUp
    }

    suspend fun updateStreak(correct: Boolean) {
        context.profileDataStore.edit { prefs ->
            if (correct) {
                val next = (prefs[Keys.STREAK] ?: 0) + 1
                val best = prefs[Keys.BEST_STREAK] ?: 0
                prefs[Keys.STREAK] = next
                if (next > best) prefs[Keys.BEST_STREAK] = next
            } else {
                prefs[Keys.STREAK] = 0
            }
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.profileDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.profileDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setLastUnit(unitId: Int) {
        context.profileDataStore.edit { it[Keys.LAST_UNIT_ID] = unitId }
    }

    suspend fun setLastArena(arenaId: String) {
        context.profileDataStore.edit { it[Keys.LAST_ARENA_ID] = arenaId }
    }

    suspend fun setLastCard(cardId: String, unitId: Int) {
        context.profileDataStore.edit {
            it[Keys.LAST_CARD_ID] = cardId
            it[Keys.LAST_UNIT_ID] = unitId
        }
    }
}
