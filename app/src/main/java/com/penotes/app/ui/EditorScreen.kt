package com.penotes.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.penotes.app.R
import com.penotes.app.data.AppSettings
import kotlinx.coroutines.delay

private const val AUTOSAVE_DELAY_MS = 400L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    onBack: () -> Unit,
    settings: AppSettings,
    viewModel: EditorViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val shareState by viewModel.shareState.collectAsStateWithLifecycle()
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var showShareDialog by rememberSaveable { mutableStateOf(false) }
    var showColorPicker by rememberSaveable { mutableStateOf(false) }
    val editorBackground = noteEditorBackground(uiState.colorHex)

    val closeEditor: () -> Unit = {
        viewModel.saveAndClose(onClosed = onBack)
    }

    LaunchedEffect(
        uiState.title,
        uiState.content.text,
        uiState.isFavorite,
        uiState.colorHex,
        uiState.isLoading,
        uiState.isMissing
    ) {
        if (uiState.isLoading || uiState.isMissing) return@LaunchedEffect
        delay(AUTOSAVE_DELAY_MS)
        viewModel.saveDraft()
    }

    BackHandler {
        closeEditor()
    }

    Scaffold(
        containerColor = editorBackground,
        topBar = {
            Column {
                TopAppBar(
                    title = {},
                    navigationIcon = {
                        IconButton(onClick = closeEditor) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back)
                            )
                        }
                    },
                    actions = {
                        if (!uiState.isLoading && !uiState.isMissing) {
                            IconButton(
                                onClick = {
                                    viewModel.clearShareState()
                                    showShareDialog = true
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = stringResource(R.string.share_note)
                                )
                            }
                            IconButton(onClick = { showColorPicker = !showColorPicker }) {
                                Icon(
                                    imageVector = Icons.Outlined.Palette,
                                    contentDescription = stringResource(R.string.note_color),
                                    tint = if (showColorPicker) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                        if (!uiState.isNew && !uiState.isMissing) {
                            IconButton(onClick = { showDeleteDialog = true }) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.delete_note)
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = editorBackground,
                        scrolledContainerColor = editorBackground
                    )
                )

                if (!uiState.isLoading && !uiState.isMissing) {
                    Surface(
                        color = editorBackground,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        EditorFormatToolbar(
                            onBold = viewModel::applyBold,
                            onItalic = viewModel::applyItalic,
                            onHeading = viewModel::applyHeading,
                            onList = viewModel::applyList,
                            onChecklist = viewModel::applyChecklist
                        )
                    }
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            when {
                uiState.isLoading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = MaterialTheme.colorScheme.primary
                )

                uiState.isMissing -> EmptyState(
                    icon = Icons.Outlined.Description,
                    title = stringResource(R.string.note_not_found_title),
                    message = stringResource(R.string.note_not_found_message),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                )

                else -> EditorContent(
                    uiState = uiState,
                    settings = settings,
                    showColorPicker = showColorPicker,
                    onTitleChange = viewModel::onTitleChange,
                    onContentChange = viewModel::onContentChange,
                    onFavoriteChange = viewModel::onFavoriteChange,
                    onColorChange = viewModel::onColorChange
                )
            }
        }
    }

    if (showDeleteDialog) {
        DeleteNoteDialog(
            onConfirm = {
                showDeleteDialog = false
                viewModel.delete(onDeleted = onBack)
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    if (showShareDialog) {
        ShareNoteDialog(
            state = shareState,
            onShare = viewModel::shareNoteWith,
            onDismiss = {
                showShareDialog = false
                viewModel.clearShareState()
            }
        )
    }
}

@Composable
private fun EditorContent(
    uiState: EditorUiState,
    settings: AppSettings,
    showColorPicker: Boolean,
    onTitleChange: (String) -> Unit,
    onContentChange: (TextFieldValue) -> Unit,
    onFavoriteChange: (Boolean) -> Unit,
    onColorChange: (String?) -> Unit
) {
    val markerColor = MaterialTheme.colorScheme.primary
    val headingFontSize = (settings.noteTextSize + 6).sp
    val markupTransformation = remember(markerColor, headingFontSize) {
        NoteMarkupTransformation(
            markerColor = markerColor,
            headingFontSize = headingFontSize
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(4.dp))

        if (showColorPicker) {
            NoteColorPicker(
                selectedHex = uiState.colorHex,
                cornerRadius = settings.cardCornerRadius,
                onColorSelected = onColorChange
            )
            Spacer(Modifier.height(16.dp))
        }

        EditorTextField(
            value = uiState.title,
            onValueChange = onTitleChange,
            placeholder = stringResource(R.string.note_title_hint),
            textStyle = MaterialTheme.typography.headlineMedium.copy(
                fontSize = (settings.noteTextSize + 12).sp,
                lineHeight = (settings.noteTextSize + 20).sp,
                fontWeight = FontWeight.Bold
            )
        )

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        )
        Spacer(Modifier.height(12.dp))

        EditorContentField(
            value = uiState.content,
            onValueChange = onContentChange,
            placeholder = stringResource(R.string.note_content_hint),
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontSize = settings.noteTextSize.sp,
                lineHeight = (settings.noteTextSize * 1.5f).sp
            ),
            visualTransformation = markupTransformation,
            modifier = Modifier.heightIn(min = 220.dp)
        )

        Spacer(Modifier.height(24.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(settings.cardCornerRadius.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (uiState.isFavorite) {
                        Icons.Filled.Star
                    } else {
                        Icons.Outlined.StarBorder
                    },
                    contentDescription = null,
                    tint = if (uiState.isFavorite) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(
                        if (uiState.isFavorite) {
                            R.string.favorite_toggle_on
                        } else {
                            R.string.favorite_toggle
                        }
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = uiState.isFavorite,
                    onCheckedChange = onFavoriteChange
                )
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun NoteColorPicker(
    selectedHex: String?,
    cornerRadius: Float,
    onColorSelected: (String?) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = stringResource(R.string.note_color),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NoteColorOptions.forEach { option ->
                    NoteColorSwatch(
                        option = option,
                        selected = option.hex == selectedHex,
                        onClick = { onColorSelected(option.hex) }
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteColorSwatch(
    option: NoteColorOption,
    selected: Boolean,
    onClick: () -> Unit
) {
    val swatchColor = parseNoteColorHex(option.hex)
        ?: MaterialTheme.colorScheme.surface
    val checkColor = if (swatchColor.luminance() > 0.55f) {
        Color(0xFF1C1B1F)
    } else {
        Color.White
    }
    val description = stringResource(option.labelRes)

    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(swatchColor)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                },
                shape = CircleShape
            )
            .semantics { contentDescription = description }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = checkColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun EditorFormatToolbar(
    onBold: () -> Unit,
    onItalic: () -> Unit,
    onHeading: () -> Unit,
    onList: () -> Unit,
    onChecklist: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        FormatButton(
            icon = Icons.Outlined.FormatBold,
            label = stringResource(R.string.format_bold),
            onClick = onBold
        )
        FormatButton(
            icon = Icons.Outlined.FormatItalic,
            label = stringResource(R.string.format_italic),
            onClick = onItalic
        )
        FormatButton(
            icon = Icons.Outlined.Title,
            label = stringResource(R.string.format_heading),
            onClick = onHeading
        )
        FormatButton(
            icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
            label = stringResource(R.string.format_list),
            onClick = onList
        )
        FormatButton(
            icon = Icons.Outlined.Checklist,
            label = stringResource(R.string.format_checklist),
            onClick = onChecklist
        )
    }
}

@Composable
private fun FormatButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick) {
        Icon(
            imageVector = icon,
            contentDescription = label
        )
    }
}

@Composable
private fun EditorTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    textStyle: TextStyle,
    modifier: Modifier = Modifier
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        textStyle = textStyle.copy(color = MaterialTheme.colorScheme.onBackground),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { innerTextField ->
            Box {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = textStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
                innerTextField()
            }
        }
    )
}

@Composable
private fun EditorContentField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    placeholder: String,
    textStyle: TextStyle,
    visualTransformation: VisualTransformation,
    modifier: Modifier = Modifier
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        textStyle = textStyle.copy(color = MaterialTheme.colorScheme.onBackground),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        visualTransformation = visualTransformation,
        decorationBox = { innerTextField ->
            Box {
                if (value.text.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = textStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
                innerTextField()
            }
        }
    )
}

@Composable
private fun ShareNoteDialog(
    state: ShareUiState,
    onShare: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    val success = state.successMessage != null

    AlertDialog(
        onDismissRequest = { if (!state.isSharing) onDismiss() },
        title = { Text(stringResource(R.string.share_dialog_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.share_dialog_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.share_email_hint)) },
                    singleLine = true,
                    enabled = !state.isSharing && !success,
                    isError = state.errorMessage != null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (!state.isSharing && !success) onShare(email)
                        }
                    )
                )
                if (state.errorMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = state.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (state.successMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = state.successMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            if (success) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.share_done))
                }
            } else {
                TextButton(
                    onClick = { onShare(email) },
                    enabled = !state.isSharing
                ) {
                    if (state.isSharing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Text(stringResource(R.string.share_action))
                    }
                }
            }
        },
        dismissButton = {
            if (!success) {
                TextButton(onClick = onDismiss, enabled = !state.isSharing) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    )
}

@Composable
private fun DeleteNoteDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_note_title)) },
        text = { Text(stringResource(R.string.delete_note_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(R.string.delete),
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
