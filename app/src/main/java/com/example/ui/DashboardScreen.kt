package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActivityKind
import com.example.data.DashboardActivityItem
import com.example.data.QuizAttemptDoc
import com.example.data.SessionDoc
import com.example.data.SyllabusDoc
import com.example.data.UiState
import com.example.data.formatDuration
import com.example.data.formatTimestamp
import com.example.ui.theme.MonoFontFamily

@Composable
fun DashboardScreen(
    state: UiState<DashboardSummary>,
    userName: String,
    onSelectSyllabus: (String) -> Unit,
    onNavigateToUpload: () -> Unit,
    onNavigateToQuiz: () -> Unit,
    onNavigateToFlashcards: () -> Unit,
    onNavigateToTutor: () -> Unit,
    onAskAiAboutNode: (String) -> Unit,
    flashcardMasteredCount: Int,
    flashcardTotalCount: Int,
    onUpdateStudyGoals: (dailyGoalActions: Int, weeklyGoalSessions: Int, milestoneTargetSessions: Int) -> Unit,
    onRetry: () -> Unit
) {
    var selectedSection by remember { mutableIntStateOf(0) }
    var showGoalsSheet by remember { mutableStateOf(false) }
    val sections = listOf(
        stringResource(R.string.tab_overview),
        stringResource(R.string.tab_blueprints),
        stringResource(R.string.tab_insights),
        stringResource(R.string.tab_timeline)
    )

    when (state) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        is UiState.Error -> ErrorBannerScreen(message = state.message, onRetry = onRetry)
        is UiState.Success -> {
            val summary = state.data
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("dashboard_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Column {
                        Text(
                            text = "Hey, ${userName.substringBefore(' ').ifBlank { "Learner" }}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.dashboard_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                // Gradient Hero Mastery Banner + Dual Ring Gauge
                item {
                    HeroMasteryBanner(
                        summary = summary,
                        onNavigateToUpload = onNavigateToUpload,
                        onNavigateToQuiz = onNavigateToQuiz,
                        onNavigateToTutor = onNavigateToTutor
                    )
                }

                // Segmented Section Switcher (Overview | Insights | Timeline)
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
                            sections.forEachIndexed { idx, label ->
                                val active = selectedSection == idx
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (active) MaterialTheme.colorScheme.surface
                                            else Color.Transparent
                                        )
                                        .clickable { selectedSection = idx }
                                        .testTag("dashboard_section_$idx"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (active) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                when (selectedSection) {
                    0 -> {
                        // Daily Study Streak & Learning Goal Milestone Counter
                        item {
                            StreakAndGoalDashboardCard(
                                summary = summary.streakGoalSummary,
                                onOpenGoalsSheet = { showGoalsSheet = true }
                            )
                        }

                        // KPI Strip
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                item {
                                    MetricPillCard(
                                        icon = Icons.Rounded.CheckCircle,
                                        label = stringResource(R.string.sessions_completed_label),
                                        value = "${summary.overallCompletedCount}/${summary.overallTotalCount}",
                                        accent = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                item {
                                    MetricPillCard(
                                        icon = Icons.Rounded.TrendingUp,
                                        label = stringResource(R.string.best_quiz_score_label),
                                        value = if (summary.quizAttempts.isEmpty()) "—" else "${summary.bestAccuracyPercent}%",
                                        accent = MaterialTheme.colorScheme.primary
                                    )
                                }
                                item {
                                    MetricPillCard(
                                        icon = Icons.Rounded.Timer,
                                        label = stringResource(R.string.last_quiz_time_label),
                                        value = if (summary.latestQuizAttempt == null) "—"
                                        else formatDuration(summary.latestQuizAttempt.durationSeconds),
                                        accent = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                                item {
                                    MetricPillCard(
                                        icon = Icons.Rounded.LibraryBooks,
                                        label = stringResource(R.string.syllabi_count_label),
                                        value = "${summary.allSyllabi.size}",
                                        accent = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        // Teaser to open interactive AI & AWS Blueprints
                        item {
                            BlueprintTeaserCard(onExploreClick = { selectedSection = 1 })
                        }

                        // Teaser to open AI Active-Recall Flashcards
                        item {
                            FlashcardTeaserCard(
                                masteredCount = flashcardMasteredCount,
                                totalCount = flashcardTotalCount,
                                onOpenFlashcards = onNavigateToFlashcards
                            )
                        }

                        // Quiz Trend Chart
                        item { QuizTrendCard(attempts = summary.quizAttempts) }

                        // All Syllabi Progress Breakdown
                        item {
                            AllSyllabiProgressCard(
                                syllabi = summary.allSyllabi,
                                allSessions = summary.allSessions,
                                activeId = summary.activeSyllabus?.id,
                                onSelectSyllabus = onSelectSyllabus
                            )
                        }
                    }
                    1 -> {
                        item {
                            ArchitectureBlueprintExplorer(
                                onAskAiAboutNode = onAskAiAboutNode
                            )
                        }
                    }
                    2 -> {
                        if (summary.allSyllabi.size > 1) {
                            item {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(summary.allSyllabi, key = { it.id }) { syl ->
                                        FilterChip(
                                            selected = syl.id == summary.activeSyllabus?.id,
                                            onClick = { onSelectSyllabus(syl.id) },
                                            label = { Text(syl.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                        )
                                    }
                                }
                            }
                        }
                        summary.activeSyllabus?.let { syl ->
                            item {
                                InsightAnalysisCard(
                                    title = stringResource(R.string.syllabus_analysis_title),
                                    badge = syl.title,
                                    timestamp = formatTimestamp(syl.uploadedAt ?: syl.createdAt),
                                    analysis = syl.analysisSummary,
                                    keyPoints = syl.keyPoints,
                                    accent = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        summary.latestQuizAttempt?.let { att ->
                            item {
                                InsightAnalysisCard(
                                    title = stringResource(R.string.latest_quiz_analysis_title),
                                    badge = "${att.score}/${att.totalQuestions} (${att.accuracyPercent}%) • ${formatDuration(att.durationSeconds)}",
                                    timestamp = formatTimestamp(att.takenAt ?: att.createdAt),
                                    analysis = att.analysisSummary,
                                    keyPoints = att.keyPoints,
                                    accent = MaterialTheme.colorScheme.secondary
                                )
                            }
                        } ?: item {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = stringResource(R.string.no_quiz_attempts),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    }
                    else -> {
                        if (summary.activityTimeline.isEmpty()) {
                            item {
                                Surface(
                                    shape = MaterialTheme.shapes.large,
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = stringResource(R.string.no_activity_yet),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(20.dp)
                                    )
                                }
                            }
                        } else {
                            items(summary.activityTimeline, key = { it.id }) { item ->
                                ActivityTimelineCard(item = item)
                            }
                        }
                    }
                }
            }

            if (showGoalsSheet) {
                EditGoalsAndMilestonesSheet(
                    summary = summary.streakGoalSummary,
                    onSaveGoals = onUpdateStudyGoals,
                    onDismiss = { showGoalsSheet = false }
                )
            }
        }
    }
}

@Composable
private fun HeroMasteryBanner(
    summary: DashboardSummary,
    onNavigateToUpload: () -> Unit,
    onNavigateToQuiz: () -> Unit,
    onNavigateToTutor: () -> Unit
) {
    val activeFraction = if (summary.activeTotalCount > 0) {
        summary.activeCompletedCount.toFloat() / summary.activeTotalCount.toFloat()
    } else 0f
    val overallFraction = if (summary.overallTotalCount > 0) {
        summary.overallCompletedCount.toFloat() / summary.overallTotalCount.toFloat()
    } else 0f

    val animActive by animateFloatAsState(activeFraction.coerceIn(0f, 1f), tween(700), label = "activeRing")
    val animOverall by animateFloatAsState(overallFraction.coerceIn(0f, 1f), tween(900), label = "overallRing")

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val onBanner = Color.White

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        primary,
                        primary.copy(alpha = 0.85f),
                        secondary.copy(alpha = 0.9f)
                    )
                )
            )
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Dual progress ring gauge
                Box(modifier = Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val outerStroke = 8.dp.toPx()
                        val innerStroke = 6.dp.toPx()
                        drawArc(
                            color = Color.White.copy(alpha = 0.22f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(outerStroke / 2f, outerStroke / 2f),
                            size = Size(size.width - outerStroke, size.height - outerStroke),
                            style = Stroke(outerStroke, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = Color.White,
                            startAngle = -90f,
                            sweepAngle = 360f * animActive,
                            useCenter = false,
                            topLeft = Offset(outerStroke / 2f, outerStroke / 2f),
                            size = Size(size.width - outerStroke, size.height - outerStroke),
                            style = Stroke(outerStroke, cap = StrokeCap.Round)
                        )
                        val inset = outerStroke + 7.dp.toPx()
                        drawArc(
                            color = Color.White.copy(alpha = 0.16f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            style = Stroke(innerStroke, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = Color(0xFFCCFBF1),
                            startAngle = -90f,
                            sweepAngle = 360f * animOverall,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            style = Stroke(innerStroke, cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = "${(animActive * 100).toInt()}%",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = onBanner
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.course_mastery),
                        style = MaterialTheme.typography.labelSmall,
                        color = onBanner.copy(alpha = 0.8f)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = summary.activeSyllabus?.title ?: "No Active Syllabus",
                        style = MaterialTheme.typography.titleLarge,
                        color = onBanner,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${summary.activeCompletedCount}/${summary.activeTotalCount} active • ${summary.overallCompletedCount}/${summary.overallTotalCount} total",
                        style = MaterialTheme.typography.bodySmall,
                        color = onBanner.copy(alpha = 0.88f)
                    )
                }
            }

            // 3 sleek quick action tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeroActionTile(
                    icon = Icons.Rounded.UploadFile,
                    label = stringResource(R.string.upload_syllabus_cta).substringBefore(' '),
                    onClick = onNavigateToUpload,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_upload_button")
                )
                HeroActionTile(
                    icon = Icons.Rounded.Quiz,
                    label = stringResource(R.string.nav_quiz),
                    onClick = onNavigateToQuiz,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_quiz_button")
                )
                HeroActionTile(
                    icon = Icons.Rounded.Bolt,
                    label = stringResource(R.string.ask_ai_cta),
                    onClick = onNavigateToTutor,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_tutor_button")
                )
            }
        }
    }
}

@Composable
private fun HeroActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.18f),
        modifier = modifier
            .height(48.dp)
            .clickable { onClick() }
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MetricPillCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.width(136.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AllSyllabiProgressCard(
    syllabi: List<SyllabusDoc>,
    allSessions: List<SessionDoc>,
    activeId: String?,
    onSelectSyllabus: (String) -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.all_syllabi_summary),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            syllabi.forEach { syl ->
                val sesForSyl = allSessions.filter { it.syllabusId == syl.id }
                val done = sesForSyl.count { it.completed }
                val total = sesForSyl.size.coerceAtLeast(1)
                val progress = done.toFloat() / total.toFloat()
                val isSelected = syl.id == activeId
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        )
                        .clickable { onSelectSyllabus(syl.id) }
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = syl.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "$done/${sesForSyl.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = formatTimestamp(syl.uploadedAt ?: syl.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun QuizTrendCard(attempts: List<QuizAttemptDoc>) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.quiz_trend_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (attempts.isNotEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "${attempts.size} attempts",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            if (attempts.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_quiz_attempts),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val ordered = attempts.take(7).reversed()
                val barStart = MaterialTheme.colorScheme.primary
                val barEnd = MaterialTheme.colorScheme.secondary
                val track = MaterialTheme.colorScheme.surfaceVariant
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(128.dp)
                ) {
                    val count = ordered.size
                    val slotWidth = size.width / count.coerceAtLeast(1)
                    val barWidth = (slotWidth * 0.44f).coerceAtMost(34.dp.toPx())
                    ordered.forEachIndexed { idx, attempt ->
                        val ratio = (attempt.accuracyPercent.toFloat() / 100f).coerceIn(0.06f, 1f)
                        val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                        drawRoundRect(
                            color = track,
                            topLeft = Offset(left, 0f),
                            size = Size(barWidth, size.height),
                            cornerRadius = CornerRadius(14f, 14f)
                        )
                        val h = size.height * ratio
                        drawRoundRect(
                            brush = Brush.verticalGradient(listOf(barStart, barEnd)),
                            topLeft = Offset(left, size.height - h),
                            size = Size(barWidth, h),
                            cornerRadius = CornerRadius(14f, 14f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    ordered.forEach { attempt ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "${attempt.accuracyPercent}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = formatDuration(attempt.durationSeconds),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightAnalysisCard(
    title: String,
    badge: String,
    timestamp: String,
    analysis: String,
    keyPoints: List<String>,
    accent: Color
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = timestamp,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (analysis.isNotBlank()) {
                Text(
                    text = analysis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (keyPoints.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.key_points_header),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    keyPoints.forEach { point ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                            Text(
                                text = point,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityTimelineCard(item: DashboardActivityItem) {
    var expanded by remember(item.id) { mutableStateOf(false) }
    val (icon, tint) = when (item.kind) {
        ActivityKind.SYLLABUS_UPLOAD -> Icons.Rounded.UploadFile to MaterialTheme.colorScheme.primary
        ActivityKind.SESSION_COMPLETED -> Icons.Rounded.CheckCircle to MaterialTheme.colorScheme.secondary
        ActivityKind.QUIZ_ATTEMPT -> Icons.Rounded.Quiz to MaterialTheme.colorScheme.tertiary
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .testTag("timeline_item_${item.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tint.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatTimestamp(item.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = tint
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
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (item.analysis.isNotBlank()) {
                        Text(
                            text = item.analysis,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (item.keyPoints.isNotEmpty()) {
                        item.keyPoints.forEach { pt ->
                            Text(
                                text = "• $pt",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ErrorBannerScreen(
    message: String,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Button(
                    onClick = onRetry,
                    modifier = Modifier.testTag("error_retry_button")
                ) {
                    Text(stringResource(R.string.retry))
                }
            }
        }
    }
}
