package io.github.periodictable.maintain.data

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.text.Normalizer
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
    val rejections: List<CompoundReferenceRejection> = emptyList(),
)

data class CompoundReferenceRejection(
    val recordIndex: Int,
    val id: String?,
    val reason: String,
)

object CompoundReferenceParser {
    fun parse(json: String): CompoundReferenceData {
        val parsedRoot = JsonParser.parseString(json)
        require(parsedRoot.isJsonObject) { "root must be a JSON object" }
        val recordsElement = parsedRoot.asJsonObject.get("compounds")
            ?: throw IllegalArgumentException("missing compounds array")
        require(recordsElement.isJsonArray) { "compounds must be an array" }
        val records = recordsElement.asJsonArray
        val seenIds = mutableSetOf<String>()
        val rejections = mutableListOf<CompoundReferenceRejection>()
        val parsed = buildList {
            records.forEachIndexed { index, record ->
                runCatching { record.toCompoundReference(seenIds) }
                    .onSuccess { compound ->
                        seenIds.add(compound.id)
                        add(compound)
                    }
                    .onFailure { error ->
                        rejections += CompoundReferenceRejection(
                            recordIndex = index,
                            id = record.optionalId(),
                            reason = error.message?.takeIf { it.isNotBlank() }
                                ?: error::class.java.simpleName,
                        )
                    }
            }
        }
        return CompoundReferenceData(
            compounds = parsed,
            rejectedRecords = rejections.size,
            rejections = rejections,
        )
    }

    private fun com.google.gson.JsonElement.toCompoundReference(
        seenIds: Set<String>,
    ): CompoundReference {
        require(isJsonObject) { "record must be an object" }
        val item = asJsonObject
        val id = item.requiredString("id")
        require(id.matches(COMPOUND_ID_PATTERN)) { "invalid compound id: $id" }
        require(id !in seenIds) { "duplicate compound id: $id" }
        val formula = item.requiredString("formula")
        validateFormulaSyntax(formula, "formula for $id")
        val molecularFormula = item.requiredStringAllowBlank("molecularFormula")
        if (molecularFormula.isNotBlank()) {
            validateFormulaSyntax(molecularFormula, "molecularFormula for $id")
        }
        val formulaAliases = item.requiredStringList("formulaAliases").also { aliases ->
            aliases.forEachIndexed { index, alias ->
                require(alias.isNotBlank()) { "formulaAliases[$index] must not be blank for $id" }
                validateFormulaSyntax(alias, "formulaAliases[$index] for $id")
            }
        }
        val kindId = item.requiredString("kind")
        val kind = CompoundKind.fromId(kindId)
            ?: throw IllegalArgumentException("unknown compound kind: $kindId")
        return CompoundReference(
            id = id,
            formula = formula,
            molecularFormula = molecularFormula,
            formulaAliases = formulaAliases,
            nameZh = item.requiredString("nameZh"),
            nameEn = item.requiredString("nameEn"),
            aliases = item.requiredStringList("aliases").also { aliases ->
                require(aliases.all { it.isNotBlank() }) { "aliases must not contain blanks for $id" }
            },
            kind = kind,
            tags = item.requiredStringList("tags").also {
                require(it.isNotEmpty()) { "tags must not be empty for $id" }
                require(it.all { tag -> tag.isNotBlank() }) { "tags must not contain blanks for $id" }
            },
            phase = item.requiredString("phase"),
            summary = item.requiredString("summary"),
            commonUse = item.requiredString("commonUse"),
            safetyNote = item.requiredStringAllowBlank("safetyNote"),
        )
    }

    private fun JsonObject.requiredString(key: String): String =
        requiredStringAllowBlank(key).takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("missing non-blank JSON string: $key")

    private fun JsonObject.requiredStringAllowBlank(key: String): String {
        val value = get(key) ?: throw IllegalArgumentException("missing JSON string: $key")
        require(value.isJsonPrimitive && value.asJsonPrimitive.isString) {
            "$key must be a string"
        }
        return value.asString
    }

    private fun JsonObject.requiredStringList(key: String): List<String> {
        val value = get(key) ?: throw IllegalArgumentException("missing JSON array: $key")
        require(value.isJsonArray) { "$key must be an array" }
        return value.asJsonArray.mapIndexed { index, item ->
            require(item.isJsonPrimitive && item.asJsonPrimitive.isString) {
                "$key[$index] must be a string"
            }
            item.asString
        }
    }

    private fun com.google.gson.JsonElement.optionalId(): String? {
        if (!isJsonObject) return null
        val value = asJsonObject.get("id") ?: return null
        return value.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
            ?.asString
            ?.takeIf { it.isNotBlank() }
    }

    private fun validateFormulaSyntax(formula: String, field: String) {
        require(formula.isNotEmpty()) { "$field must not be empty" }
        require(formula.none { it.isWhitespace() }) { "$field must not contain whitespace: $formula" }
        var cursor = 0
        var segmentIndex = 0
        while (cursor < formula.length) {
            cursor = validateFormulaSegment(
                formula = formula,
                start = cursor,
                allowLeadingCoefficient = segmentIndex > 0,
                field = field,
            )
            if (cursor == formula.length) return
            require(formula[cursor] in HYDRATE_SEPARATORS) {
                "$field has an invalid separator at index $cursor: $formula"
            }
            cursor++
            require(cursor < formula.length) { "$field must not end with a hydrate separator" }
            segmentIndex++
        }
    }

    private fun validateFormulaSegment(
        formula: String,
        start: Int,
        allowLeadingCoefficient: Boolean,
        field: String,
    ): Int {
        var cursor = start
        if (allowLeadingCoefficient && cursor < formula.length && formula[cursor].isDigit()) {
            cursor = consumeFormulaCount(formula, cursor, field)
        }

        val closingBrackets = mutableListOf<Char>()
        val groupContentCounts = mutableListOf<Int>()
        var rootContentCount = 0

        fun markContent() {
            if (groupContentCounts.isEmpty()) {
                rootContentCount++
            } else {
                val lastIndex = groupContentCounts.lastIndex
                groupContentCounts[lastIndex] = groupContentCounts[lastIndex] + 1
            }
        }

        while (cursor < formula.length && formula[cursor] !in HYDRATE_SEPARATORS) {
            val char = formula[cursor]
            when {
                char in 'A'..'Z' -> {
                    cursor++
                    if (cursor < formula.length && formula[cursor] in 'a'..'z') {
                        cursor++
                    }
                    cursor = consumeFormulaCount(formula, cursor, field)
                    markContent()
                }
                char == '(' || char == '[' -> {
                    closingBrackets += if (char == '(') ')' else ']'
                    groupContentCounts += 0
                    cursor++
                }
                char == ')' || char == ']' -> {
                    require(closingBrackets.isNotEmpty() && closingBrackets.last() == char) {
                        "$field has an unmatched closing bracket at index $cursor: $formula"
                    }
                    require(groupContentCounts.last() > 0) {
                        "$field has an empty group at index $cursor: $formula"
                    }
                    closingBrackets.removeAt(closingBrackets.lastIndex)
                    groupContentCounts.removeAt(groupContentCounts.lastIndex)
                    cursor++
                    cursor = consumeFormulaCount(formula, cursor, field)
                    markContent()
                }
                char.isDigit() -> {
                    throw IllegalArgumentException(
                        "$field has an unexpected number at index $cursor: $formula",
                    )
                }
                else -> {
                    throw IllegalArgumentException(
                        "$field has an invalid character '$char' at index $cursor: $formula",
                    )
                }
            }
        }

        require(closingBrackets.isEmpty()) { "$field has an unclosed group: $formula" }
        require(rootContentCount > 0) { "$field has no element token: $formula" }
        return cursor
    }

    private fun consumeFormulaCount(formula: String, start: Int, field: String): Int {
        if (start >= formula.length || !formula[start].isDigit()) return start
        require(formula[start] != '0') { "$field has an invalid zero count at index $start: $formula" }
        var cursor = start + 1
        while (cursor < formula.length && formula[cursor].isDigit()) {
            cursor++
        }
        return cursor
    }

    private val COMPOUND_ID_PATTERN = Regex("""^[a-z0-9]+(?:-[a-z0-9]+)*$""")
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
        canonicalizeChemicalCharacters(formula)
            .filterNot { it.isWhitespace() }
            .forEach { char ->
                when {
                    char.isDigit() && (atSegmentStart || inHydrateCoefficient) -> {
                        append(char)
                        atSegmentStart = false
                        inHydrateCoefficient = true
                    }
                    char in HYDRATE_SEPARATORS -> {
                        append('·')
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
        val formulaQuery = normalizeFormula(query)
        val formulas = buildList {
            add(compound.formula)
            if (compound.molecularFormula.isNotBlank()) add(compound.molecularFormula)
            addAll(compound.formulaAliases)
        }.map(::normalizeFormula)
        val namesZh = listOf(compound.nameZh) + compound.aliases
        val namesEn = listOf(compound.nameEn)
        val tags = compound.tags

        return when {
            formulaQuery.isNotEmpty() && formulas.any { it == formulaQuery } -> 0
            namesZh.any { normalizeText(it) == query } -> 1
            namesEn.any { normalizeText(it) == query } -> 2
            formulaQuery.isNotEmpty() && formulas.any { it.startsWith(formulaQuery) } -> 10
            namesZh.any { normalizeText(it).contains(query) } -> 20
            namesEn.any { normalizeText(it).contains(query) } -> 21
            formulaQuery.isNotEmpty() && formulas.any { it.contains(formulaQuery) } -> 30
            tags.any { normalizeText(it).contains(query) } -> 40
            else -> null
        }
    }

    private fun normalizeFormula(value: String): String =
        normalizeText(value).filterNot { it == '·' }

    private fun normalizeText(value: String): String =
        canonicalizeChemicalCharacters(value)
            .trim()
            .lowercase(Locale.ROOT)
            .toCharArray()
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
}

private fun canonicalizeChemicalCharacters(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFKC)
        .map { char ->
            SUBSCRIPT_DIGITS[char]
                ?: if (char in HYDRATE_SEPARATORS) '·' else char
        }
        .joinToString("")

private val HYDRATE_SEPARATORS = setOf(
    '.',
    '*',
    '·',
    '•',
    '‧',
    '∙',
    '⋅',
    '・',
)

private val SUBSCRIPT_DIGITS = mapOf(
    '₀' to '0',
    '₁' to '1',
    '₂' to '2',
    '₃' to '3',
    '₄' to '4',
    '₅' to '5',
    '₆' to '6',
    '₇' to '7',
    '₈' to '8',
    '₉' to '9',
)
