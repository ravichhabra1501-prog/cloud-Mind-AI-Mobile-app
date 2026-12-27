package com.example

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.CloudMindDatabase
import com.example.data.CurriculumRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

class CloudMindViewModel(
    private val repository: CurriculumRepository
) : ViewModel() {

    init {
        viewModelScope.launch {
            repository.seedIfNeeded()
        }
    }

    val curriculum: StateFlow<List<WeeklyCurriculum>> = repository.curriculum
        .filter { it.isNotEmpty() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = getSyllabusData()
        )

    val completedModuleCount: StateFlow<Int> = repository.completedModuleCount
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = 0
        )

    private val _activeTab = MutableStateFlow("overview")
    val activeTab: StateFlow<String> = _activeTab.asStateFlow()

    private val _studyStreak = MutableStateFlow(4)
    val studyStreak: StateFlow<Int> = _studyStreak.asStateFlow()

    private val _syllabusParsed = MutableStateFlow(true)
    val syllabusParsed: StateFlow<Boolean> = _syllabusParsed.asStateFlow()

    private val _quizQuestions = MutableStateFlow<List<QuizQuestion>>(getQuizQuestions())
    val quizQuestions: StateFlow<List<QuizQuestion>> = _quizQuestions.asStateFlow()

    private val _currentQuizIndex = MutableStateFlow(0)
    val currentQuizIndex: StateFlow<Int> = _currentQuizIndex.asStateFlow()

    private val _selectedQuizAnswer = MutableStateFlow<Int?>(null)
    val selectedQuizAnswer: StateFlow<Int?> = _selectedQuizAnswer.asStateFlow()

    private val _quizIsSubmitted = MutableStateFlow(false)
    val quizIsSubmitted: StateFlow<Boolean> = _quizIsSubmitted.asStateFlow()

    private val _quizScore = MutableStateFlow(0)
    val quizScore: StateFlow<Int> = _quizScore.asStateFlow()

    private val _quizFinished = MutableStateFlow(false)
    val quizFinished: StateFlow<Boolean> = _quizFinished.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                id = "init",
                text = "Hi there! I am your **CloudMind AI Study Assistant**. I have fully parsed your Agentic AI + AWS Cloud course syllabus.\n\nAsk me anything about Pinecone RAG, AWS Lambda triggers, LangChain, Claude API setups, or study schedules!",
                isUser = false
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private val _examWeeks = MutableStateFlow(4.0f)
    val examWeeks: StateFlow<Float> = _examWeeks.asStateFlow()

    private val _studyIntensity = MutableStateFlow("Balanced")
    val studyIntensity: StateFlow<String> = _studyIntensity.asStateFlow()

    private val _selectedSNSChannels = MutableStateFlow<Set<String>>(setOf("Email"))
    val selectedSNSChannels: StateFlow<Set<String>> = _selectedSNSChannels.asStateFlow()

    private val _generatedSchedule = MutableStateFlow<String?>(null)
    val generatedSchedule: StateFlow<String?> = _generatedSchedule.asStateFlow()

    private val _isGeneratingSchedule = MutableStateFlow(false)
    val isGeneratingSchedule: StateFlow<Boolean> = _isGeneratingSchedule.asStateFlow()

    private val _selectedArchNode = MutableStateFlow<String?>("node1")
    val selectedArchNode: StateFlow<String?> = _selectedArchNode.asStateFlow()

    fun setActiveTab(tab: String) {
        _activeTab.value = tab
    }

    fun setSelectedArchNode(nodeId: String?) {
        _selectedArchNode.value = nodeId
    }

    fun toggleSessionCompletion(weekIndex: Int, sessionIndex: Int) {
        val moduleId = curriculum.value
            .getOrNull(weekIndex)
            ?.sessions
            ?.getOrNull(sessionIndex)
            ?.id ?: return
        toggleModuleCompletion(moduleId)
    }

    fun toggleModuleCompletion(moduleId: String) {
        viewModelScope.launch {
            repository.toggleModuleCompletion(moduleId)
        }
    }

    fun setModuleCompletion(moduleId: String, isCompleted: Boolean) {
        viewModelScope.launch {
            repository.setModuleCompletion(moduleId, isCompleted)
        }
    }

    fun resetCurriculumProgress() {
        viewModelScope.launch {
            repository.resetAllProgress()
        }
    }

    fun selectQuizAnswer(index: Int) {
        if (!_quizIsSubmitted.value) {
            _selectedQuizAnswer.value = index
        }
    }

    fun submitQuizAnswer() {
        val currentIdx = _currentQuizIndex.value
        val selectedIdx = _selectedQuizAnswer.value ?: return
        val currentQuestion = _quizQuestions.value[currentIdx]
        _quizIsSubmitted.value = true
        if (selectedIdx == currentQuestion.correctAnswerIndex) {
            _quizScore.value = _quizScore.value + 1
        }
    }

    fun nextQuizQuestion() {
        val currentIdx = _currentQuizIndex.value
        if (currentIdx + 1 < _quizQuestions.value.size) {
            _currentQuizIndex.value = currentIdx + 1
            _selectedQuizAnswer.value = null
            _quizIsSubmitted.value = false
        } else {
            _quizFinished.value = true
        }
    }

    fun resetQuiz() {
        _currentQuizIndex.value = 0
        _selectedQuizAnswer.value = null
        _quizIsSubmitted.value = false
        _quizScore.value = 0
        _quizFinished.value = false
    }

    fun sendChatMessage(text: String) {
        if (text.isBlank()) return
        val userMsg = ChatMessage(id = UUID.randomUUID().toString(), text = text, isUser = true)
        _chatMessages.value = _chatMessages.value + userMsg
        _isChatLoading.value = true
        viewModelScope.launch {
            val reply = try {
                callGeminiAPI(text)
            } catch (e: Exception) {
                getFallbackTutorResponse(text)
            }
            val botMsg = ChatMessage(id = UUID.randomUUID().toString(), text = reply, isUser = false)
            _chatMessages.value = _chatMessages.value + botMsg
            _isChatLoading.value = false
        }
    }

    private suspend fun callGeminiAPI(prompt: String): String = withContext(Dispatchers.IO) {
        val rawKey = ""
        val isPlaceholder = rawKey == "MY_GEMINI_API_KEY" || rawKey.isEmpty()
        if (isPlaceholder) {
            return@withContext getFallbackTutorResponse(prompt)
        }

        val client = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$rawKey"

        val jsonBody = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", prompt)
                        })
                    })
                })
            })
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().apply {
                    put(JSONObject().apply {
                        put(
                            "text",
                            "You are CloudMind Tutor, an expert AI assistant specialized in Agentic AI and AWS Serverless architectures. Your goal is to help students understand the CloudMind course: S3 triggers, Claude syllabus parsing, DynamoDB storage, LangChain Tavily search agents, Pinecone RAG chat pipelines, adaptive quizzes, and EventBridge notifications. Answer questions directly, visually cleanly, using Markdown bullet points."
                        )
                    })
                })
            })
        }

        val mediaType = "application/json".toMediaType()
        val requestBody = jsonBody.toString().toRequestBody(mediaType)
        val request = Request.Builder().url(url).post(requestBody).build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                return@withContext "Error: API Response was unsuccessful (${response.code}). Using local offline study database instead.\n\n" +
                        getFallbackTutorResponse(prompt)
            }
            val body = response.body?.string() ?: return@withContext "Error: Empty response body."
            val json = JSONObject(body)
            val candidates = json.optJSONArray("candidates")
            val candidate = candidates?.optJSONObject(0)
            val content = candidate?.optJSONObject("content")
            val parts = content?.optJSONArray("parts")
            val text = parts?.optJSONObject(0)?.optString("text")
            text ?: "The tutor assistant could not generate text. Please ask again!"
        }
    }

    private fun getFallbackTutorResponse(prompt: String): String {
        val normalized = prompt.lowercase(Locale.ROOT)
        return when {
            normalized.contains("rag") || normalized.contains("vector") || normalized.contains("pinecone") ->
                """
                📚 **CloudMind RAG Architecture:**

                In our curriculum (Week 4), you build a **Retrieval-Augmented Generation** engine:

                1. **Chunking & Embedding:** Uploaded study notes are parsed and divided into chunks of 500 characters.
                2. **Vectorization:** Each chunk is passed to an embedding model (e.g. OpenAI or Cohere) and translated into a 1536-dimensional vector.
                3. **Pinecone Indexing:** Vectors are stored in a Pinecone index.
                4. **Retrieval Loop:** When you ask a question, Pinecone conducts a cosine-similarity search, pulls the most relevant context blocks, and injects them as a custom system prompt into the Claude API.
                """.trimIndent()

            normalized.contains("lambda") || normalized.contains("aws") || normalized.contains("s3") ->
                """
                ⚡ **AWS Serverless Computing & Triggers:**

                AWS Lambda runs code without provisioning servers. In CloudMind:
                - **Event Trigger:** Uploading a PDF syllabus to an S3 bucket immediately emits a JSON notification payload.
                - **S3 Trigger Binding:** S3 fires the Lambda function, passing file coordinates (`bucketName` and `objectKey`).
                - **PyMuPDF Processing:** The Lambda uses a Python script with PyMuPDF layers to read the S3 PDF, extracts the syllabus raw text, and streams it to Claude Sonnet to output structured JSON.
                """.trimIndent()

            normalized.contains("search") || normalized.contains("tavily") || normalized.contains("agent") ->
                """
                🔍 **Autonomous Web Searching (LangChain + Tavily):**

                - In Week 3, we build the **Research Agent** using the ReAct (Reasoning and Action) loop.
                - When a new topic is parsed from the syllabus, the agent triggers **Tavily Search API** autonomously.
                - Tavily returns high-quality, filtered educational references (avoiding SEO spam).
                - The agent crawls the page text, summarizes the content into flashcards, and uploads them directly into a DynamoDB resource deck.
                """.trimIndent()

            normalized.contains("dynamodb") || normalized.contains("database") ->
                """
                🗄️ **AWS DynamoDB NoSQL Architecture:**

                DynamoDB stores all student state serverlessly:
                - **Syllabus Table:** Maps weeks and topic deadlines as primary partition keys.
                - **Quiz Scores Table:** Tracks performance, history, and current streak statistics.
                - **Topic Mastery Table:** Log of mastery grades. This data feeds directly to the React + Tailwind frontend dashboard!
                """.trimIndent()

            normalized.contains("sns") || normalized.contains("schedule") || normalized.contains("reminder") ->
                """
                🔔 **EventBridge & SNS Notification System:**

                - **Cron Event:** AWS EventBridge runs a trigger daily at 8:00 AM.
                - **Lambda Audit:** The trigger fires a Lambda audit script which checks DynamoDB for study sessions slated for the upcoming week.
                - **SNS Dispatch:** The Lambda formats a personalized study alert and publishes to an AWS SNS Topic. SNS broadcasts emails or SMS messages to the student automatically.
                """.trimIndent()

            else ->
                """
                🎓 **CloudMind Tutor Tip:**

                That's a great question about the course! In this CloudMind student project blueprint, we cover 4 core learning pillars:

                1. **Agentic AI:** Tool-use, memory, multi-step ReAct chains.
                2. **Serverless Architectures:** AWS Lambda, S3, DynamoDB, API Gateway, and EventBridge.
                3. **RAG Vector Search:** Document indexing, embeddings, and context retrievals.
                4. **Web Crawlers:** Tavily search APIs and content summaries.

                Could you elaborate on what specific layer you would like to explore? (Or try asking about: *RAG*, *Lambda triggers*, *Tavily search*, or *NoSQL DynamoDB*!)
                """.trimIndent()
        }
    }

    fun generateStudySchedule() {
        _isGeneratingSchedule.value = true
        viewModelScope.launch {
            delay(1800L)
            val weeks = _examWeeks.value.toInt()
            val intensity = _studyIntensity.value
            val channels = _selectedSNSChannels.value.joinToString(" and ")

            _generatedSchedule.value = """
                🚀 **CloudMind Study Schedule Generated Successfully!**
                *Deployed as active EventBridge rules & SNS trigger bind*

                📅 **Timeline:** $weeks Weeks until Target Exam
                🔥 **Intensity Profile:** $intensity ($intensity coverage pace)
                🔔 **Notifications Configured:** Alerts dispatched daily via $channels

                ---

                ### 📋 Weekly Learning Sprint Blueprint:

                ${if (weeks >= 1) "📍 **Week 1 (Foundations):** Focus on Core AWS S3 + Lambda triggers. Study S3 PDF syllabus parse architecture." else ""}
                ${if (weeks >= 2) "📍 **Week 2 (LLM Schemas):** Call Claude API using structured JSON parameters. Design DynamoDB schemas." else ""}
                ${if (weeks >= 3) "📍 **Week 3 (Autonomous Agents):** Write LangChain Tavily search agent loops. Auto-crawl supplemental course guides." else ""}
                ${if (weeks >= 4) "📍 **Week 4 (RAG Systems):** Deploy vector search in Pinecone. Run context-augmented student chats." else ""}
                ${if (weeks >= 5) "📍 **Week 5 (Adaptive Testing):** Take active topic quizzes. Let Lambda adapt difficulty metrics based on progress." else ""}
                ${if (weeks >= 6) "📍 **Week 6 (Dashboards):** Review and present your serverless CloudMind agent portfolio!" else ""}

                ---
                🔔 **SNS Setup Complete:** EventBridge has registered a daily cron `cron(0 8 * * ? *)` mapping directly to the study scheduler Lambda!
            """.trimIndent()
            _isGeneratingSchedule.value = false
        }
    }

    fun setExamWeeks(weeks: Float) {
        _examWeeks.value = weeks
    }

    fun setStudyIntensity(intensity: String) {
        _studyIntensity.value = intensity
    }

    fun toggleSNSChannel(channel: String) {
        val current = _selectedSNSChannels.value.toMutableSet()
        if (current.contains(channel)) {
            if (current.size > 1) {
                current.remove(channel)
            }
        } else {
            current.add(channel)
        }
        _selectedSNSChannels.value = current
    }

    fun resetSchedule() {
        _generatedSchedule.value = null
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(CloudMindViewModel::class.java)) {
                        val database = CloudMindDatabase.getInstance(context.applicationContext)
                        val repository = CurriculumRepository(database.curriculumDao())
                        return CloudMindViewModel(repository) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
    }
}
