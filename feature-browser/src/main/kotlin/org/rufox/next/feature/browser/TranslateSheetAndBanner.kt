package org.rufox.next.feature.browser

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.rufox.next.core.design.LocalRufoxColors
import org.rufox.next.core.design.RufoxCircleButton
import org.rufox.next.core.design.RufoxHaptics
import org.rufox.next.core.design.RufoxMotion
import org.rufox.next.core.design.RufoxPillButton
import org.rufox.next.core.design.RufoxSegmentedGroup
import org.rufox.next.core.design.RufoxSegmentedRow
import org.rufox.next.core.design.RufoxShapes
import org.rufox.next.core.design.RufoxSwitchRow
import org.rufox.next.core.model.PageTranslationState
import org.rufox.next.core.model.RufoxTranslationLanguages
import org.rufox.next.core.model.SnippetTranslationState
import org.rufox.next.core.model.TranslationPhase
import org.rufox.next.core.model.TranslatorConfig
import org.rufox.next.core.model.TranslatorProvider

@Composable
fun RufoxTranslationBanner(
    state: PageTranslationState?,
    visible: Boolean,
    hapticsEnabled: Boolean,
    onOpenSheet: () -> Unit,
    onRestore: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    AnimatedVisibility(
        visible = visible && state != null && state.phase != TranslationPhase.IDLE,
        enter = slideInVertically(RufoxMotion.emphasizedSpec(220)) { it / 2 } + fadeIn(RufoxMotion.effectsSpec(160)),
        exit = slideOutVertically(RufoxMotion.effectsSpec(150)) { it / 2 } + fadeOut(RufoxMotion.effectsSpec(120)),
        modifier = modifier
    ) {
        val current = state ?: return@AnimatedVisibility
        val isProcessing = current.phase == TranslationPhase.TRANSLATING
        val isTranslated = current.phase == TranslationPhase.TRANSLATED
        val isError = current.phase == TranslationPhase.ERROR
        val targetName = RufoxTranslationLanguages.displayName(current.targetLanguage)
        val sourceName = current.sourceLanguage?.let { RufoxTranslationLanguages.displayName(it) }.orEmpty()

        val title = when {
            isProcessing -> "Перевод страницы…"
            isError -> "Не удалось перевести"
            sourceName.isNotEmpty() && sourceName != targetName -> "$sourceName → $targetName"
            else -> "Страница переведена"
        }
        val errorText = current.error
        val subtitle = when {
            isError && !errorText.isNullOrBlank() -> errorText
            else -> "${current.provider.shortLabel} · $targetName"
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RufoxShapes.Card,
            tonalElevation = 4.dp,
            shadowElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        RufoxHaptics.tap(view, hapticsEnabled)
                        onOpenSheet()
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (isError) ext.dangerSoft else ext.primarySoft),
                    contentAlignment = Alignment.Center
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = null,
                            tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isTranslated) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(ext.primarySoft)
                            .clickable {
                                RufoxHaptics.confirm(view, hapticsEnabled)
                                onRestore()
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "Оригинал",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else if (isError) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(ext.primarySoft)
                            .clickable {
                                RufoxHaptics.confirm(view, hapticsEnabled)
                                onRetry()
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "Повторить",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable {
                            RufoxHaptics.tap(view, hapticsEnabled)
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Скрыть",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RufoxTranslateSheet(
    pageUrl: String?,
    config: TranslatorConfig,
    activeTranslation: PageTranslationState?,
    hapticsEnabled: Boolean,
    onApplyAndTranslate: (provider: TranslatorProvider, targetLanguagePref: String) -> Unit,
    onRestoreOriginal: () -> Unit,
    onToggleNeverTranslateHost: (host: String, never: Boolean) -> Unit,
    onSavePreferencesOnly: (provider: TranslatorProvider, targetLanguagePref: String) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val host = remember(pageUrl) { RufoxTranslationLanguages.hostOf(pageUrl) }
    val canTranslate = host != null
    val isCurrentlyTranslated = activeTranslation?.phase == TranslationPhase.TRANSLATED ||
        activeTranslation?.phase == TranslationPhase.TRANSLATING
    val activeProvider = if (isCurrentlyTranslated && activeTranslation != null) {
        activeTranslation.provider
    } else {
        config.provider
    }
    val activeTargetCode = if (isCurrentlyTranslated && activeTranslation != null) {
        RufoxTranslationLanguages.effectiveTargetCode(activeTranslation.targetLanguage)
    } else {
        RufoxTranslationLanguages.effectiveTargetCode(config.targetLanguage)
    }

    var selectedProvider by remember(activeProvider) { mutableStateOf(activeProvider) }
    var selectedLangPref by remember(config.targetLanguage) {
        mutableStateOf(RufoxTranslationLanguages.normalizeCode(config.targetLanguage).orEmpty())
    }
    var pickingLanguage by remember { mutableStateOf(false) }
    var languageQuery by remember { mutableStateOf("") }

    val effectiveSelectedLang = RufoxTranslationLanguages.effectiveTargetCode(selectedLangPref)
    val effectiveSelectedName = RufoxTranslationLanguages.displayName(effectiveSelectedLang)
    val languageLabel = if (selectedLangPref.isEmpty()) {
        "Авто ($effectiveSelectedName)"
    } else {
        effectiveSelectedName
    }
    val hasChanges = selectedProvider != activeProvider || effectiveSelectedLang != activeTargetCode
    val isNeverHost = remember(pageUrl, config.neverTranslateHosts) {
        RufoxTranslationLanguages.isNeverTranslateHost(pageUrl, config.neverTranslateHosts)
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (!isCurrentlyTranslated) {
                onSavePreferencesOnly(selectedProvider, selectedLangPref)
            }
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RufoxShapes.SheetCompact
    ) {
        AnimatedContent(
            targetState = pickingLanguage,
            transitionSpec = { RufoxMotion.sharedAxisX(forward = targetState, durationMillis = 220) },
            label = "rufoxTranslateSheetMode"
        ) { showLangPicker ->
            if (showLangPicker) {
                val allCodes = remember { RufoxTranslationLanguages.allAvailableCodes() }
                val q = languageQuery.trim().lowercase()
                val filteredCodes = remember(allCodes, q) {
                    if (q.isEmpty()) {
                        allCodes
                    } else {
                        allCodes.filter { code ->
                            code.contains(q) ||
                                RufoxTranslationLanguages.displayName(code).lowercase().contains(q) ||
                                RufoxTranslationLanguages.nativeName(code).lowercase().contains(q)
                        }
                    }
                }
                val systemName = RufoxTranslationLanguages.displayName(RufoxTranslationLanguages.effectiveTargetCode(""))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RufoxCircleButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Назад",
                            hapticsEnabled = hapticsEnabled,
                            onClick = {
                                pickingLanguage = false
                                languageQuery = ""
                            }
                        )
                        Text(
                            text = "Язык перевода",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (languageQuery.isEmpty()) {
                                Text(
                                    text = "Поиск языка",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            BasicTextField(
                                value = languageQuery,
                                onValueChange = { languageQuery = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (languageQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Очистить",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { languageQuery = "" }
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (q.isEmpty()) {
                            item(key = "lang_auto") {
                                RufoxSegmentedRow(
                                    title = "Авто ($systemName)",
                                    subtitle = "Язык системы",
                                    shape = RufoxShapes.Card,
                                    hapticsEnabled = hapticsEnabled,
                                    trailing = if (selectedLangPref.isEmpty()) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        selectedLangPref = ""
                                        pickingLanguage = false
                                        languageQuery = ""
                                    }
                                )
                            }
                        }
                        itemsIndexed(filteredCodes, key = { _, c -> "lang_$c" }) { idx, code ->
                            val disp = RufoxTranslationLanguages.displayName(code)
                            val nat = RufoxTranslationLanguages.nativeName(code)
                            val selected = selectedLangPref == code
                            RufoxSegmentedRow(
                                title = disp,
                                subtitle = if (nat.equals(disp, ignoreCase = true)) code.uppercase() else "$nat · ${code.uppercase()}",
                                shape = RufoxShapes.segmented(idx, filteredCodes.size),
                                hapticsEnabled = hapticsEnabled,
                                trailing = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else {
                                    null
                                },
                                onClick = {
                                    selectedLangPref = code
                                    pickingLanguage = false
                                    languageQuery = ""
                                }
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(ext.primarySoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Перевод страницы",
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (host != null) {
                                Text(
                                    text = host,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (isCurrentlyTranslated) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(ext.primarySoft)
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "Переведено",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TranslatorProvider.entries.forEach { entry ->
                            val selected = selectedProvider == entry
                            val bg by animateColorAsState(
                                targetValue = if (selected) ext.primarySoft else Color.Transparent,
                                animationSpec = RufoxMotion.effectsSpec(140),
                                label = "translateProviderBg"
                            )
                            val fg by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                animationSpec = RufoxMotion.effectsSpec(140),
                                label = "translateProviderFg"
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(bg)
                                    .clickable {
                                        RufoxHaptics.tap(view, hapticsEnabled)
                                        selectedProvider = entry
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = entry.shortLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = fg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    RufoxSegmentedRow(
                        title = languageLabel,
                        subtitle = "Язык перевода",
                        shape = RufoxShapes.Card,
                        icon = Icons.Rounded.Language,
                        showChevron = true,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { pickingLanguage = true }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when {
                            isCurrentlyTranslated && !hasChanges -> {
                                RufoxPillButton(
                                    text = "Показать оригинал",
                                    primary = false,
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = {
                                        onRestoreOriginal()
                                        onDismiss()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            isCurrentlyTranslated && hasChanges -> {
                                RufoxPillButton(
                                    text = "Оригинал",
                                    primary = false,
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = {
                                        onRestoreOriginal()
                                        onDismiss()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                RufoxPillButton(
                                    text = "Перевести заново",
                                    primary = true,
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = {
                                        if (canTranslate) {
                                            onApplyAndTranslate(selectedProvider, selectedLangPref)
                                            onDismiss()
                                        }
                                    },
                                    modifier = Modifier.weight(1.3f)
                                )
                            }
                            else -> {
                                RufoxPillButton(
                                    text = "Перевести",
                                    primary = true,
                                    hapticsEnabled = hapticsEnabled,
                                    onClick = {
                                        if (canTranslate) {
                                            onApplyAndTranslate(selectedProvider, selectedLangPref)
                                            onDismiss()
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    RufoxSegmentedGroup {
                        if (host != null) {
                            RufoxSwitchRow(
                                title = "Никогда не переводить этот сайт",
                                subtitle = host,
                                checked = isNeverHost,
                                shape = RufoxShapes.segmented(0, 2),
                                hapticsEnabled = hapticsEnabled,
                                onCheckedChange = { checked ->
                                    onToggleNeverTranslateHost(host, checked)
                                }
                            )
                        }
                        RufoxSegmentedRow(
                            title = "Настройки переводчика",
                            shape = if (host != null) RufoxShapes.segmented(1, 2) else RufoxShapes.Card,
                            icon = Icons.Rounded.Settings,
                            showChevron = true,
                            hapticsEnabled = hapticsEnabled,
                            onClick = {
                                onSavePreferencesOnly(selectedProvider, selectedLangPref)
                                onDismiss()
                                onOpenSettings()
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RufoxSelectionTranslateSheet(
    state: SnippetTranslationState,
    hapticsEnabled: Boolean,
    onSwitchProvider: (TranslatorProvider) -> Unit,
    onRetry: () -> Unit,
    onCopyResult: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var originalExpanded by remember(state.originalText) { mutableStateOf(false) }
    var copied by remember(state.translatedText) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1200L)
            copied = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = RufoxShapes.SheetCompact
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(ext.primarySoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Translate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Перевод фрагмента",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${state.provider.shortLabel} → ${RufoxTranslationLanguages.displayName(state.targetLanguage)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TranslatorProvider.entries.forEach { provider ->
                        val active = state.provider == provider
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainer
                                )
                                .clickable {
                                    if (!active) {
                                        RufoxHaptics.tap(view, hapticsEnabled)
                                        onSwitchProvider(provider)
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = provider.shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RufoxShapes.Card)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable { originalExpanded = !originalExpanded }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Оригинал",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = state.originalText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (originalExpanded) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RufoxShapes.Card)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val errMsg = state.error
                when {
                    state.isLoading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Переводим…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    !errMsg.isNullOrBlank() -> {
                        Text(
                            text = errMsg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        RufoxPillButton(
                            text = "Повторить",
                            primary = true,
                            hapticsEnabled = hapticsEnabled,
                            onClick = onRetry
                        )
                    }
                    else -> {
                        SelectionContainer {
                            Text(
                                text = state.translatedText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (copied) ext.okSoft else ext.primarySoft)
                                    .clickable {
                                        RufoxHaptics.confirm(view, hapticsEnabled)
                                        onCopyResult(state.translatedText)
                                        copied = true
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    tint = if (copied) ext.ok else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (copied) "Скопировано" else "Копировать",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (copied) ext.ok else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
