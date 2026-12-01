package io.github.periodictable.maintain.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ElementDataTest {
    @Test
    fun officialElementsAreContinuousAndValid() {
        val elements = bundledElements()
        assertEquals(118, elements.size)
        assertEquals((1..118).toList(), elements.map { it.atomicNumber })
        assertTrue(ElementJsonParser.validate(elements).isEmpty())
    }

    @Test
    fun symbolsAreUnique() {
        val elements = bundledElements()
        assertEquals(elements.size, elements.map { it.symbol }.distinct().size)
    }

    @Test
    fun parserRejectsDuplicateSymbol() {
        val template = testElements().first()
        ElementJsonParser.validate(listOf(template, template.copy(atomicNumber = 2, symbol = template.symbol)))
            .also { issues ->
                assertTrue(issues.any { it.contains("唯一") })
            }
    }

    @Test
    fun gridCoordinatesAreUniqueAcrossTheOfficialTable() {
        val elements = bundledElements()
        val occupied = mutableSetOf<Pair<Int, Int>>()
        elements.forEach { element ->
            assertTrue("Coordinate out of range for ${element.atomicNumber}", element.gridRow in 1..9)
            assertTrue("Coordinate out of range for ${element.atomicNumber}", element.gridColumn in 1..18)
            assertTrue(
                "Duplicate coordinate at ${element.gridRow},${element.gridColumn}",
                occupied.add(element.gridRow to element.gridColumn),
            )
        }
        assertEquals(118, occupied.size)
    }

    @Test
    fun meltingAndBoilingPointsDoNotContradictWhenBothPresent() {
        bundledElements().forEach { element ->
            val melting = parseKelvin(element.meltingPoint)
            val boiling = parseKelvin(element.boilingPoint)
            if (melting != null && boiling != null) {
                assertTrue(
                    "Element ${element.atomicNumber} (${element.symbol}) has boiling point <= melting point",
                    boiling > melting,
                )
            }
        }
    }

    private fun parseKelvin(value: String): Double? =
        value.removeSuffix(" K").toDoubleOrNull()

    private fun bundledElements(): List<Element> =
        ElementJsonParser.parse(locateAsset("elements_base.json").readText())

    private fun testElements(): List<Element> = (1..118).map { number ->
        Element(
            atomicNumber = number,
            symbol = "S$number",
            nameZh = "元素$number",
            nameEn = "Element$number",
            atomicMass = number.toString(),
            category = ElementCategory.TRANSITION_METAL,
            period = when {
                number <= 2 -> 1
                number <= 10 -> 2
                number <= 18 -> 3
                number <= 36 -> 4
                number <= 54 -> 5
                number <= 86 -> 6
                else -> 7
            },
            group = when {
                number in 1..2 -> number
                number in 57..71 || number in 89..103 -> null
                else -> periodGroup(number)
            },
            block = "s",
            electronConfiguration = "1s1",
            description = "test",
        )
    }

    private fun periodGroup(number: Int): Int = when {
        number in 3..18 -> (number - 3) % 8 + 1
        number in 19..36 -> (number - 19) % 18 + 1
        number in 37..54 -> (number - 37) % 18 + 1
        number in 55..86 -> (number - 55) % 18 + 1
        else -> (number - 87) % 18 + 1
    }

    private fun locateAsset(name: String): File {
        val candidates = listOf(
            File("src/main/assets/$name"),
            File("app/src/main/assets/$name"),
            File("../app/src/main/assets/$name"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: throw AssertionError("Cannot locate $name from ${File(".").absolutePath}")
    }
}
