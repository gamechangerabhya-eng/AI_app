package com.aivastu.homearchitect.geometry

object FloorPlanParser {
    fun parse(prompt: String): Requirements {
        val text = prompt.lowercase()
        val plot = Regex("""(\d+(?:\.\d+)?)\s*(?:x|by|\*)\s*(\d+(?:\.\d+)?)""").find(text)
        val width = plot?.groupValues?.get(1)?.toFloatOrNull() ?: 60f
        val length = plot?.groupValues?.get(2)?.toFloatOrNull() ?: 40f
        val orientation = when {
            Regex("""\b(north|uttar)\s*[- ]?facing\b""").containsMatchIn(text) -> Orientation.NORTH
            Regex("""\b(south|dakshin)\s*[- ]?facing\b""").containsMatchIn(text) -> Orientation.SOUTH
            Regex("""\b(west|paschim)\s*[- ]?facing\b""").containsMatchIn(text) -> Orientation.WEST
            else -> Orientation.EAST
        }
        val ground = mutableMapOf<String, Int>()
        val first = mutableMapOf<String, Int>()
        val roomPatterns = listOf(
            "bedroom" to Regex("""(\d+)\s*(?:bed(?:room)?s?|bed rooms?)"""),
            "kitchen" to Regex("""(\d+)\s*(?:kitchen(?:s)?|cooking(?: room)?s?)"""),
            "hall" to Regex("""(\d+)\s*(?:hall(?:s)?|living(?: room)?s?)"""),
            "bathroom" to Regex("""(\d+)\s*(?:bath(?:room)?s?|toilet(?:s)?|washroom(?:s)? )"""),
            "puja" to Regex("""(\d+)\s*(?:puja|pooja|prayer)(?: room)?(?:s)?"""),
            "balcony" to Regex("""(\d+)\s*balcon(?:y|ies)"""),
            "terrace" to Regex("""(\d+)\s*(?:open\s+)?terrace(?:s)?""")
        )
        var firstSection = text.substringAfter("first floor", text)
        val groundSection = text.substringBefore("first floor", text)
        if (text.contains("first floor") && firstSection == text) firstSection = text
        for ((key, pattern) in roomPatterns) {
            val groundMatch = pattern.find(groundSection)
            if (groundMatch != null) ground[key] = groundMatch.groupValues[1].toInt()
            val firstMatch = pattern.find(firstSection)
            if (firstMatch != null) first[key] = firstMatch.groupValues[1].toInt()
        }
        if (!text.contains("bedroom") && !text.contains("kitchen") && !text.contains("hall")) {
            ground.putAll(mapOf("bedroom" to 2, "kitchen" to 1, "hall" to 1, "bathroom" to 2))
        }
        val floorMap = mutableMapOf<Int, Map<String, Int>>()
        floorMap[0] = ground.ifEmpty { mapOf("bedroom" to 2, "kitchen" to 1, "hall" to 1, "bathroom" to 2) }
        if (text.contains("first floor") || first.isNotEmpty()) floorMap[1] = first.ifEmpty { mapOf("bedroom" to 1, "bathroom" to 1, "balcony" to 1) }
        val mode = when {
            text.contains("strict vastu") -> VastuMode.STRICT
            text.contains("minimal vastu") -> VastuMode.MINIMAL
            text.contains("no vastu") || text.contains("vastu disabled") -> VastuMode.DISABLED
            else -> VastuMode.BALANCED
        }
        return Requirements(
            plotWidthFeet = width,
            plotLengthFeet = length,
            orientation = orientation,
            floors = floorMap,
            vastuMode = mode,
            staircase = text.contains("stair") || text.contains("staircase"),
            parking = text.contains("parking") || text.contains("car"),
            terrace = text.contains("terrace") || text.contains("open terrace")
        )
    }
}
