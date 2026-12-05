package io.github.periodictable.maintain.ui

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ChemistryTextZhTest {
    @Test
    fun everyBundledStructureNoteHasACompleteChineseTranslation() {
        val notes = bundledJson("elements_properties.json")
            .getAsJsonArray("elements")
            .map { element -> element.asJsonObject.get("structureNote")?.asString.orEmpty() }
            .filter { it.isNotBlank() }
            .distinct()

        assertEquals(10, notes.size)
        notes.forEach { source ->
            val translated = structureNoteZh(source)
            assertFalse("untranslated structure note: $source", translated == source)
            assertFalse("English prose remains: $translated", ENGLISH_PROSE.containsMatchIn(translated))
            assertTrue("translation should be Chinese: $translated", CJK.containsMatchIn(translated))
        }
    }

    @Test
    fun standardCrystallographicSymbolsArePreserved() {
        val source = bundledJson("elements_properties.json")
            .getAsJsonArray("elements")
            .map { it.asJsonObject }
            .first { it.get("structureNote")?.asString?.contains("triclinic P-1") == true }

        val translated = structureNoteZh(source.get("structureNote").asString)

        assertTrue(translated.contains("P-1"))
    }

    @Test
    fun everyBundledElementImageTitleHasAChineseCaption() {
        val titles = bundledJson("element_images.json")
            .getAsJsonArray("elements")
            .map { element ->
                element.asJsonObject.get("title")?.takeUnless { it.isJsonNull }?.asString.orEmpty()
            }
            .filter { it.isNotBlank() }
            .distinct()

        assertTrue(titles.isNotEmpty())
        titles.forEach { source ->
            val translated = imageTitleZh(source)
            assertFalse("untranslated image title: $source", translated == source)
            assertTrue(
                "image title should contain Chinese text: $source -> $translated",
                CJK.containsMatchIn(translated),
            )
        }
    }

    @Test
    fun predictedStandardStatesAreLocalized() {
        assertEquals("预计为固态", standardStateZh("Expected to be a Solid"))
        assertEquals("预计为气态", standardStateZh("Expected to be a Gas"))
        assertEquals("预计为液态", standardStateZh("Expected to be a Liquid"))
    }

    @Test
    fun spectrumSourceAndSelectionNoteAreChineseButKeepCitation() {
        val source = "NIST ASD v5.12, Fe I observed lines in air, 380-780 nm; DOI 10.18434/T4W30F"
        val sourceZh = spectrumSourceZh(source)
        assertTrue(sourceZh.startsWith("NIST 原子光谱数据库"))
        assertTrue(sourceZh.contains("Fe I"))
        assertTrue(sourceZh.contains("doi 10.18434/T4W30F", ignoreCase = true))
        assertFalse(sourceZh.contains("observed lines in air"))

        val note = "Up to 12 strongest experimentally observed neutral-atom lines were " +
            "retained from the NIST ASD query; relative intensities are selection metadata " +
            "and are not stored in this field."
        val noteZh = spectrumNoteZh(note)
        assertTrue(noteZh.startsWith("从 NIST ASD"))
        assertFalse(ENGLISH_PROSE.containsMatchIn(noteZh))
    }

    @Test
    fun everyExtendedAppearanceAndClassificationHasAChineseTranslation() {
        val elements = bundledJson("elements_extended_properties.json")
            .getAsJsonArray("elements")
            .map { it.asJsonObject }

        val fields = mapOf(
            "appearance" to ::appearanceZh,
            "magneticOrdering" to ::magneticOrderingZh,
            "electricalType" to ::electricalTypeZh,
            "gasPhase" to { value: String ->
                when (value.trim().lowercase()) {
                    "diatomic" -> "双原子分子"
                    "monoatomic" -> "单原子"
                    else -> value
                }
            },
        )
        fields.forEach { (field, translate) ->
            elements.mapNotNull { it.get(field)?.takeUnless { value -> value.isJsonNull }?.asString }
                .filter(String::isNotBlank)
                .distinct()
                .forEach { source ->
                    val translated = translate(source)
                    assertFalse(
                        "untranslated $field: $source",
                        translated.equals(source, ignoreCase = true),
                    )
                    assertTrue(
                        "translation should be Chinese for $source: $translated",
                        CJK.containsMatchIn(translated),
                    )
                }
        }
    }

    @Test
    fun everyHalfLifeAndAbundanceValueUsesChineseUnits() {
        val elements = bundledJson("elements_extended_properties.json")
            .getAsJsonArray("elements")
            .map { it.asJsonObject }

        elements.mapNotNull { it.get("halfLife")?.takeUnless { value -> value.isJsonNull }?.asString }
            .filter(String::isNotBlank)
            .distinct()
            .forEach { source ->
                val translated = halfLifeZh(source)
                assertFalse("English half-life unit remains: $translated", ENGLISH_UNIT.containsMatchIn(translated))
                assertTrue("half-life should use a Chinese unit: $source -> $translated", CJK.containsMatchIn(translated))
            }

        listOf(
            "universeAbundance",
            "solarAbundance",
            "crustAbundance",
            "oceanAbundance",
            "meteoriteAbundance",
            "humanAbundance",
        ).forEach { field ->
            elements.mapNotNull { it.get(field)?.takeUnless { value -> value.isJsonNull }?.asString }
                .filter(String::isNotBlank)
                .distinct()
                .forEach { source ->
                    val translated = abundanceZh(source)
                    assertFalse(
                        "English abundance wording remains: $translated",
                        ENGLISH_PROSE.containsMatchIn(translated),
                    )
                    assertTrue(
                        "abundance should use Chinese wording: $source -> $translated",
                        !translated.contains(" by "),
                    )
                }
        }
    }

    @Test
    fun propertySourceIdsBecomeReadableChineseNames() {
        val sources = bundledJson("elements_properties.json")
            .getAsJsonObject("metadata")
            .getAsJsonArray("sources")

        sources.forEach { source ->
            val item = source.asJsonObject
            val id = item.get("id").asString
            val translated = propertySourceNameZh(id, item.get("title")?.asString.orEmpty())
            assertFalse("source id should not be displayed raw: $id", translated == id)
            assertTrue("source should have Chinese text: $translated", CJK.containsMatchIn(translated))
        }

        val extendedSources = bundledJson("elements_extended_properties.json")
            .getAsJsonArray("elements")
            .flatMap { element ->
                element.asJsonObject.getAsJsonArray("sourceIds")
                    ?.map { it.asString }
                    .orEmpty()
            }
            .toSet()
        assertTrue(extendedSources.isNotEmpty())
        extendedSources.forEach { id ->
            val translated = propertySourceNameZh(id)
            assertFalse("extended source id should not be displayed raw: $id", translated == id)
            assertTrue("extended source should have Chinese text: $translated", CJK.containsMatchIn(translated))
        }
    }

    @Test
    fun sourceSummariesAttributionPricesAndSpaceGroupsAreLocalized() {
        assertEquals(
            "原始安装包快照 / IUPAC-CIAAW 2024 原子量 / PubChem",
            propertySourceNameZh("APK / CIAAW 2024 / PubChem"),
        )
        assertEquals("靶恩（b）", neutronCrossSectionUnitZh())

        val attribution = imageAttributionZh(
            "User:Jurii, CC BY 3.0 <https://creativecommons.org/licenses/by/3.0>, " +
                "via Wikimedia Commons, source: https://images-of-elements.com/hydrogen.php",
        )
        assertTrue(attribution.contains("用户：Jurii"))
        assertTrue(attribution.contains("来自维基共享资源"))
        assertTrue(attribution.contains("图像来源："))
        assertTrue(attribution.contains("https://images-of-elements.com/hydrogen.php"))
        assertFalse(attribution.contains("via Wikimedia Commons", ignoreCase = true))

        assertEquals("65.8 美元/100 克", costZh("65.8 USD/100 g"))
        assertEquals("P6_3/mmc（编号 194）", spaceGroupZh("P6_3/mmc (No. 194)"))
        assertEquals("6980 kg/m³（6.98 g/cm³）", liquidDensityZh("6980 kg/m³"))
        assertEquals("2570 kg/m³（2.57 g/cm³）", liquidDensityZh("2570 kg/m^3"))
        assertEquals("927 kg/m³（0.927 g/cm³）", liquidDensityZh("927 kg/m3"))
        assertTrue(imageLicenseZh("CC BY-SA 3.0").contains("知识共享署名-相同方式共享 3.0"))
    }

    @Test
    fun abundanceAndMagneticUnitsAreLocalized() {
        assertEquals("23（质量分数）%", abundanceZh("23 % by mass"))
        assertEquals("0.7（体积分数）%", abundanceZh("0.7 % by volume"))
        assertEquals("5（原子分数）%", abundanceZh("5 % by atoms"))
        assertEquals(
            "-3.47e-05（无量纲，SI 体积磁化率）",
            magneticSusceptibilityZh("-3.47e-05 (dimensionless SI volume susceptibility)"),
        )
    }

    @Test
    fun discovererPhrasesInstitutionsAndPeopleAreLocalized() {
        assertEquals("古代即已为人们所知", discovererZh("Known to the ancients."))
        assertEquals("理化学研究所（RIKEN）", discovererZh("RIKEN"))
        assertEquals(
            "劳伦斯·利弗莫尔国家实验室",
            discovererZh("Lawrence Livermore National Laboratory"),
        )
        assertEquals("皮埃尔·居里、玛丽·居里", discovererZh("Pierre and Marie Curie"))
        assertEquals("约翰·加多林", discovererZh("Johann Gadolin"))
    }

    @Test
    fun everyBundledDiscovererAndAlternativeNameHasAChineseTranslation() {
        val elements = bundledJson("elements_extended_properties.json")
            .getAsJsonArray("elements")
            .map { it.asJsonObject }

        elements.mapNotNull { it.get("discoverer")?.takeUnless { value -> value.isJsonNull }?.asString }
            .filter(String::isNotBlank)
            .distinct()
            .forEach { source ->
                val translated = discovererZh(source)
                assertFalse("untranslated discoverer: $source", translated == source)
                assertTrue(
                    "discoverer translation should contain Chinese: $source -> $translated",
                    CJK.containsMatchIn(translated),
                )
            }

        elements.flatMap { element ->
            element.get("alternativeNames")
                ?.takeUnless { value -> value.isJsonNull }
                ?.asJsonArray
                ?.map { it.asString }
                .orEmpty()
        }.distinct().forEach { source ->
            val translated = alternativeNameZh(source)
            assertFalse("untranslated alternative name: $source", translated == source)
            assertTrue(
                "alternative-name translation should contain Chinese: $source -> $translated",
                CJK.containsMatchIn(translated),
            )
        }
    }

    @Test
    fun electronegativityScaleUsesAChineseLabel() {
        assertEquals("鲍林标度", electronegativityScaleZh("Pauling"))
        assertEquals("马利肯标度", electronegativityScaleZh("Mulliken"))
    }

    @Test
    fun unknownNoteFallsBackWithoutInventingATranslation() {
        val unknown = "This is an intentionally unknown structure note."

        assertEquals(unknown, structureNoteZh(unknown))
    }

    private fun bundledJson(name: String) = JsonParser.parseString(
        locateAsset(name).readText(Charsets.UTF_8),
    ).asJsonObject

    private fun locateAsset(name: String): File {
        val candidates = listOf(
            File("src/main/assets/$name"),
            File("app/src/main/assets/$name"),
            File("../app/src/main/assets/$name"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: throw AssertionError("Cannot locate $name from ${File(".").absolutePath}")
    }

    private companion object {
        val CJK = Regex("""[\u3400-\u9fff]""")
        val ENGLISH_PROSE = Regex("""\b(the|these|fields|standard|source|selected|crystal|structure|lattice)\b""", RegexOption.IGNORE_CASE)
        val ENGLISH_UNIT = Regex("""\b(milliseconds?|seconds?|minutes?|hours?|days?|years?)\b""", RegexOption.IGNORE_CASE)
    }
}
