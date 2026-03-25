package deepresearch.part1

import ai.koog.agents.core.tools.SimpleTool
import ai.koog.agents.core.tools.annotations.LLMDescription
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable

object GetTodaysDate : SimpleTool<GetTodaysDate.Args>(
    argsSerializer = Args.serializer(),
    name = "get_todays_date",
    description = "Gets today's current date and time"
) {
    @Serializable
    data class Args(
        @property:LLMDescription("Pass 'now' to get the current date and time")
        val placeholder: String = "now"
    )

    override suspend fun execute(args: Args): String {
        val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
        val date = now.date
        val time = now.time

        return "Today is ${date.dayOfWeek}, ${date.month} ${date.dayOfMonth}, ${date.year} at ${time.hour}:${time.minute.toString().padStart(2, '0')}"
    }
}

object FamilyCalendar : SimpleTool<FamilyCalendar.Args>(
    argsSerializer = Args.serializer(),
    name = "family_calendar",
    description = "Checks birthday of a family member. Takes a name as input and returns if today is their birthday"
) {
    @Serializable
    data class Args(
        @property:LLMDescription("Name of the family member to check if today is their birthday")
        val name: String
    )

    private val birthdays = mapOf(
        "Alice" to "1990-06-15",
        "Bob" to "1985-12-01",
        "Charlie" to "2000-04-20"
    )

    override suspend fun execute(args: Args): String {
        val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
        val birthdayStr = birthdays[args.name]
        if (birthdayStr != null) {
            val parts = birthdayStr.split("-")
            if (parts.size == 3) {
                val month = parts[1].toIntOrNull()
                val day = parts[2].toIntOrNull()
                if (month == today.monthNumber && day == today.dayOfMonth) {
                    return "Today is ${args.name}'s birthday!"
                }
            }
            return "Today is not ${args.name}'s birthday."
        }
        return "I don't have birthday information for ${args.name}."
    }
}

// Mom's "Phone" - to call venues, caterers, friends
object PhoneTool : SimpleTool<PhoneTool.Args>(
    argsSerializer = Args.serializer(),
    name = "make_phone_call",
    description = "Mom's phone tool to call venues, caterers, friends, or entertainment services for party planning"
) {
    @Serializable
    data class Args(
        @property:LLMDescription("Type of contact: 'venue', 'caterer', 'friend', 'entertainment', 'decoration_store'")
        val contactType: String,
        @property:LLMDescription("What you're calling about (e.g., 'book birthday party venue', 'order birthday cake')")
        val purpose: String
    )

    private val contacts = mapOf(
        "venue" to listOf("Community Center", "Pizza Palace", "Local Park Pavilion", "Chuck E. Cheese"),
        "caterer" to listOf("Sweet Dreams Bakery", "Party Pizza Co.", "Hometown Deli"),
        "entertainment" to listOf("DJ Mike", "Bounce House Rentals", "Face Painting by Sarah"),
        "decoration_store" to listOf("Party City", "Dollar Store", "Walmart"),
        "friend" to listOf("Sarah's Mom", "Jessica's Mom", "Tommy's Dad")
    )

    override suspend fun execute(args: Args): String {
        val availableContacts = contacts[args.contactType] ?: return "I don't have contacts for ${args.contactType}"
        println("📞 Mom is calling ${args.contactType} about: ${args.purpose}")

        return when (args.contactType) {
            "venue" -> {
                val venue = availableContacts.random()
                "Called $venue: Available Saturday 2-6pm for \$150. Includes tables, chairs, and cleanup!"
            }
            "caterer" -> {
                val caterer = availableContacts.random()
                "Called $caterer: Can make a custom birthday cake for \$45, pizza party package for 12 kids is \$80"
            }
            "entertainment" -> {
                val entertainer = availableContacts.random()
                "Called $entertainer: Available for 3-hour party booking at \$200, includes setup and cleanup"
            }
            "decoration_store" -> {
                val store = availableContacts.random()
                "Called $store: Birthday theme decorations in stock - balloons, banners, party hats for about \$50"
            }
            "friend" -> {
                val friend = availableContacts.random()
                "Called $friend: They can help with setup and their kid is excited to come! They'll bring chips and drinks."
            }
            else -> "Called about ${args.purpose} - got some good information!"
        }
    }
}

// Mom's "Car" — to drive places and pick things up
object CarTool : SimpleTool<CarTool.Args>(
    argsSerializer = Args.serializer(),
    name = "drive_to_location",
    description = "Mom's car tool to drive to stores, venues, or other locations to pick things up or handle tasks"
) {
    @Serializable
    data class Args(
        @property:LLMDescription("Where to drive (e.g., 'bakery', 'party store', 'venue', 'grocery store')")
        val destination: String,
        @property:LLMDescription("What to do there (e.g., 'pick up cake', 'buy decorations', 'check out venue')")
        val purpose: String
    )

    override suspend fun execute(args: Args): String {
        println("🚗 Mom is driving to ${args.destination} to ${args.purpose}")

        return when (args.destination.lowercase()) {
            "bakery" -> "Drove to bakery: Picked up the custom birthday cake - it looks amazing! The kids will love it."
            "party store", "party city" -> "Drove to party store: Got balloons, streamers, party hats, and themed decorations. Total: \$52"
            "grocery store" -> "Drove to grocery store: Picked up snacks, drinks, ice cream, and paper plates. Everything we need!"
            "venue" -> "Drove to venue: Checked it out in person - perfect space, clean, and the staff is helpful!"
            "dollar store" -> "Drove to dollar store: Found great budget decorations and party favors for the goodie bags!"
            else -> "Drove to ${args.destination}: Completed task - ${args.purpose}. Everything is coming together!"
        }
    }
}

// Mom's "Computer" — to research and book online
object ComputerTool : SimpleTool<ComputerTool.Args>(
    argsSerializer = Args.serializer(),
    name = "use_computer",
    description = "Mom's computer tool to research party ideas, compare prices, read reviews, or book services online"
) {
    @Serializable
    data class Args(
        @property:LLMDescription("What to research (e.g., 'birthday party themes', 'party venues near me', 'DIY decorations')")
        val searchTopic: String,
        @property:LLMDescription("What to do: 'research', 'book', 'compare_prices', 'read_reviews'")
        val task: String
    )

    override suspend fun execute(args: Args): String {
        println("💻 Mom is using computer to ${args.task} about: ${args.searchTopic}")

        return when (args.task) {
            "research" -> "Researched ${args.searchTopic}: Found great ideas! Pinterest has amazing DIY decorations, and there are themes like superheroes, princess, sports, or gaming that kids love."
            "compare_prices" -> "Compared prices for ${args.searchTopic}: Found the best deals - local venues are cheaper than chains, and buying decorations in bulk saves money!"
            "read_reviews" -> "Read reviews for ${args.searchTopic}: Great feedback! Most parents say kids had amazing time, good value for money, and staff was helpful."
            "book" -> "Booked ${args.searchTopic} online: Confirmed reservation! Got confirmation email and all the details."
            else -> "Used computer for ${args.task}: Got the information we needed for ${args.searchTopic}!"
        }
    }
}

// Mom's "Network of Friends" — to get recommendations and help
object FriendsNetworkTool : SimpleTool<FriendsNetworkTool.Args>(
    argsSerializer = Args.serializer(),
    name = "contact_mom_friends",
    description = "Mom's network tool to get recommendations, ask for help, or send invitations through her mom friends"
) {
    @Serializable
    data class Args(
        @property:LLMDescription("Type of request: 'recommendation', 'help', 'advice', 'invitation'")
        val requestType: String,
        @property:LLMDescription("What you need (e.g., 'birthday venue recommendations', 'help with setup', 'party planning advice')")
        val topic: String
    )

    override suspend fun execute(args: Args): String {
        println("👥 Mom is reaching out to her network for ${args.requestType} about: ${args.topic}")

        return when (args.requestType) {
            "recommendation" -> "Asked mom friends for recommendations: Sarah recommends Pizza Palace (great for kids), Lisa loves the community center (affordable), and Jenny suggests outdoor parties (weather permitting)!"
            "help" -> "Asked for help with ${args.topic}: Three moms volunteered! Sarah will help with decorations, Lisa can assist with setup, and Jenny will help with cleanup."
            "advice" -> "Got advice about ${args.topic}: Experienced moms say keep it simple, have backup activities, and don't forget goodie bags. Most importantly - take lots of pictures!"
            "invitation" -> "Sent invitations through mom network: All the kids' friends are invited! Parents confirmed attendance and offered to help bring snacks and drinks."
            else -> "Contacted mom network about ${args.topic}: Got great support from other parents!"
        }
    }
}

// Mom's "Credit Card" — to make purchases
object CreditCardTool : SimpleTool<CreditCardTool.Args>(
    argsSerializer = Args.serializer(),
    name = "make_purchase",
    description = "Mom's credit card tool to purchase party supplies, food, decorations, or services"
) {
    @Serializable
    data class Args(
        @property:LLMDescription("What to buy (e.g., 'birthday cake', 'decorations', 'venue booking', 'entertainment')")
        val item: String,
        @property:LLMDescription("Cost in dollars")
        val amount: Double,
        @property:LLMDescription("Where purchasing from")
        val store: String
    )

    private var totalSpent = 0.0

    override suspend fun execute(args: Args): String {
        totalSpent += args.amount
        println("💳 Mom is purchasing ${args.item} for $${args.amount} from ${args.store}")

        return "Purchased ${args.item} for $${args.amount} from ${args.store}. " +
                "Transaction approved! Total party budget spent so far: $${String.format("%.2f", totalSpent)}"
    }
}

// Mom's "Planning Brain" — to track and organize everything
object PlanningTool : SimpleTool<PlanningTool.Args>(
    argsSerializer = Args.serializer(),
    name = "party_planning_organizer",
    description = "Mom's organizational tool to create checklists, track progress, adapt plans, and manage timeline"
) {
    @Serializable
    data class Args(
        @property:LLMDescription("Planning task: 'create_checklist', 'check_progress', 'adapt_plan', 'set_timeline'")
        val task: String,
        @property:LLMDescription("Specific details about the planning task")
        val details: String
    )

    override suspend fun execute(args: Args): String {
        println("📋 Mom is organizing: ${args.task} - ${args.details}")

        return when (args.task) {
            "create_checklist" -> {
                """Created party planning checklist:
                Venue: [ ] Book location
                Food: [ ] Order cake, [ ] Plan menu, [ ] Buy snacks
                Decorations: [ ] Choose theme, [ ] Buy supplies, [ ] Set up
                Entertainment: [ ] Book DJ/activities, [ ] Plan games
                Guests: [ ] Send invitations, [ ] Track RSVPs
                Goodie bags: [ ] Buy items, [ ] Assemble bags"""
            }
            "check_progress" -> "Progress check: We've made great progress! Venue is booked, decorations are bought, cake is ordered. Still need to finalize guest list and prepare goodie bags."
            "adapt_plan" -> "Plan adapted for: ${args.details}. No worries! Moms are experts at handling changes. We have backup options and can make it work!"
            "set_timeline" -> {
                """Party timeline set:
                2 weeks before: Send invitations
                1 week before: Confirm venue, order cake, buy decorations
                3 days before: Confirm entertainment, prepare goodie bags
                1 day before: Set up decorations, prepare food
                Party day: Final setup, enjoy the celebration!"""
            }
            else -> "Organized ${args.task}: Everything is under control!"
        }
    }
}
