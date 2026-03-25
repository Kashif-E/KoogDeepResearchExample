package deepresearch.part2

import ai.koog.agents.core.agent.AIAgent
import ai.koog.agents.core.agent.config.AIAgentConfig
import ai.koog.agents.core.dsl.builder.forwardTo
import ai.koog.agents.core.dsl.builder.strategy
import ai.koog.agents.core.tools.ToolRegistry
import ai.koog.agents.ext.agent.subgraphWithTask
import ai.koog.agents.ext.tool.SayToUser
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


fun createResearchStrategy() = strategy<String, String>("deep-research") {

    val planningTools = listOf(SayToUser)
    val investigationTools = listOf(WebSearchTool, ReadSourceTool, NoteTool, SayToUser)
    val synthesisTools = listOf(NoteTool, SayToUser)

    val planPhase by subgraphWithTask<String, String>(
        tools = planningTools,
        assistantResponseRepeatMax = 10
    ) { topic ->
        """You are a research planner. Break this research question into 3-5 specific sub-questions:

        "$topic"

        CRITICAL: You MUST call the finalize_task_result tool with your numbered list. Do NOT respond with plain text. ONLY use tools."""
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

    edge(nodeStart forwardTo planPhase)
    edge(planPhase forwardTo investigatePhase)
    edge(investigatePhase forwardTo synthesizePhase)
    edge(synthesizePhase forwardTo nodeFinish transformed { it })
}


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
                id = "deep-researcher",
                params = LLMParams(temperature = 0.3)
            ) {
                system(
                    content = """You are a deep research agent. Your job is to thoroughly research
                    any topic given to you by:
                    1. Breaking it down into manageable sub-questions
                    2. Investigating each sub-question using available tools
                    3. Synthesizing your findings into a full report

                    Be thorough, accurate, and organized in your research."""
                )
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
            strategy = createResearchStrategy(),
            agentConfig = agentConfig,
            toolRegistry = toolRegistry
        )

        println("Deep Research Agent Ready!")
        println("Enter your research topic:")
        val topic = readlnOrNull()
            ?: "What are the current best practices for state management in Kotlin Multiplatform?"

        println("\nStarting research on: $topic\n")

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
