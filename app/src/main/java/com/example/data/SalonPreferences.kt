package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.salonDataStore by preferencesDataStore(name = "salon_preferences")

data class SalonSettings(
    val autoValidatePortrait: Boolean = true,
    val twoStageAnalysis: Boolean = false,
    val defaultStyleNote: String = ""
)

class SalonPreferences(private val context: Context) {
    private object Keys {
        val AUTO_VALIDATE = booleanPreferencesKey("auto_validate_portrait")
        val TWO_STAGE = booleanPreferencesKey("two_stage_analysis")
        val DEFAULT_NOTE = stringPreferencesKey("default_style_note")
    }

    val settingsFlow: Flow<SalonSettings> = context.salonDataStore.data.map { prefs ->
        SalonSettings(
            autoValidatePortrait = prefs[Keys.AUTO_VALIDATE] ?: true,
            twoStageAnalysis = prefs[Keys.TWO_STAGE] ?: false,
            defaultStyleNote = prefs[Keys.DEFAULT_NOTE] ?: ""
        )
    }

    suspend fun setAutoValidate(enabled: Boolean) {
        context.salonDataStore.edit { it[Keys.AUTO_VALIDATE] = enabled }
    }

    suspend fun setTwoStageAnalysis(enabled: Boolean) {
        context.salonDataStore.edit { it[Keys.TWO_STAGE] = enabled }
    }

    suspend fun setDefaultStyleNote(note: String) {
        context.salonDataStore.edit { it[Keys.DEFAULT_NOTE] = note.trim() }
    }
}
