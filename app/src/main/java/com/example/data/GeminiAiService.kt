package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class GeminiAiService {
    private companion object {
        const val TAG = "GeminiAiService"
        // Ultra-fast model with minimal thinking for instant interactive mobile UX
        const val FAST_MODEL = "gemini-3.5-flash-lite"
        // Deep reasoning model for complex multimodal PDF extraction & deep tutoring
        const val DEEP_MODEL = "gemini-4-hydrogen"

        const val FAST_TIMEOUT_MS = 18_000L
        const val DEEP_TIMEOUT_MS = 30_000L
        const val PDF_PRIMARY_TIMEOUT_MS = 25_000L
        const val PDF_FALLBACK_TIMEOUT_MS = 35_000L

        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }

    internal fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || "attestation" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        val msg = e.message.orEmpty().lowercase()
        if ("app check" in msg || "attestation" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
            return false
        }
        return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
            TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in msg }
    }

    internal fun cleanJsonText(raw: String): String {
        val trimmed = raw.trim()
        val unfenced = if (trimmed.startsWith("```")) {
            trimmed
                .removePrefix("```json")
                .removePrefix("```JSON")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
        } else {
            trimmed
        }
        val firstBrace = unfenced.indexOf('{')
        val lastBrace = unfenced.lastIndexOf('}')
        return if (firstBrace >= 0 && lastBrace > firstBrace) {
            unfenced.substring(firstBrace, lastBrace + 1)
        } else {
            unfenced
        }
    }

    private val syllabusSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Concise course title"),
                "analysisSummary" to Schema.string("2-3 sentence analysis of scope, difficulty, and pacing"),
                "keyPoints" to Schema.array(
                    Schema.string("High-value course takeaway"),
                    description = "5 to 7 key points from the syllabus"
                ),
                "weeks" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "weekNumber" to Schema.integer("1-based week number"),
                            "theme" to Schema.string("Week theme title"),
                            "description" to Schema.string("Short overview of this week"),
                            "sessions" to Schema.array(
                                Schema.obj(
                                    properties = mapOf(
                                        "title" to Schema.string("Session or module title"),
                                        "summary" to Schema.string("Concise session summary"),
                                        "labTitle" to Schema.string("Practical exercise or lab title"),
                                        "labSummary" to Schema.string("Short practice task summary"),
                                        "keyPoints" to Schema.array(Schema.string("Concise key point"))
                                    )
                                )
                            )
                        )
                    )
                ),
                "quizQuestions" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "question" to Schema.string("Multiple-choice question grounded in the syllabus"),
                            "options" to Schema.array(Schema.string("Answer option")),
                            "correctAnswerIndex" to Schema.integer("0-based index of correct option"),
                            "explanation" to Schema.string("Concise explanation")
                        )
                    )
                )
            )
        )
    }

    private val quizAnalysisSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "analysisSummary" to Schema.string("2 concise sentences analyzing accuracy and pacing"),
                "keyPoints" to Schema.array(
                    Schema.string("Actionable focus point")
                )
            )
        )
    }

    private val moduleQuizSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "questions" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "question" to Schema.string("Focused multiple-choice question"),
                            "options" to Schema.array(Schema.string("Option text")),
                            "correctAnswerIndex" to Schema.integer("0-based correct index"),
                            "explanation" to Schema.string("Short clear explanation")
                        )
                    ),
                    description = "Generated multiple-choice practice questions"
                )
            )
        )
    }

    private fun diagramSchema(nodeDescription: String): Schema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Short clear diagram title"),
            "layoutType" to Schema.enumeration(
                values = listOf("FLOW", "HIERARCHY", "CYCLE"),
                description = "FLOW for sequential pipelines, HIERARCHY for parent-to-children concepts, CYCLE for iterative loops"
            ),
            "caption" to Schema.string("One sentence describing how to read this diagram"),
            "nodes" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "id" to Schema.string("Short unique node id like n1, n2, n3"),
                        "label" to Schema.string("Concise 2-4 word node label"),
                        "role" to Schema.string("Brief 3-8 word explanation of what this node does"),
                        "step" to Schema.integer("1-based step or level order")
                    )
                ),
                description = nodeDescription
            ),
            "edges" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "fromId" to Schema.string("Source node id"),
                        "toId" to Schema.string("Destination node id"),
                        "label" to Schema.string("Short 1-3 word relation or data flow label")
                    )
                ),
                description = "Directed connections linking the diagram nodes"
            )
        )
    )

    private val referenceNotesSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "overview" to Schema.string("Concise 1-2 sentence overview of what this topic teaches"),
                "coreExplanation" to Schema.string("Clear 3-4 sentence explanation of how the topic works in practice"),
                "keyTerms" to Schema.array(
                    Schema.string("Important term or service name"),
                    description = "4 to 6 essential terms"
                ),
                "topicDiagram" to diagramSchema("4 to 5 nodes representing the main topic architecture or workflow"),
                "subtopics" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "title" to Schema.string("Subtopic heading"),
                            "explanation" to Schema.string("Clear 2-3 sentence explanation of this subtopic"),
                            "keyTakeaway" to Schema.string("Single crisp takeaway sentence"),
                            "exampleOrTip" to Schema.string("Concrete real-world example or practical study tip"),
                            "diagram" to diagramSchema("3 to 4 nodes illustrating this specific subtopic")
                        )
                    ),
                    description = "3 to 4 subtopics covering every part of the module"
                ),
                "quickSummary" to Schema.string("Memorable 2-sentence revision recap")
            )
        )
    }

    private val flashcardsSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "deckTitle" to Schema.string("Short crisp deck title"),
                "cards" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "frontQuestion" to Schema.string("Focused active-recall prompt or scenario question"),
                            "backAnswer" to Schema.string("Clear concise 2-3 sentence answer explaining why"),
                            "hint" to Schema.string("Short 1-sentence cue that jogs memory without giving it away"),
                            "category" to Schema.string("Short 1-3 word tag such as AWS S3, RAG, ReAct, IAM, or EventBridge"),
                            "mnemonic" to Schema.string("Memorable 1-line mental hook or rule of thumb")
                        )
                    ),
                    description = "Active-recall flashcards"
                )
            )
        )
    }

    private val voiceNotePolishSchema: Schema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Short crisp 3-6 word study note title"),
                "cleanedTranscript" to Schema.string("Readable punctuated version of the student's spoken transcript preserving meaning"),
                "summary" to Schema.string("Concise 2-sentence study summary"),
                "keyPoints" to Schema.array(
                    Schema.string("Crisp bullet takeaway"),
                    description = "3 to 5 key takeaways from the dictated note"
                )
            )
        )
    }

    private fun buildModel(
        modelName: String,
        useMinimalThinking: Boolean,
        responseSchema: Schema? = null,
        systemInstruction: String? = null,
        maxOutputTokens: Int = 4096
    ): GenerativeModel = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            this.maxOutputTokens = maxOutputTokens
            this.thinkingConfig = thinkingConfig {
                thinkingLevel = if (useMinimalThinking) ThinkingLevel.MINIMAL else ThinkingLevel.LOW
            }
            if (responseSchema != null) {
                responseMimeType = "application/json"
                this.responseSchema = responseSchema
            }
        },
        systemInstruction = systemInstruction?.let { content { text(it) } }
    )

    // Lazy cached models — zero re-instantiation overhead per call
    private val syllabusFast by lazy { buildModel(FAST_MODEL, true, syllabusSchema, maxOutputTokens = 8192) }
    private val syllabusDeep by lazy { buildModel(DEEP_MODEL, false, syllabusSchema, maxOutputTokens = 8192) }

    private val quizAnalysisFast by lazy { buildModel(FAST_MODEL, true, quizAnalysisSchema, maxOutputTokens = 1024) }
    private val quizAnalysisDeep by lazy { buildModel(DEEP_MODEL, false, quizAnalysisSchema, maxOutputTokens = 2048) }

    private val moduleQuizFast by lazy { buildModel(FAST_MODEL, true, moduleQuizSchema, maxOutputTokens = 4096) }
    private val moduleQuizDeep by lazy { buildModel(DEEP_MODEL, false, moduleQuizSchema, maxOutputTokens = 6144) }

    private val referenceNotesFast by lazy { buildModel(FAST_MODEL, true, referenceNotesSchema, maxOutputTokens = 8192) }
    private val referenceNotesDeep by lazy { buildModel(DEEP_MODEL, false, referenceNotesSchema, maxOutputTokens = 8192) }

    private val flashcardsFast by lazy { buildModel(FAST_MODEL, true, flashcardsSchema, maxOutputTokens = 6144) }
    private val flashcardsDeep by lazy { buildModel(DEEP_MODEL, false, flashcardsSchema, maxOutputTokens = 8192) }

    private val voicePolishFast by lazy { buildModel(FAST_MODEL, true, voiceNotePolishSchema, maxOutputTokens = 4096) }
    private val voicePolishDeep by lazy { buildModel(DEEP_MODEL, false, voiceNotePolishSchema, maxOutputTokens = 6144) }

    private var cachedTutorKey: String? = null
    private var cachedTutorModel: GenerativeModel? = null

    private fun getTutorModel(
        fastMode: Boolean,
        syllabusTitle: String,
        syllabusAnalysis: String,
        keyPoints: List<String>
    ): GenerativeModel {
        val cacheKey = "${if (fastMode) "fast" else "deep"}|$syllabusTitle"
        val existing = cachedTutorModel
        if (existing != null && cachedTutorKey == cacheKey) return existing

        val systemPrompt = buildString {
            appendLine("You are CloudMind AI Tutor. Reply fast, crisply, and practically for mobile reading.")
            appendLine("Use short paragraphs or bullet points. No unnecessary filler.")
            appendLine("Active Syllabus: $syllabusTitle")
            if (syllabusAnalysis.isNotBlank()) appendLine("Overview: ${syllabusAnalysis.take(500)}")
            if (keyPoints.isNotEmpty()) appendLine("Key Concepts: ${keyPoints.take(6).joinToString("; ")}")
        }

        val built = if (fastMode) {
            buildModel(FAST_MODEL, true, systemInstruction = systemPrompt, maxOutputTokens = 1536)
        } else {
            buildModel(DEEP_MODEL, false, systemInstruction = systemPrompt, maxOutputTokens = 3072)
        }
        cachedTutorKey = cacheKey
        cachedTutorModel = built
        return built
    }

    /**
     * Parses uploaded PDF or text syllabus documents using streaming JSON generation
     * for minimal latency. Uses Gemini 4 Hydrogen for complex PDFs and fast Flash-Lite
     * for plain text syllabi with automatic failover.
     */
    suspend fun parseSyllabusDocument(
        fileName: String,
        mimeType: String,
        fileBytes: ByteArray?,
        extractedText: String?
    ): Result<ParsedSyllabusResult> = try {
        val isPdf = mimeType.contains("pdf", ignoreCase = true) || fileName.endsWith(".pdf", ignoreCase = true)
        val prompt = """
            Parse "$fileName" into a clean structured course curriculum:
            - Concise course title
            - 2-3 sentence analysisSummary
            - 5-7 keyPoints
            - 2-6 logical weeks (1-3 sessions each with title, summary, labTitle, labSummary, 2 keyPoints)
            - 5 multiple-choice quizQuestions (4 options, 0-based correctAnswerIndex, concise explanation)
        """.trimIndent()

        val requestContent: Content = content {
            if (isPdf && fileBytes != null && fileBytes.isNotEmpty()) {
                inlineData(fileBytes, "application/pdf")
                text(prompt)
            } else {
                val safeText = (extractedText ?: "").take(45_000)
                text("$prompt\n\nCONTENT:\n$safeText")
            }
        }

        val jsonText = if (isPdf) {
            streamJsonWithFailover(
                primaryTimeoutMs = PDF_PRIMARY_TIMEOUT_MS,
                fallbackTimeoutMs = PDF_FALLBACK_TIMEOUT_MS,
                primaryModel = syllabusDeep,
                fallbackModel = syllabusFast,
                requestContent = requestContent
            )
        } else {
            streamJsonWithFailover(
                primaryTimeoutMs = FAST_TIMEOUT_MS,
                fallbackTimeoutMs = DEEP_TIMEOUT_MS,
                primaryModel = syllabusFast,
                fallbackModel = syllabusDeep,
                requestContent = requestContent
            )
        }

        val parsed = parseSyllabusJson(
            rawJson = jsonText,
            fileName = fileName,
            sourceType = if (isPdf) "PDF" else "TEXT"
        )
        Result.success(parsed)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Failed to parse syllabus document", e)
        Result.failure(e)
    }

    /**
     * Ultra-fast post-quiz performance analysis via Flash-Lite + streaming JSON.
     */
    suspend fun analyzeQuizPerformance(
        syllabusTitle: String,
        score: Int,
        totalQuestions: Int,
        durationSeconds: Int,
        missedQuestionsSummary: List<String>
    ): Result<QuizAnalysisResult> = try {
        val accuracy = if (totalQuestions > 0) (score * 100) / totalQuestions else 0
        val missedText = if (missedQuestionsSummary.isEmpty()) {
            "None — perfect score!"
        } else {
            missedQuestionsSummary.take(5).joinToString("\n- ", prefix = "- ")
        }

        val prompt = """
            Course: $syllabusTitle | Score: $score/$totalQuestions ($accuracy%) | Time: ${durationSeconds}s
            Missed:
            $missedText
            Give a crisp 2-sentence analysisSummary (accuracy + speed) and 3-4 actionable keyPoints.
        """.trimIndent()

        val jsonText = streamJsonWithFailover(
            primaryTimeoutMs = FAST_TIMEOUT_MS,
            fallbackTimeoutMs = DEEP_TIMEOUT_MS,
            primaryModel = quizAnalysisFast,
            fallbackModel = quizAnalysisDeep,
            requestContent = content { text(prompt) }
        )

        val obj = JSONObject(cleanJsonText(jsonText))
        val summary = obj.optString("analysisSummary").trim()
        val keyPointsArray = obj.optJSONArray("keyPoints")
        val keyPoints = buildList {
            if (keyPointsArray != null) {
                for (i in 0 until keyPointsArray.length()) {
                    val item = keyPointsArray.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }
        Result.success(
            QuizAnalysisResult(
                analysisSummary = summary.ifBlank { "Scored $score/$totalQuestions ($accuracy%) in ${formatDuration(durationSeconds.toLong())}." },
                keyPoints = keyPoints
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Failed to analyze quiz performance", e)
        Result.failure(e)
    }

    /**
     * Generates interactive multiple-choice practice questions rapidly via Flash-Lite
     * with minimal thinking and streaming JSON collection.
     */
    suspend fun generateModulePracticeQuiz(
        syllabusTitle: String,
        weekNumber: Int,
        weekTheme: String,
        moduleTitle: String,
        moduleSummary: String,
        labTitle: String,
        labSummary: String,
        keyPoints: List<String>,
        questionCount: Int,
        difficulty: String
    ): Result<List<ParsedQuizQuestionInput>> = try {
        val safeCount = questionCount.coerceIn(3, 10)
        val kpBlock = if (keyPoints.isEmpty()) "Focus on summary and lab."
        else keyPoints.take(6).joinToString("; ")

        val prompt = """
            Generate $safeCount "$difficulty" MCQ questions for this module:
            Course: $syllabusTitle | W$weekNumber: $weekTheme
            Module: $moduleTitle
            Summary: $moduleSummary
            Lab: $labTitle — $labSummary
            Key Points: $kpBlock
            Each question must have 4 options, 0-based correctAnswerIndex, and a concise explanation.
        """.trimIndent()

        val jsonText = streamJsonWithFailover(
            primaryTimeoutMs = FAST_TIMEOUT_MS,
            fallbackTimeoutMs = DEEP_TIMEOUT_MS,
            primaryModel = moduleQuizFast,
            fallbackModel = moduleQuizDeep,
            requestContent = content { text(prompt) }
        )

        val obj = JSONObject(cleanJsonText(jsonText))
        val qArr = obj.optJSONArray("questions")
        val questions = buildList {
            if (qArr != null) {
                for (i in 0 until qArr.length()) {
                    val q = qArr.optJSONObject(i) ?: continue
                    val options = buildList {
                        val oArr = q.optJSONArray("options")
                        if (oArr != null) {
                            for (j in 0 until oArr.length()) {
                                val opt = oArr.optString(j).trim()
                                if (opt.isNotEmpty()) add(opt)
                            }
                        }
                    }
                    val questionText = q.optString("question").trim()
                    if (questionText.isNotEmpty() && options.size >= 2) {
                        val correct = q.optInt("correctAnswerIndex", 0).coerceIn(0, options.size - 1)
                        add(
                            ParsedQuizQuestionInput(
                                question = questionText,
                                options = options.take(6),
                                correctAnswerIndex = correct,
                                explanation = q.optString("explanation").trim()
                            )
                        )
                    }
                }
            }
        }

        if (questions.isEmpty()) {
            throw IllegalStateException("AI could not generate questions for this module. Please try again.")
        }
        Result.success(questions)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Failed to generate module practice quiz", e)
        Result.failure(e)
    }

    /**
     * Generates structured reference notes covering the main topic and every subtopic,
     * each paired with an interactive visual diagram specification (FLOW, HIERARCHY, or CYCLE).
     * Uses Flash-Lite (MINIMAL thinking) + streaming JSON for fast mobile latency with automatic failover.
     */
    suspend fun generateReferenceNotes(
        syllabusTitle: String,
        session: SessionDoc
    ): Result<ModuleReferenceGuide> = try {
        val kpBlock = if (session.keyPoints.isEmpty()) "Derive key concepts from title, summary, and lab."
        else session.keyPoints.take(6).joinToString("; ")

        val prompt = """
            Create concise, high-clarity study reference notes for a mobile student covering this syllabus topic and its subtopics, with a clear diagram for the main topic AND a mini diagram for every subtopic.
            Course: $syllabusTitle
            Week ${session.weekNumber}: ${session.weekTheme}
            Topic: ${session.title}
            Summary: ${session.summary}
            Lab: ${session.labTitle} — ${session.labSummary}
            Key Points: $kpBlock

            Requirements:
            - Pick the best layoutType (FLOW, HIERARCHY, or CYCLE) for each diagram.
            - Keep node labels short (2-4 words) and edge labels concise (1-3 words) so diagrams stay crisp on phone screens.
            - Include 3 to 4 distinct subtopics that break down the topic thoroughly, each with explanation, keyTakeaway, exampleOrTip, and a 3-node diagram.
            - Keep prose clear, scannable, and practical (no fluff).
        """.trimIndent()

        val jsonText = streamJsonWithFailover(
            primaryTimeoutMs = PDF_PRIMARY_TIMEOUT_MS,
            fallbackTimeoutMs = PDF_FALLBACK_TIMEOUT_MS,
            primaryModel = referenceNotesFast,
            fallbackModel = referenceNotesDeep,
            requestContent = content { text(prompt) }
        )

        val guide = parseReferenceNotesJson(jsonText, session)
        Result.success(guide)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Failed to generate reference notes", e)
        Result.failure(e)
    }

    /**
     * Generates a fresh active-recall flashcard deck focused on AWS architecture,
     * Agentic AI systems, both, or the user's active syllabus.
     */
    suspend fun generateFlashcardDeck(
        focus: FlashcardFocus,
        syllabusTitle: String?,
        keyPoints: List<String>,
        cardCount: Int,
        difficulty: String
    ): Result<Pair<String, List<FlashcardItem>>> = try {
        val safeCount = cardCount.coerceIn(4, 15)
        val focusDescription = when (focus) {
            FlashcardFocus.BOTH -> "an even mix of AWS serverless cloud architecture (S3, Lambda, DynamoDB, EventBridge, SQS/SNS, API Gateway, IAM/JWT, CloudWatch) and Agentic AI concepts (ReAct loop, tool calling, planner/router, RAG embeddings, memory, guardrails, streaming)"
            FlashcardFocus.AWS -> "AWS cloud & serverless architecture (S3 event triggers, Lambda sizing/cold starts, DynamoDB PK/SK, API Gateway auth/CORS, EventBridge crons, SQS+DLQ, SNS fan-out, CloudWatch)"
            FlashcardFocus.AGENTIC_AI -> "Agentic AI engineering (ReAct planning loops, tool execution schemas, RAG chunking & retrieval, short/long memory, verifier guardrails, token streaming, latency & failover)"
            FlashcardFocus.SYLLABUS -> "the student's active syllabus '${syllabusTitle ?: "CloudMind Curriculum"}'"
        }
        val kpBlock = if (keyPoints.isEmpty()) "" else "\nFocus key concepts: ${keyPoints.take(8).joinToString("; ")}"

        val prompt = """
            Generate $safeCount "$difficulty" active-recall flashcards for mobile study.
            Topic Focus: $focusDescription.$kpBlock

            Rules:
            - frontQuestion: ask a sharp recall or "why/how" question (no yes/no trivia).
            - backAnswer: crisp 2-3 sentence answer.
            - hint: helpful clue without spoiling the answer.
            - category: short 1-3 word concept tag.
            - mnemonic: punchy 1-line memory hook or rule of thumb.
        """.trimIndent()

        val jsonText = streamJsonWithFailover(
            primaryTimeoutMs = FAST_TIMEOUT_MS,
            fallbackTimeoutMs = DEEP_TIMEOUT_MS,
            primaryModel = flashcardsFast,
            fallbackModel = flashcardsDeep,
            requestContent = content { text(prompt) }
        )

        val obj = JSONObject(cleanJsonText(jsonText))
        val title = obj.optString("deckTitle").trim().ifBlank { "${focus.label} Deck" }
        val cardsArr = obj.optJSONArray("cards")
        val cards = buildList {
            if (cardsArr != null) {
                for (i in 0 until cardsArr.length()) {
                    val c = cardsArr.optJSONObject(i) ?: continue
                    val front = c.optString("frontQuestion").trim()
                    val back = c.optString("backAnswer").trim()
                    if (front.isNotEmpty() && back.isNotEmpty()) {
                        add(
                            FlashcardItem(
                                id = "ai_${System.currentTimeMillis()}_$i",
                                frontQuestion = front,
                                backAnswer = back,
                                hint = c.optString("hint").trim(),
                                category = c.optString("category").trim().ifBlank { focus.label },
                                mnemonic = c.optString("mnemonic").trim(),
                                difficulty = difficulty
                            )
                        )
                    }
                }
            }
        }

        if (cards.isEmpty()) {
            throw IllegalStateException("AI could not generate flashcards. Please try again.")
        }
        Result.success(title to cards)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Failed to generate flashcard deck", e)
        Result.failure(e)
    }

    /**
     * Cleans raw dictated voice-to-text transcripts and extracts a concise title,
     * study summary, and bullet key points via fast Flash-Lite streaming JSON.
     */
    suspend fun polishVoiceNote(
        rawTranscript: String,
        syllabusTitle: String
    ): Result<VoiceNotePolishResult> = try {
        val clean = rawTranscript.trim().take(9000)
        require(clean.isNotEmpty()) { "Dictate or type a note before polishing with AI." }
        val prompt = """
            Course Context: $syllabusTitle
            Raw dictated study note:
            "$clean"

            Return:
            - title: crisp 3-6 word title
            - cleanedTranscript: fix punctuation/filler words without losing the student's ideas
            - summary: clear 2-sentence study summary
            - keyPoints: 3-5 short bullet takeaways
        """.trimIndent()

        val jsonText = streamJsonWithFailover(
            primaryTimeoutMs = FAST_TIMEOUT_MS,
            fallbackTimeoutMs = DEEP_TIMEOUT_MS,
            primaryModel = voicePolishFast,
            fallbackModel = voicePolishDeep,
            requestContent = content { text(prompt) }
        )

        val obj = JSONObject(cleanJsonText(jsonText))
        val kpArr = obj.optJSONArray("keyPoints")
        val keyPoints = buildList {
            if (kpArr != null) {
                for (i in 0 until kpArr.length()) {
                    val item = kpArr.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }
        Result.success(
            VoiceNotePolishResult(
                title = obj.optString("title").trim().ifBlank { "Study Voice Note" },
                cleanedTranscript = obj.optString("cleanedTranscript").trim().ifBlank { clean },
                summary = obj.optString("summary").trim(),
                keyPoints = keyPoints
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Failed to polish voice note", e)
        Result.failure(e)
    }

    /**
     * Ultra-responsive streaming AI Tutor using cached model instance.
     * Supports Fast Mode (Flash-Lite, MINIMAL thinking) or Deep Mode (Hydrogen, LOW thinking).
     */
    fun streamTutorResponse(
        syllabusTitle: String,
        syllabusAnalysis: String,
        keyPoints: List<String>,
        history: List<TutorChatMessage>,
        userMessage: String,
        fastMode: Boolean = true
    ): Flow<String> = flow {
        val chatHistory = history
            .filter { !it.isError && it.text.isNotBlank() }
            .takeLast(6)
            .map { msg ->
                content(role = if (msg.fromUser) "user" else "model") { text(msg.text.take(600)) }
            }

        val primaryModel = getTutorModel(fastMode, syllabusTitle, syllabusAnalysis, keyPoints)
        val primaryTimeout = if (fastMode) FAST_TIMEOUT_MS else DEEP_TIMEOUT_MS
        val fallbackTimeout = if (fastMode) DEEP_TIMEOUT_MS else FAST_TIMEOUT_MS

        var emittedAny = false
        try {
            val chat = primaryModel.startChat(history = chatHistory)
            withTimeout(primaryTimeout) {
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        emittedAny = true
                        emit(delta)
                    }
                }
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            currentCoroutineContext().ensureActive()
            if (!emittedAny) {
                Log.w(TAG, "Primary tutor timed out; failing over")
                val fallback = getTutorModel(!fastMode, syllabusTitle, syllabusAnalysis, keyPoints)
                emitFromFallbackTutor(fallback, chatHistory, userMessage, fallbackTimeout) { emit(it) }
            } else throw e
        } catch (e: Exception) {
            if (emittedAny || !isTransientAiFailure(e)) {
                Log.e(TAG, "Primary tutor failed with non-transient error", e)
                throw e
            }
            Log.w(TAG, "Primary tutor hit transient error (${e.message}); failing over")
            val fallback = getTutorModel(!fastMode, syllabusTitle, syllabusAnalysis, keyPoints)
            emitFromFallbackTutor(fallback, chatHistory, userMessage, fallbackTimeout) { emit(it) }
        }
    }

    private suspend fun emitFromFallbackTutor(
        model: GenerativeModel,
        chatHistory: List<Content>,
        userMessage: String,
        timeoutMs: Long,
        onChunk: suspend (String) -> Unit
    ) {
        val fallbackChat = model.startChat(history = chatHistory)
        withTimeout(timeoutMs) {
            fallbackChat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) onChunk(delta)
            }
        }
    }

    private suspend fun streamJsonWithFailover(
        primaryTimeoutMs: Long,
        fallbackTimeoutMs: Long,
        primaryModel: GenerativeModel,
        fallbackModel: GenerativeModel,
        requestContent: Content
    ): String {
        val primaryText = try {
            withTimeout(primaryTimeoutMs) {
                collectStream(primaryModel, requestContent)
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary JSON stream timed out, failing over")
            null
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                Log.e(TAG, "Primary JSON stream failed with non-transient error", e)
                throw e
            }
            Log.w(TAG, "Primary JSON stream hit transient error (${e.message}), failing over")
            null
        }

        if (!primaryText.isNullOrBlank()) return primaryText

        val fallbackText = withTimeout(fallbackTimeoutMs) {
            collectStream(fallbackModel, requestContent)
        }
        if (fallbackText.isBlank()) {
            throw IllegalStateException("AI returned an empty response. Please try again.")
        }
        return fallbackText
    }

    private suspend fun collectStream(
        model: GenerativeModel,
        requestContent: Content
    ): String {
        val buffer = StringBuilder()
        model.generateContentStream(requestContent).collect { chunk ->
            val part = chunk.text
            if (!part.isNullOrEmpty()) {
                buffer.append(part)
            }
        }
        return buffer.toString().trim()
    }

    private fun parseSyllabusJson(
        rawJson: String,
        fileName: String,
        sourceType: String
    ): ParsedSyllabusResult {
        val obj = JSONObject(cleanJsonText(rawJson))
        val title = obj.optString("title").trim().ifBlank { fileName.substringBeforeLast('.') }
        val analysis = obj.optString("analysisSummary").trim()

        val keyPoints = buildList {
            val arr = obj.optJSONArray("keyPoints")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }

        val weeks = buildList {
            val arr = obj.optJSONArray("weeks")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val w = arr.optJSONObject(i) ?: continue
                    val weekNumber = w.optInt("weekNumber", i + 1).coerceAtLeast(1)
                    val theme = w.optString("theme").trim().ifBlank { "Week $weekNumber" }
                    val desc = w.optString("description").trim()
                    val sessions = buildList {
                        val sArr = w.optJSONArray("sessions")
                        if (sArr != null) {
                            for (j in 0 until sArr.length()) {
                                val s = sArr.optJSONObject(j) ?: continue
                                val sPoints = buildList {
                                    val kp = s.optJSONArray("keyPoints")
                                    if (kp != null) {
                                        for (k in 0 until kp.length()) {
                                            val pt = kp.optString(k).trim()
                                            if (pt.isNotEmpty()) add(pt)
                                        }
                                    }
                                }
                                add(
                                    ParsedSessionInput(
                                        title = s.optString("title").trim().ifBlank { "Session ${j + 1}" },
                                        summary = s.optString("summary").trim(),
                                        labTitle = s.optString("labTitle").trim().ifBlank { "Practice Exercise" },
                                        labSummary = s.optString("labSummary").trim(),
                                        keyPoints = sPoints
                                    )
                                )
                            }
                        }
                    }
                    if (sessions.isNotEmpty()) {
                        add(ParsedWeekInput(weekNumber, theme, desc, sessions))
                    }
                }
            }
        }

        val quizQuestions = buildList {
            val qArr = obj.optJSONArray("quizQuestions")
            if (qArr != null) {
                for (i in 0 until qArr.length()) {
                    val q = qArr.optJSONObject(i) ?: continue
                    val options = buildList {
                        val oArr = q.optJSONArray("options")
                        if (oArr != null) {
                            for (j in 0 until oArr.length()) {
                                val opt = oArr.optString(j).trim()
                                if (opt.isNotEmpty()) add(opt)
                            }
                        }
                    }
                    if (options.size >= 2) {
                        val correct = q.optInt("correctAnswerIndex", 0).coerceIn(0, options.size - 1)
                        add(
                            ParsedQuizQuestionInput(
                                question = q.optString("question").trim(),
                                options = options,
                                correctAnswerIndex = correct,
                                explanation = q.optString("explanation").trim()
                            )
                        )
                    }
                }
            }
        }

        if (weeks.isEmpty()) {
            throw IllegalStateException("Could not extract structured weeks from this syllabus. Try a clearer PDF or text file.")
        }

        return ParsedSyllabusResult(
            title = title,
            fileName = fileName,
            sourceType = sourceType,
            analysisSummary = analysis,
            keyPoints = keyPoints,
            weeks = weeks,
            quizQuestions = quizQuestions
        )
    }

    private fun parseReferenceNotesJson(
        rawJson: String,
        session: SessionDoc
    ): ModuleReferenceGuide {
        val obj = JSONObject(cleanJsonText(rawJson))
        val keyTerms = buildList {
            val arr = obj.optJSONArray("keyTerms")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val term = arr.optString(i).trim()
                    if (term.isNotEmpty()) add(term)
                }
            }
        }
        val mainDiagram = parseTopicDiagram(
            obj.optJSONObject("topicDiagram"),
            fallbackTitle = session.title
        ) ?: throw IllegalStateException("AI did not return a diagram for this topic. Please retry.")

        val subtopics = buildList {
            val arr = obj.optJSONArray("subtopics")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val st = arr.optJSONObject(i) ?: continue
                    val title = st.optString("title").trim()
                    val explanation = st.optString("explanation").trim()
                    if (title.isNotEmpty() && explanation.isNotEmpty()) {
                        add(
                            SubtopicReferenceNote(
                                title = title,
                                explanation = explanation,
                                keyTakeaway = st.optString("keyTakeaway").trim(),
                                exampleOrTip = st.optString("exampleOrTip").trim(),
                                diagram = parseTopicDiagram(st.optJSONObject("diagram"), fallbackTitle = title)
                            )
                        )
                    }
                }
            }
        }

        if (subtopics.isEmpty()) {
            throw IllegalStateException("AI did not return subtopic breakdowns. Please retry.")
        }

        return ModuleReferenceGuide(
            sessionId = session.id,
            moduleTitle = session.title,
            weekNumber = session.weekNumber.toInt(),
            overview = obj.optString("overview").trim().ifBlank { session.summary },
            coreExplanation = obj.optString("coreExplanation").trim().ifBlank { session.summary },
            keyTerms = keyTerms.take(8),
            topicDiagram = mainDiagram,
            subtopics = subtopics,
            quickSummary = obj.optString("quickSummary").trim()
        )
    }

    private fun parseTopicDiagram(
        obj: JSONObject?,
        fallbackTitle: String
    ): TopicDiagram? {
        if (obj == null) return null
        val nodes = buildList {
            val nArr = obj.optJSONArray("nodes")
            if (nArr != null) {
                for (i in 0 until nArr.length()) {
                    val n = nArr.optJSONObject(i) ?: continue
                    val id = n.optString("id").trim().ifBlank { "n${i + 1}" }
                    val label = n.optString("label").trim()
                    if (label.isNotEmpty()) {
                        add(
                            DiagramNodeInput(
                                id = id,
                                label = label,
                                role = n.optString("role").trim(),
                                step = n.optInt("step", i + 1).coerceAtLeast(1)
                            )
                        )
                    }
                }
            }
        }.sortedBy { it.step }.take(6)

        if (nodes.isEmpty()) return null

        val validIds = nodes.map { it.id }.toSet()
        val edges = buildList {
            val eArr = obj.optJSONArray("edges")
            if (eArr != null) {
                for (i in 0 until eArr.length()) {
                    val e = eArr.optJSONObject(i) ?: continue
                    val fromId = e.optString("fromId").trim()
                    val toId = e.optString("toId").trim()
                    if (fromId in validIds && toId in validIds && fromId != toId) {
                        add(
                            DiagramEdgeInput(
                                fromId = fromId,
                                toId = toId,
                                label = e.optString("label").trim()
                            )
                        )
                    }
                }
            }
        }

        val layoutRaw = obj.optString("layoutType").trim().uppercase()
        val layoutType = when (layoutRaw) {
            "HIERARCHY" -> DiagramLayoutType.HIERARCHY
            "CYCLE" -> DiagramLayoutType.CYCLE
            else -> DiagramLayoutType.FLOW
        }

        return TopicDiagram(
            title = obj.optString("title").trim().ifBlank { fallbackTitle },
            layoutType = layoutType,
            caption = obj.optString("caption").trim(),
            nodes = nodes,
            edges = if (edges.isNotEmpty()) edges else {
                nodes.zipWithNext { a, b -> DiagramEdgeInput(a.id, b.id, "") }
            }
        )
    }
}
