package com.aivastu.homearchitect.geometry

import com.aivastu.homearchitect.vastu.VastuEngine
import kotlin.math.ceil
import kotlin.math.sqrt

object FloorPlanGenerator {
    fun generateAll(requirements: Requirements): List<HouseDesign> =
        listOf(
            generate(requirements, AlternativeKind.VASTU, "Vastu-focused"),
            generate(requirements, AlternativeKind.OPTIMIZED, "Space-optimized"),
            generate(requirements, AlternativeKind.MODERN, "Modern residential")
        )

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
        val count = ordered.size.coerceAtLeast(1)
        val columns = ceil(sqrt(count.toFloat())).toInt().coerceAtLeast(1)
        val rows = ceil(count.toFloat() / columns).toInt().coerceAtLeast(1)
        val gap = 1f
        val cellWidth = (plot.width - gap * (columns - 1)) / columns
        val cellHeight = (plot.height - gap * (rows - 1)) / rows

        val rooms = ordered.mapIndexed { index, name ->
            val col = index % columns
            val row = index / columns
            var width = cellWidth
            var height = cellHeight
            if (name.contains("Living") || name.contains("Hall")) {
                width = (width * 1.15f).coerceAtMost(plot.width)
            }
            if (name.contains("Bathroom") || name.contains("Puja")) {
                width = (width * 0.75f).coerceAtLeast(6f)
            }
            val x = plot.x + col * (cellWidth + gap)
            val y = plot.y + row * (cellHeight + gap)
            Room(
                id = "f${floorNumber}-r$index",
                floor = floorNumber,
                name = name,
                rect = Rect(x, y, minOf(width, plot.right - x), minOf(height, plot.bottom - y))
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
