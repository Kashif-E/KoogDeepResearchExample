package deepresearch.part4

import ai.koog.agents.core.agent.AIAgent
import ai.koog.agents.core.agent.config.AIAgentConfig
import ai.koog.agents.core.tools.ToolRegistry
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
import deepresearch.part2.createResearchStrategy
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.runBlocking

// ============================================================
// Main — Part 4: Making Sure It Actually Works
// (Observable agent with tracing + events)
// ============================================================

private val logger = KotlinLogging.logger("DeepResearch-Part4")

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
                id = "observable-researcher",
                params = LLMParams(temperature = 0.3)
            ) {
                system(content = """You are a deep research agent.
                Research topics thoroughly and produce detailed reports.""")
            },
            model = llm,
            maxAgentIterations = 50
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
        ) {
            install(Tracing) {
                addMessageProcessor(TraceFeatureMessageLogWriter(logger))
            }

            install(EventHandler) {
                onSubgraphExecutionStarting { context ->
                    println("\n${"=".repeat(40)}")
                    println("Phase: ${context.subgraph.name}")
                    println("=".repeat(40))
                }

                onToolCallStarting { context ->
                    println("  [Tool] ${context.toolName}(${context.toolArgs})")
                }

                onToolCallCompleted { context ->
                    val preview = context.toolResult?.toString()?.take(80) ?: "no result"
                    println("  [OK] $preview")
                }

                onToolCallFailed { context ->
                    println("  [FAIL] ${context.toolName} failed: ${context.message}")
                }

                onAgentCompleted { _ ->
                    println("\n[Done] Research complete!")
                }

                onAgentExecutionFailed { context ->
                    println("\n[Error] Failed: ${context.throwable.message}")
                }
            }
        }

        println("Observable Deep Research Agent")
        println("Enter your research topic:")
        val topic = readlnOrNull() ?: "AI agents in mobile development"

        NoteTool.clear()

        val result = researcher.run(topic)
        println("\nReport:\n$result")
    }
}
