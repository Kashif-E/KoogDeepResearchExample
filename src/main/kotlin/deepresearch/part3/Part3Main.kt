package deepresearch.part3

import ai.koog.agents.chatMemory.feature.ChatMemory
import ai.koog.agents.chatMemory.feature.InMemoryChatHistoryProvider
import ai.koog.agents.core.agent.AIAgent
import ai.koog.agents.core.agent.config.AIAgentConfig
import ai.koog.agents.core.dsl.builder.forwardTo
import ai.koog.agents.core.dsl.builder.strategy
import ai.koog.agents.core.tools.ToolRegistry
import ai.koog.agents.ext.agent.CriticResult
import ai.koog.agents.ext.agent.subgraphWithTask
import ai.koog.agents.ext.agent.subgraphWithVerification
import ai.koog.agents.ext.tool.SayToUser
import ai.koog.agents.features.eventHandler.feature.EventHandler
import ai.koog.prompt.dsl.prompt
import ai.koog.prompt.executor.llms.all.simpleOllamaAIExecutor
import ai.koog.prompt.llm.LLMCapability
import ai.koog.prompt.llm.LLMProvider
import ai.koog.prompt.llm.LLModel
import ai.koog.prompt.params.LLMParams
import deepresearch.NoteTool
import deepresearch.ReadSourceTool
import deepresearch.WebSearchTool
import kotlinx.coroutines.runBlocking

// ============================================================
// Verified Research Strategy (Article Part 3)
// ============================================================

fun createVerifiedResearchStrategy() = strategy<String, String>("verified-deep-research") {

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

    val synthesizePhase by subgraphWithTask<String, String>(
        tools = synthesisTools,
        assistantResponseRepeatMax = 10
    ) { findings ->
        """You are a research synthesizer. Based on these findings:

        $findings

        Create a research report with: Executive Summary, Key Findings, Analysis, Conclusions.
        Call finalize_task_result with the complete report. ONLY use tools, do NOT respond with plain text."""
    }

    val verifyPhase by subgraphWithVerification<String>(
        tools = verificationTools,
        assistantResponseRepeatMax = 10
    ) { report ->
        """Evaluate this research report:

        $report

        Check: Are sub-questions answered? Evidence present? Contradictions? Thorough analysis? Supported conclusions?
        Mark isCorrect true if quality is acceptable, false otherwise. ONLY use tools."""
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
    edge(investigatePhase forwardTo synthesizePhase)
    edge(synthesizePhase forwardTo verifyPhase)
    edge(verifyPhase forwardTo nodeFinish onCondition { it.successful } transformed { it.input })
    edge(verifyPhase forwardTo fixPhase onCondition { !it.successful })
    edge(fixPhase forwardTo nodeFinish transformed { it })
}

// ============================================================
// Main — Part 3: Giving Your Agent Memory and Real Tools
// ============================================================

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
                id = "deep-researcher-v3",
                params = LLMParams(temperature = 0.3)
            ) {
                system(content = """You are a deep research agent with memory and self-verification.

            Your research process:
            1. Break down the topic into sub-questions
            2. Investigate each sub-question thoroughly
            3. Synthesize findings into a detailed report
            4. Verify the report quality — fix issues if found

            Be thorough, accurate, and organized.""")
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
            strategy = createVerifiedResearchStrategy(),
            agentConfig = agentConfig,
            toolRegistry = toolRegistry
        ) {
            install(ChatMemory) {
                chatHistoryProvider = InMemoryChatHistoryProvider()
                windowSize(20)
            }

            install(EventHandler) {
                onAgentStarting { println("Research agent starting...") }
                onToolCallStarting { context ->
                    println("  [Tool] ${context.toolName}")
                }
                onAgentCompleted { _ ->
                    println("  [Done] Research complete!")
                }
            }
        }

        println("Deep Research Agent v3 — with Memory & Verification")
        println("Enter your research topic:")
        val topic = readlnOrNull()
            ?: "What are the current best practices for state management in Kotlin Multiplatform?"

        println("\nStarting research on: $topic\n")
        NoteTool.clear()

        val result = researcher.run(topic)

        println("\n" + "=".repeat(60))
        println("VERIFIED RESEARCH REPORT")
        println("=".repeat(60))
        println(result)
    }
}
