package com.example.ui.i18n

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

enum class AppUiLanguage(
    val code: String,
    val displayLabel: String,
    val shortBadge: String
) {
    EN("en", "English", "EN"),
    HI("hi", "हिंदी", "हिं");

    companion object {
        fun fromCode(code: String?): AppUiLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EN
    }
}

private val Context.uiLanguageDataStore by preferencesDataStore(name = "shivam_ui_prefs")

class AppLanguagePreferences(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("app_ui_language")

    val languageFlow: Flow<AppUiLanguage> = context.applicationContext.uiLanguageDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs -> AppUiLanguage.fromCode(prefs[keyLanguage]) }

    suspend fun setLanguage(language: AppUiLanguage) {
        context.applicationContext.uiLanguageDataStore.edit { prefs ->
            prefs[keyLanguage] = language.code
        }
    }
}

val LocalAppLanguage = compositionLocalOf { AppUiLanguage.EN }

@Composable
fun tr(en: String, hi: String): String {
    return if (LocalAppLanguage.current == AppUiLanguage.HI) hi else en
}

@Composable
fun CompactLanguageToggleButton(
    current: AppUiLanguage,
    onToggle: (AppUiLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    val next = if (current == AppUiLanguage.EN) AppUiLanguage.HI else AppUiLanguage.EN
    OutlinedButton(
        onClick = { onToggle(next) },
        modifier = modifier
            .height(48.dp)
            .testTag("top_language_toggle"),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f))
    ) {
        Icon(
            imageVector = Icons.Filled.Translate,
            contentDescription = tr("Switch app language", "ऐप की भाषा बदलें"),
            tint = NeonCyan,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.size(4.dp))
        Text(
            text = next.shortBadge,
            style = MaterialTheme.typography.labelMedium,
            color = NeonCyan
        )
    }
}

@Composable
fun DrawerLanguageSelector(
    current: AppUiLanguage,
    onSelect: (AppUiLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MidnightSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Translate,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = tr("App Language • भाषा", "ऐप की भाषा • Language"),
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonCyan
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppUiLanguage.entries.forEach { lang ->
                    val selected = current == lang
                    FilterChip(
                        selected = selected,
                        onClick = { onSelect(lang) },
                        label = { Text(lang.displayLabel) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("drawer_lang_${lang.code}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonCyan,
                            selectedLabelColor = ObsidianBlack
                        )
                    )
                }
            }
        }
    }
}
