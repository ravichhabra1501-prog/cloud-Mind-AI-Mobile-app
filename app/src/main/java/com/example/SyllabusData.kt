package com.example

fun getArchNodeDetails(id: String): ArchNodeDetail {
    return when (id) {
        "node1" -> ArchNodeDetail(
            title = "📍 AWS S3 Event Pipeline:",
            techDetails = "S3 Bucket Event -> Lambda Target ARN (s3:ObjectCreated:*)",
            learningOutcome = "Learn how files uploaded to cloud storage trigger automated serverless workloads instantly. No polling servers required!"
        )
        "node2" -> ArchNodeDetail(
            title = "📍 Claude Parse Logic & DynamoDB Schemas:",
            techDetails = "Claude API call (temperature: 0.1) -> DynamoDB PutItem request",
            learningOutcome = "Master structured JSON extraction from raw PDF byte arrays. Map syllabus schemas into DynamoDB partition & sort key indices."
        )
        "node3" -> ArchNodeDetail(
            title = "📍 LangChain ReAct search loop:",
            techDetails = "LangChain Custom Agent -> Tavily Web Search -> Text chunking",
            learningOutcome = "Understand how autonomous LLM agents leverage external tools to search online resource logs, avoiding promotional spam or outdated pages."
        )
        "node4" -> ArchNodeDetail(
            title = "📍 Pinecone Vector Embeddings (RAG):",
            techDetails = "OpenAI text-embedding-3-small -> Pinecone upsert -> Chat Context Retrieval",
            learningOutcome = "Master document segmenting (chunk size: 500), embedding distance algorithms, and how to query context directories in real time."
        )
        else -> ArchNodeDetail("", "", "")
    }
}

fun getSyllabusData(): List<WeeklyCurriculum> {
    return listOf(
        WeeklyCurriculum(
            weekNumber = 1,
            theme = "Foundations, Cloud Setup & S3 Pipelines",
            description = "Overview of the CloudMind serverless design on AWS, S3 buckets, and setting up python runtime triggers.",
            sessions = listOf(
                StudySession(
                    id = "w1s1",
                    title = "AWS Console & SAM CLI Setup",
                    summary = "Provision IAM roles, configure API secret variables, and install AWS SAM/CDK.",
                    labTitle = "Local SAM Init",
                    labSummary = "Deploy a local skeleton Lambda using the SAM CLI toolkit."
                ),
                StudySession(
                    id = "w1s2",
                    title = "S3 Storage Event Bindings",
                    summary = "Create an S3 bucket configured to publish JSON event files.",
                    labTitle = "S3 Bucket Deploy",
                    labSummary = "Validate that adding files to S3 triggers Lambda executions automatically."
                )
            )
        ),
        WeeklyCurriculum(
            weekNumber = 2,
            theme = "LLM Schema Parsers & DynamoDB NoSQL",
            description = "Configure Claude's LLM parameters to parse Messy PDF Syllabus text arrays into robust structured JSON schemas.",
            sessions = listOf(
                StudySession(
                    id = "w2s1",
                    title = "Structured Prompt Schemas",
                    summary = "Prompt engineering with schema parameters to parse topics, grades, and deadlines.",
                    labTitle = "Claude Parse Sandbox",
                    labSummary = "Test PDF parsing locally in a terminal notebook."
                ),
                StudySession(
                    id = "w2s2",
                    title = "DynamoDB NoSQL Schemas",
                    summary = "Design single-table DynamoDB indexes for syllabus milestones.",
                    labTitle = "DynamoDB Active Binding",
                    labSummary = "Bind Lambda parsing results directly into DynamoDB databases."
                )
            )
        ),
        WeeklyCurriculum(
            weekNumber = 3,
            theme = "LangChain Agents & Tavily Web Search",
            description = "Build autonomous study guides. Wire LangChain agents to search Tavily for curated supplemental study items.",
            sessions = listOf(
                StudySession(
                    id = "w3s1",
                    title = "Autonomous ReAct Agents",
                    summary = "Implement custom Agent loops that can autonomously invoke web searching tools.",
                    labTitle = "Search Tool Bind",
                    labSummary = "Integrate the Tavily Search SDK in Python Lambda environments."
                ),
                StudySession(
                    id = "w3s2",
                    title = "Automated Study Deck Logging",
                    summary = "Summarize search articles into card logs and update DynamoDB databases.",
                    labTitle = "Decks Pipeline Run",
                    labSummary = "Run an agent to search, parse, and upload 5 topic study decks."
                )
            )
        ),
        WeeklyCurriculum(
            weekNumber = 4,
            theme = "RAG Vectors & Pinecone Q&A",
            description = "Chunk study cards and lecture notes. Index them in Pinecone for real-time semantic RAG Q&A loops.",
            sessions = listOf(
                StudySession(
                    id = "w4s1",
                    title = "Chunking & Vector Embeddings",
                    summary = "Divide PDFs into semantic text segments and generate vector embeddings.",
                    labTitle = "Embeddings Pipeline",
                    labSummary = "Embed 50 text chunks using an OpenAI or Cohere endpoint model."
                ),
                StudySession(
                    id = "w4s2",
                    title = "Pinecone Chat Rooms",
                    summary = "Bind Pinecone indexes to a search API Gateway /chat REST interface.",
                    labTitle = "Live RAG Chat REST",
                    labSummary = "Query Pinecone for context-augmented responses in the UI."
                )
            )
        ),
        WeeklyCurriculum(
            weekNumber = 5,
            theme = "SNS Email Reminders & Adaptive Testing",
            description = "Schedule crons with EventBridge, broadcast daily summaries with SNS, and generate adaptive difficulty quizzes.",
            sessions = listOf(
                StudySession(
                    id = "w5s1",
                    title = "Daily EventBridge Crons",
                    summary = "Configure EventBridge triggers to run checks every morning.",
                    labTitle = "Daily Audit Rule",
                    labSummary = "Map EventBridge crons directly to study schedulers."
                ),
                StudySession(
                    id = "w5s2",
                    title = "SNS Topic Broadcasts",
                    summary = "Dispatch text messages or formatted email templates automatically using AWS SNS.",
                    labTitle = "SNS Email Dispatch",
                    labSummary = "Validate SNS triggers are received safely by students."
                )
            )
        ),
        WeeklyCurriculum(
            weekNumber = 6,
            theme = "Security, React Frontends & Cloud Deployment",
            description = "Enable proper CORS, secure API endpoints with JWT, build a React frontend, and deploy using CDK CI/CD.",
            sessions = listOf(
                StudySession(
                    id = "w6s1",
                    title = "API Gateway CORS & JWT Security",
                    summary = "Secure REST APIs with CORS constraints and token authentication.",
                    labTitle = "Secured REST Endpoint",
                    labSummary = "Authorize mock requests via JWT payload tests."
                ),
                StudySession(
                    id = "w6s2",
                    title = "CDK / SAM Cloud Synthesis",
                    summary = "Synthesize all AWS resources as Infrastructure as Code for 1-click deploys.",
                    labTitle = "AWS Cloud Deploy",
                    labSummary = "Execute your SAM deploy script to produce the live CloudMind endpoint!"
                )
            )
        )
    )
}

fun getQuizQuestions(): List<QuizQuestion> {
    return listOf(
        QuizQuestion(
            id = 1,
            question = "Which AWS service is used to trigger a Lambda function immediately when a syllabus PDF is uploaded to CloudMind?",
            options = listOf("AWS EventBridge", "AWS S3 Bucket Notification", "AWS DynamoDB Stream", "AWS SNS"),
            correctAnswerIndex = 1,
            explanation = "AWS S3 Bucket Notifications publish event payloads directly when objects are created (`s3:ObjectCreated:*`), instantly triggering target AWS Lambda handler functions without any server polling."
        ),
        QuizQuestion(
            id = 2,
            question = "What primary role does the Vector Database (Pinecone/FAISS) perform in the CloudMind RAG pipeline?",
            options = listOf(
                "It runs the Claude LLM locally",
                "It stores text chunk embeddings for fast semantic lookup",
                "It handles secure user authentication",
                "It stores raw S3 syllabus files"
            ),
            correctAnswerIndex = 1,
            explanation = "Vector databases specialize in storing text embeddings and conducting fast mathematical searches (like cosine similarity) to retrieve semantic context chunks matching user queries."
        ),
        QuizQuestion(
            id = 3,
            question = "Which search engine API is utilized autonomously by our LangChain agent to find curated online articles?",
            options = listOf("Tavily Search API", "Claude API", "AWS API Gateway", "DynamoDB Index API"),
            correctAnswerIndex = 0,
            explanation = "Tavily Search API is optimized specifically for LLM agent actions. It returns clean, parsed, and filtered content, bypassing promotional sites and SEO-cluttered search pages."
        ),
        QuizQuestion(
            id = 4,
            question = "How does CloudMind achieve close to $0 operational cost on AWS cloud platforms?",
            options = listOf(
                "By running databases in the local browser cache",
                "By utilizing AWS Free Tier and event-driven serverless architectures",
                "By running on local computer hardware",
                "By bypassing secure auth models"
            ),
            correctAnswerIndex = 1,
            explanation = "AWS Serverless services (S3, Lambda, API Gateway, DynamoDB) charge strictly per request. Combined with the generous AWS Free Tier, low-volume student projects cost practically nothing to host."
        ),
        QuizQuestion(
            id = 5,
            question = "Which AWS component allows CloudMind to perform automated daily study audits and reminder checks at 8:00 AM?",
            options = listOf(
                "AWS API Gateway Route",
                "AWS EventBridge Cron Scheduler Rule",
                "AWS SNS Topic",
                "AWS SQS Queue"
            ),
            correctAnswerIndex = 1,
            explanation = "AWS EventBridge allows setting serverless crons using standard schedules (like `cron(0 8 * * ? *)`) that periodically invoke specific Lambda functions to run checks automatically."
        )
    )
}
