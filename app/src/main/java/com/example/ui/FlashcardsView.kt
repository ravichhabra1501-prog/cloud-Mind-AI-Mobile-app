package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FlashcardDeckState
import com.example.data.FlashcardFocus
import com.example.data.FlashcardGenState
import com.example.data.FlashcardItem
import com.example.data.RecallRating
import com.example.data.SyllabusDoc
import com.example.ui.theme.MonoFontFamily

val starterAwsAgenticFlashcards: List<FlashcardItem> = listOf(
    FlashcardItem(
        id = "starter_1",
        frontQuestion = "How does Amazon S3 trigger AWS Lambda without polling servers?",
        backAnswer = "S3 Bucket Event Notifications push an event payload (e.g. s3:ObjectCreated:*) directly to the Lambda ARN whenever a file arrives, running compute only on demand.",
        hint = "Think push-based notifications tied to object creation events.",
        category = "AWS S3",
        mnemonic = "Upload fires event → Lambda wakes only when needed.",
        difficulty = "Foundations"
    ),
    FlashcardItem(
        id = "starter_2",
        frontQuestion = "What is the core loop of an Agentic AI ReAct architecture?",
        backAnswer = "The agent alternates between Reasoning (planning the next step), Acting (calling an external tool with structured arguments), and Observing tool outputs until it has enough evidence to answer.",
        hint = "It combines two words: Reason + Act.",
        category = "Agentic AI",
        mnemonic = "Think → Call Tool → Observe → Repeat (with a step cap!).",
        difficulty = "Intermediate"
    ),
    FlashcardItem(
        id = "starter_3",
        frontQuestion = "Why do RAG pipelines use 10–15% chunk overlap when splitting documents?",
        backAnswer = "Overlap keeps sentences, definitions, or table rows that cross chunk boundaries intact inside at least one vector embedding, preventing missing context during semantic search.",
        hint = "Consider what happens to a definition cut in half at token 500.",
        category = "RAG Vectors",
        mnemonic = "Overlap bridges the gap so context never snaps.",
        difficulty = "Intermediate"
    ),
    FlashcardItem(
        id = "starter_4",
        frontQuestion = "Why attach a Dead-Letter Queue (DLQ) to an Amazon SQS queue?",
        backAnswer = "After a message fails processing past its maxReceiveCount, SQS routes it to the DLQ so poison payloads stop blocking healthy jobs and engineers can inspect and replay failures safely.",
        hint = "What happens when one bad message crashes Lambda every retry?",
        category = "AWS SQS",
        mnemonic = "Bad message? Move it aside to the DLQ so the line keeps moving.",
        difficulty = "Intermediate"
    ),
    FlashcardItem(
        id = "starter_5",
        frontQuestion = "Why should Agentic AI tool loops enforce a strict max iteration cap?",
        backAnswer = "An uncapped agent can enter infinite retry or search loops, causing runaway latency, exhausted rate limits, and unpredictable token bills. Capping loops (e.g. 3–5 steps) ensures graceful termination.",
        hint = "Think about cost, latency, and stuck reasoning loops.",
        category = "Agent Guardrails",
        mnemonic = "Cap the loop before the loop caps your budget.",
        difficulty = "Intermediate"
    ),
    FlashcardItem(
        id = "starter_6",
        frontQuestion = "How do Partition Keys (PK) and Sort Keys (SK) speed up DynamoDB dashboard reads?",
        backAnswer = "Partitioning by userId isolates a user's items on one logical key space, while sorting by timestamp lets a single Query fetch chronological activity without scanning the entire table.",
        hint = "Think single-query lookup vs full table scan.",
        category = "DynamoDB",
        mnemonic = "PK picks the drawer; SK orders the folders inside.",
        difficulty = "Intermediate"
    ),
    FlashcardItem(
        id = "starter_7",
        frontQuestion = "What is the key difference between AWS EventBridge and Amazon SNS?",
        backAnswer = "EventBridge routes events by rules and runs scheduled crons (cron/rate expressions), while SNS specializes in high-throughput pub/sub fan-out delivery to email, SMS, SQS, or mobile push.",
        hint = "One schedules & filters; the other broadcasts to subscribers.",
        category = "EventBridge & SNS",
        mnemonic = "EventBridge decides WHEN; SNS broadcasts to WHOM.",
        difficulty = "Foundations"
    ),
    FlashcardItem(
        id = "starter_8",
        frontQuestion = "Why pair a fast minimal-thinking model with a deeper fallback model in production?",
        backAnswer = "Minimal thinking slashes Time-to-First-Token for snappy mobile UX, while automatic split-timeout failover to a second model absorbs transient 429/503 spikes without failing the user request.",
        hint = "Balance perceived speed with resilience against rate limits.",
        category = "AI Latency",
        mnemonic = "Fast by default, resilient on failover.",
        difficulty = "Advanced"
    )
)

@Composable
fun FlashcardTeaserCard(
    masteredCount: Int,
    totalCount: Int,
    onOpenFlashcards: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenFlashcards() }
            .testTag("dashboard_flashcard_teaser")
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Style,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.flashcards_teaser_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (totalCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = "$masteredCount/$totalCount",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.flashcards_teaser_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = stringResource(R.string.mode_flashcards),
                tint = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@Composable
fun FlashcardReviewSection(
    activeSyllabus: SyllabusDoc?,
    deckState: FlashcardDeckState,
    genState: FlashcardGenState,
    onFlipCard: () -> Unit,
    onToggleHint: () -> Unit,
    onRateCard: (RecallRating) -> Unit,
    onShuffleDeck: () -> Unit,
    onRestartDeck: () -> Unit,
    onGenerateDeck: (FlashcardFocus, Int, QuizDifficulty) -> Unit,
    onResetGenState: () -> Unit,
    onAskTutorAboutCard: (String) -> Unit
) {
    var showGenSheet by remember { mutableStateOf(false) }

    LaunchedEffect(genState) {
        if (genState is FlashcardGenState.Ready) {
            showGenSheet = false
            onResetGenState()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Deck header + New AI Deck / Shuffle controls
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (deckState.isAiGenerated) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = stringResource(
                                        if (deckState.isAiGenerated) R.string.flashcard_ai_badge
                                        else R.string.flashcard_starter_badge
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (deckState.isAiGenerated) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = deckState.difficultyLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = deckState.deckTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onShuffleDeck,
                        enabled = !deckState.completed,
                        modifier = Modifier.testTag("flashcard_shuffle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = stringResource(R.string.flashcard_shuffle),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Active Recall Progress Bar + Compact Stats
                val resolvedCount = (deckState.totalCards - deckState.remainingCount).coerceAtLeast(0)
                val progress = if (deckState.totalCards > 0) {
                    resolvedCount.toFloat() / deckState.totalCards.toFloat()
                } else 0f

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${deckState.remainingCount} left • ${deckState.masteredIds.size} mastered • ${deckState.reviewedCount} reviews",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FilledTonalButton(
                    onClick = {
                        onResetGenState()
                        showGenSheet = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_generate_flashcards_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.flashcard_generate_ai))
                }
            }
        }

        if (deckState.completed) {
            FlashcardSessionCompleteCard(
                deckState = deckState,
                onReviewAgain = onRestartDeck,
                onGenerateNew = {
                    onResetGenState()
                    showGenSheet = true
                }
            )
        } else {
            val currentCard = deckState.currentCard
            if (currentCard != null) {
                FlippableFlashcard(
                    card = currentCard,
                    isFlipped = deckState.isFlipped,
                    showHint = deckState.showHint,
                    onFlip = onFlipCard,
                    onToggleHint = onToggleHint
                )

                // Active Recall Rating Buttons
                AnimatedVisibility(visible = deckState.isFlipped) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RecallRatingButton(
                            label = stringResource(R.string.flashcard_again),
                            subLabel = stringResource(R.string.flashcard_again_sub),
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            onClick = { onRateCard(RecallRating.AGAIN) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("flashcard_rate_again")
                        )
                        RecallRatingButton(
                            label = stringResource(R.string.flashcard_good),
                            subLabel = stringResource(R.string.flashcard_good_sub),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = { onRateCard(RecallRating.GOOD) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("flashcard_rate_good")
                        )
                        RecallRatingButton(
                            label = stringResource(R.string.flashcard_easy),
                            subLabel = stringResource(R.string.flashcard_easy_sub),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            onClick = { onRateCard(RecallRating.EASY) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("flashcard_rate_easy")
                        )
                    }
                }

                if (!deckState.isFlipped) {
                    Button(
                        onClick = onFlipCard,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("flashcard_reveal_button")
                    ) {
                        Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.flashcard_tap_to_reveal))
                    }
                }

                OutlinedButton(
                    onClick = {
                        onAskTutorAboutCard(
                            "In '${currentCard.category}', explain this concept more deeply with a concrete production example:\nQ: ${currentCard.frontQuestion}\nA: ${currentCard.backAnswer}"
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("flashcard_deep_dive_button")
                ) {
                    Icon(Icons.Rounded.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("${stringResource(R.string.flashcard_ask_tutor)} with Fast AI")
                }
            }
        }
    }

    if (showGenSheet) {
        GenerateFlashcardsSheet(
            activeSyllabus = activeSyllabus,
            genState = genState,
            onGenerate = onGenerateDeck,
            onDismiss = {
                showGenSheet = false
                onResetGenState()
            }
        )
    }
}

@Composable
private fun FlippableFlashcard(
    card: FlashcardItem,
    isFlipped: Boolean,
    showHint: Boolean,
    onFlip: () -> Unit,
    onToggleHint: () -> Unit
) {
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "flashcardFlip"
    )
    val density = LocalDensity.current.density

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 270.dp)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
            }
            .clickable { onFlip() }
            .testTag("flashcard_card_surface")
    ) {
        if (rotation <= 90f) {
            // Front Face (Question)
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 270.dp)
                    .border(
                        1.5.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                        MaterialTheme.shapes.extraLarge
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = card.category,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = "QUESTION",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(22.dp))

                    Text(
                        text = card.frontQuestion,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Start
                    )

                    Spacer(Modifier.height(18.dp))

                    if (card.hint.isNotBlank()) {
                        AnimatedVisibility(visible = showHint) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lightbulb,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = card.hint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = onToggleHint,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("flashcard_hint_toggle")
                            ) {
                                Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    stringResource(
                                        if (showHint) R.string.flashcard_hide_hint
                                        else R.string.flashcard_show_hint
                                    )
                                )
                            }
                            Text(
                                text = stringResource(R.string.flashcard_tap_to_reveal),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.flashcard_tap_to_reveal),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }
            }
        } else {
            // Back Face (Answer + Memory Hook), counter-rotated so text reads left-to-right
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 270.dp)
                    .graphicsLayer { rotationY = 180f }
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                                MaterialTheme.colorScheme.surface
                            )
                        ),
                        shape = MaterialTheme.shapes.extraLarge
                    )
                    .border(
                        1.5.dp,
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f),
                        MaterialTheme.shapes.extraLarge
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = card.category,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = "ANSWER",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    Text(
                        text = card.backAnswer,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (card.mnemonic.isNotBlank()) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TipsAndUpdates,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(16.dp)
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.flashcard_mnemonic_label),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = card.mnemonic,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.flashcard_tap_to_front),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }
    }
}

@Composable
private fun RecallRatingButton(
    label: String,
    subLabel: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        modifier = modifier
            .height(58.dp)
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = contentColor
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun FlashcardSessionCompleteCard(
    deckState: FlashcardDeckState,
    onReviewAgain: () -> Unit,
    onGenerateNew: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f), MaterialTheme.shapes.extraLarge)
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = stringResource(R.string.flashcard_deck_complete),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatChipBox("Mastered", "${deckState.easyCount}", MaterialTheme.colorScheme.secondaryContainer, Modifier.weight(1f))
                StatChipBox("Good", "${deckState.goodCount}", MaterialTheme.colorScheme.primaryContainer, Modifier.weight(1f))
                StatChipBox("Again", "${deckState.againCount}", MaterialTheme.colorScheme.errorContainer, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onReviewAgain,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("flashcard_review_again_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.flashcard_review_again))
                }
                Button(
                    onClick = onGenerateNew,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("flashcard_new_deck_button")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.flashcard_generate_ai))
                }
            }
        }
    }
}

@Composable
private fun StatChipBox(
    label: String,
    value: String,
    bgColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = bgColor.copy(alpha = 0.7f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun GenerateFlashcardsSheet(
    activeSyllabus: SyllabusDoc?,
    genState: FlashcardGenState,
    onGenerate: (FlashcardFocus, Int, QuizDifficulty) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedFocus by remember { mutableStateOf(FlashcardFocus.BOTH) }
    var selectedDifficulty by remember { mutableStateOf(QuizDifficulty.INTERMEDIATE) }
    var selectedCount by remember { mutableIntStateOf(8) }
    val isGenerating = genState is FlashcardGenState.Generating

    ModalBottomSheet(
        onDismissRequest = { if (!isGenerating) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Style,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.flashcard_generate_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = stringResource(R.string.flashcard_generate_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.flashcard_focus_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FlashcardFocus.entries.forEach { focus ->
                        val enabled = !isGenerating && (focus != FlashcardFocus.SYLLABUS || activeSyllabus != null)
                        FilterChip(
                            selected = selectedFocus == focus,
                            onClick = { selectedFocus = focus },
                            enabled = enabled,
                            label = { Text(focus.label) },
                            modifier = Modifier.testTag("flashcard_focus_${focus.name.lowercase()}")
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.difficulty_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuizDifficulty.entries.forEach { diff ->
                        FilterChip(
                            selected = selectedDifficulty == diff,
                            onClick = { selectedDifficulty = diff },
                            enabled = !isGenerating,
                            label = { Text(diff.label) },
                            modifier = Modifier.testTag("flashcard_diff_${diff.name.lowercase()}")
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.flashcard_card_count_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 8, 12).forEach { count ->
                        FilterChip(
                            selected = selectedCount == count,
                            onClick = { selectedCount = count },
                            enabled = !isGenerating,
                            label = { Text("$count cards") },
                            modifier = Modifier.testTag("flashcard_count_$count")
                        )
                    }
                }
            }

            if (genState is FlashcardGenState.Error) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = genState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = { onGenerate(selectedFocus, selectedCount, selectedDifficulty) },
                enabled = !isGenerating,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_generate_flashcards_button")
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.flashcard_generating))
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.generate_quiz_cta),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}
