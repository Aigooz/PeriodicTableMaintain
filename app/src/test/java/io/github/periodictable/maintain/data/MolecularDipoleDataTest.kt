package io.github.periodictable.maintain.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MolecularDipoleDataTest {
    @Test
    fun bundledDipoleDataParsesWithUniqueIsomerAwareRecords() {
        val data = MolecularDipoleParser.parse(findBundled().readText())

        assertEquals(0, data.rejectedRecords)
        assertTrue(data.molecules.size >= 35)
        assertEquals(data.molecules.size, data.molecules.map { it.id }.distinct().size)
        assertTrue(data.molecules.all {
            it.nameZh.isNotBlank() && it.nameEn.isNotBlank() && it.formula.isNotBlank()
        })
        assertTrue(
            "nameEn fields must remain English labels",
            data.molecules.none { CJK.containsMatchIn(it.nameEn) },
        )
        assertTrue(data.molecules.all { it.dipoleDebye.isFinite() && it.dipoleDebye >= 0.0 })
    }

    @Test
    fun checkedNistReferenceValuesArePresent() {
        val values = MolecularDipoleParser.parse(findBundled().readText())
            .molecules
            .associate { it.id to it.dipoleDebye }

        mapOf(
            "hydrogen" to 0.000,
            "hydrogen-fluoride" to 1.827,
            "hydrogen-chloride" to 1.093,
            "hydrogen-cyanide" to 2.980,
            "water" to 1.857,
            "nitrous-oxide" to 0.161,
            "carbon-dioxide" to 0.000,
            "carbon-monoxide" to 0.112,
            "nitrogen-dioxide" to 0.316,
            "ozone" to 0.530,
            "hydrogen-sulfide" to 0.977,
            "sulfur-dioxide" to 1.633,
            "acetylene" to 0.000,
            "ammonia" to 1.476,
            "methane" to 0.000,
            "chloroform" to 1.040,
            "ethylene" to 0.000,
            "methanol" to 1.672,
            "acetic-acid" to 1.700,
            "benzene" to 0.000,
            "nitric-oxide" to 0.159,
            "formaldehyde" to 2.332,
            "acetonitrile" to 3.919,
            "dimethyl-ether" to 1.302,
            "acetone" to 2.880,
            "pyridine" to 2.190,
            "toluene" to 0.332,
            "phosphorus-trichloride" to 0.560,
        ).forEach { (id, expected) ->
            assertEquals(id, expected, values.getValue(id), 0.0005)
        }
    }

    @Test
    fun debyeConversionIsExactEnoughForTeachingUse() {
        val water = MolecularDipoleParser.parse(findBundled().readText())
            .molecules
            .first { it.id == "water" }

        assertEquals(1.857 * 3.335641e-30, water.dipoleCoulombMetre, 1e-34)
    }

    @Test
    fun malformedDuplicateAndUnknownMethodRecordsAreRejected() {
        val data = MolecularDipoleParser.parse(
            """
            {
              "molecules": [
                {"id":"valid","nameZh":"有效","nameEn":"Valid","formula":"AB","dipoleDebye":1.2,"method":"experimental","phase":"gas"},
                {"id":"valid","nameZh":"重复","nameEn":"Duplicate","formula":"AC","dipoleDebye":1.0,"method":"experimental","phase":"gas"},
                {"id":"negative","nameZh":"负数","nameEn":"Negative","formula":"AD","dipoleDebye":-1.0,"method":"experimental","phase":"gas"},
                {"id":"unknown-method","nameZh":"未知","nameEn":"Unknown","formula":"AE","dipoleDebye":1.0,"method":"other","phase":"gas"},
                {"id":"missing-name","nameEn":"Missing","formula":"AF","dipoleDebye":1.0,"method":"computed","phase":"gas"}
              ]
            }
            """.trimIndent(),
        )

        assertEquals(1, data.molecules.size)
        assertEquals(4, data.rejectedRecords)
    }

    private fun findBundled(): File {
        val candidates = listOf(
            File("src/main/assets/molecular_dipoles.json"),
            File("app/src/main/assets/molecular_dipoles.json"),
            File("../app/src/main/assets/molecular_dipoles.json"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: throw AssertionError("Cannot locate molecular_dipoles.json from ${File(".").absolutePath}")
    }

    private companion object {
        val CJK = Regex("""[\u3400-\u9FFF]""")
    }
}
