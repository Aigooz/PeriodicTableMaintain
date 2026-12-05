package io.github.periodictable.maintain.data

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser

enum class GlossaryDomain(val id: String, val displayName: String) {
    ATOM_MOLECULE("atom-molecule", "原子与分子"),
    CHEMICAL_BOND("chemical-bond", "化学键"),
    THERMODYNAMICS("thermodynamics", "热力学"),
    ELECTROCHEMISTRY("electrochemistry", "电化学"),
    ORGANIC("organic", "有机化学"),
    ANALYTICAL("analytical", "分析化学"),
    ACID_BASE("acid-base", "酸碱与溶液"),
    ;

    companion object {
        fun fromId(id: String): GlossaryDomain? = entries.firstOrNull { it.id == id }
    }
}

enum class ReactionCategory(val id: String, val displayName: String) {
    SYNTHESIS("synthesis", "合成"),
    DECOMPOSITION("decomposition", "分解"),
    SINGLE_DISPLACEMENT("single-displacement", "置换"),
    DOUBLE_DISPLACEMENT("double-displacement", "复分解"),
    COMBUSTION("combustion", "燃烧"),
    ACID_BASE("acid-base", "酸碱"),
    REDOX("redox", "氧化还原"),
    ADDITION("addition", "加成"),
    SUBSTITUTION("substitution", "取代"),
    ELIMINATION("elimination", "消去"),
    ESTERIFICATION("esterification", "酯化"),
    HYDROLYSIS("hydrolysis", "水解"),
    POLYMERIZATION("polymerization", "聚合"),
    PRECIPITATION("precipitation", "沉淀"),
    ;

    companion object {
        fun fromId(id: String): ReactionCategory? = entries.firstOrNull { it.id == id }
    }
}

data class GlossaryEntry(
    val termZh: String,
    val termEn: String,
    val definition: String,
    val domain: GlossaryDomain,
)

data class ReactionEntry(
    val id: String,
    val category: ReactionCategory,
    val title: String,
    val equation: String,
    val conditions: String,
    val note: String,
)

data class IndicatorEntry(
    val nameZh: String,
    val nameEn: String,
    val phMin: Double,
    val phMax: Double,
    val acidColor: String,
    val baseColor: String,
    val note: String,
)

data class PhysicalConstant(
    val nameZh: String,
    val nameEn: String,
    val symbol: String,
    val value: Double,
    val unit: String,
    val note: String,
)

data class ElectrochemicalHalfReaction(
    val id: String,
    val halfReaction: String,
    val eStandardV: Double,
    val note: String,
)

data class SolubilityIon(
    val symbol: String,
    val nameZh: String,
)

enum class SolubilityMark(val marker: String, val displayName: String) {
    P("P", "可溶"),
    S("S", "微溶"),
    I("I", "难溶"),
    NONE("—", "无可靠数据或不适用"),
    ;

    companion object {
        fun fromMarker(marker: String): SolubilityMark? =
            entries.firstOrNull { it.marker == marker }
    }
}

data class SolubilityCell(
    val cation: String,
    val anion: String,
    val result: SolubilityMark,
    val note: String,
)

data class SolubilityTable(
    val legend: Map<SolubilityMark, String> = emptyMap(),
    val generationNote: String = "",
    val cations: List<SolubilityIon> = emptyList(),
    val anions: List<SolubilityIon> = emptyList(),
    val cells: List<SolubilityCell> = emptyList(),
) {
    private val cellIndex: Map<Pair<String, String>, SolubilityCell> by lazy {
        cells.associateBy { it.cation to it.anion }
    }

    val isComplete: Boolean
        get() = cations.isNotEmpty() && anions.isNotEmpty() &&
            cells.size == cations.size * anions.size

    fun result(cation: String, anion: String): SolubilityMark =
        cellIndex[cation to anion]?.result ?: SolubilityMark.NONE

    fun cell(cation: String, anion: String): SolubilityCell? =
        cellIndex[cation to anion]
}

data class AlkaneEntry(
    val nameZh: String,
    val nameEn: String,
    val formula: String,
    val molarMass: Double,
    val boilingPointC: Double,
    val meltingPointC: Double,
)

data class PolycyclicAromatic(
    val nameZh: String,
    val nameEn: String,
    val formula: String,
    val ringCount: Int,
    val molarMass: Double,
    val meltingPointC: Double,
    val boilingPointC: Double,
    val note: String,
)

data class QualitativeReaction(
    val id: String,
    val target: String,
    val targetType: String,
    val reagent: String,
    val observation: String,
    val equation: String,
    val note: String,
)

data class ChemistryReferenceData(
    val glossary: List<GlossaryEntry> = emptyList(),
    val reactions: List<ReactionEntry> = emptyList(),
    val indicators: List<IndicatorEntry> = emptyList(),
    val constants: List<PhysicalConstant> = emptyList(),
    val electrochemicalSeries: List<ElectrochemicalHalfReaction> = emptyList(),
    val solubilityRules: SolubilityTable = SolubilityTable(),
    val alkanes: List<AlkaneEntry> = emptyList(),
    val polycyclicAromatics: List<PolycyclicAromatic> = emptyList(),
    val qualitativeReactions: List<QualitativeReaction> = emptyList(),
    val rejectedRecords: Int = 0,
) {
    val totalEntryCount: Int
        get() = glossary.size + reactions.size + indicators.size + constants.size +
            electrochemicalSeries.size + solubilityRules.cells.size + alkanes.size +
            polycyclicAromatics.size + qualitativeReactions.size
}

object ChemistryReferenceParser {
    fun parse(json: String): ChemistryReferenceData {
        val root = JsonParser.parseString(json).asJsonObject
        var rejected = 0

        val glossaryRecords = rawRecords(root, "glossary").also { rejected += it.second }.first
        val glossary = glossaryRecords.mapNotNull { item ->
            runCatching {
                val domainId = item.requiredString("domain")
                val domain = GlossaryDomain.fromId(domainId)
                    ?: throw IllegalArgumentException("unknown glossary domain: $domainId")
                GlossaryEntry(
                    termZh = item.requiredString("termZh"),
                    termEn = item.requiredString("termEn"),
                    definition = item.requiredString("definition"),
                    domain = domain,
                )
            }.getOrNull().also { if (it == null) rejected++ }
        }

        val reactionRecords = rawRecords(root, "reactions").also { rejected += it.second }.first
        val reactionIds = mutableSetOf<String>()
        val reactions = reactionRecords.mapNotNull { item ->
            runCatching {
                val id = item.requiredString("id")
                require(id.matches(Regex("[a-z0-9-]+"))) { "invalid reaction id: $id" }
                require(reactionIds.add(id)) { "duplicate reaction id: $id" }
                val categoryId = item.requiredString("category")
                val category = ReactionCategory.fromId(categoryId)
                    ?: throw IllegalArgumentException("unknown reaction category: $categoryId")
                ReactionEntry(
                    id = id,
                    category = category,
                    title = item.requiredString("title"),
                    equation = item.requiredString("equation"),
                    conditions = item.requiredString("conditions"),
                    note = item.requiredString("note"),
                )
            }.getOrNull().also { if (it == null) rejected++ }
        }

        val indicatorRecords = rawRecords(root, "indicators").also { rejected += it.second }.first
        val indicators = indicatorRecords.mapNotNull { item ->
            runCatching {
                val min = item.requiredFiniteDouble("phMin")
                val max = item.requiredFiniteDouble("phMax")
                require(min in 0.0..14.0 && max in 0.0..14.0 && min < max) {
                    "invalid pH range"
                }
                IndicatorEntry(
                    nameZh = item.requiredString("nameZh"),
                    nameEn = item.requiredString("nameEn"),
                    phMin = min,
                    phMax = max,
                    acidColor = item.requiredString("acidColor"),
                    baseColor = item.requiredString("baseColor"),
                    note = item.string("note"),
                )
            }.getOrNull().also { if (it == null) rejected++ }
        }

        val constantRecords = rawRecords(root, "constants").also { rejected += it.second }.first
        val constants = constantRecords.mapNotNull { item ->
            runCatching {
                val value = item.requiredFiniteDouble("value")
                PhysicalConstant(
                    nameZh = item.requiredString("nameZh"),
                    nameEn = item.requiredString("nameEn"),
                    symbol = item.requiredString("symbol"),
                    value = value,
                    unit = item.requiredString("unit"),
                    note = item.string("note"),
                )
            }.getOrNull().also { if (it == null) rejected++ }
        }

        val electrochemistryRecords =
            rawRecords(root, "electrochemicalSeries").also { rejected += it.second }.first
        val halfReactionIds = mutableSetOf<String>()
        val electrochemicalSeries = electrochemistryRecords.mapNotNull { item ->
            runCatching {
                val id = item.requiredString("id")
                require(id.matches(Regex("[a-z0-9-]+"))) { "invalid half-reaction id: $id" }
                require(halfReactionIds.add(id)) { "duplicate half-reaction id: $id" }
                ElectrochemicalHalfReaction(
                    id = id,
                    halfReaction = item.requiredString("halfReaction"),
                    eStandardV = item.requiredFiniteDouble("eStandardV"),
                    note = item.string("note"),
                )
            }.getOrNull().also { if (it == null) rejected++ }
        }

        val solubility = parseSolubility(root.get("solubilityRules"), rejected = { rejected += it })

        val alkaneRecords = rawRecords(root, "alkanes").also { rejected += it.second }.first
        val alkanes = alkaneRecords.mapNotNull { item ->
            runCatching {
                val molarMass = item.requiredFiniteDouble("molarMass")
                require(molarMass > 0.0) { "molar mass must be positive" }
                AlkaneEntry(
                    nameZh = item.requiredString("nameZh"),
                    nameEn = item.requiredString("nameEn"),
                    formula = item.requiredString("formula"),
                    molarMass = molarMass,
                    boilingPointC = item.requiredFiniteDouble("boilingPointC"),
                    meltingPointC = item.requiredFiniteDouble("meltingPointC"),
                )
            }.getOrNull().also { if (it == null) rejected++ }
        }

        val aromaticRecords =
            rawRecords(root, "polycyclicAromatics").also { rejected += it.second }.first
        val polycyclicAromatics = aromaticRecords.mapNotNull { item ->
            runCatching {
                val ringCount = item.requiredInt("ringCount")
                require(ringCount in 1..12) { "ring count is outside 1..12" }
                val molarMass = item.requiredFiniteDouble("molarMass")
                require(molarMass > 0.0) { "molar mass must be positive" }
                PolycyclicAromatic(
                    nameZh = item.requiredString("nameZh"),
                    nameEn = item.requiredString("nameEn"),
                    formula = item.requiredString("formula"),
                    ringCount = ringCount,
                    molarMass = molarMass,
                    meltingPointC = item.requiredFiniteDouble("meltingPointC"),
                    boilingPointC = item.requiredFiniteDouble("boilingPointC"),
                    note = item.string("note"),
                )
            }.getOrNull().also { if (it == null) rejected++ }
        }

        val qualitativeRecords =
            rawRecords(root, "qualitativeReactions").also { rejected += it.second }.first
        val qualitativeIds = mutableSetOf<String>()
        val qualitativeReactions = qualitativeRecords.mapNotNull { item ->
            runCatching {
                val id = item.requiredString("id")
                require(id.matches(Regex("[a-z0-9-]+"))) { "invalid qualitative test id: $id" }
                require(qualitativeIds.add(id)) { "duplicate qualitative test id: $id" }
                QualitativeReaction(
                    id = id,
                    target = item.requiredString("target"),
                    targetType = item.requiredString("targetType"),
                    reagent = item.requiredString("reagent"),
                    observation = item.requiredString("observation"),
                    equation = item.string("equation"),
                    note = item.string("note"),
                )
            }.getOrNull().also { if (it == null) rejected++ }
        }

        return ChemistryReferenceData(
            glossary = glossary,
            reactions = reactions,
            indicators = indicators,
            constants = constants,
            electrochemicalSeries = electrochemicalSeries,
            solubilityRules = solubility,
            alkanes = alkanes,
            polycyclicAromatics = polycyclicAromatics,
            qualitativeReactions = qualitativeReactions,
            rejectedRecords = rejected,
        )
    }

    private fun parseSolubility(value: com.google.gson.JsonElement?, rejected: (Int) -> Unit): SolubilityTable {
        if (value == null || value.isJsonNull) return SolubilityTable()
        require(value.isJsonObject) { "solubilityRules must be an object" }
        val root = value.asJsonObject
        var rejectedRecords = 0

        fun ions(key: String): List<SolubilityIon> {
            val array = root.arrayOrEmpty(key)
            return array.mapNotNull { item ->
                runCatching {
                    val record = item.asJsonObject
                    SolubilityIon(
                        symbol = record.requiredString("symbol"),
                        nameZh = record.requiredString("nameZh"),
                    )
                }.getOrNull().also { if (it == null) rejectedRecords++ }
            }
        }

        val cations = ions("cations")
        val anions = ions("anions")
        val rules = root.arrayOrEmpty("rules").mapNotNull { item ->
            runCatching {
                val record = item.asJsonObject
                val resultMarker = record.requiredString("result")
                val result = SolubilityMark.fromMarker(resultMarker)
                    ?: throw IllegalArgumentException("unknown solubility mark: $resultMarker")
                SolubilityRule(
                    cations = record.stringList("cations"),
                    anions = record.stringList("anions"),
                    result = result,
                    note = record.string("note"),
                )
            }.getOrNull().also { if (it == null) rejectedRecords++ }
        }

        val legend = SolubilityMark.entries.associateWith { mark ->
            root.get("legend")?.takeIf { it.isJsonObject }
                ?.asJsonObject
                ?.get(mark.marker)
                ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
                ?.asString
                ?: mark.displayName
        }

        val explicitCells = root.arrayOrEmpty("cells").mapNotNull { item ->
            runCatching {
                val record = item.asJsonObject
                val resultMarker = record.requiredString("result")
                SolubilityCell(
                    cation = record.requiredString("cation"),
                    anion = record.requiredString("anion"),
                    result = SolubilityMark.fromMarker(resultMarker)
                        ?: throw IllegalArgumentException("unknown solubility mark: $resultMarker"),
                    note = record.string("note"),
                )
            }.getOrNull().also { if (it == null) rejectedRecords++ }
        }

        val cells = if (explicitCells.isNotEmpty()) {
            explicitCells.filter { cell ->
                cations.any { it.symbol == cell.cation } && anions.any { it.symbol == cell.anion }
            }
        } else {
            val cellIndices = mutableMapOf<Pair<String, String>, Int>()
            val generated = mutableListOf<SolubilityCell>()
            cations.forEach { cation ->
                anions.forEach { anion ->
                    cellIndices[cation.symbol to anion.symbol] = generated.size
                    generated += SolubilityCell(
                        cation = cation.symbol,
                        anion = anion.symbol,
                        result = SolubilityMark.NONE,
                        note = "",
                    )
                }
            }
            rules.forEach { rule ->
                cations.forEach { cation ->
                    anions.forEach { anion ->
                        if (rule.matches(cation.symbol, anion.symbol)) {
                            cellIndices[cation.symbol to anion.symbol]?.let { index ->
                                generated[index] = generated[index].copy(
                                    result = rule.result,
                                    note = rule.note,
                                )
                            }
                        }
                    }
                }
            }
            generated
        }
        rejected(rejectedRecords)
        return SolubilityTable(
            legend = legend,
            generationNote = root.string("generationNote"),
            cations = cations,
            anions = anions,
            cells = cells,
        )
    }

    private fun rawRecords(root: JsonObject, key: String): Pair<List<JsonObject>, Int> {
        val value = root.get(key) ?: return emptyList<JsonObject>() to 0
        require(value.isJsonArray) { "$key must be an array" }
        var rejected = 0
        val parsed = value.asJsonArray.mapNotNull { item ->
            runCatching { item.asJsonObject }
                .getOrNull()
                .also { if (it == null) rejected++ }
        }
        return parsed to rejected
    }

    private data class SolubilityRule(
        val cations: List<String>,
        val anions: List<String>,
        val result: SolubilityMark,
        val note: String,
    ) {
        fun matches(cation: String, anion: String): Boolean =
            (cations.isEmpty() || cation in cations) &&
                (anions.isEmpty() || anion in anions)
    }

    private fun JsonObject.arrayOrEmpty(key: String): JsonArray {
        val value = get(key) ?: return JsonArray()
        if (value.isJsonNull) return JsonArray()
        require(value.isJsonArray) { "$key must be an array" }
        return value.asJsonArray
    }

    private fun JsonObject.requiredString(key: String): String =
        string(key).takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("missing non-blank JSON string: $key")

    private fun JsonObject.string(key: String): String {
        val value = get(key) ?: return ""
        if (value.isJsonNull) return ""
        require(value.isJsonPrimitive && value.asJsonPrimitive.isString) {
            "$key must be a string or null"
        }
        return value.asString
    }

    private fun JsonObject.stringList(key: String): List<String> {
        val value = get(key) ?: return emptyList()
        if (value.isJsonNull) return emptyList()
        require(value.isJsonArray) { "$key must be an array or null" }
        return value.asJsonArray.mapIndexed { index, item ->
            require(item.isJsonPrimitive && item.asJsonPrimitive.isString) {
                "$key[$index] must be a string"
            }
            item.asString
        }
    }

    private fun JsonObject.requiredFiniteDouble(key: String): Double {
        val value = get(key) ?: throw IllegalArgumentException("missing JSON number: $key")
        require(value.isJsonPrimitive && value.asJsonPrimitive.isNumber) {
            "$key must be a number"
        }
        return value.asDouble.also { require(it.isFinite()) { "$key must be finite" } }
    }

    private fun JsonObject.requiredInt(key: String): Int {
        val number = requiredFiniteDouble(key)
        require(number % 1.0 == 0.0 && number in Int.MIN_VALUE.toDouble()..Int.MAX_VALUE.toDouble()) {
            "$key must be an integer"
        }
        return number.toInt()
    }
}
