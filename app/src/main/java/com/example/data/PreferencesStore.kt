package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.LiquidAlign
import com.example.model.LiquidFontFamily
import com.example.model.LiquidPreferences
import com.example.model.LiquidTone
import com.example.model.ReadMode
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.folioDataStore by preferencesDataStore(name = "folio_prefs")

class PreferencesStore(private val context: Context) {
    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val DEFAULT_MODE = stringPreferencesKey("default_mode")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val LINE_HEIGHT = floatPreferencesKey("line_height")
        val PARAGRAPH_SPACING = floatPreferencesKey("paragraph_spacing")
        val FONT_FAMILY = stringPreferencesKey("font_family")
        val ALIGN = stringPreferencesKey("align")
        val TONE = stringPreferencesKey("tone")
        val INVERT_DARK = booleanPreferencesKey("invert_dark")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    }

    val themeMode: Flow<ThemeMode> = context.folioDataStore.data.map { p ->
        runCatching { ThemeMode.valueOf(p[Keys.THEME] ?: ThemeMode.DARK.name) }
            .getOrDefault(ThemeMode.DARK)
    }

    val onboardingDone: Flow<Boolean> = context.folioDataStore.data.map { p ->
        p[Keys.ONBOARDING_DONE] ?: false
    }

    val liquidPreferences: Flow<LiquidPreferences> = context.folioDataStore.data.map { p ->
        LiquidPreferences(
            defaultMode = runCatching { ReadMode.valueOf(p[Keys.DEFAULT_MODE] ?: ReadMode.LIQUID.name) }
                .getOrDefault(ReadMode.LIQUID),
            fontScale = (p[Keys.FONT_SCALE] ?: 1.15f).coerceIn(0.9f, 2.4f),
            lineHeight = (p[Keys.LINE_HEIGHT] ?: 1.65f).coerceIn(1.2f, 2.2f),
            paragraphSpacing = (p[Keys.PARAGRAPH_SPACING] ?: 1.05f).coerceIn(0.6f, 2.0f),
            fontFamily = runCatching {
                LiquidFontFamily.valueOf(p[Keys.FONT_FAMILY] ?: LiquidFontFamily.SANS.name)
            }.getOrDefault(LiquidFontFamily.SANS),
            align = runCatching {
                LiquidAlign.valueOf(p[Keys.ALIGN] ?: LiquidAlign.LEFT.name)
            }.getOrDefault(LiquidAlign.LEFT),
            tone = runCatching {
                LiquidTone.valueOf(p[Keys.TONE] ?: LiquidTone.THEME.name)
            }.getOrDefault(LiquidTone.THEME),
            invertOriginalInDark = p[Keys.INVERT_DARK] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.folioDataStore.edit { it[Keys.THEME] = mode.name }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.folioDataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun updateLiquidPreferences(prefs: LiquidPreferences) {
        context.folioDataStore.edit {
            it[Keys.DEFAULT_MODE] = prefs.defaultMode.name
            it[Keys.FONT_SCALE] = prefs.fontScale
            it[Keys.LINE_HEIGHT] = prefs.lineHeight
            it[Keys.PARAGRAPH_SPACING] = prefs.paragraphSpacing
            it[Keys.FONT_FAMILY] = prefs.fontFamily.name
            it[Keys.ALIGN] = prefs.align.name
            it[Keys.TONE] = prefs.tone.name
            it[Keys.INVERT_DARK] = prefs.invertOriginalInDark
        }
    }
}
