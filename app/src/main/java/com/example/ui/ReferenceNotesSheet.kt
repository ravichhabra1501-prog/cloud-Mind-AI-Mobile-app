package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DiagramLayoutType
import com.example.data.DiagramNodeInput
import com.example.data.ModuleReferenceGuide
import com.example.data.ReferenceNotesState
import com.example.data.SubtopicReferenceNote
import com.example.data.TopicDiagram
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReferenceNotesSheet(
    state: ReferenceNotesState,
    onRegenerate: () -> Unit,
    onRetry: () -> Unit,
    onAskAi: (String) -> Unit,
    onOpenPracticeQuiz: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.testTag("reference_notes_sheet")
    ) {
        when (state) {
            is ReferenceNotesState.Idle -> Unit

            is ReferenceNotesState.Loading -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 3.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = state.moduleTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.reference_notes_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            is ReferenceNotesState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = state.moduleTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) { Text(stringResource(R.string.cancel)) }
                        Button(
                            onClick = onRetry,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("reference_notes_retry_button")
                        ) { Text(stringResource(R.string.retry)) }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            is ReferenceNotesState.Ready -> {
                ReferenceNotesContent(
                    guide = state.guide,
                    onRegenerate = onRegenerate,
                    onAskAi = onAskAi,
                    onOpenPracticeQuiz = onOpenPracticeQuiz,
                    onDismiss = onDismiss
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReferenceNotesContent(
    guide: ModuleReferenceGuide,
    onRegenerate: () -> Unit,
    onAskAi: (String) -> Unit,
    onOpenPracticeQuiz: () -> Unit,
    onDismiss: () -> Unit
) {
    val expandedSubtopics = remember(guide.sessionId) {
        mutableStateMapOf<Int, Boolean>().apply {
            guide.subtopics.indices.forEach { idx -> this[idx] = idx == 0 }
        }
    }
    val allExpanded = guide.subtopics.indices.all { expandedSubtopics[it] == true }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "W${guide.weekNumber} • ${stringResource(R.string.reference_notes_title)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = guide.moduleTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onRegenerate,
                modifier = Modifier.testTag("reference_notes_regenerate_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.reference_notes_regenerate),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("reference_notes_close_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.close_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .testTag("reference_notes_scroll"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Topic Overview & Core Explanation
            item {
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
                        Text(
                            text = stringResource(R.string.reference_notes_overview),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = guide.overview,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = guide.coreExplanation,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (guide.keyTerms.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.reference_notes_key_terms),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                guide.keyTerms.forEach { term ->
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                    ) {
                                        Text(
                                            text = term,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Main Topic Visual Diagram
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.reference_notes_main_diagram),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TopicDiagramCard(
                        diagram = guide.topicDiagram,
                        compact = false
                    )
                }
            }

            // 3. Subtopics Section Header + Expand/Collapse All
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${stringResource(R.string.reference_notes_subtopics)} (${guide.subtopics.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = {
                            val target = !allExpanded
                            guide.subtopics.indices.forEach { idx -> expandedSubtopics[idx] = target }
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(if (allExpanded) "Collapse all" else "Expand all")
                    }
                }
            }

            // 4. Every Subtopic Explained with its Own Diagram
            itemsIndexed(guide.subtopics) { index, subtopic ->
                val expanded = expandedSubtopics[index] == true
                SubtopicNoteCard(
                    index = index + 1,
                    subtopic = subtopic,
                    expanded = expanded,
                    onToggle = { expandedSubtopics[index] = !expanded },
                    onAskAi = {
                        onAskAi(
                            "From the topic '${guide.moduleTitle}', briefly explain the subtopic '${subtopic.title}' with one simple analogy and a practical takeaway."
                        )
                    }
                )
            }

            // 5. Quick Summary Card
            if (guide.quickSummary.isNotBlank()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                MaterialTheme.shapes.large
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TipsAndUpdates,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.reference_notes_quick_summary),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = guide.quickSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // 6. Quick Actions: Ask AI Tutor & Practice Quiz
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onAskAi(
                                "Give me a quick 3-bullet mental model for '${guide.moduleTitle}' and one common mistake students make."
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("reference_notes_ask_tutor_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.reference_notes_ask_tutor),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onOpenPracticeQuiz,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("reference_notes_practice_quiz_button")
                    ) {
                        Text(
                            text = stringResource(R.string.practice_module_quiz),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SubtopicNoteCard(
    index: Int,
    subtopic: SubtopicReferenceNote,
    expanded: Boolean,
    onToggle: () -> Unit,
    onAskAi: () -> Unit
) {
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
                    .clickable { onToggle() }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = index.toString().padStart(2, '0'),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = subtopic.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!expanded) {
                        Text(
                            text = subtopic.explanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = subtopic.explanation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (subtopic.diagram != null) {
                        TopicDiagramCard(
                            diagram = subtopic.diagram,
                            compact = true
                        )
                    }

                    if (subtopic.keyTakeaway.isNotBlank()) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lightbulb,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(16.dp)
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.reference_notes_key_takeaway),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    Text(
                                        text = subtopic.keyTakeaway,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    if (subtopic.exampleOrTip.isNotBlank()) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = stringResource(R.string.reference_notes_example_tip),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = subtopic.exampleOrTip,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    TextButton(
                        onClick = onAskAi,
                        modifier = Modifier
                            .align(Alignment.End)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Explain this subtopic more")
                    }
                }
            }
        }
    }
}

@Composable
private fun TopicDiagramCard(
    diagram: TopicDiagram,
    compact: Boolean
) {
    var selectedNodeId by remember(diagram.title, diagram.nodes.size) {
        mutableStateOf(diagram.nodes.firstOrNull()?.id)
    }
    val selectedNode = diagram.nodes.firstOrNull { it.id == selectedNodeId }

    val layoutLabel = when (diagram.layoutType) {
        DiagramLayoutType.FLOW -> stringResource(R.string.diagram_flow_label)
        DiagramLayoutType.HIERARCHY -> stringResource(R.string.diagram_hierarchy_label)
        DiagramLayoutType.CYCLE -> stringResource(R.string.diagram_cycle_label)
    }
    val layoutIcon = when (diagram.layoutType) {
        DiagramLayoutType.FLOW -> Icons.Rounded.Route
        DiagramLayoutType.HIERARCHY -> Icons.Rounded.AccountTree
        DiagramLayoutType.CYCLE -> Icons.Rounded.Loop
    }

    val pulseTransition = rememberInfiniteTransition(label = "diagramPulse")
    val pulsePhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "diagramPulsePhase"
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val lineColor = MaterialTheme.colorScheme.outlineVariant

    Surface(
        shape = if (compact) MaterialTheme.shapes.medium else MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f),
                if (compact) MaterialTheme.shapes.medium else MaterialTheme.shapes.large
            )
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 12.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Diagram Header + Layout Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = diagram.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = primaryColor.copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = layoutIcon,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = layoutLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = primaryColor
                        )
                    }
                }
            }

            if (diagram.caption.isNotBlank()) {
                Text(
                    text = diagram.caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Visual Layout Renderer
            when (diagram.layoutType) {
                DiagramLayoutType.HIERARCHY -> {
                    HierarchyDiagramBody(
                        diagram = diagram,
                        selectedNodeId = selectedNodeId,
                        onSelectNode = { selectedNodeId = it },
                        primaryColor = primaryColor,
                        secondaryColor = secondaryColor,
                        lineColor = lineColor,
                        pulsePhase = pulsePhase
                    )
                }

                DiagramLayoutType.CYCLE -> {
                    CycleDiagramBody(
                        diagram = diagram,
                        selectedNodeId = selectedNodeId,
                        onSelectNode = { selectedNodeId = it },
                        primaryColor = primaryColor,
                        tertiaryColor = tertiaryColor,
                        lineColor = lineColor,
                        pulsePhase = pulsePhase
                    )
                }

                DiagramLayoutType.FLOW -> {
                    FlowDiagramBody(
                        diagram = diagram,
                        selectedNodeId = selectedNodeId,
                        onSelectNode = { selectedNodeId = it },
                        primaryColor = primaryColor,
                        secondaryColor = secondaryColor,
                        lineColor = lineColor,
                        pulsePhase = pulsePhase
                    )
                }
            }

            // Selected Node Role Inspector Strip
            AnimatedVisibility(visible = selectedNode != null) {
                val node = selectedNode ?: return@AnimatedVisibility
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(primaryColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${node.step}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Text(
                            text = if (node.role.isNotBlank()) "${node.label}: ${node.role}" else node.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (selectedNode == null) {
                Text(
                    text = stringResource(R.string.reference_notes_tap_node_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FlowDiagramBody(
    diagram: TopicDiagram,
    selectedNodeId: String?,
    onSelectNode: (String) -> Unit,
    primaryColor: Color,
    secondaryColor: Color,
    lineColor: Color,
    pulsePhase: Float
) {
    val nodes = diagram.nodes
    Column(modifier = Modifier.fillMaxWidth()) {
        nodes.forEachIndexed { idx, node ->
            DiagramStepNodeBox(
                node = node,
                accent = if (idx % 2 == 0) primaryColor else secondaryColor,
                selected = node.id == selectedNodeId,
                onClick = { onSelectNode(node.id) },
                modifier = Modifier.fillMaxWidth()
            )

            if (idx < nodes.lastIndex) {
                val nextNode = nodes[idx + 1]
                val edgeLabel = diagram.edges.firstOrNull {
                    it.fromId == node.id && it.toId == nextNode.id
                }?.label.orEmpty()
                FlowConnectorRow(
                    label = edgeLabel,
                    accent = if (node.id == selectedNodeId || nextNode.id == selectedNodeId) primaryColor else lineColor,
                    pulseColor = secondaryColor,
                    pulsePhase = pulsePhase
                )
            }
        }
    }
}

@Composable
private fun HierarchyDiagramBody(
    diagram: TopicDiagram,
    selectedNodeId: String?,
    onSelectNode: (String) -> Unit,
    primaryColor: Color,
    secondaryColor: Color,
    lineColor: Color,
    pulsePhase: Float
) {
    val root = diagram.nodes.firstOrNull() ?: return
    val children = diagram.nodes.drop(1)

    Column(modifier = Modifier.fillMaxWidth()) {
        DiagramStepNodeBox(
            node = root,
            accent = primaryColor,
            selected = root.id == selectedNodeId,
            onClick = { onSelectNode(root.id) },
            modifier = Modifier.fillMaxWidth()
        )

        if (children.isNotEmpty()) {
            val childRows = children.chunked(2)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
            ) {
                val centerX = size.width / 2f
                val midY = size.height / 2f
                val leftX = size.width * 0.25f
                val rightX = size.width * 0.75f
                val stroke = 3f

                drawLine(primaryColor.copy(alpha = 0.7f), Offset(centerX, 0f), Offset(centerX, midY), strokeWidth = stroke, cap = StrokeCap.Round)
                if (children.size > 1) {
                    drawLine(lineColor, Offset(leftX, midY), Offset(rightX, midY), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(lineColor, Offset(leftX, midY), Offset(leftX, size.height), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(lineColor, Offset(rightX, midY), Offset(rightX, size.height), strokeWidth = stroke, cap = StrokeCap.Round)
                    val travelX = leftX + (rightX - leftX) * pulsePhase
                    drawCircle(secondaryColor, radius = 4.dp.toPx(), center = Offset(travelX, midY))
                } else {
                    drawLine(primaryColor, Offset(centerX, midY), Offset(centerX, size.height), strokeWidth = stroke, cap = StrokeCap.Round)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                childRows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { child ->
                            DiagramStepNodeBox(
                                node = child,
                                accent = secondaryColor,
                                selected = child.id == selectedNodeId,
                                onClick = { onSelectNode(child.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CycleDiagramBody(
    diagram: TopicDiagram,
    selectedNodeId: String?,
    onSelectNode: (String) -> Unit,
    primaryColor: Color,
    tertiaryColor: Color,
    lineColor: Color,
    pulsePhase: Float
) {
    val rows = diagram.nodes.chunked(2)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rows.forEachIndexed { rIdx, pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                pair.forEachIndexed { cIdx, node ->
                    DiagramStepNodeBox(
                        node = node,
                        accent = if ((rIdx + cIdx) % 2 == 0) primaryColor else tertiaryColor,
                        selected = node.id == selectedNodeId,
                        onClick = { onSelectNode(node.id) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        // Visual feedback loop return arc
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
                val startX = size.width * 0.82f
                val endX = size.width * 0.18f
                val topY = 2.dp.toPx()
                val bottomY = size.height - 4.dp.toPx()
                val dash = PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f)

                drawLine(tertiaryColor.copy(alpha = 0.7f), Offset(startX, topY), Offset(startX, bottomY), 3f, cap = StrokeCap.Round)
                drawLine(tertiaryColor.copy(alpha = 0.7f), Offset(startX, bottomY), Offset(endX, bottomY), 3f, pathEffect = dash, cap = StrokeCap.Round)
                drawLine(tertiaryColor.copy(alpha = 0.7f), Offset(endX, bottomY), Offset(endX, topY), 3f, cap = StrokeCap.Round)

                val arrowPath = Path().apply {
                    moveTo(endX, topY - 1f)
                    lineTo(endX - 5.dp.toPx(), topY + 6.dp.toPx())
                    lineTo(endX + 5.dp.toPx(), topY + 6.dp.toPx())
                    close()
                }
                drawPath(arrowPath, color = tertiaryColor)

                val dotX = startX - (startX - endX) * pulsePhase
                drawCircle(primaryColor, radius = 4.dp.toPx(), center = Offset(dotX, bottomY))
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface
            ) {
                Text(
                    text = "Repeats back to Step 1",
                    style = MaterialTheme.typography.labelSmall,
                    color = tertiaryColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun FlowConnectorRow(
    label: String,
    accent: Color,
    pulseColor: Color,
    pulsePhase: Float
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(
            modifier = Modifier
                .width(18.dp)
                .height(26.dp)
        ) {
            val x = size.width / 2f
            val endY = size.height - 2.dp.toPx()
            drawLine(accent, Offset(x, 0f), Offset(x, endY - 4.dp.toPx()), strokeWidth = 3f, cap = StrokeCap.Round)
            val arrow = Path().apply {
                moveTo(x, endY)
                lineTo(x - 4.5.dp.toPx(), endY - 6.dp.toPx())
                lineTo(x + 4.5.dp.toPx(), endY - 6.dp.toPx())
                close()
            }
            drawPath(arrow, color = accent)
            val dotY = (endY - 5.dp.toPx()) * pulsePhase
            drawCircle(pulseColor, radius = 3.dp.toPx(), center = Offset(x, dotY))
        }
        if (label.isNotBlank()) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun DiagramStepNodeBox(
    node: DiagramNodeInput,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        modifier = modifier
            .heightIn(min = 48.dp)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .testTag("diagram_node_${node.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${node.step}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = accent
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = node.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (node.role.isNotBlank() && !selected) {
                    Text(
                        text = node.role,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
