package com.aivastu.homearchitect.geometry

import com.aivastu.homearchitect.vastu.VastuEngine
import kotlin.math.ceil
import kotlin.math.sqrt

object FloorPlanGenerator {
    fun generateAll(requirements: Requirements): List<HouseDesign> {
        validateRequirements(requirements)
        return listOf(
            generate(requirements, AlternativeKind.VASTU, "Vastu-focused"),
            generate(requirements, AlternativeKind.OPTIMIZED, "Space-optimized"),
            generate(requirements, AlternativeKind.MODERN, "Modern residential")
        )
    }

    private fun validateRequirements(requirements: Requirements) {
        require(requirements.plotWidthFeet.isFinite() && requirements.plotWidthFeet > 4f) {
            "Plot width must be greater than 4 feet."
        }
        require(requirements.plotLengthFeet.isFinite() && requirements.plotLengthFeet > 4f) {
            "Plot length must be greater than 4 feet."
        }
        require(requirements.floors.isNotEmpty()) {
            "At least one floor is required."
        }
        require(requirements.floors.values.all { counts -> counts.values.all { it >= 0 } }) {
            "Room counts cannot be negative."
        }
    }

    private fun generate(
        requirements: Requirements,
        kind: AlternativeKind,
        title: String
    ): HouseDesign {
        val floors = requirements.floors.entries.sortedBy { it.key }.map { (floorNumber, counts) ->
            generateFloor(floorNumber, counts, requirements, kind)
        }
        val initialDesign = HouseDesign(
            id = "${System.currentTimeMillis()}-${kind.name}",
            title = title,
            kind = kind,
            requirements = requirements,
            floors = floors,
            vastu = VastuAssessment(100, emptyList())
        )
        return initialDesign.copy(vastu = VastuEngine.assess(initialDesign))
    }

    private fun generateFloor(
        floorNumber: Int,
        counts: Map<String, Int>,
        requirements: Requirements,
        kind: AlternativeKind
    ): FloorLayout {
        val plotWidth = requirements.plotWidthFeet
        val plotLength = requirements.plotLengthFeet
        val setback = if (kind == AlternativeKind.OPTIMIZED) 1f else 2f
        val plot = Rect(setback, setback, plotWidth - setback * 2f, plotLength - setback * 2f)
        val roomNames = mutableListOf<String>()
        counts.forEach { (roomType, count) ->
            repeat(count) { index ->
                val label = if (roomType == "bedroom" && count > 1) "Bedroom ${index + 1}"
                    else if (roomType == "bathroom" && count > 1) "Bathroom ${index + 1}"
                    else roomType.replaceFirstChar { it.uppercase() }
                roomNames += label
            }
        }
        if (requirements.staircase) roomNames += "Staircase"
        if (requirements.parking && floorNumber == 0) roomNames += "Car Parking"
        if (requirements.terrace && floorNumber > 0) roomNames += "Open Terrace"

        val ordered = if (kind == AlternativeKind.VASTU) vastuOrder(roomNames) else roomNames
        require(ordered.isNotEmpty()) {
            "Floor $floorNumber must contain at least one room."
        }
        val count = ordered.size
        val columns = ceil(sqrt(count.toFloat())).toInt().coerceAtLeast(1)
        val rows = ceil(count.toFloat() / columns).toInt().coerceAtLeast(1)
        val gapX = minOf(1f, plot.width / (columns * 2f))
        val gapY = minOf(1f, plot.height / (rows * 2f))
        val cellWidth = (plot.width - gapX * (columns - 1)) / columns
        val cellHeight = (plot.height - gapY * (rows - 1)) / rows

        val rooms = ordered.mapIndexed { index, name ->
            val col = index % columns
            val row = index / columns
            val requestedWidth = when {
                name.contains("Living") || name.contains("Hall") -> cellWidth * 1.15f
                name.contains("Bathroom") || name.contains("Puja") ->
                    (cellWidth * 0.75f).coerceAtLeast(6f)
                else -> cellWidth
            }
            val width = minOf(requestedWidth, cellWidth)
            val x = plot.x + col * (cellWidth + gapX)
            val y = plot.y + row * (cellHeight + gapY)
            Room(
                id = "f${floorNumber}-r$index",
                floor = floorNumber,
                name = name,
                rect = Rect(x, y, minOf(width, plot.right - x), minOf(cellHeight, plot.bottom - y))
            )
        }

        val walls = rooms.flatMapIndexed { index, room ->
            val r = room.rect
            listOf(
                Wall("f${floorNumber}-w${index}-n", Rect(r.x, r.y, r.width, 0.35f), WallSide.TOP),
                Wall("f${floorNumber}-w${index}-e", Rect(r.right - 0.35f, r.y, 0.35f, r.height), WallSide.RIGHT),
                Wall("f${floorNumber}-w${index}-s", Rect(r.x, r.bottom - 0.35f, r.width, 0.35f), WallSide.BOTTOM),
                Wall("f${floorNumber}-w${index}-w", Rect(r.x, r.y, 0.35f, r.height), WallSide.LEFT)
            )
        }
        val doors = rooms.mapIndexed { index, room ->
            Door("f${floorNumber}-d$index", walls[index * 4].id, room.rect.width / 2f)
        }
        val windows = rooms.mapIndexed { index, room ->
            Window("f${floorNumber}-win$index", walls[index * 4 + 1].id, room.rect.height / 2f)
        }
        val stairs = if (requirements.staircase) listOf(
            Stair("f${floorNumber}-stairs", Rect(plot.right - 8f, plot.bottom - 8f, 7f, 7f))
        ) else emptyList()
        val name = if (floorNumber == 0) "Ground Floor" else "Floor $floorNumber"
        return FloorLayout(floorNumber, name, rooms, walls, doors, windows, stairs)
    }

    private fun vastuOrder(names: List<String>): List<String> {
        val priority = listOf("Puja", "Kitchen", "Staircase", "Master", "Bedroom", "Hall", "Bathroom", "Balcony")
        return names.sortedWith(compareBy { name ->
            priority.indexOfFirst { name.contains(it, true) }.let { if (it < 0) priority.size else it }
        })
    }
}
