package com.example.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ReferenceNotesState
import com.example.data.SessionDoc
import com.example.data.SyllabusDoc
import com.example.data.UiState
import com.example.data.UploadState
import com.example.data.extractDebugTokenFromMessage
import com.example.data.formatTimestamp

@Composable
fun SyllabusScreen(
    dashboardState: UiState<DashboardSummary>,
    uploadState: UploadState,
    moduleQuizGenState: ModuleQuizGenState,
    referenceNotesState: ReferenceNotesState,
    cachedNoteSessionIds: Set<String>,
    onUploadUri: (Uri) -> Unit,
    onDismissUploadState: () -> Unit,
    onSelectSyllabus: (String) -> Unit,
    onToggleSession: (SessionDoc) -> Unit,
    onResetProgress: (List<SessionDoc>) -> Unit,
    onDeleteSyllabus: (SyllabusDoc, List<SyllabusDoc>) -> Unit,
    onGenerateModuleQuiz: (SyllabusDoc, SessionDoc, Int, QuizDifficulty) -> Unit,
    onResetModuleQuizGenState: () -> Unit,
    onOpenReferenceNotes: (SyllabusDoc, SessionDoc, Boolean) -> Unit,
    onDismissReferenceNotes: () -> Unit,
    onAskAiAboutTopic: (String) -> Unit,
    onRetry: () -> Unit
) {
    // Zero-permission Android Storage Access Framework document picker
    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onUploadUri(uri)
        }
    }

    var showResetDialog by remember { mutableStateOf(false) }
    var syllabusToDelete by remember { mutableStateOf<SyllabusDoc?>(null) }
    var sessionForQuiz by remember { mutableStateOf<SessionDoc?>(null) }
    var sessionForNotes by remember { mutableStateOf<SessionDoc?>(null) }

    when (dashboardState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> ErrorBannerScreen(dashboardState.message, onRetry)
        is UiState.Success -> {
            val summary = dashboardState.data
            val activeSyllabus = summary.activeSyllabus
            val groupedWeeks = remember(summary.activeSessions) {
                summary.activeSessions.groupBy { it.weekNumber.toInt() }.toSortedMap()
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("syllabus_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Text(
                        text = stringResource(R.string.syllabus_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                // Upload Your Own Syllabus Card
                item {
                    UploadSyllabusCard(
                        uploadState = uploadState,
                        onPickFile = {
                            documentPickerLauncher.launch(
                                arrayOf(
                                    "application/pdf",
                                    "text/plain",
                                    "text/markdown",
                                    "text/*"
                                )
                            )
                        },
                        onDismissStatus = onDismissUploadState
                    )
                }

                // Syllabus Switcher
                if (summary.allSyllabi.isNotEmpty()) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(summary.allSyllabi, key = { it.id }) { syl ->
                                FilterChip(
                                    selected = syl.id == activeSyllabus?.id,
                                    onClick = { onSelectSyllabus(syl.id) },
                                    label = {
                                        Text(
                                            text = syl.title,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("syllabus_chip_${syl.id}")
                                )
                            }
                        }
                    }
                }

                // Active Syllabus Overview & Actions
                if (activeSyllabus != null) {
                    item {
                        ActiveSyllabusHeaderCard(
                            syllabus = activeSyllabus,
                            completedCount = summary.activeCompletedCount,
                            totalCount = summary.activeTotalCount,
                            canDelete = summary.allSyllabi.size > 1,
                            onResetClick = { showResetDialog = true },
                            onDeleteClick = { syllabusToDelete = activeSyllabus }
                        )
                    }
                }

                // Expandable Weekly Modules & Sessions
                groupedWeeks.forEach { (weekNum, sessions) ->
                    item(key = "week_${activeSyllabus?.id}_$weekNum") {
                        WeekSessionsCard(
                            weekNumber = weekNum,
                            theme = sessions.firstOrNull()?.weekTheme ?: "Week $weekNum",
                            description = sessions.firstOrNull()?.weekDescription ?: "",
                            sessions = sessions,
                            cachedNoteSessionIds = cachedNoteSessionIds,
                            onToggleSession = onToggleSession,
                            onNotesClick = { session ->
                                if (activeSyllabus != null) {
                                    sessionForNotes = session
                                    onOpenReferenceNotes(activeSyllabus, session, false)
                                }
                            },
                            onPracticeQuizClick = { session ->
                                onResetModuleQuizGenState()
                                sessionForQuiz = session
                            }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }

            if (showResetDialog) {
                AlertDialog(
                    onDismissRequest = { showResetDialog = false },
                    title = { Text(stringResource(R.string.reset_confirm_title)) },
                    text = { Text(stringResource(R.string.reset_confirm_body)) },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showResetDialog = false
                                onResetProgress(summary.activeSessions)
                            },
                            modifier = Modifier.testTag("confirm_reset_button")
                        ) { Text(stringResource(R.string.reset)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showResetDialog = false }) {
                            Text(stringResource(R.string.cancel))
                        }
                    }
                )
            }

            val pendingDelete = syllabusToDelete
            if (pendingDelete != null) {
                AlertDialog(
                    onDismissRequest = { syllabusToDelete = null },
                    title = { Text(stringResource(R.string.delete_syllabus_confirm_title)) },
                    text = { Text(stringResource(R.string.delete_syllabus_confirm_body)) },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                syllabusToDelete = null
                                onDeleteSyllabus(pendingDelete, summary.allSyllabi)
                            },
                            modifier = Modifier.testTag("confirm_delete_syllabus_button")
                        ) {
                            Text(
                                text = stringResource(R.string.delete),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { syllabusToDelete = null }) {
                            Text(stringResource(R.string.cancel))
                        }
                    }
                )
            }

            val quizSession = sessionForQuiz
            if (quizSession != null && activeSyllabus != null) {
                ModuleQuizConfigSheet(
                    session = quizSession,
                    genState = moduleQuizGenState,
                    onGenerate = { count, diff ->
                        onGenerateModuleQuiz(activeSyllabus, quizSession, count, diff)
                    },
                    onDismiss = {
                        sessionForQuiz = null
                        onResetModuleQuizGenState()
                    }
                )
            }

            val notesSession = sessionForNotes
            if (notesSession != null && activeSyllabus != null && referenceNotesState !is ReferenceNotesState.Idle) {
                ReferenceNotesSheet(
                    state = referenceNotesState,
                    onRegenerate = { onOpenReferenceNotes(activeSyllabus, notesSession, true) },
                    onRetry = { onOpenReferenceNotes(activeSyllabus, notesSession, true) },
                    onAskAi = { prompt ->
                        onDismissReferenceNotes()
                        sessionForNotes = null
                        onAskAiAboutTopic(prompt)
                    },
                    onOpenPracticeQuiz = {
                        onDismissReferenceNotes()
                        sessionForNotes = null
                        onResetModuleQuizGenState()
                        sessionForQuiz = notesSession
                    },
                    onDismiss = {
                        onDismissReferenceNotes()
                        sessionForNotes = null
                    }
                )
            }
        }
    }
}

@Composable
private fun UploadSyllabusCard(
    uploadState: UploadState,
    onPickFile: () -> Unit,
    onDismissStatus: () -> Unit
) {
    val isBusy = uploadState is UploadState.Reading ||
        uploadState is UploadState.Analyzing ||
        uploadState is UploadState.Saving

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), MaterialTheme.shapes.extraLarge)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.upload_card_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.upload_card_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when (uploadState) {
                is UploadState.Reading -> StatusRow(stringResource(R.string.upload_reading))
                is UploadState.Analyzing -> StatusRow(stringResource(R.string.upload_analyzing))
                is UploadState.Saving -> StatusRow(stringResource(R.string.upload_saving))
                is UploadState.Success -> {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "${stringResource(R.string.upload_success)} (${uploadState.syllabusTitle})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onDismissStatus) {
                                Text(stringResource(R.string.dismiss))
                            }
                        }
                    }
                }
                is UploadState.Error -> {
                    val clipboard = LocalClipboardManager.current
                    var copied by remember(uploadState.message) { mutableStateOf(false) }
                    val debugToken = remember(uploadState.message) {
                        extractDebugTokenFromMessage(uploadState.message)
                    }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = uploadState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(debugToken ?: uploadState.message))
                                        copied = true
                                    },
                                    modifier = Modifier.testTag("upload_error_copy_button")
                                ) {
                                    Icon(
                                        imageVector = if (copied) Icons.Rounded.CheckCircle else Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = when {
                                            copied -> stringResource(R.string.copied_to_clipboard)
                                            debugToken != null -> stringResource(R.string.copy_debug_token)
                                            else -> stringResource(R.string.copy_error_details)
                                        }
                                    )
                                }
                                TextButton(onClick = onDismissStatus) {
                                    Text(stringResource(R.string.dismiss))
                                }
                            }
                        }
                    }
                }
                is UploadState.Idle -> Unit
            }

            Button(
                onClick = onPickFile,
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("upload_syllabus_file_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.choose_file_button))
            }
        }
    }
}

@Composable
private fun StatusRow(label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ActiveSyllabusHeaderCard(
    syllabus: SyllabusDoc,
    completedCount: Int,
    totalCount: Int,
    canDelete: Boolean,
    onResetClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val progress = if (totalCount > 0) completedCount.toFloat() / totalCount.toFloat() else 0f
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = if (syllabus.sourceType == "DEFAULT") {
                            stringResource(R.string.default_syllabus_badge)
                        } else {
                            stringResource(R.string.uploaded_syllabus_badge)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = formatTimestamp(syllabus.uploadedAt ?: syllabus.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = syllabus.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = syllabus.fileName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
            )

            Text(
                text = "$completedCount / $totalCount sessions completed • ${syllabus.weekCount} weeks • ${syllabus.quizQuestionCount} quiz questions",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (syllabus.analysisSummary.isNotBlank()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp)
                    )
                    Text(
                        text = syllabus.analysisSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.reference_notes_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onResetClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("reset_progress_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.reset_progress))
                }
                if (canDelete) {
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.testTag("delete_syllabus_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.delete_syllabus),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekSessionsCard(
    weekNumber: Int,
    theme: String,
    description: String,
    sessions: List<SessionDoc>,
    cachedNoteSessionIds: Set<String>,
    onToggleSession: (SessionDoc) -> Unit,
    onNotesClick: (SessionDoc) -> Unit,
    onPracticeQuizClick: (SessionDoc) -> Unit
) {
    var expanded by remember(weekNumber) { mutableStateOf(weekNumber <= 2) }
    val done = sessions.count { it.completed }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (done == sessions.size && sessions.isNotEmpty())
                                MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.primaryContainer
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "W$weekNumber",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (done == sessions.size && sessions.isNotEmpty())
                            MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = theme,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$done / ${sessions.size} completed",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (description.isNotBlank()) {
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    sessions.forEach { session ->
                        SessionRowCard(
                            session = session,
                            hasCachedNotes = session.id in cachedNoteSessionIds,
                            onToggle = { onToggleSession(session) },
                            onNotesClick = { onNotesClick(session) },
                            onPracticeQuizClick = { onPracticeQuizClick(session) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionRowCard(
    session: SessionDoc,
    hasCachedNotes: Boolean,
    onToggle: () -> Unit,
    onNotesClick: () -> Unit,
    onPracticeQuizClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (session.completed) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .testTag("session_card_${session.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Checkbox(
                checked = session.completed,
                onCheckedChange = { onToggle() },
                modifier = Modifier.testTag("session_checkbox_${session.id}")
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 6.dp, end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = session.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        textDecoration = if (session.completed) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (session.completed && session.completedAt != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Completed ${formatTimestamp(session.completedAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                if (session.summary.isNotBlank()) {
                    Text(
                        text = session.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (session.labTitle.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Science,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${session.labTitle}: ${session.labSummary}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (session.keyPoints.isNotEmpty()) {
                    Column(
                        modifier = Modifier.padding(top = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        session.keyPoints.forEach { kp ->
                            Text(
                                text = "• $kp",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (hasCachedNotes) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = stringResource(R.string.reference_notes_ready_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onNotesClick,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_notes_${session.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MenuBook,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.reference_notes_cta),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onPracticeQuizClick,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("generate_module_quiz_${session.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.practice_module_quiz),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
