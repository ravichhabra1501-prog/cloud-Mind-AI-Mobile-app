package com.example.ui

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FlashcardDeckState
import com.example.data.FlashcardFocus
import com.example.data.FlashcardGenState
import com.example.data.QuizAttemptDoc
import com.example.data.QuizQuestionDoc
import com.example.data.RecallRating
import com.example.data.SessionDoc
import com.example.data.SyllabusDoc
import com.example.data.formatDuration
import com.example.data.formatTimestamp
import com.example.ui.theme.MonoFontFamily

@Composable
fun QuizScreen(
    activeSyllabus: SyllabusDoc?,
    sessions: List<SessionDoc>,
    questions: List<QuizQuestionDoc>,
    attempts: List<QuizAttemptDoc>,
    quizState: QuizSessionState,
    moduleQuizGenState: ModuleQuizGenState,
    showFlashcardsInitially: Boolean,
    flashcardDeckState: FlashcardDeckState,
    flashcardGenState: FlashcardGenState,
    onModeChanged: (Boolean) -> Unit,
    onStartQuizIfNeeded: (String, List<QuizQuestionDoc>) -> Unit,
    onRestartFullQuiz: (String, List<QuizQuestionDoc>) -> Unit,
    onRetakeCurrentQuiz: () -> Unit,
    onGenerateModuleQuiz: (SyllabusDoc, SessionDoc, Int, QuizDifficulty) -> Unit,
    onResetModuleQuizGenState: () -> Unit,
    onSelectOption: (Int) -> Unit,
    onAdvance: (String) -> Unit,
    onFlipFlashcard: () -> Unit,
    onToggleFlashcardHint: () -> Unit,
    onRateFlashcard: (RecallRating) -> Unit,
    onShuffleFlashcards: () -> Unit,
    onRestartFlashcards: () -> Unit,
    onGenerateFlashcardDeck: (FlashcardFocus, Int, QuizDifficulty) -> Unit,
    onResetFlashcardGenState: () -> Unit,
    onAskTutorAboutCard: (String) -> Unit
) {
    var showModulePicker by remember { mutableStateOf(false) }
    var selectedSessionForQuiz by remember { mutableStateOf<SessionDoc?>(null) }
    val showingFlashcards = showFlashcardsInitially

    LaunchedEffect(activeSyllabus?.id, questions.size) {
        val sylId = activeSyllabus?.id ?: return@LaunchedEffect
        if (questions.isNotEmpty()) {
            onStartQuizIfNeeded(sylId, questions)
        }
    }

    LaunchedEffect(moduleQuizGenState) {
        if (moduleQuizGenState is ModuleQuizGenState.Ready) {
            selectedSessionForQuiz = null
            onResetModuleQuizGenState()
        }
    }

    val displayedQuestions = quizState.questions.ifEmpty { questions }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("quiz_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            if (showingFlashcards) R.string.flashcards_title else R.string.quiz_title
                        ),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = activeSyllabus?.title ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!showingFlashcards && displayedQuestions.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = formatDuration(quizState.elapsedSeconds.toLong()),
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.testTag("quiz_timer_text")
                            )
                        }
                    }
                }
            }
        }

        // Quiz | Flashcards Mode Switcher
        item {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val modes = listOf(
                        false to stringResource(R.string.mode_quiz),
                        true to stringResource(R.string.mode_flashcards)
                    )
                    modes.forEach { (isFlashcardsMode, label) ->
                        val active = showingFlashcards == isFlashcardsMode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.surface else Color.Transparent
                                )
                                .clickable { onModeChanged(isFlashcardsMode) }
                                .testTag(if (isFlashcardsMode) "mode_tab_flashcards" else "mode_tab_quiz"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (showingFlashcards) {
            item {
                FlashcardReviewSection(
                    activeSyllabus = activeSyllabus,
                    deckState = flashcardDeckState,
                    genState = flashcardGenState,
                    onFlipCard = onFlipFlashcard,
                    onToggleHint = onToggleFlashcardHint,
                    onRateCard = onRateFlashcard,
                    onShuffleDeck = onShuffleFlashcards,
                    onRestartDeck = onRestartFlashcards,
                    onGenerateDeck = onGenerateFlashcardDeck,
                    onResetGenState = onResetFlashcardGenState,
                    onAskTutorAboutCard = onAskTutorAboutCard
                )
            }
            item { Spacer(modifier = Modifier.height(24.dp)) }
        } else {
        // Dynamic Module Practice Controls
        if (sessions.isNotEmpty() && activeSyllabus != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showModulePicker = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("practice_by_module_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.practice_by_module_cta))
                    }

                    if (quizState.isModulePractice && questions.isNotEmpty()) {
                        FilterChip(
                            selected = false,
                            onClick = { onRestartFullQuiz(activeSyllabus.id, questions) },
                            label = { Text(stringResource(R.string.full_syllabus_quiz_cta)) },
                            modifier = Modifier.testTag("switch_full_syllabus_quiz_chip")
                        )
                    }
                }
            }
        }

        if (quizState.isModulePractice && !quizState.moduleTitle.isNullOrBlank()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${stringResource(R.string.module_practice_badge)}: ${quizState.moduleTitle} (${quizState.difficultyLabel ?: "Intermediate"})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        if (displayedQuestions.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Quiz,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = stringResource(R.string.quiz_empty_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stringResource(R.string.quiz_empty_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else if (quizState.finished) {
            item {
                QuizResultsSummaryCard(
                    quizState = quizState,
                    onRetake = onRetakeCurrentQuiz
                )
            }
        } else {
            val currentQuestion = quizState.questions.getOrNull(quizState.currentIndex)
            if (currentQuestion != null) {
                item {
                    val progress = (quizState.currentIndex + 1).toFloat() / quizState.questions.size.coerceAtLeast(1)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Question ${quizState.currentIndex + 1} of ${quizState.questions.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                    }
                }

                item {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraLarge)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = currentQuestion.question,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            val selected = quizState.selectedOptionIndex
                            val correctIdx = currentQuestion.correctAnswerIndex.toInt()

                            currentQuestion.options.forEachIndexed { idx, option ->
                                val isSelected = selected == idx
                                val isCorrectOption = idx == correctIdx
                                val bgColor = when {
                                    selected == null -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    isCorrectOption -> MaterialTheme.colorScheme.secondaryContainer
                                    isSelected -> MaterialTheme.colorScheme.errorContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                }
                                val borderColor = when {
                                    selected != null && isCorrectOption -> MaterialTheme.colorScheme.secondary
                                    selected != null && isSelected -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(MaterialTheme.shapes.medium)
                                        .background(bgColor)
                                        .border(1.dp, borderColor, MaterialTheme.shapes.medium)
                                        .clickable(enabled = selected == null) { onSelectOption(idx) }
                                        .padding(horizontal = 14.dp, vertical = 14.dp)
                                        .testTag("quiz_option_$idx"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "${('A' + idx)}.",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = option,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selected != null && isCorrectOption) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    } else if (selected != null && isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Cancel,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }

                            if (selected != null) {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = currentQuestion.explanation,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }

                                Button(
                                    onClick = { onAdvance(activeSyllabus?.title ?: "Course Quiz") },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("quiz_next_button")
                                ) {
                                    Text(
                                        if (quizState.currentIndex + 1 < quizState.questions.size) {
                                            stringResource(R.string.quiz_next)
                                        } else {
                                            stringResource(R.string.quiz_finish)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Past Quiz Attempts History
        if (attempts.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.quiz_history_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(attempts, key = { it.id }) { attempt ->
                QuizAttemptHistoryCard(attempt = attempt)
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showModulePicker && activeSyllabus != null) {
        ModulePickerSheet(
            syllabusTitle = activeSyllabus.title,
            sessions = sessions,
            onPickModule = { picked ->
                showModulePicker = false
                onResetModuleQuizGenState()
                selectedSessionForQuiz = picked
            },
            onDismiss = { showModulePicker = false }
        )
    }

    val pickedSession = selectedSessionForQuiz
    if (pickedSession != null && activeSyllabus != null) {
        ModuleQuizConfigSheet(
            session = pickedSession,
            genState = moduleQuizGenState,
            onGenerate = { count, diff ->
                onGenerateModuleQuiz(activeSyllabus, pickedSession, count, diff)
            },
            onDismiss = {
                selectedSessionForQuiz = null
                onResetModuleQuizGenState()
            }
        )
    }
}

@Composable
private fun QuizResultsSummaryCard(
    quizState: QuizSessionState,
    onRetake: () -> Unit
) {
    val total = quizState.questions.size.coerceAtLeast(1)
    val accuracy = (quizState.score * 100) / total
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f), MaterialTheme.shapes.extraLarge)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.quiz_complete_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricBox(
                    label = stringResource(R.string.score_label),
                    value = "${quizState.score}/$total",
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    label = stringResource(R.string.accuracy_label),
                    value = "$accuracy%",
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    label = stringResource(R.string.time_taken_label),
                    value = formatDuration(quizState.elapsedSeconds.toLong()),
                    modifier = Modifier.weight(1f)
                )
            }

            if (quizState.analyzing) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        text = stringResource(R.string.quiz_analyzing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (quizState.lastAttemptAnalysis.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.analysis_header),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = quizState.lastAttemptAnalysis,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (quizState.lastAttemptKeyPoints.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.key_points_header),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                quizState.lastAttemptKeyPoints.forEach { pt ->
                    Text(
                        text = "• $pt",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = onRetake,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("quiz_retake_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.quiz_retake))
            }
        }
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QuizAttemptHistoryCard(attempt: QuizAttemptDoc) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = attempt.syllabusTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "${attempt.score}/${attempt.totalQuestions} (${attempt.accuracyPercent}%)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = formatDuration(attempt.durationSeconds),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = formatTimestamp(attempt.takenAt ?: attempt.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (attempt.analysisSummary.isNotBlank()) {
                Text(
                    text = attempt.analysisSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (attempt.keyPoints.isNotEmpty()) {
                attempt.keyPoints.take(3).forEach { kp ->
                    Text(
                        text = "• $kp",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
