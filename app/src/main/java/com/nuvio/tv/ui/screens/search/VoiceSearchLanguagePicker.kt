package com.nuvio.tv.ui.screens.search

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.data.local.VoiceSearchLanguageDataStore
import com.nuvio.tv.ui.components.NuvioDialog
import com.nuvio.tv.ui.theme.NuvioTheme
import java.util.Locale

/**
 * Languages offered for voice search, as BCP 47 tags the speech service understands. The device's
 * own language comes first; whether a given TV can recognize each one is up to its speech service.
 */
internal val VOICE_SEARCH_LANGUAGE_OPTIONS: List<String> = listOf(
    VoiceSearchLanguageDataStore.DEVICE_LANGUAGE,
    "en-US", "en-GB",
    "zh-CN", "zh-TW", "yue-HK",
    "es-ES", "es-MX", "fr-FR", "de-DE", "it-IT", "pt-BR", "pt-PT",
    "ja-JP", "ko-KR", "hi-IN", "bn-IN", "ta-IN", "vi-VN", "th-TH", "id-ID", "ms-MY", "fil-PH",
    "ar-SA", "he-IL", "tr-TR", "ru-RU", "uk-UA", "pl-PL", "cs-CZ", "sk-SK", "hu-HU", "ro-RO",
    "bg-BG", "el-GR", "hr-HR", "sr-RS", "bs-BA", "sl-SI", "sq-AL", "lt-LT",
    "nl-NL", "sv-SE", "da-DK", "nb-NO", "fi-FI"
)

private fun String.capitalizedIn(locale: Locale): String =
    replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }

/** The language's name in that language, e.g. "中文 (中国)" for zh-CN. */
private fun nativeName(tag: String): String {
    val locale = Locale.forLanguageTag(tag)
    return locale.getDisplayName(locale).capitalizedIn(locale)
}

/** The language's name in the app's language, e.g. "Chinese (China)" for zh-CN. */
private fun localName(tag: String): String =
    Locale.forLanguageTag(tag).getDisplayName(Locale.getDefault()).capitalizedIn(Locale.getDefault())

/**
 * The language's official code for the chip: "EN", "HU", "YUE". The region is added ("EN-US") only
 * when two picked languages would otherwise read the same. Taken from the tag itself, because
 * Locale can give outdated codes ("iw" for Hebrew, "in" for Indonesian).
 */
internal fun voiceSearchLanguageCode(tag: String, chosen: List<String>): String {
    val language = tag.substringBefore('-')
    val sameLanguage = chosen.count { it.substringBefore('-') == language }
    return (if (sameLanguage > 1) tag else language).uppercase(Locale.ROOT)
}

/** The chip's short label: the language's code, or "Auto" for the device language. */
@Composable
internal fun voiceSearchLanguageLabel(tag: String, chosen: List<String>): String =
    if (tag == VoiceSearchLanguageDataStore.DEVICE_LANGUAGE) {
        stringResource(R.string.voice_search_language_auto)
    } else {
        voiceSearchLanguageCode(tag, chosen)
    }

/** Full name for messages and the screen reader: "中文 (中国)", or "Device language". */
@Composable
internal fun voiceSearchLanguageName(tag: String): String =
    if (tag == VoiceSearchLanguageDataStore.DEVICE_LANGUAGE) {
        stringResource(R.string.voice_search_language_device)
    } else {
        nativeName(tag)
    }

/**
 * Sits beside the mic. Press it to switch to the next picked language (or, with only one picked,
 * to pick some); hold it to change which languages are picked.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun VoiceSearchLanguageChip(
    activeTag: String,
    chosen: List<String>,
    isVoiceListening: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val label = voiceSearchLanguageLabel(activeTag, chosen)
    val description = stringResource(R.string.cd_voice_search_language, voiceSearchLanguageName(activeTag))
    Button(
        onClick = onClick,
        onLongClick = onLongClick,
        enabled = !isVoiceListening,
        modifier = modifier
            .onFocusChanged { isFocused = it.isFocused }
            .height(NuvioTheme.spacing.huge)
            .widthIn(max = 180.dp)
            .border(
                width = if (isFocused) NuvioTheme.spacing.xxs else NuvioTheme.spacing.hairline,
                color = if (isFocused) NuvioTheme.colors.FocusRing else NuvioTheme.colors.Border,
                shape = RoundedCornerShape(NuvioTheme.radii.md)
            )
            .semantics { contentDescription = description },
        shape = ButtonDefaults.shape(RoundedCornerShape(NuvioTheme.radii.md)),
        colors = ButtonDefaults.colors(
            containerColor = NuvioTheme.colors.BackgroundCard,
            contentColor = NuvioTheme.colors.TextPrimary,
            focusedContainerColor = NuvioTheme.colors.BackgroundCard,
            focusedContentColor = NuvioTheme.colors.TextPrimary
        ),
        scale = ButtonDefaults.scale(focusedScale = 1f),
        contentPadding = PaddingValues(horizontal = NuvioTheme.spacing.md)
    ) {
        // The TV Button's content row doesn't fill a fixed size, so center the label ourselves.
        // Wide enough for "EN-US", so the search box doesn't move when the language changes.
        Box(
            modifier = Modifier.fillMaxHeight().widthIn(min = 48.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Pick the languages the chip switches between. They are kept in the order they were picked. */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun VoiceSearchLanguageDialog(
    chosen: List<String>,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val picked = remember { mutableStateListOf<String>().apply { addAll(chosen) } }
    val firstItemRequester = remember { FocusRequester() }
    val saveRequester = remember { FocusRequester() }
    // Already-picked languages first, so they're in view without scrolling; the order is fixed
    // while the dialog is open so rows don't jump around as they're checked.
    val options = remember {
        chosen.filter { it in VOICE_SEARCH_LANGUAGE_OPTIONS } +
            VOICE_SEARCH_LANGUAGE_OPTIONS.filter { it !in chosen }
    }

    LaunchedEffect(Unit) {
        repeat(10) {
            if (firstItemRequester.requestFocus(FocusDirection.Enter)) return@LaunchedEffect
            withFrameNanos { }
        }
    }

    NuvioDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.voice_search_languages_title),
        subtitle = stringResource(R.string.voice_search_languages_subtitle),
        width = 560.dp
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 340.dp)
                .weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(options, key = { it }) { tag ->
                val isChecked = tag in picked
                val secondary = if (tag == VoiceSearchLanguageDataStore.DEVICE_LANGUAGE) null else localName(tag)
                val primary = voiceSearchLanguageName(tag)
                Button(
                    onClick = { if (isChecked) picked.remove(tag) else picked.add(tag) },
                    modifier = (if (tag == options.first()) Modifier.focusRequester(firstItemRequester) else Modifier)
                        // Right jumps to Save from anywhere in the list, so there's no need to
                        // scroll past every language to reach it.
                        .focusProperties { right = saveRequester }
                        .fillMaxWidth()
                        .semantics {
                            role = Role.Checkbox
                            toggleableState = if (isChecked) ToggleableState.On else ToggleableState.Off
                        },
                    colors = ButtonDefaults.colors(
                        containerColor = NuvioTheme.colors.BackgroundCard,
                        contentColor = NuvioTheme.colors.TextPrimary
                    )
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = primary,
                            fontWeight = if (isChecked) FontWeight.SemiBold else null,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (secondary != null && secondary != primary) {
                            Text(
                                text = secondary,
                                style = MaterialTheme.typography.bodySmall,
                                color = LocalContentColor.current.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (isChecked) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier
                                .padding(start = 12.dp)
                                .size(20.dp)
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = NuvioTheme.colors.Border, thickness = NuvioTheme.spacing.hairline)

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            Button(
                onClick = { onSave(picked.toList()) },
                modifier = Modifier.focusRequester(saveRequester),
                colors = ButtonDefaults.colors(
                    containerColor = NuvioTheme.colors.BackgroundCard,
                    contentColor = NuvioTheme.colors.TextPrimary
                )
            ) {
                Text(stringResource(R.string.action_save))
            }
        }
    }
}
