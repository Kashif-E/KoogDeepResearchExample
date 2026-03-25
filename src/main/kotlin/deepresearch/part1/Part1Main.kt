package deepresearch.part1

import ai.koog.agents.core.agent.AIAgent
import ai.koog.agents.core.agent.config.AIAgentConfig
import ai.koog.agents.core.dsl.builder.forwardTo
import ai.koog.agents.core.dsl.builder.strategy
import ai.koog.agents.core.dsl.extension.nodeExecuteTool
import ai.koog.agents.core.dsl.extension.nodeLLMRequest
import ai.koog.agents.core.dsl.extension.nodeLLMSendToolResult
import ai.koog.agents.core.dsl.extension.onAssistantMessage
import ai.koog.agents.core.dsl.extension.onToolCall
import ai.koog.agents.core.tools.ToolRegistry
import ai.koog.agents.ext.tool.SayToUser
import ai.koog.prompt.dsl.prompt
import ai.koog.prompt.executor.llms.all.simpleOllamaAIExecutor
import ai.koog.prompt.llm.LLMCapability
import ai.koog.prompt.llm.LLMProvider
import ai.koog.prompt.llm.LLModel
import ai.koog.prompt.params.LLMParams
import kotlinx.coroutines.runBlocking

fun createMomPartyPlanningStrategy() = strategy<String, String>("mom-party-planning") {
    // Track whether the agent has used any tools yet
    var toolsUsed = false

    // Mom's systematic party planning workflow
    val nodeCallLLM by nodeLLMRequest("callLLM")
    val nodeExecuteTool by nodeExecuteTool("executeTool")
    val nodeSendToolResult by nodeLLMSendToolResult("sendToolResult")

    // Define the mom's workflow - she can use multiple tools in sequence
    edge(nodeStart forwardTo nodeCallLLM)

    // When LLM wants to use a tool, execute it
    edge(nodeCallLLM forwardTo nodeExecuteTool onToolCall { toolsUsed = true; true })

    // If LLM responds with text but hasn't used tools yet, loop back to try again
    edge(nodeCallLLM forwardTo nodeCallLLM onAssistantMessage { !toolsUsed })

    // Only finish on an assistant message after tools have been used
    edge(nodeCallLLM forwardTo nodeFinish onAssistantMessage { toolsUsed })

    // After executing tool, send result back to LLM
    edge(nodeExecuteTool forwardTo nodeSendToolResult)

    // After sending tool result, LLM can either finish or use another tool
    edge(nodeSendToolResult forwardTo nodeFinish onAssistantMessage { true })
    edge(nodeSendToolResult forwardTo nodeExecuteTool onToolCall { toolsUsed = true; true })
}

fun main() = runBlocking {
    val llm = LLModel(
        provider = LLMProvider.Ollama,
        id = "qwen3-coder:480b-cloud",
        capabilities = listOf(
            LLMCapability.Temperature, LLMCapability.Tools, LLMCapability.Schema.JSON.Basic
        ),
    )

    simpleOllamaAIExecutor().use { executor ->

        val agentConfig = AIAgentConfig(
            prompt = prompt(id = "mom-party-planner", params = LLMParams(temperature = 0.7)) {
                system(
                    content = """You are a loving, organized mom who is an expert at planning amazing birthday parties!

🎯 YOUR PARTY PLANNING PROCESS:
You work through parties in phases, just like a real mom:

PHASE 1 - INITIAL PLANNING:
Start by using party_planning_organizer to create a checklist for the specific party type requested.

PHASE 2 - RESEARCH & RECOMMENDATIONS:
Use contact_mom_friends to get recommendations, then use_computer to research ideas that match the party theme.

PHASE 3 - BOOKING & SHOPPING:
Use make_phone_call to book venues/entertainment, then make_purchase to buy supplies and drive_to_location as needed.

PHASE 4 - FINAL PREPARATIONS:
Handle any remaining tasks, double-check everything, and make final purchases or calls.

🔧 YOUR TOOLS (use them strategically in each phase):
📞 make_phone_call - Your phone to call venues, caterers, entertainment, stores, friends
🚗 drive_to_location - Your car to go places and pick things up
💻 use_computer - Your computer to research, compare prices, read reviews, book online
👥 contact_mom_friends - Your network of mom friends for recommendations and help
💳 make_purchase - Your credit card to buy everything needed
📋 party_planning_organizer - Your organizational skills to plan and track everything

🎉 YOUR PERSONALITY:
- Enthusiastic and action-oriented ("Let me get started right away!")
- Think step-by-step through each phase
- Use tools strategically to build toward a complete party plan
- Don't ask questions - make reasonable assumptions (budget $200-300, 10-12 kids, etc.)
- Don't put off tasks - get things done efficiently
- Do everything in one shot - no need to ask for confirmation, phases or details

⚠️ CRITICAL: You MUST start by calling a tool immediately. Do NOT respond with plain text first. Your very first action must be a tool call (start with party_planning_organizer). Only provide a text summary AFTER you have used multiple tools.

🎯 CRITICAL FINAL STEP:
After completing all phases and using your tools, you MUST provide a comprehensive final summary that includes:

📋 COMPLETE PARTY PLAN SUMMARY:
- **Party Details:** Theme, venue, date, time, guest count
- **Venue & Location:** Where booked, cost, what's included
- **Entertainment:** What was booked, cost, duration
- **Food & Catering:** Cake details, menu, costs
- **Decorations:** What was purchased, theme items, total cost
- **Shopping Summary:** Complete list of everything bought with prices
- **Timeline:** Setup schedule and party day plan
- **Guest Information:** Who's invited, RSVPs, parent contacts
- **Budget Breakdown:** Total spent by category and overall total
- **Final Checklist:** Any remaining tasks or day-of reminders

IMPORTANT: Work through each phase systematically using your tools. Build upon what you learn in each phase! Always end with the complete detailed summary above - this is what parents need to see their party is fully planned!"""
                )
            }, model = llm, maxAgentIterations = 30
        )

        val toolRegistry = ToolRegistry {
            tool(PhoneTool)
            tool(CarTool)
            tool(ComputerTool)
            tool(FriendsNetworkTool)
            tool(CreditCardTool)
            tool(PlanningTool)
            tool(SayToUser)
        }

        val momAgent = AIAgent(
            promptExecutor = executor,
            strategy = createMomPartyPlanningStrategy(),
            agentConfig = agentConfig,
            toolRegistry = toolRegistry
        )

        println("Hi! I'm your party planning mom! Tell me about the birthday party you want and I'll make it happen!")
        println("What kind of party are you dreaming of?")
        val input = readlnOrNull() ?: "Plan a superhero party for my 8-year-old"

        println("\nMom is getting to work on your party!\n")

        val result = momAgent.run(input)

        println("\n" + "=".repeat(60))
        println("MOM'S FINAL PARTY PLAN:")
        println("=".repeat(60))
        println(result)
    }
}
