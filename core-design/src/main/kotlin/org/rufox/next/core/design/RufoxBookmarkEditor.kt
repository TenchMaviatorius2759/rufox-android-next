package org.rufox.next.core.design

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.rufox.next.core.model.BookmarkFolder
import org.rufox.next.core.model.BookmarkFolderLogic
import org.rufox.next.core.model.RufoxBookmark
import org.rufox.next.core.model.RufoxUrlResolver
import java.util.UUID

@Composable
fun RufoxBookmarkEditorOverlay(
    visible: Boolean,
    editingBookmark: RufoxBookmark?,
    initialTitle: String = "",
    initialUrl: String = "",
    initialFolderId: String? = null,
    folders: List<BookmarkFolder>,
    bookmarks: List<RufoxBookmark>,
    hapticsEnabled: Boolean,
    onSave: (id: String?, title: String, rawUrl: String, folderId: String?) -> Unit,
    onDelete: ((RufoxBookmark) -> Unit)? = null,
    onCreateFolder: (id: String, name: String, parentId: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val colors = MaterialTheme.colorScheme

    val editorKey = remember(visible, editingBookmark?.id, initialUrl, initialFolderId) {
        if (!visible) "hidden" else "${editingBookmark?.id ?: "new"}:$initialUrl:$initialFolderId"
    }
    val startTitle = editingBookmark?.title ?: initialTitle
    val startUrl = editingBookmark?.url ?: initialUrl
    val startFolderId = editingBookmark?.folderId ?: initialFolderId

    var titleField by remember(editorKey) {
        mutableStateOf(TextFieldValue(startTitle, TextRange(0, startTitle.length)))
    }
    var urlField by remember(editorKey) {
        mutableStateOf(TextFieldValue(startUrl, TextRange(0, startUrl.length)))
    }
    var selectedFolderId by remember(editorKey) { mutableStateOf(startFolderId) }
    var folderPickerOpen by remember(editorKey) { mutableStateOf(false) }

    val validFolderIds = remember(folders) { BookmarkFolderLogic.validFolderIds(folders) }
    val normalizedSelectedFolderId = selectedFolderId?.takeIf { it in validFolderIds }
    if (selectedFolderId != normalizedSelectedFolderId) {
        selectedFolderId = normalizedSelectedFolderId
    }

    val trimmedUrl = urlField.text.trim()
    val urlValid = remember(trimmedUrl) {
        if (trimmedUrl.isEmpty()) {
            false
        } else if (RufoxUrlResolver.isSafeNavigableUrl(trimmedUrl)) {
            true
        } else {
            !trimmedUrl.contains(' ') && !trimmedUrl.contains(':') && trimmedUrl.contains('.')
        }
    }
    val showUrlError = trimmedUrl.isNotEmpty() && !urlValid
    val hasChanges = editingBookmark == null ||
        titleField.text.trim() != editingBookmark.title ||
        trimmedUrl != editingBookmark.url ||
        normalizedSelectedFolderId != editingBookmark.folderId

    fun commitAndDismiss() {
        if (!urlValid) return
        val cleanTitle = titleField.text.trim().ifEmpty { trimmedUrl }
        onSave(editingBookmark?.id, cleanTitle, trimmedUrl, normalizedSelectedFolderId)
        onDismiss()
    }

    fun handleBackPress() {
        if (folderPickerOpen) {
            folderPickerOpen = false
            return
        }
        if (editingBookmark != null && hasChanges && urlValid) {
            commitAndDismiss()
        } else {
            onDismiss()
        }
    }

    BackHandler(enabled = visible && !folderPickerOpen) {
        handleBackPress()
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(RufoxMotion.spatialSpec()) { it / 4 } + fadeIn(RufoxMotion.effectsSpec(200)),
        exit = slideOutHorizontally(RufoxMotion.effectsSpec(180)) { it / 4 } + fadeOut(RufoxMotion.effectsSpec(160)),
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.surface)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(64.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val backInt = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .rufoxPressScale(backInt, pressedScale = 0.92f)
                            .clip(CircleShape)
                            .clickable(interactionSource = backInt, indication = null) {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                handleBackPress()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Назад",
                            tint = colors.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = if (editingBookmark != null) "Изменить закладку" else "Добавить закладку",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )
                    if (editingBookmark != null && onDelete != null) {
                        val delInt = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .rufoxPressScale(delInt, pressedScale = 0.92f)
                                .clip(CircleShape)
                                .clickable(interactionSource = delInt, indication = null) {
                                    RufoxHaptics.confirm(view, hapticsEnabled)
                                    onDelete(editingBookmark)
                                    onDismiss()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Удалить закладку",
                                tint = colors.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    OutlinedTextField(
                        value = titleField,
                        onValueChange = { titleField = it },
                        label = { Text("Название") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = urlField,
                        onValueChange = { urlField = it },
                        label = { Text("URL") },
                        singleLine = true,
                        isError = showUrlError,
                        supportingText = if (showUrlError) {
                            { Text("Укажите корректный адрес (http:// или https://)") }
                        } else {
                            null
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Папка",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(start = 2.dp, top = 4.dp)
                        )
                        val folderObj = normalizedSelectedFolderId?.let { id -> folders.firstOrNull { it.id == id } }
                        val folderLabel = folderObj?.name ?: "Закладки"
                        val folderCount = remember(folders, bookmarks, folderObj?.id) {
                            BookmarkFolderLogic.countBookmarksInSubtree(folders, bookmarks, folderObj?.id)
                        }
                        val folderRowInt = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .rufoxPressScale(folderRowInt, pressedScale = 0.985f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(interactionSource = folderRowInt, indication = null) {
                                    RufoxHaptics.tap(view, hapticsEnabled)
                                    folderPickerOpen = true
                                }
                                .defaultMinSize(minHeight = 60.dp)
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(ext.primarySoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Text(
                                text = "$folderLabel ($folderCount)",
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = editingBookmark == null || hasChanges,
                    enter = slideInVertically(RufoxMotion.fastSpatialSpec()) { it } + fadeIn(RufoxMotion.effectsSpec(160)),
                    exit = slideOutVertically(RufoxMotion.effectsSpec(140)) { it } + fadeOut(RufoxMotion.effectsSpec(120))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BookmarkActionTextButton(
                            text = "Отмена",
                            hapticsEnabled = hapticsEnabled,
                            onClick = onDismiss
                        )
                        BookmarkPrimaryPillButton(
                            text = if (editingBookmark != null) "Сохранить" else "Добавить",
                            enabled = urlValid,
                            hapticsEnabled = hapticsEnabled,
                            onClick = { commitAndDismiss() }
                        )
                    }
                }
            }

            RufoxBookmarkFolderPickerOverlay(
                visible = folderPickerOpen,
                folders = folders,
                bookmarks = bookmarks,
                initialFolderId = normalizedSelectedFolderId,
                hapticsEnabled = hapticsEnabled,
                onCreateFolder = onCreateFolder,
                onSelectFolder = { chosenId ->
                    selectedFolderId = chosenId
                    folderPickerOpen = false
                },
                onDismiss = { folderPickerOpen = false }
            )
        }
    }
}

@Composable
fun RufoxBookmarkFolderPickerOverlay(
    visible: Boolean,
    folders: List<BookmarkFolder>,
    bookmarks: List<RufoxBookmark>,
    initialFolderId: String?,
    excludedFolderIds: Set<String> = emptySet(),
    hapticsEnabled: Boolean,
    onCreateFolder: (id: String, name: String, parentId: String?) -> Unit,
    onSelectFolder: (targetFolderId: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val view = LocalView.current
    val ext = LocalRufoxColors.current
    val colors = MaterialTheme.colorScheme
    val glass = ext.glass

    var browsingFolderId by remember(visible, initialFolderId) { mutableStateOf<String?>(null) }
    var navForward by remember(visible) { mutableStateOf(true) }
    var showCreateDialog by remember(visible) { mutableStateOf(false) }

    val foldersById = remember(folders) { folders.associateBy { it.id } }
    val validIds = remember(folders) { BookmarkFolderLogic.validFolderIds(folders) }
    val normalizedInitial = initialFolderId?.takeIf { it in validIds }
    val browsingFolder = browsingFolderId?.let { foldersById[it] }
    if (browsingFolderId != null && browsingFolder == null) {
        browsingFolderId = null
    }

    val canMoveHere = browsingFolderId != normalizedInitial &&
        (browsingFolderId == null || browsingFolderId !in excludedFolderIds)

    fun handleBack() {
        val current = browsingFolder
        if (current != null) {
            navForward = false
            browsingFolderId = current.parentId?.takeIf { it in validIds }
        } else {
            onDismiss()
        }
    }

    BackHandler(enabled = visible && !showCreateDialog) {
        handleBack()
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(RufoxMotion.spatialSpec()) { it / 3 } + fadeIn(RufoxMotion.effectsSpec(200)),
        exit = slideOutHorizontally(RufoxMotion.effectsSpec(180)) { it / 3 } + fadeOut(RufoxMotion.effectsSpec(160)),
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.surface)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(64.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val backInt = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .rufoxPressScale(backInt, pressedScale = 0.92f)
                            .clip(CircleShape)
                            .clickable(interactionSource = backInt, indication = null) {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                handleBack()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Назад",
                            tint = colors.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = browsingFolder?.name ?: "Место перемещения",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )
                    val addFolderInt = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .rufoxPressScale(addFolderInt, pressedScale = 0.92f)
                            .clip(CircleShape)
                            .clickable(interactionSource = addFolderInt, indication = null) {
                                RufoxHaptics.tap(view, hapticsEnabled)
                                showCreateDialog = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CreateNewFolder,
                            contentDescription = "Новая папка",
                            tint = colors.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                AnimatedContent(
                    targetState = browsingFolderId,
                    transitionSpec = { RufoxMotion.sharedAxisX(forward = navForward) },
                    modifier = Modifier.weight(1f),
                    label = "rufoxFolderPickerLevel"
                ) { levelFolderId ->
                    val childList = remember(folders, levelFolderId, excludedFolderIds) {
                        BookmarkFolderLogic.childFolders(folders, levelFolderId, excludedFolderIds)
                    }
                    val isRootLevel = levelFolderId == null

                    if (childList.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(if (isRootLevel) ext.primarySoft else colors.surfaceContainerHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = if (isRootLevel) colors.primary else colors.onSurfaceVariant,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = if (isRootLevel) "Папок пока нет" else "Нет вложенных папок",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Нажмите «Переместить сюда» или создайте новую папку кнопкой сверху",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(items = childList, key = { it.id }) { folder ->
                                val itemCount = remember(folders, bookmarks, folder.id) {
                                    BookmarkFolderLogic.countBookmarksInSubtree(folders, bookmarks, folder.id)
                                }
                                val rowInt = remember { MutableInteractionSource() }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .rufoxPressScale(rowInt, pressedScale = 0.985f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable(interactionSource = rowInt, indication = null) {
                                            RufoxHaptics.tap(view, hapticsEnabled)
                                            navForward = true
                                            browsingFolderId = folder.id
                                        }
                                        .defaultMinSize(minHeight = 64.dp)
                                        .padding(horizontal = 4.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(if (isRootLevel) ext.primarySoft else colors.surfaceContainerHigh),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Folder,
                                            contentDescription = null,
                                            tint = if (isRootLevel) colors.primary else colors.onSurfaceVariant,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Text(
                                        text = "${folder.name} ($itemCount)",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = colors.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BookmarkActionTextButton(
                        text = "Отмена",
                        hapticsEnabled = hapticsEnabled,
                        onClick = onDismiss
                    )
                    BookmarkPrimaryPillButton(
                        text = "Переместить сюда",
                        enabled = canMoveHere,
                        hapticsEnabled = hapticsEnabled,
                        onClick = { onSelectFolder(browsingFolderId) }
                    )
                }
            }

            if (showCreateDialog) {
                var folderName by remember { mutableStateOf(TextFieldValue("")) }
                val focusRequester = remember { FocusRequester() }
                LaunchedEffect(Unit) {
                    runCatching { focusRequester.requestFocus() }
                }
                BackHandler(enabled = true) {
                    showCreateDialog = false
                }
                RufoxGlassDialogOverlay(
                    visible = true,
                    title = "Новая папка",
                    onDismiss = { showCreateDialog = false },
                    buttons = {
                        RufoxPillButton(
                            text = "Отмена",
                            primary = false,
                            containerColor = glass.modalInnerCardElevated,
                            hapticsEnabled = hapticsEnabled
                        ) { showCreateDialog = false }
                        RufoxPillButton(
                            text = "Создать",
                            hapticsEnabled = hapticsEnabled
                        ) {
                            val clean = folderName.text.trim()
                            if (clean.isNotBlank()) {
                                val newId = UUID.randomUUID().toString()
                                onCreateFolder(newId, clean, browsingFolderId)
                                showCreateDialog = false
                                navForward = true
                                browsingFolderId = newId
                            }
                        }
                    }
                ) {
                    OutlinedTextField(
                        value = folderName,
                        onValueChange = { folderName = it },
                        label = { Text("Название папки") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                    )
                }
            }
        }
    }
}

@Composable
private fun BookmarkActionTextButton(
    text: String,
    hapticsEnabled: Boolean,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 64.dp, minHeight = 44.dp)
            .rufoxPressScale(interactionSource, pressedScale = 0.94f)
            .clip(CircleShape)
            .clickable(interactionSource = interactionSource, indication = null) {
                RufoxHaptics.tap(view, hapticsEnabled)
                onClick()
            }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1
        )
    }
}

@Composable
private fun BookmarkPrimaryPillButton(
    text: String,
    enabled: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor: Color = if (enabled) colors.primary else colors.surfaceContainerHighest
    val fgColor: Color = if (enabled) colors.onPrimary else colors.onSurfaceVariant.copy(alpha = 0.48f)
    Box(
        modifier = Modifier
            .height(44.dp)
            .then(if (enabled) Modifier.rufoxPressScale(interactionSource, pressedScale = 0.95f) else Modifier)
            .clip(CircleShape)
            .background(bgColor)
            .then(
                if (enabled) {
                    Modifier.clickable(interactionSource = interactionSource, indication = null) {
                        RufoxHaptics.confirm(view, hapticsEnabled)
                        onClick()
                    }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = fgColor,
            maxLines = 1
        )
    }
}
