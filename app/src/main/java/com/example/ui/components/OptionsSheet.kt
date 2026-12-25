package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.LiquidAlign
import com.example.model.LiquidFontFamily
import com.example.model.LiquidPreferences
import com.example.model.LiquidTone
import com.example.model.ReadMode
import com.example.model.ThemeMode
import com.example.pdf.AndroidActions
import com.example.ui.theme.LocalFolioPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptionsSheet(
    themeMode: ThemeMode,
    preferences: LiquidPreferences,
    hasActiveDoc: Boolean,
    onDismiss: () -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onUpdatePrefs: (LiquidPreferences) -> Unit,
    onOpenFile: () -> Unit,
    onOpenFolder: () -> Unit,
    onPrint: () -> Unit,
    onShare: () -> Unit,
    onStartTour: () -> Unit
) {
    val palette = LocalFolioPalette.current
    val context = LocalContext.current
    val authorEmail = stringResource(R.string.author_email)
    var tab by remember { mutableIntStateOf(0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        modifier = Modifier.testTag("options_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surfaceSubtle)
                    .padding(4.dp)
            ) {
                listOf(
                    0 to stringResource(R.string.tab_options),
                    1 to stringResource(R.string.tab_about)
                ).forEach { (i, label) ->
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (tab == i) palette.surface else Color.Transparent)
                            .clickable { tab = i }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                            .testTag(if (i == 0) "options_tab_settings" else "options_tab_about"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (tab == i) palette.ink else palette.inkMuted
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            if (tab == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionButton(
                        icon = Icons.Outlined.FolderOpen,
                        label = stringResource(R.string.action_open),
                        enabled = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_open"),
                        onClick = {
                            onDismiss()
                            onOpenFile()
                        }
                    )
                    QuickActionButton(
                        icon = Icons.Outlined.Folder,
                        label = stringResource(R.string.action_folder),
                        enabled = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_folder"),
                        onClick = {
                            onDismiss()
                            onOpenFolder()
                        }
                    )
                    QuickActionButton(
                        icon = Icons.Outlined.Print,
                        label = stringResource(R.string.action_print),
                        enabled = hasActiveDoc,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_print"),
                        onClick = {
                            onDismiss()
                            onPrint()
                        }
                    )
                    QuickActionButton(
                        icon = Icons.Outlined.Share,
                        label = stringResource(R.string.action_share),
                        enabled = hasActiveDoc,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_action_share"),
                        onClick = {
                            onDismiss()
                            onShare()
                        }
                    )
                }

                if (!hasActiveDoc) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.no_active_doc_hint),
                        fontSize = 11.sp,
                        color = palette.inkMuted
                    )
                }

                Spacer(Modifier.height(18.dp))
                SectionLabel(stringResource(R.string.screen_mode_label))
                Spacer(Modifier.height(8.dp))
                SegmentedOptionRow(
                    options = listOf(
                        ThemeMode.DARK to stringResource(R.string.theme_dark),
                        ThemeMode.LIGHT to stringResource(R.string.theme_light),
                        ThemeMode.PEACH to stringResource(R.string.theme_peach)
                    ),
                    selected = themeMode,
                    onSelect = onSetTheme
                )

                Spacer(Modifier.height(16.dp))
                SectionLabel(stringResource(R.string.default_read_mode_label))
                Spacer(Modifier.height(8.dp))
                SegmentedOptionRow(
                    options = listOf(
                        ReadMode.LIQUID to stringResource(R.string.mode_liquid),
                        ReadMode.ORIGINAL to stringResource(R.string.mode_original)
                    ),
                    selected = preferences.defaultMode,
                    onSelect = { onUpdatePrefs(preferences.copy(defaultMode = it)) }
                )

                Spacer(Modifier.height(16.dp))
                SectionLabel(stringResource(R.string.liquid_style_label))
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(Modifier.weight(1f)) {
                        SegmentedOptionRow(
                            options = listOf(
                                LiquidFontFamily.SANS to stringResource(R.string.font_sans),
                                LiquidFontFamily.SERIF to stringResource(R.string.font_serif)
                            ),
                            selected = preferences.fontFamily,
                            onSelect = { onUpdatePrefs(preferences.copy(fontFamily = it)) }
                        )
                    }
                    Box(Modifier.weight(1f)) {
                        SegmentedOptionRow(
                            options = listOf(
                                LiquidAlign.LEFT to stringResource(R.string.align_left),
                                LiquidAlign.JUSTIFY to stringResource(R.string.align_justify)
                            ),
                            selected = preferences.align,
                            onSelect = { onUpdatePrefs(preferences.copy(align = it)) }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                SegmentedOptionRow(
                    options = listOf(
                        LiquidTone.THEME to stringResource(R.string.tone_theme),
                        LiquidTone.PEACH to stringResource(R.string.tone_peach),
                        LiquidTone.SEPIA to stringResource(R.string.tone_sepia),
                        LiquidTone.SOFT_DARK to stringResource(R.string.tone_soft_dark)
                    ),
                    selected = preferences.tone,
                    onSelect = { onUpdatePrefs(preferences.copy(tone = it)) }
                )

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable {
                            onUpdatePrefs(preferences.copy(invertOriginalInDark = !preferences.invertOriginalInDark))
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.invert_dark_label),
                        fontSize = 13.sp,
                        color = palette.ink,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = preferences.invertOriginalInDark,
                        onCheckedChange = {
                            onUpdatePrefs(preferences.copy(invertOriginalInDark = it))
                        },
                        modifier = Modifier.testTag("invert_dark_switch")
                    )
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FolioLogo(Modifier.size(52.dp))
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.app_brand_short),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.ink
                        )
                        Text(
                            text = stringResource(R.string.app_version_label),
                            fontSize = 12.sp,
                            color = palette.inkMuted
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = palette.hairline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { AndroidActions.openEmail(context, authorEmail) }
                        .padding(vertical = 12.dp)
                        .testTag("contact_author_row"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.author_contact_label),
                        fontSize = 13.sp,
                        color = palette.inkMuted
                    )
                    Text(
                        text = authorEmail,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.accent
                    )
                }
                HorizontalDivider(color = palette.hairline)
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.about_features_title),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.ink
                )
                Spacer(Modifier.height(8.dp))
                listOf(
                    R.string.about_feature_reader,
                    R.string.about_feature_temp,
                    R.string.about_feature_tick,
                    R.string.about_feature_menu,
                    R.string.about_feature_order
                ).forEach { strRes ->
                    Row(
                        modifier = Modifier.padding(bottom = 6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(14.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(strRes),
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = palette.inkMuted
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        onDismiss()
                        onStartTour()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.surfaceSubtle,
                        contentColor = palette.ink
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("start_tour_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.view_quick_guide),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    val palette = LocalFolioPalette.current
    Text(
        text = text,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        color = palette.ink
    )
}

@Composable
private fun QuickActionButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalFolioPalette.current
    Column(
        modifier = modifier
            .heightIn(min = 64.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceSubtle)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.ink,
            maxLines = 1
        )
    }
}

@Composable
private fun <T> SegmentedOptionRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    val palette = LocalFolioPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceSubtle)
            .padding(4.dp)
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isSelected) palette.surface else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(vertical = 10.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSelected) palette.ink else palette.inkMuted,
                    maxLines = 1
                )
            }
        }
    }
}
