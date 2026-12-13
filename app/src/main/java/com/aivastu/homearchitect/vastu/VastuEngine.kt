package com.aivastu.homearchitect.vastu

import com.aivastu.homearchitect.geometry.*
import kotlin.math.max
import kotlin.math.min

object VastuEngine {
    fun preferredZones(roomName: String, plotOrientation: Orientation): List<WallSide> = when {
        roomName.contains("kitchen", true) -> listOf(WallSide.RIGHT, WallSide.BOTTOM)
        roomName.contains("master", true) || roomName.contains("bedroom", true) -> listOf(WallSide.LEFT, WallSide.BOTTOM)
        roomName.contains("puja", true) -> listOf(WallSide.LEFT, WallSide.TOP)
        roomName.contains("living", true) || roomName.contains("hall", true) -> listOf(WallSide.TOP, WallSide.LEFT)
        roomName.contains("bath", true) || roomName.contains("toilet", true) -> listOf(WallSide.RIGHT)
        roomName.contains("stair", true) -> listOf(WallSide.RIGHT, WallSide.BOTTOM)
        roomName.contains("balcony", true) -> listOf(WallSide.TOP)
        else -> listOf(WallSide.TOP)
    }

    fun assess(design: HouseDesign): VastuAssessment {
        val findings = mutableListOf<VastuFinding>()
        var total = 0
        design.floors.forEach { floor ->
            floor.rooms.forEachIndexed { index, room ->
                val preferred = preferredZones(room.name, design.requirements.orientation)
                val actual = directionForRoom(room.rect, design.requirements.plotWidthFeet, design.requirements.plotLengthFeet)
                val score = if (actual in preferred) 100 else 55
                total += score
                findings += VastuFinding(
                    roomId = room.id,
                    roomName = room.name,
                    preferredDirections = preferred,
                    actualDirection = actual,
                    score = score,
                    message = if (actual in preferred)
                        "${room.name} is in a traditionally preferred zone."
                    else
                        "${room.name} is not in its preferred Vastu zone; consider moving it."
                )
            }
        }
        val overall = if (findings.isEmpty()) 100 else min(100, max(0, total / findings.size))
        return VastuAssessment(
            score = if (design.requirements.vastuMode == VastuMode.DISABLED) 100 else overall,
            findings = findings
        )
    }

    private fun directionForRoom(rect: Rect, plotWidth: Float, plotLength: Float): WallSide {
        val cx = rect.x + rect.width / 2f
        val cy = rect.y + rect.height / 2f
        val horizontalBias = cx / plotWidth
        val verticalBias = cy / plotLength
        return if (horizontalBias < 0.35f) WallSide.LEFT
        else if (horizontalBias > 0.65f) WallSide.RIGHT
        else if (verticalBias < 0.35f) WallSide.TOP
        else WallSide.BOTTOM
    }
}
*** End Patch
