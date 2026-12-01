package io.github.periodictable.maintain.data

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.util.Locale

enum class CompoundKind(val displayName: String) {
    INORGANIC("无机"),
    ORGANIC("有机"),
    ;

    companion object {
        fun fromId(id: String): CompoundKind? =
            entries.firstOrNull { it.name == id }
    }
}

data class CompoundReference(
    val id: String,
    val formula: String,
    val molecularFormula: String,
    val formulaAliases: List<String>,
    val nameZh: String,
    val nameEn: String,
    val aliases: List<String>,
    val kind: CompoundKind,
    val tags: List<String>,
    val phase: String,
    val summary: String,
    val commonUse: String,
    val safetyNote: String,
)

data class CompoundReferenceData(
    val compounds: List<CompoundReference> = emptyList(),
    val rejectedRecords: Int = 0,
)

object CompoundReferenceParser {
    fun parse(json: String): CompoundReferenceData {
        val root = JsonParser.parseString(json).asJsonObject
        val records = root.get("compounds")?.takeIf { it.isJsonArray }?.asJsonArray
            ?: return CompoundReferenceData()
        val seenIds = mutableSetOf<String>()
        var rejected = 0
        val parsed = records.mapNotNull { record ->
            runCatching {
                val item = record.asJsonObject
                val id = item.requiredString("id")
                require(id.matches(Regex("""[a-z0-9-]+"""))) { "invalid compound id: $id" }
                require(id !in seenIds) { "duplicate compound id: $id" }
                val formula = item.requiredString("formula")
                require(formula.matches(Regex("""^[A-Za-z0-9()\[\].·*•]+$"""))) {
                    "invalid formula for $id: $formula"
                }
                val kindId = item.requiredString("kind")
                val kind = CompoundKind.fromId(kindId)
                    ?: throw IllegalArgumentException("unknown compound kind: $kindId")
                CompoundReference(
                    id = id,
                    formula = formula,
                    molecularFormula = item.string("molecularFormula"),
                    formulaAliases = item.stringList("formulaAliases"),
                    nameZh = item.requiredString("nameZh"),
                    nameEn = item.requiredString("nameEn"),
                    aliases = item.stringList("aliases"),
                    kind = kind,
                    tags = item.stringList("tags").also {
                        require(it.isNotEmpty()) { "tags must not be empty for $id" }
                    },
                    phase = item.requiredString("phase"),
                    summary = item.requiredString("summary"),
                    commonUse = item.requiredString("commonUse"),
                    safetyNote = item.string("safetyNote"),
                ).also { seenIds.add(id) }
            }.getOrNull().also {
                if (it == null) rejected++
            }
        }
        return CompoundReferenceData(compounds = parsed, rejectedRecords = rejected)
    }

    private fun JsonObject.requiredString(key: String): String =
        string(key).takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("missing non-blank JSON string: $key")

    private fun JsonObject.string(key: String): String {
        val value = get(key) ?: return ""
        require(value.isJsonPrimitive && value.asJsonPrimitive.isString) {
            "$key must be a string"
        }
        return value.asString
    }

    private fun JsonObject.stringList(key: String): List<String> {
        val value = get(key) ?: return emptyList()
        require(value.isJsonArray) { "$key must be an array" }
        return value.asJsonArray.mapIndexed { index, item ->
            require(item.isJsonPrimitive && item.asJsonPrimitive.isString) {
                "$key[$index] must be a string"
            }
            item.asString
        }
    }
}

object CompoundReferenceSearch {
    fun filter(
        compounds: List<CompoundReference>,
        query: String,
        kind: CompoundKind?,
    ): List<CompoundReference> {
        val normalizedQuery = normalizeText(query)
        val filtered = compounds.filter { kind == null || it.kind == kind }
        if (normalizedQuery.isEmpty()) {
            return filtered.sortedWith(
                compareBy<CompoundReference> { it.kind.ordinal }
                    .thenBy { it.nameZh },
            )
        }
        return filtered.mapNotNull { compound ->
            score(compound, normalizedQuery)?.let { score -> compound to score }
        }.sortedWith(
            compareBy<Pair<CompoundReference, Int>> { it.second }
                .thenBy { it.first.kind.ordinal }
                .thenBy { it.first.nameZh },
        ).map { it.first }
    }

    fun displayFormula(formula: String): String = buildString {
        var atSegmentStart = true
        var inHydrateCoefficient = false
        formula.forEach { char ->
            when {
                char.isDigit() && (atSegmentStart || inHydrateCoefficient) -> {
                    append(char)
                    atSegmentStart = false
                    inHydrateCoefficient = true
                }
                char in HYDRATE_SEPARATORS -> {
                    append(char)
                    atSegmentStart = true
                    inHydrateCoefficient = false
                }
                else -> {
                    append(if (char.isDigit()) subscriptDigit(char) else char)
                    if (!char.isWhitespace()) {
                        atSegmentStart = false
                        inHydrateCoefficient = false
                    }
                }
            }
        }
    }

    private fun score(compound: CompoundReference, query: String): Int? {
        val formulas = buildList {
            add(compound.formula)
            if (compound.molecularFormula.isNotBlank()) add(compound.molecularFormula)
            addAll(compound.formulaAliases)
        }.map(::normalizeFormula)
        val namesZh = listOf(compound.nameZh) + compound.aliases
        val namesEn = listOf(compound.nameEn)
        val tags = compound.tags

        return when {
            formulas.any { it == query } -> 0
            namesZh.any { normalizeText(it) == query } -> 1
            namesEn.any { normalizeText(it) == query } -> 2
            formulas.any { it.startsWith(query) } -> 10
            namesZh.any { normalizeText(it).contains(query) } -> 20
            namesEn.any { normalizeText(it).contains(query) } -> 21
            formulas.any { it.contains(query) } -> 30
            tags.any { normalizeText(it).contains(query) } -> 40
            else -> null
        }
    }

    private fun normalizeFormula(value: String): String =
        normalizeText(value).filterNot { it in setOf('·', '*', '•', '.') }

    private fun normalizeText(value: String): String =
        value.trim()
            .lowercase(Locale.ROOT)
            .map { char ->
                when (char) {
                    '₀' -> '0'
                    '₁' -> '1'
                    '₂' -> '2'
                    '₃' -> '3'
                    '₄' -> '4'
                    '₅' -> '5'
                    '₆' -> '6'
                    '₇' -> '7'
                    '₈' -> '8'
                    '₉' -> '9'
                    else -> char
                }
            }
            .filterNot { it.isWhitespace() }
            .joinToString("")

    private fun subscriptDigit(char: Char): Char = when (char) {
        '0' -> '₀'
        '1' -> '₁'
        '2' -> '₂'
        '3' -> '₃'
        '4' -> '₄'
        '5' -> '₅'
        '6' -> '₆'
        '7' -> '₇'
        '8' -> '₈'
        '9' -> '₉'
        else -> char
    }

    private val HYDRATE_SEPARATORS = setOf('·', '*', '•', '.')
}
