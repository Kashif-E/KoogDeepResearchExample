package deepresearch

import ai.koog.agents.core.tools.SimpleTool
import ai.koog.agents.core.tools.annotations.LLMDescription
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy

// ============================================================
// Tavily API DTOs
// ============================================================

@Serializable
data class TavilySearchRequest(
    val query: String,
    val api_key: String,
    val search_depth: String = "advanced",
    val include_answer: Boolean = true,
    val max_results: Int = 5
)

@Serializable
data class TavilySearchResponse(
    val answer: String? = null,
    val results: List<TavilyResult> = emptyList()
)

@Serializable
data class TavilyResult(
    val title: String = "",
    val url: String = "",
    val content: String = "",
    val score: Double = 0.0
)

// ============================================================
// Shared HTTP client
// ============================================================

@OptIn(ExperimentalSerializationApi::class)
private val tavilyJson = Json {
    ignoreUnknownKeys = true
    prettyPrint = false
    explicitNulls = false
    namingStrategy = JsonNamingStrategy.SnakeCase
}

private val httpClient = HttpClient {
    install(ContentNegotiation) {
        json(tavilyJson)
    }
}

private val tavilyApiKey: String
    get() = System.getProperty("TAVILY_API_KEY")
        ?: System.getenv("TAVILY_API_KEY")
        ?: error("TAVILY_API_KEY not set in gradle.properties or environment")

// ============================================================
// Web Search Tool — powered by Tavily
// ============================================================

object WebSearchTool : SimpleTool<WebSearchTool.Args>(
    argsSerializer = Args.serializer(),
    name = "web_search",
    description = "Searches the web and returns detailed results with titles, URLs, and content snippets. Use specific, detailed queries for best results. Call multiple times with different queries to get full coverage."
) {
    @Serializable
    data class Args(
        @property:LLMDescription("A specific, detailed search query. Use quotes for exact phrases. Include year for recent info.")
        val query: String
    )

    override suspend fun execute(args: Args): String {
        println("  Searching Tavily for: ${args.query}")

        val response = httpClient.post("https://api.tavily.com/search") {
            contentType(ContentType.Application.Json)
            setBody(
                TavilySearchRequest(
                    query = args.query,
                    api_key = tavilyApiKey,
                    max_results = 8
                )
            )
        }.body<TavilySearchResponse>()

        val sb = StringBuilder()
        if (response.answer != null) {
            sb.appendLine("AI-generated answer: ${response.answer}")
            sb.appendLine()
        }
        response.results.forEachIndexed { i, result ->
            sb.appendLine("${i + 1}. [${result.title}](${result.url})")
            sb.appendLine("   ${result.content}")
            sb.appendLine()
        }

        return sb.toString().ifBlank { "No results found for \"${args.query}\"" }
    }
}

// ============================================================
// Read Source Tool — deep-reads a source via Tavily
// ============================================================

object ReadSourceTool : SimpleTool<ReadSourceTool.Args>(
    argsSerializer = Args.serializer(),
    name = "read_source",
    description = "Deep-reads a specific source or topic by performing a focused search. Returns detailed content extracts. Use this after web_search to dive deeper into promising results."
) {
    @Serializable
    data class Args(
        @property:LLMDescription("The URL, domain, or topic to deep-read. For a specific site use the URL or domain. For a topic use descriptive keywords.")
        val source: String,
        @property:LLMDescription("Specific aspect to focus on. Be precise: 'performance benchmarks comparing X vs Y' not just 'performance'")
        val focusArea: String
    )

    override suspend fun execute(args: Args): String {
        println("  Reading source: ${args.source} | Focus: ${args.focusArea}")

        val query = if (args.source.startsWith("http") || args.source.contains(".")) {
            "${args.focusArea} site:${args.source}"
        } else {
            "${args.source} ${args.focusArea}"
        }

        val response = httpClient.post("https://api.tavily.com/search") {
            contentType(ContentType.Application.Json)
            setBody(
                TavilySearchRequest(
                    query = query,
                    api_key = tavilyApiKey,
                    search_depth = "advanced",
                    max_results = 5
                )
            )
        }.body<TavilySearchResponse>()

        val sb = StringBuilder()
        sb.appendLine("Deep-read of \"${args.source}\" focusing on ${args.focusArea}:")
        sb.appendLine()
        if (response.answer != null) {
            sb.appendLine("Summary: ${response.answer}")
            sb.appendLine()
        }
        response.results.forEach { result ->
            sb.appendLine("Source: ${result.title} (${result.url})")
            sb.appendLine(result.content)
            sb.appendLine()
        }

        return sb.toString().ifBlank {
            "Could not extract content from \"${args.source}\" for focus area \"${args.focusArea}\""
        }
    }
}

// ============================================================
// Note Tool — external memory that survives history compression
// ============================================================

object NoteTool : SimpleTool<NoteTool.Args>(
    argsSerializer = Args.serializer(),
    name = "save_note",
    description = "Saves a research note. IMPORTANT: Save notes with specific facts, numbers, quotes, and source URLs — not vague summaries. Each note should contain concrete, citable information."
) {
    @Serializable
    data class Args(
        @property:LLMDescription("A specific, descriptive title. Bad: 'Performance'. Good: 'Kotlin/Native 2.0 compilation is 2x faster than 1.9'")
        val title: String,
        @property:LLMDescription("Detailed content with specific facts, numbers, dates, quotes, comparisons, and source URLs. Include concrete evidence, not vague claims.")
        val content: String,
        @property:LLMDescription("Category: 'finding' (verified fact), 'question' (needs more research), 'source' (useful reference), 'insight' (your analysis), 'contradiction' (conflicting info)")
        val category: String
    )

    private val notes = mutableListOf<Triple<String, String, String>>()

    override suspend fun execute(args: Args): String {
        notes.add(Triple(args.title, args.content, args.category))
        println("  Note saved: [${args.category}] ${args.title}")
        return "Note saved successfully. Total notes: ${notes.size}. Category: ${args.category}"
    }

    fun getAllNotes(): List<Triple<String, String, String>> = notes.toList()

    fun clear() {
        notes.clear()
    }
}
