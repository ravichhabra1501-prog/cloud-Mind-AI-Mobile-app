package com.example.ui

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.MonoFontFamily

enum class ArchLayer(val label: String) {
    ALL("All"),
    AI_AGENT("AI / Agents"),
    AWS_INFRA("AWS Infra"),
    STORAGE("Storage")
}

data class BlueprintNode(
    val id: String,
    val stepNumber: Int,
    val title: String,
    val shortLabel: String,
    val layer: ArchLayer,
    val roleBadge: String,
    val icon: ImageVector,
    val services: List<String>,
    val summary: String,
    val bestPractice: String,
    val latencyBadge: String,
    val costBadge: String
)

data class BlueprintEdge(
    val fromId: String,
    val toId: String,
    val label: String
)

data class ArchitectureBlueprint(
    val id: String,
    val shortTitle: String,
    val title: String,
    val subtitle: String,
    val nodes: List<BlueprintNode>,
    val edges: List<BlueprintEdge>
)

private val defaultBlueprints = listOf(
    ArchitectureBlueprint(
        id = "aws_rag",
        shortTitle = "RAG Pipeline",
        title = "Serverless AWS RAG & Ingestion",
        subtitle = "Event-driven PDF syllabus parsing, vector indexing, and secure mobile API delivery.",
        nodes = listOf(
            BlueprintNode(
                id = "s3", stepNumber = 1, title = "Amazon S3 Bucket", shortLabel = "S3 Upload",
                layer = ArchLayer.AWS_INFRA, roleBadge = "Ingestion", icon = Icons.Rounded.Cloud,
                services = listOf("Amazon S3", "ObjectCreated:*"),
                summary = "Stores uploaded syllabus PDFs and immediately emits an event notification without server polling.",
                bestPractice = "Use prefix filters (uploads/*.pdf) and lifecycle rules to auto-expire stale temp files.",
                latencyBadge = "~40ms", costBadge = "Free Tier"
            ),
            BlueprintNode(
                id = "lambda", stepNumber = 2, title = "Lambda Parser", shortLabel = "Lambda",
                layer = ArchLayer.AWS_INFRA, roleBadge = "Compute", icon = Icons.Rounded.Bolt,
                services = listOf("AWS Lambda", "Python 3.12"),
                summary = "Validates file size, extracts document bytes or text, and orchestrates structured LLM extraction.",
                bestPractice = "Right-size memory (512 MB–1 GB) to reduce cold starts and billable execution duration.",
                latencyBadge = "~180ms", costBadge = "Pay/Req"
            ),
            BlueprintNode(
                id = "llm", stepNumber = 3, title = "LLM Schema Extractor", shortLabel = "LLM Parse",
                layer = ArchLayer.AI_AGENT, roleBadge = "AI Engine", icon = Icons.Rounded.Psychology,
                services = listOf("JSON Schema", "Flash-Lite"),
                summary = "Converts unstructured syllabus text into typed weeks, sessions, labs, key points, and quiz items.",
                bestPractice = "Enforce strict response schemas and low/minimal thinking for fast, deterministic JSON.",
                latencyBadge = "~1.2s", costBadge = "Low Token"
            ),
            BlueprintNode(
                id = "vector", stepNumber = 4, title = "Vector Store (RAG)", shortLabel = "Vector DB",
                layer = ArchLayer.STORAGE, roleBadge = "Retrieval", icon = Icons.Rounded.Hub,
                services = listOf("Embeddings", "OpenSearch / Pinecone"),
                summary = "Indexes 500-token semantic chunks so the AI Tutor retrieves exact syllabus passages in real time.",
                bestPractice = "Use 10–15% chunk overlap so definitions spanning page boundaries stay intact.",
                latencyBadge = "~60ms", costBadge = "Serverless"
            ),
            BlueprintNode(
                id = "ddb", stepNumber = 5, title = "NoSQL Progress Store", shortLabel = "DynamoDB",
                layer = ArchLayer.STORAGE, roleBadge = "Database", icon = Icons.Rounded.Storage,
                services = listOf("DynamoDB / Firestore", "PK/SK"),
                summary = "Persists structured syllabi, module completion timestamps, quiz scores, and attempt durations.",
                bestPractice = "Partition by userId and sort by timestamp for single-query dashboard timeline reads.",
                latencyBadge = "~15ms", costBadge = "On-Demand"
            ),
            BlueprintNode(
                id = "apigw", stepNumber = 6, title = "API Gateway & Auth", shortLabel = "API + JWT",
                layer = ArchLayer.AWS_INFRA, roleBadge = "Security", icon = Icons.Rounded.Security,
                services = listOf("API Gateway", "JWT / IAM"),
                summary = "Terminates TLS, verifies identity tokens, enforces rate limits, and routes mobile requests safely.",
                bestPractice = "Apply strict CORS allowlists and verify token issuer/audience at the gateway authorizer.",
                latencyBadge = "~25ms", costBadge = "Free Tier"
            )
        ),
        edges = listOf(
            BlueprintEdge("s3", "lambda", "ObjectCreated"),
            BlueprintEdge("lambda", "llm", "Extract JSON"),
            BlueprintEdge("llm", "vector", "Embed Chunks"),
            BlueprintEdge("llm", "ddb", "Save Syllabus"),
            BlueprintEdge("vector", "apigw", "RAG Context"),
            BlueprintEdge("ddb", "apigw", "Progress Data")
        )
    ),
    ArchitectureBlueprint(
        id = "agentic_loop",
        shortTitle = "Agentic Loop",
        title = "Autonomous Agentic AI (ReAct)",
        subtitle = "Goal decomposition, dynamic tool calling, memory grounding, and safety verification.",
        nodes = listOf(
            BlueprintNode(
                id = "goal", stepNumber = 1, title = "User Goal & Context", shortLabel = "User Goal",
                layer = ArchLayer.AI_AGENT, roleBadge = "Input", icon = Icons.Rounded.Bolt,
                services = listOf("Intent Capture", "Active Syllabus"),
                summary = "Packages the learner prompt with active syllabus metadata, weak quiz topics, and speed mode.",
                bestPractice = "Keep context compact—inject only relevant headers instead of dumping entire documents.",
                latencyBadge = "~10ms", costBadge = "Client"
            ),
            BlueprintNode(
                id = "planner", stepNumber = 2, title = "Planner / Router Agent", shortLabel = "Planner",
                layer = ArchLayer.AI_AGENT, roleBadge = "Orchestrator", icon = Icons.Rounded.AccountTree,
                services = listOf("Function Calling", "ReAct Loop"),
                summary = "Breaks the goal into ordered steps and picks which tool (search, quiz builder, or RAG) to run.",
                bestPractice = "Cap loop iterations (e.g. max 3–5 steps) to prevent runaway latency and token spend.",
                latencyBadge = "~450ms", costBadge = "Low Token"
            ),
            BlueprintNode(
                id = "tools", stepNumber = 3, title = "Tool Execution Layer", shortLabel = "Tools",
                layer = ArchLayer.AWS_INFRA, roleBadge = "Actions", icon = Icons.Rounded.Cloud,
                services = listOf("Lambda Tools", "Search API"),
                summary = "Executes sandboxed external calls—web lookups, calculator checks, or dynamic quiz writes.",
                bestPractice = "Validate every tool argument against strict schemas and set short per-tool timeouts.",
                latencyBadge = "~300ms", costBadge = "Pay/Req"
            ),
            BlueprintNode(
                id = "memory", stepNumber = 4, title = "Short & Long Memory", shortLabel = "Memory",
                layer = ArchLayer.STORAGE, roleBadge = "State", icon = Icons.Rounded.Memory,
                services = listOf("Session Window", "Vector RAG"),
                summary = "Combines recent chat turns with persistent semantic recall from uploaded course notes.",
                bestPractice = "Summarize older turns periodically to keep prompt size small and response times fast.",
                latencyBadge = "~35ms", costBadge = "On-Demand"
            ),
            BlueprintNode(
                id = "guardrail", stepNumber = 5, title = "Verifier & Guardrails", shortLabel = "Verifier",
                layer = ArchLayer.AI_AGENT, roleBadge = "Safety", icon = Icons.Rounded.VerifiedUser,
                services = listOf("Schema Check", "Grounding"),
                summary = "Checks generated answers or quizzes for schema validity, factual alignment, and safe formatting.",
                bestPractice = "Use deterministic code validation for JSON bounds before returning output to the UI.",
                latencyBadge = "~120ms", costBadge = "Low Cost"
            ),
            BlueprintNode(
                id = "stream", stepNumber = 6, title = "Streaming Response Sink", shortLabel = "Stream UI",
                layer = ArchLayer.AWS_INFRA, roleBadge = "Delivery", icon = Icons.Rounded.Bolt,
                services = listOf("SSE / Flow", "Token Stream"),
                summary = "Streams tokens straight into Jetpack Compose as they arrive so perceived latency feels instant.",
                bestPractice = "Pair fast Flash-Lite streaming with automatic failover to a deeper reasoning model.",
                latencyBadge = "~0.8s TTFT", costBadge = "Minimal"
            )
        ),
        edges = listOf(
            BlueprintEdge("goal", "planner", "Prompt + Meta"),
            BlueprintEdge("planner", "tools", "Tool Call"),
            BlueprintEdge("tools", "memory", "Read / Write"),
            BlueprintEdge("memory", "guardrail", "Grounded Draft"),
            BlueprintEdge("tools", "guardrail", "Tool Output"),
            BlueprintEdge("guardrail", "stream", "Verified Tokens")
        )
    ),
    ArchitectureBlueprint(
        id = "automation",
        shortTitle = "Automation",
        title = "Event-Driven Study Automation",
        subtitle = "Scheduled AWS audits, adaptive quiz triggers, async queues, and smart notifications.",
        nodes = listOf(
            BlueprintNode(
                id = "eb", stepNumber = 1, title = "EventBridge Scheduler", shortLabel = "EventBridge",
                layer = ArchLayer.AWS_INFRA, roleBadge = "Trigger", icon = Icons.Rounded.Schedule,
                services = listOf("EventBridge", "cron(0 8 * * ? *)"),
                summary = "Fires reliable serverless schedules daily to audit overdue modules and quiz review intervals.",
                bestPractice = "Store each user's timezone so reminders arrive during active study hours.",
                latencyBadge = "Scheduled", costBadge = "Free Tier"
            ),
            BlueprintNode(
                id = "orch", stepNumber = 2, title = "Audit Orchestrator", shortLabel = "Orchestrator",
                layer = ArchLayer.AWS_INFRA, roleBadge = "Compute", icon = Icons.Rounded.Bolt,
                services = listOf("AWS Lambda", "Batch Query"),
                summary = "Computes completion percentages, identifies low-score quizzes, and decides what nudges to send.",
                bestPractice = "Emit structured JSON logs with correlation IDs for end-to-end debugging.",
                latencyBadge = "~150ms", costBadge = "Pay/Req"
            ),
            BlueprintNode(
                id = "quiz_agent", stepNumber = 3, title = "Adaptive Quiz Agent", shortLabel = "Quiz Agent",
                layer = ArchLayer.AI_AGENT, roleBadge = "AI Engine", icon = Icons.Rounded.Psychology,
                services = listOf("Gemini AI", "Difficulty Tuned"),
                summary = "Generates targeted practice questions focused on missed concepts from recent quiz history.",
                bestPractice = "Cache generated question sets so retakes load instantly without extra AI calls.",
                latencyBadge = "~1.5s", costBadge = "Low Token"
            ),
            BlueprintNode(
                id = "sqs", stepNumber = 4, title = "Amazon SQS Queue", shortLabel = "SQS Buffer",
                layer = ArchLayer.STORAGE, roleBadge = "Reliability", icon = Icons.Rounded.Storage,
                services = listOf("Amazon SQS", "DLQ Retries"),
                summary = "Decouples bursty quiz-generation jobs and automatically retries transient downstream failures.",
                bestPractice = "Always attach a Dead-Letter Queue (DLQ) with alarms to catch poison messages.",
                latencyBadge = "~20ms", costBadge = "Free Tier"
            ),
            BlueprintNode(
                id = "sns", stepNumber = 5, title = "Amazon SNS Alerts", shortLabel = "SNS Notify",
                layer = ArchLayer.AWS_INFRA, roleBadge = "Delivery", icon = Icons.Rounded.NotificationsActive,
                services = listOf("Amazon SNS", "Push / Email"),
                summary = "Fans out personalized daily study digests and streak reminders to email and mobile push topics.",
                bestPractice = "Batch non-urgent nudges into one digest to prevent notification fatigue.",
                latencyBadge = "~90ms", costBadge = "Free Tier"
            ),
            BlueprintNode(
                id = "cw", stepNumber = 6, title = "CloudWatch Observability", shortLabel = "CloudWatch",
                layer = ArchLayer.AWS_INFRA, roleBadge = "Telemetry", icon = Icons.Rounded.Security,
                services = listOf("CloudWatch", "Latency Alarms"),
                summary = "Tracks p95 AI latency, Lambda error rates, queue depth, and cost guardrails in real time.",
                bestPractice = "Alert on error rate spikes and fallback invocations before users notice slowness.",
                latencyBadge = "Real-time", costBadge = "Low Cost"
            )
        ),
        edges = listOf(
            BlueprintEdge("eb", "orch", "Daily Cron"),
            BlueprintEdge("orch", "sqs", "Enqueue Job"),
            BlueprintEdge("sqs", "quiz_agent", "Generate Set"),
            BlueprintEdge("quiz_agent", "sns", "Digest Ready"),
            BlueprintEdge("orch", "cw", "Emit Metrics"),
            BlueprintEdge("sns", "cw", "Delivery Status")
        )
    )
)

@Composable
fun BlueprintTeaserCard(
    onExploreClick: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onExploreClick() }
            .testTag("dashboard_blueprint_teaser")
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
                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountTree,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.blueprints_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.blueprints_teaser_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = stringResource(R.string.explore_blueprints_cta),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun ArchitectureBlueprintExplorer(
    onAskAiAboutNode: (String) -> Unit
) {
    var selectedBlueprintId by remember { mutableStateOf(defaultBlueprints.first().id) }
    var selectedNodeId by remember(selectedBlueprintId) {
        mutableStateOf(defaultBlueprints.first { it.id == selectedBlueprintId }.nodes.first().id)
    }
    var activeLayer by remember { mutableStateOf(ArchLayer.ALL) }
    var isFlowPlaying by remember { mutableStateOf(true) }

    val blueprint = remember(selectedBlueprintId) {
        defaultBlueprints.first { it.id == selectedBlueprintId }
    }
    val selectedNode = remember(blueprint, selectedNodeId) {
        blueprint.nodes.firstOrNull { it.id == selectedNodeId } ?: blueprint.nodes.first()
    }
    val connectedNodeIds = remember(blueprint, selectedNode.id) {
        buildSet {
            add(selectedNode.id)
            blueprint.edges.forEach { edge ->
                if (edge.fromId == selectedNode.id) add(edge.toId)
                if (edge.toId == selectedNode.id) add(edge.fromId)
            }
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "blueprintPulse")
    val pulsePhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulsePhase"
    )
    val effectivePulse = if (isFlowPlaying) pulsePhase else 0.5f

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Blueprint Selector Pills
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(defaultBlueprints, key = { it.id }) { bp ->
                FilterChip(
                    selected = bp.id == selectedBlueprintId,
                    onClick = { selectedBlueprintId = bp.id },
                    label = { Text(bp.shortTitle) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AccountTree,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.testTag("blueprint_chip_${bp.id}")
                )
            }
        }

        // Layer Filter Chips + Flow Play/Pause Control
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(ArchLayer.entries) { layer ->
                    FilterChip(
                        selected = activeLayer == layer,
                        onClick = { activeLayer = layer },
                        label = { Text(layer.label) },
                        modifier = Modifier.testTag("blueprint_layer_${layer.name.lowercase()}")
                    )
                }
            }
            IconButton(
                onClick = { isFlowPlaying = !isFlowPlaying },
                modifier = Modifier.testTag("blueprint_play_toggle")
            ) {
                Icon(
                    imageVector = if (isFlowPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isFlowPlaying) "Pause data flow animation" else "Play data flow animation",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Interactive Visual Flow Diagram Card
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column {
                    Text(
                        text = blueprint.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = blueprint.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // 3x2 Interactive Architecture Canvas + Nodes
                val rows = remember(blueprint) { blueprint.nodes.chunked(2) }
                val primaryColor = MaterialTheme.colorScheme.primary
                val secondaryColor = MaterialTheme.colorScheme.secondary
                val mutedLine = MaterialTheme.colorScheme.outlineVariant

                rows.forEachIndexed { rowIdx, pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { node ->
                            val matchesLayer = activeLayer == ArchLayer.ALL || node.layer == activeLayer
                            val isSelected = node.id == selectedNode.id
                            val isRelated = node.id in connectedNodeIds
                            val nodeAlpha = when {
                                !matchesLayer -> 0.35f
                                isSelected || isRelated -> 1f
                                else -> 0.65f
                            }
                            DiagramNodeTile(
                                node = node,
                                selected = isSelected,
                                connected = isRelated && !isSelected,
                                modifier = Modifier
                                    .weight(1f)
                                    .alpha(nodeAlpha)
                                    .clickable { selectedNodeId = node.id }
                                    .testTag("blueprint_node_${node.id}")
                            )
                        }
                    }

                    // Animated data flow connectors between rows
                    if (rowIdx < rows.lastIndex) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp)
                        ) {
                            val leftX = size.width * 0.25f
                            val rightX = size.width * 0.75f
                            val startY = 2.dp.toPx()
                            val endY = size.height - 2.dp.toPx()

                            val activeEdge = blueprint.edges.any { edge ->
                                (edge.fromId == pair.firstOrNull()?.id || edge.fromId == pair.lastOrNull()?.id) &&
                                    (edge.fromId == selectedNode.id || edge.toId == selectedNode.id)
                            }
                            val lineColor = if (activeEdge) primaryColor else mutedLine
                            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)

                            // Vertical lanes
                            drawLine(lineColor, Offset(leftX, startY), Offset(leftX, endY), strokeWidth = 3f, pathEffect = dash, cap = StrokeCap.Round)
                            drawLine(lineColor, Offset(rightX, startY), Offset(rightX, endY), strokeWidth = 3f, pathEffect = dash, cap = StrokeCap.Round)
                            // Diagonal handoff hint
                            drawLine(
                                lineColor.copy(alpha = 0.55f),
                                Offset(leftX, startY + 4f),
                                Offset(rightX, endY - 4f),
                                strokeWidth = 2f,
                                cap = StrokeCap.Round
                            )

                            // Moving pulse dots
                            val pulseY = startY + (endY - startY) * effectivePulse
                            drawCircle(
                                color = if (activeEdge) secondaryColor else primaryColor.copy(alpha = 0.7f),
                                radius = 5.dp.toPx(),
                                center = Offset(leftX, pulseY)
                            )
                            drawCircle(
                                color = if (activeEdge) primaryColor else secondaryColor.copy(alpha = 0.7f),
                                radius = 5.dp.toPx(),
                                center = Offset(rightX, endY - (pulseY - startY))
                            )
                        }
                    }
                }

                // Step-by-step Walkthrough Controls
                val currentIdx = blueprint.nodes.indexOfFirst { it.id == selectedNode.id }.coerceAtLeast(0)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val prev = (currentIdx - 1 + blueprint.nodes.size) % blueprint.nodes.size
                            selectedNodeId = blueprint.nodes[prev].id
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("blueprint_prev_node")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Prev")
                    }

                    Text(
                        text = "Step ${currentIdx + 1} / ${blueprint.nodes.size}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedButton(
                        onClick = {
                            val next = (currentIdx + 1) % blueprint.nodes.size
                            selectedNodeId = blueprint.nodes[next].id
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("blueprint_next_node")
                    ) {
                        Text("Next")
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Animated Selected Node Inspector Card
        AnimatedContent(
            targetState = selectedNode,
            label = "nodeInspector"
        ) { node ->
            NodeInspectorCard(
                blueprintTitle = blueprint.title,
                node = node,
                onAskAi = {
                    onAskAiAboutNode(
                        "In the '${blueprint.title}' architecture, briefly explain '${node.title}' (${node.services.joinToString(", ")}), how it connects to adjacent steps, and one key production tip."
                    )
                }
            )
        }
    }
}

@Composable
private fun DiagramNodeTile(
    node: BlueprintNode,
    selected: Boolean,
    connected: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = when (node.layer) {
        ArchLayer.AI_AGENT -> MaterialTheme.colorScheme.primary
        ArchLayer.AWS_INFRA -> MaterialTheme.colorScheme.tertiary
        ArchLayer.STORAGE -> MaterialTheme.colorScheme.secondary
        ArchLayer.ALL -> MaterialTheme.colorScheme.primary
    }
    val bgColor = when {
        selected -> accent.copy(alpha = 0.16f)
        connected -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    }

    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(bgColor)
            .then(
                if (selected) Modifier.border(2.dp, accent, MaterialTheme.shapes.medium)
                else Modifier.border(1.dp, Color.Transparent, MaterialTheme.shapes.medium)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = node.icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = "0${node.stepNumber}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent
            )
        }
        Text(
            text = node.shortLabel,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = node.roleBadge,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun NodeInspectorCard(
    blueprintTitle: String,
    node: BlueprintNode,
    onAskAi: () -> Unit
) {
    val accent = when (node.layer) {
        ArchLayer.AI_AGENT -> MaterialTheme.colorScheme.primary
        ArchLayer.AWS_INFRA -> MaterialTheme.colorScheme.tertiary
        ArchLayer.STORAGE -> MaterialTheme.colorScheme.secondary
        ArchLayer.ALL -> MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = node.icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = node.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${node.roleBadge} • ${node.layer.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
            }

            // Stack + Latency + Cost Pills
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(node.services) { svc ->
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = svc,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                item {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = node.latencyBadge,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                item {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = node.costBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = node.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = stringResource(R.string.best_practice_label),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = node.bestPractice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Button(
                onClick = onAskAi,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("blueprint_explain_ai_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.explain_node_ai_cta))
            }
        }
    }
}
