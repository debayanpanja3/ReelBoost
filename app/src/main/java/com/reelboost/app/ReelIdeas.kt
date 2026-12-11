package com.reelboost.app

object ReelIdeas {
    val niches = listOf(
        "Lifestyle", "Fitness", "Food", "Travel", "Fashion", "Beauty",
        "Tech", "Comedy", "Education", "Business", "Gaming", "Music"
    )

    private val hooks = listOf(
        "Stop scrolling: this {topic} trick took me years to learn",
        "Nobody tells you this about {topic}…",
        "3 {topic} mistakes you're probably making",
        "I tried {topic} for 30 days. Here's what happened",
        "If you care about {topic}, watch this before you waste more time",
        "The {topic} hack I wish I knew sooner",
        "POV: you finally figured out {topic}",
        "Here's why your {topic} isn't working",
        "Do this one thing for better {topic} (takes 10 seconds)",
        "{topic} in 15 seconds. Save this for later",
        "This is the fastest way to get better at {topic}",
        "Be honest: are you still doing {topic} the old way?"
    )

    private val values = listOf(
        "Here's the part most people skip, and it changes everything.",
        "Small tweak, big difference. Try it once and you'll see.",
        "I learned this the hard way so you don't have to.",
        "Quick breakdown so you can start today."
    )

    private val ctas = listOf(
        "Save this for later 📌",
        "Send this to someone who needs it 💬",
        "Follow for more {topic} tips 🔔",
        "Which one will you try first? Tell me below 👇"
    )

    private val broad = listOf(
        "reels", "reelsinstagram", "explorepage", "viral", "trending", "instareels", "reelitfeelit"
    )

    private val nicheTags = mapOf(
        "Lifestyle" to listOf("lifestyle", "dailyroutine", "selfimprovement", "productivity", "mindset", "aesthetic"),
        "Fitness" to listOf("fitness", "workout", "gym", "fitnessmotivation", "homeworkout", "healthylifestyle"),
        "Food" to listOf("foodie", "recipe", "easyrecipes", "foodreels", "streetfood", "homecooking"),
        "Travel" to listOf("travel", "wanderlust", "traveltips", "budgettravel", "explore", "traveldiaries"),
        "Fashion" to listOf("fashion", "ootd", "styleinspo", "fashionreels", "outfitideas", "streetstyle"),
        "Beauty" to listOf("beauty", "skincare", "makeuptutorial", "glowup", "beautytips", "grwm"),
        "Tech" to listOf("tech", "gadgets", "techreview", "techtips", "ai", "smartphone"),
        "Comedy" to listOf("funny", "comedy", "relatable", "memes", "funnyreels", "humor"),
        "Education" to listOf("learnontiktok", "education", "studytips", "didyouknow", "knowledge", "learnsomethingnew"),
        "Business" to listOf("business", "entrepreneur", "smallbusiness", "marketingtips", "sidehustle", "growthmindset"),
        "Gaming" to listOf("gaming", "gamer", "gameplay", "mobilegaming", "gamingreels", "streamer"),
        "Music" to listOf("music", "musician", "singing", "cover", "newmusic", "musicreels")
    )

    fun hooks(topic: String, n: Int = 5): List<String> =
        hooks.shuffled().take(n).map { it.replace("{topic}", topic) }

    fun caption(topic: String): String {
        val hook = hooks.random().replace("{topic}", topic)
        val value = values.random()
        val cta = ctas.random().replace("{topic}", topic)
        return "$hook\n\n$value\n\n$cta"
    }

    fun hashtags(topic: String, niche: String, count: Int): List<String> {
        val words = topic.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length > 2 }
        val joined = words.joinToString("")
        val own = if (joined.isEmpty()) emptyList()
        else listOf(joined, joined + "tips", joined + "ideas", joined + "reels")
        val nicheList = (nicheTags[niche] ?: emptyList()).shuffled()
        val bigList = broad.shuffled()

        val nOwn = maxOf(1, (count * 0.3f).toInt())
        val nNiche = maxOf(1, (count * 0.4f).toInt())
        val result = LinkedHashSet<String>()
        result.addAll(own.take(nOwn))
        result.addAll(nicheList.take(nNiche))
        result.addAll(bigList.take(count - result.size))
        for (t in own + nicheList + bigList) {
            if (result.size >= count) break
            result.add(t)
        }
        return result.take(count).map { "#$it" }
    }
}
