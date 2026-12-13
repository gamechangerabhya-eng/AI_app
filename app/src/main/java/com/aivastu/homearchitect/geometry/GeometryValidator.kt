package com.aivastu.homearchitect.geometry

object GeometryValidator {
    fun validate(layout: FloorLayout, plot: Rect): List<String> {
        val warnings = mutableListOf<String>()
        layout.rooms.forEach { room ->
            val r = room.rect
            if (r.x < plot.x || r.y < plot.y || r.right > plot.right || r.bottom > plot.bottom) {
                warnings += "${room.name} extends beyond the plot boundary."
            }
            if (r.width <= 0f || r.height <= 0f) warnings += "${room.name} has invalid dimensions."
        }
        for (i in layout.rooms.indices) {
            for (j in i + 1 until layout.rooms.size) {
                if (layout.rooms[i].rect.overlaps(layout.rooms[j].rect)) {
                    warnings += "${layout.rooms[i].name} overlaps ${layout.rooms[j].name}."
                }
            }
        }
        if (layout.rooms.isEmpty()) warnings += "The floor has no generated rooms."
        return warnings
    }

    fun canMove(room: Room, candidate: Rect, layout: FloorLayout, plot: Rect): Boolean {
        if (candidate.x < plot.x || candidate.y < plot.y ||
            candidate.right > plot.right || candidate.bottom > plot.bottom
        ) return false
        if (layout.rooms.any { it.id != room.id && it.rect.overlaps(candidate) }) return false
        return true
    }
}
