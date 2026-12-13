package com.aivastu.homearchitect

import com.aivastu.homearchitect.geometry.FloorPlanParser
import com.aivastu.homearchitect.geometry.FloorPlanGenerator
import com.aivastu.homearchitect.geometry.GeometryValidator
import com.aivastu.homearchitect.geometry.Orientation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignTest {
    @Test
    fun parsesExamplePrompt() {
        val prompt = "Create an 80 x 80 feet east-facing house plan. Ground floor: 2 bedrooms 1 kitchen 1 hall 2 bathrooms 1 puja room 1 staircase. First floor: 1 bedroom 1 attached bathroom 1 balcony open terrace."
        val requirements = FloorPlanParser.parse(prompt)

        assertEquals(80f, requirements.plotWidthFeet)
        assertEquals(80f, requirements.plotLengthFeet)
        assertEquals(Orientation.EAST, requirements.orientation)
        assertEquals(2, requirements.floors[0]?.get("bedroom"))
        assertEquals(1, requirements.floors[1]?.get("bedroom"))
    }

    @Test
    fun generatesThreeValidEditableAlternatives() {
        val requirements = FloorPlanParser.parse(
            "Create 60 x 40 feet north-facing house plan with 2 bedrooms 1 kitchen 1 hall 2 bathrooms."
        )
        val alternatives = FloorPlanGenerator.generateAll(requirements)

        assertEquals(3, alternatives.size)
        alternatives.forEach { design ->
            assertTrue(design.floors.isNotEmpty())
            assertTrue(design.floors.flatMap { it.rooms }.all { !it.locked })
            design.floors.forEach { floor ->
                val plot = com.aivastu.homearchitect.geometry.Rect(
                    2f, 2f, requirements.plotWidthFeet - 4f, requirements.plotLengthFeet - 4f
                )
                assertTrue(GeometryValidator.validate(floor, plot).isEmpty())
            }
        }
    }

    @Test
    fun rejectsPlotsTooSmallForGeneratedSetbacks() {
        val requirements = FloorPlanParser.parse("Create 4 x 40 feet north-facing house plan.")

        try {
            FloorPlanGenerator.generateAll(requirements)
            throw AssertionError("Expected invalid plot dimensions to be rejected.")
        } catch (expected: IllegalArgumentException) {
            assertEquals("Plot width must be greater than 4 feet.", expected.message)
        }
    }

    @Test
    fun fallbackWorksForMinimalPrompt() {
        val requirements = FloorPlanParser.parse("2 bedroom house")
        val designs = FloorPlanGenerator.generateAll(requirements)

        assertTrue(designs.flatMap { it.floors }.flatMap { it.rooms }.any {
            it.name.contains("Bedroom")
        })
    }
}
