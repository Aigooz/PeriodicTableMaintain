package io.github.periodictable.maintain

import io.github.periodictable.maintain.data.ChemistryReferenceParser
import io.github.periodictable.maintain.data.ElementExtendedPropertiesParser
import io.github.periodictable.maintain.data.ElementJsonParser
import io.github.periodictable.maintain.data.ElementPropertiesParser
import io.github.periodictable.maintain.data.MolecularDipoleParser
import io.github.periodictable.maintain.ui.MaintainState
import io.github.periodictable.maintain.ui.ReferenceCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ReferenceCatalogContractTest {
    @Test
    fun productionCatalogContainsFifteenPopulatedInteractiveTables() {
        val catalog = productionCatalog()

        assertEquals(
            "available table ids: ${catalog.tables.map { it.id }}",
            15,
            catalog.tables.size,
        )
        assertEquals(catalog.tables.size, catalog.tables.map { it.id }.distinct().size)
        assertTrue(catalog.tables.all { it.rows.isNotEmpty() })
        assertTrue(catalog.tables.all { it.columns.isNotEmpty() })
        assertTrue(catalog.tables.all { table -> catalog.categories.any { it.id == table.categoryId } })
    }

    @Test
    fun correctedScientificTablesKeepTheRightColumnsAndMeaning() {
        val catalog = productionCatalog()

        val qualitative = catalog.tables.first { it.id == "qualitative" }
        assertTrue(qualitative.rows.all { it.cells.first() == it.header })
        assertTrue(qualitative.rows.all { it.copy(cells = it.cells.drop(1)).cells.size == 3 })

        val reductionSeries = catalog.tables.first { it.id == "activity-series" }
        assertEquals("标准还原半反应序", reductionSeries.title)
        assertTrue(reductionSeries.description.contains("氧化还原电对"))
        assertTrue(reductionSeries.description.contains("非金属"))

        val neutron = catalog.tables.first { it.id == "neutron-cross-section" }
        assertTrue(neutron.description.contains("条件"))
        assertTrue(neutron.rows.all { it.cells.last() == "来源报告值；条件未区分" })
    }

    private fun productionCatalog(): ReferenceCatalog {
        val elements = ElementJsonParser.parse(locateAsset("elements_base.json").readText())
        val properties = ElementPropertiesParser.parse(
            locateAsset("elements_properties.json").readText(),
        )
        val extended = ElementExtendedPropertiesParser.parse(
            locateAsset("elements_extended_properties.json").readText(),
        )
        val references = ChemistryReferenceParser.parse(
            locateAsset("chemistry_reference.json").readText(),
        )
        val dipoles = MolecularDipoleParser.parse(
            locateAsset("molecular_dipoles.json").readText(),
        )
        return referenceCatalog(
            MaintainState(
                elements = elements,
                elementProperties = properties.byElement,
                elementExtendedProperties = extended.byElement,
                chemistryReferences = references,
                molecularDipoles = dipoles,
            ),
        )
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
