package com.aivastu.homearchitect.geometry

import kotlin.math.abs

enum class Orientation { NORTH, SOUTH, EAST, WEST }
enum class VastuMode { STRICT, BALANCED, MINIMAL, DISABLED }
enum class WallSide { TOP, RIGHT, BOTTOM, LEFT }
enum class AlternativeKind { VASTU, OPTIMIZED, MODERN }

data class Requirements(
    val plotWidthFeet: Float = 60f,
    val plotLengthFeet: Float = 40f,
    val orientation: Orientation = Orientation.EAST,
    val floors: MutableMap<Int, Map<String, Int>> = mutableMapOf(
        0 to mapOf("bedroom" to 2, "kitchen" to 1, "hall" to 1, "bathroom" to 2, "puja" to 1),
        1 to mapOf("bedroom" to 1, "bathroom" to 1, "balcony" to 1)
    ),
    val vastuMode: VastuMode = VastuMode.BALANCED,
    val staircase: Boolean = true,
    val parking: Boolean = true,
    val terrace: Boolean = true
)

data class Rect(val x: Float, val y: Float, val width: Float, val height: Float) {
    val right get() = x + width
    val bottom get() = y + height
    val area get() = width * height

    fun overlaps(other: Rect): Boolean =
        x < other.right && right > other.x && y < other.bottom && bottom > other.y

    fun containsPoint(px: Float, py: Float) =
        px >= x && px <= right && py >= y && py <= bottom
}

data class Wall(val id: String, val rect: Rect, val side: WallSide)
data class Door(val id: String, val wallId: String, val position: Float, val width: Float = 3f)
data class Window(val id: String, val wallId: String, val position: Float, val width: Float = 4f)
data class Stair(val id: String, val rect: Rect)

data class Room(
    val id: String,
    val floor: Int,
    val name: String,
    val rect: Rect,
    val locked: Boolean = false
) {
    val area: Float get() = rect.area
}

data class FloorLayout(
    val floor: Int,
    val name: String,
    val rooms: List<Room>,
    val walls: List<Wall> = emptyList(),
    val doors: List<Door> = emptyList(),
    val windows: List<Window> = emptyList(),
    val stairs: List<Stair> = emptyList()
) {
    val builtUpArea get() = rooms.sumOf { it.area.toDouble() }.toFloat()
}

data class VastuFinding(
    val roomId: String,
    val roomName: String,
    val preferredDirections: List<WallSide>,
    val actualDirection: WallSide,
    val score: Int,
    val message: String
)

data class VastuAssessment(
    val score: Int,
    val findings: List<VastuFinding>
)

data class HouseDesign(
    val id: String,
    val title: String,
    val kind: AlternativeKind,
    val requirements: Requirements,
    val floors: List<FloorLayout>,
    val vastu: VastuAssessment
) {
    val totalBuiltUpArea get() = floors.sumOf { it.builtUpArea.toDouble() }.toFloat()
}
