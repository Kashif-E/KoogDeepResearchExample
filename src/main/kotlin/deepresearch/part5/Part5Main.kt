package deepresearch.part5

import ai.koog.agents.chatMemory.feature.ChatMemory
import ai.koog.agents.chatMemory.feature.InMemoryChatHistoryProvider
import ai.koog.agents.core.agent.AIAgent
import ai.koog.agents.core.agent.config.AIAgentConfig
import ai.koog.agents.core.dsl.builder.forwardTo
import ai.koog.agents.core.dsl.builder.strategy
import ai.koog.agents.core.dsl.extension.HistoryCompressionStrategy
import ai.koog.agents.core.dsl.extension.nodeLLMCompressHistory
import ai.koog.agents.core.tools.ToolRegistry
import ai.koog.agents.ext.agent.CriticResult
import ai.koog.agents.ext.agent.subgraphWithTask
import ai.koog.agents.ext.agent.subgraphWithVerification
import ai.koog.agents.ext.tool.SayToUser
import ai.koog.agents.features.eventHandler.feature.EventHandler
import ai.koog.agents.features.tracing.feature.Tracing
import ai.koog.agents.features.tracing.writer.TraceFeatureMessageLogWriter
import ai.koog.prompt.dsl.prompt
import ai.koog.prompt.executor.llms.all.simpleOllamaAIExecutor
import ai.koog.prompt.llm.LLMCapability
import ai.koog.prompt.llm.LLMProvider
import ai.koog.prompt.llm.LLModel
import ai.koog.prompt.params.LLMParams
import deepresearch.NoteTool
import deepresearch.ReadSourceTool
import deepresearch.WebSearchTool
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.runBlocking

// ============================================================
// Final Research Strategy with Verification + Compression
// (Article Part 5 — The Grand Finale)
// ============================================================

fun createFinalResearchStrategy() = strategy<String, String>("deep-research-final") {

    val planningTools = listOf(SayToUser)
    val investigationTools = listOf(WebSearchTool, ReadSourceTool, NoteTool, SayToUser)
    val synthesisTools = listOf(NoteTool, SayToUser)
    val verificationTools = listOf(SayToUser)

    val planPhase by subgraphWithTask<String, String>(
        tools = planningTools,
        assistantResponseRepeatMax = 10
    ) { topic ->
        """You are a research planner. Break this research question into 3-5 specific sub-questions:

        "$topic"

        CRITICAL: You MUST call the finalize_task_result tool with your numbered list. ONLY use tools, do NOT respond with plain text."""
    }

    val investigatePhase by subgraphWithTask<String, String>(
        tools = investigationTools,
        assistantResponseRepeatMax = 10
    ) { planOutput ->
        """You are a thorough researcher. Investigate these sub-questions:

        $planOutput

        For EACH sub-question: use web_search, read_source, and save_note tools.
        When done, call finalize_task_result with your summary. ONLY use tools, do NOT respond with plain text."""
    }

    val compress by nodeLLMCompressHistory<String>(
        strategy = HistoryCompressionStrategy.FromLastNMessages(15)
    )

    val synthesizePhase by subgraphWithTask<String, String>(
        tools = synthesisTools,
        assistantResponseRepeatMax = 10
    ) { findings ->
        """You are a research synthesizer. Create a detailed report from:

        $findings

        Include: Executive Summary, Key Findings, Analysis, Conclusions.
        Call finalize_task_result with the complete report. ONLY use tools, do NOT respond with plain text."""
    }

    val verifyPhase by subgraphWithVerification<String>(
        tools = verificationTools,
        assistantResponseRepeatMax = 10
    ) { report ->
        """Evaluate this research report:

        $report

        Check: Are sub-questions answered? Evidence present? Contradictions? Thorough analysis?
        Mark isCorrect true if acceptable, false otherwise. ONLY use tools."""
    }

    val fixPhase by subgraphWithTask<CriticResult<String>, String>(
        tools = synthesisTools,
        assistantResponseRepeatMax = 10
    ) { criticResult ->
        """Revise this report based on reviewer feedback:

        REPORT: ${criticResult.input}
        FEEDBACK: ${criticResult.feedback}

        Address all concerns. Call finalize_task_result with the improved report. ONLY use tools."""
    }

    edge(nodeStart forwardTo planPhase)
    edge(planPhase forwardTo investigatePhase)
    edge(investigatePhase forwardTo compress)
    edge(compress forwardTo synthesizePhase)
    edge(synthesizePhase forwardTo verifyPhase)
    edge(verifyPhase forwardTo nodeFinish onCondition { it.successful } transformed { it.input })
    edge(verifyPhase forwardTo fixPhase onCondition { !it.successful })
    edge(fixPhase forwardTo nodeFinish transformed { it })
}

// ============================================================
// Main — Part 5: Putting It All Together
// ============================================================

private val logger = KotlinLogging.logger("DeepResearch-Part5")

fun main(): Unit = runBlocking {
    val llm = LLModel(
        provider = LLMProvider.Ollama,
        id = "qwen3-coder:480b-cloud",
        capabilities = listOf(
            LLMCapability.Temperature,
            LLMCapability.Schema.JSON.Basic,
            LLMCapability.Tools,
        )
    )

    simpleOllamaAIExecutor().use { executor ->

        val agentConfig = AIAgentConfig(
            prompt = prompt(
                id = "deep-researcher-final",
                params = LLMParams(temperature = 0.3)
            ) {
                system(content = """You are a deep research agent with memory, verification,
                and full tooling.

                Your process:
                1. Break topics into sub-questions
                2. Investigate each thoroughly using tools
                3. Synthesize into a full report
                4. Self-verify quality — fix issues if found

                Be thorough, precise, and organized.""")
            },
            model = llm,
            maxAgentIterations = 150
        )

        val toolRegistry = ToolRegistry {
            tool(WebSearchTool)
            tool(ReadSourceTool)
            tool(NoteTool)
            tool(SayToUser)
        }

        val researcher = AIAgent(
            promptExecutor = executor,
            strategy = createFinalResearchStrategy(),
            agentConfig = agentConfig,
            toolRegistry = toolRegistry
        ) {
            install(ChatMemory) {
                chatHistoryProvider = InMemoryChatHistoryProvider()
                windowSize(20)
            }

            install(Tracing) {
                addMessageProcessor(TraceFeatureMessageLogWriter(logger))
            }

            install(EventHandler) {
                onAgentStarting { _ ->
                    println("Deep Research Agent v5 — Starting")
                    println("=".repeat(50))
                }

                onSubgraphExecutionStarting { context ->
                    println("\nPhase: ${context.subgraph.name}")
                }

                onSubgraphExecutionCompleted { context ->
                    println("[OK] Complete: ${context.subgraph.name}")
                }

                onToolCallStarting { context ->
                    println("  [Tool] ${context.toolName}")
                }

                onToolCallFailed { context ->
                    println("  [FAIL] ${context.toolName}: ${context.message}")
                }

                onAgentCompleted { _ ->
                    println("\n" + "=".repeat(50))
                    println("[Done] Research complete!")
                }

                onAgentExecutionFailed { context ->
                    println("\n[Error] Failed: ${context.throwable.message}")
                }
            }
        }

        println("Deep Research Agent — Final Version")
        println("All features: subgraphs, verification, memory, tracing, events")
        println()
        println("Enter your research topic:")
        val topic = readlnOrNull()
            ?: "What are the best practices for building AI agents with Kotlin?"

        println("\nResearching: $topic\n")
        NoteTool.clear()

        val result = researcher.run(topic)

        println("\n" + "=".repeat(60))
        println("RESEARCH REPORT")
        println("=".repeat(60))
        println(result)

        val notes = NoteTool.getAllNotes()
        if (notes.isNotEmpty()) {
            println("\n" + "=".repeat(60))
            println("RESEARCH NOTES (${notes.size} total)")
            println("=".repeat(60))
            notes.forEach { (title, content, category) ->
                println("[$category] $title")
                println("  $content")
                println()
            }
        }
    }
}
