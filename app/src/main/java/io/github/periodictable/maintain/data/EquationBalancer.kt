package io.github.periodictable.maintain.data

import java.math.BigInteger
import kotlin.math.absoluteValue

enum class EquationArrow(val displaySymbol: String) {
    FORWARD("→"),
    REVERSIBLE("⇌"),
}

private fun chargeText(charge: Int): String = when {
    charge == 0 -> ""
    charge.absoluteValue == 1 -> if (charge > 0) "^+" else "^-"
    else -> "^${charge.absoluteValue}${if (charge > 0) "+" else "-"}"
}

data class ParsedSpecies(
    val formula: String,
    val atoms: Map<String, Int>,
    val charge: Int,
    val phase: String? = null,
    val inputCoefficient: Int? = null,
) {
    val isElectron: Boolean
        get() = formula.equals("e", ignoreCase = true) && atoms.isEmpty()

    fun formulaWithCharge(): String = when {
        isElectron -> "e${chargeText(charge)}"
        charge == 0 -> formula
        else -> "$formula${chargeText(charge)}"
    }

    fun display(coefficient: Int? = inputCoefficient): String = buildString {
        if (coefficient != null && coefficient != 1) append(coefficient)
        append(formulaWithCharge())
        phase?.let { append("($it)") }
    }
}

data class ParsedEquation(
    val reactants: List<ParsedSpecies>,
    val products: List<ParsedSpecies>,
    val arrow: EquationArrow,
)

data class BalancedEquation(
    val reactants: List<ParsedSpecies>,
    val products: List<ParsedSpecies>,
    val reactantCoefficients: List<Int>,
    val productCoefficients: List<Int>,
    val arrow: EquationArrow,
) {
    val text: String
        get() = EquationBalancer.formatEquation(this)
}

object EquationBalancer {
    const val MAX_INPUT_LENGTH = 2_000
    const val MAX_SPECIES = 40
    private const val MAX_FORMULA_LENGTH = 512
    private const val MAX_ATOM_COUNT = 9_999
    private const val MAX_CHARGE = 20

    fun parseEquation(input: String): Result<ParsedEquation> = runCatching {
        require(input.isNotBlank()) { "请输入化学方程式" }
        require(input.length <= MAX_INPUT_LENGTH) {
            "化学方程式过长（最多 $MAX_INPUT_LENGTH 个字符）"
        }
        val normalized = normalizeEquationText(input)
        val arrowMatch = findArrow(normalized)
        require(arrowMatch != null) { "未找到反应箭头，请使用 ->、→、= 或 ⇌" }
        val (arrowStart, arrowEnd, arrow) = arrowMatch
        val leftText = normalized.substring(0, arrowStart).trim()
        val rightText = normalized.substring(arrowEnd).trim()
        require(leftText.isNotEmpty()) { "反应箭头左侧缺少反应物" }
        require(rightText.isNotEmpty()) { "反应箭头右侧缺少生成物" }

        val reactants = parseSide(leftText)
        val products = parseSide(rightText)
        require(reactants.size + products.size <= MAX_SPECIES) {
            "方程式中的物质过多（最多 $MAX_SPECIES 种）"
        }
        ParsedEquation(reactants, products, arrow)
    }

    fun balance(input: String): Result<BalancedEquation> = runCatching {
        val equation = parseEquation(input).getOrThrow()
        val species = equation.reactants + equation.products
        val elementOrder = species.flatMap { it.atoms.keys }.distinct()
        val includeCharge = species.any { it.charge != 0 }
        val columns = species.size
        val rows = mutableListOf<Array<BigRational>>()

        elementOrder.forEach { element ->
            rows += Array(columns) { column ->
                val speciesItem = species[column]
                val count = speciesItem.atoms[element]?.toLong() ?: 0L
                BigRational.of(
                    if (column < equation.reactants.size) count else -count,
                )
            }
        }
        if (includeCharge) {
            rows += Array(columns) { column ->
                val speciesItem = species[column]
                val charge = speciesItem.charge.toLong()
                BigRational.of(
                    if (column < equation.reactants.size) charge else -charge,
                )
            }
        }

        require(rows.isNotEmpty()) { "方程式中没有可配平的元素或电荷" }
        val nullspace = nullspace(rows, columns)
        require(nullspace.dimension != 0) { "该方程式无法配平：元素或电荷不能守恒" }
        require(nullspace.dimension == 1) {
            "该方程式存在多个独立配平解，无法得到唯一结果"
        }

        val coefficients = integerCoefficients(nullspace.singleVector)
        val allPositive = coefficients.all { it > 0 }
        val allNegative = coefficients.all { it < 0 }
        require(allPositive || allNegative) {
            "该方程式不存在全正系数的配平结果，请检查反应物与生成物"
        }
        val finalCoefficients = coefficients.map { if (allNegative) -it else it }
        val splitIndex = equation.reactants.size
        BalancedEquation(
            reactants = equation.reactants,
            products = equation.products,
            reactantCoefficients = finalCoefficients.take(splitIndex),
            productCoefficients = finalCoefficients.drop(splitIndex),
            arrow = equation.arrow,
        )
    }

    fun formatEquation(equation: BalancedEquation): String {
        require(equation.reactantCoefficients.size == equation.reactants.size) {
            "反应物系数数量与反应物数量不一致"
        }
        require(equation.productCoefficients.size == equation.products.size) {
            "生成物系数数量与生成物数量不一致"
        }
        val left = equation.reactants.zip(equation.reactantCoefficients).joinToString(" + ") {
            (species, coefficient) -> species.display(coefficient)
        }
        val right = equation.products.zip(equation.productCoefficients).joinToString(" + ") {
            (species, coefficient) -> species.display(coefficient)
        }
        return "$left ${equation.arrow.displaySymbol} $right"
    }

    fun formatEquation(
        equation: ParsedEquation,
        coefficients: List<Int>,
    ): Result<String> = runCatching {
        val expected = equation.reactants.size + equation.products.size
        require(coefficients.size == expected) {
            "系数数量应为 $expected，实际为 ${coefficients.size}"
        }
        require(coefficients.all { it > 0 }) { "所有系数必须是正整数" }
        val left = equation.reactants.zip(coefficients.take(equation.reactants.size))
            .joinToString(" + ") { (species, coefficient) -> species.display(coefficient) }
        val right = equation.products.zip(coefficients.drop(equation.reactants.size))
            .joinToString(" + ") { (species, coefficient) -> species.display(coefficient) }
        "$left ${equation.arrow.displaySymbol} $right"
    }

    private fun parseSide(text: String): List<ParsedSpecies> {
        val terms = splitTerms(text)
        require(terms.isNotEmpty()) { "箭头一侧缺少物质" }
        return terms.map(::parseSpecies)
    }

    private fun splitTerms(side: String): List<String> {
        require(!Regex("""(^\s*\+)|(\s+\+\s*$)""").containsMatchIn(side)) {
            "加号两侧必须都有物质"
        }
        val separators = topLevelIndices(side) { index -> isTermSeparator(side, index) }
        val terms = mutableListOf<String>()
        var start = 0
        separators.forEach { separator ->
            terms += side.substring(start, separator).trim()
            start = separator + 1
        }
        terms += side.substring(start).trim()
        require(terms.none { it.isEmpty() }) { "加号两侧必须都有物质" }
        return terms
    }

    private fun isTermSeparator(text: String, index: Int): Boolean {
        if (text[index] != '+') return false

        var exponentStart = index - 1
        while (exponentStart >= 0 && text[exponentStart].isDigit()) exponentStart--
        if (exponentStart >= 0 && text[exponentStart] == '^') return false

        val attachedToLeft = index > 0 && !text[index - 1].isWhitespace()
        if (!attachedToLeft) return true
        if (index + 1 >= text.length) return false

        var next = index + 1
        while (next < text.length && text[next].isWhitespace()) next++
        if (next >= text.length) return false

        // In "Fe3+ + ..." the first plus is a charge and the second is the separator.
        if (text[next] == '+') return false
        if (isStateSymbolAt(text, next)) return false

        // "H2+ O2", "H2 +O2", and "H2+O2" all use the plus as a term separator.
        return true
    }

    private fun isStateSymbolAt(text: String, start: Int): Boolean {
        if (start >= text.length || text[start] != '(') return false
        val close = text.indexOf(')', start + 1)
        if (close < 0) return false
        return text.substring(start + 1, close).lowercase() in STATE_SYMBOLS
    }

    private fun topLevelIndices(text: String, predicate: (Int) -> Boolean): List<Int> {
        var roundDepth = 0
        var squareDepth = 0
        return buildList {
            text.forEachIndexed { index, char ->
                when (char) {
                    '(' -> roundDepth++
                    ')' -> roundDepth--
                    '[' -> squareDepth++
                    ']' -> squareDepth--
                }
                if (roundDepth == 0 && squareDepth == 0 && predicate(index)) add(index)
            }
            require(roundDepth == 0 && squareDepth == 0) { "化学式括号不匹配" }
        }
    }

    private fun parseSpecies(raw: String): ParsedSpecies {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "存在空的物质项" }
        val coefficientMatch = Regex("""^(\d{1,9})\s*(.+)$""").matchEntire(trimmed)
        val inputCoefficient = coefficientMatch?.groupValues?.get(1)?.toIntOrNull()
        require(inputCoefficient == null || inputCoefficient > 0) { "物质前的系数必须是正整数" }
        require(inputCoefficient == null || inputCoefficient <= MAX_ATOM_COUNT) {
            "物质前的系数（计数）不能超过 $MAX_ATOM_COUNT"
        }
        var body = coefficientMatch?.groupValues?.get(2)?.trim() ?: trimmed
        body = body.filterNot { it.isWhitespace() }
        require(body.length <= MAX_FORMULA_LENGTH + 16) { "化学式过长" }

        val stateMatch = Regex("""\(([sSlLgG]|aq|AQ|Aq)\)$""").find(body)
        val phase = stateMatch?.groupValues?.get(1)?.lowercase()
        if (stateMatch != null) body = body.substring(0, stateMatch.range.first)
        require(body.isNotEmpty()) { "物质 $raw 缺少化学式" }

        val chargeResult = parseCharge(body)
        val formula = chargeResult.formula
        val charge = chargeResult.charge
        if (formula.equals("e", ignoreCase = true)) {
            require(charge == -1) { "电子必须写作 e- 或 e^-" }
            return ParsedSpecies(
                formula = "e",
                atoms = emptyMap(),
                charge = -1,
                phase = phase,
                inputCoefficient = inputCoefficient,
            )
        }

        val atoms = FormulaParser(formula).parse()
        require(atoms.isNotEmpty()) { "化学式 $formula 中没有元素" }
        require(charge in -MAX_CHARGE..MAX_CHARGE) { "离子电荷绝对值不能超过 $MAX_CHARGE" }
        return ParsedSpecies(
            formula = formula,
            atoms = atoms,
            charge = charge,
            phase = phase,
            inputCoefficient = inputCoefficient,
        )
    }

    private data class ChargeResult(val formula: String, val charge: Int)

    private fun parseCharge(value: String): ChargeResult {
        val caretMatch = Regex("""^(.*)\^(\d*)([+-])$""").matchEntire(value)
        if (caretMatch != null) {
            val formula = caretMatch.groupValues[1]
            require(formula.isNotEmpty()) { "电荷前缺少化学式" }
            val digits = caretMatch.groupValues[2]
            val magnitude = if (digits.isEmpty()) 1 else digits.toIntOrNull()
                ?: throw IllegalArgumentException("电荷数值无效")
            require(magnitude in 1..MAX_CHARGE) { "离子电荷绝对值必须在 1 到 $MAX_CHARGE 之间" }
            val sign = if (caretMatch.groupValues[3] == "-") -1 else 1
            return ChargeResult(formula, magnitude * sign)
        }

        if (value.endsWith("+") || value.endsWith("-")) {
            val sign = if (value.endsWith("-")) -1 else 1
            val withoutSign = value.dropLast(1)
            require(withoutSign.isNotEmpty()) { "电荷前缺少化学式" }
            if (withoutSign.equals("e", ignoreCase = true)) {
                return ChargeResult("e", sign)
            }
            val simpleIon = Regex("""^([A-Z][a-z]?)(\d{1,2})$""").matchEntire(withoutSign)
            if (simpleIon != null) {
                val symbol = simpleIon.groupValues[1]
                val magnitude = simpleIon.groupValues[2].toInt()
                if (VALID_ELEMENTS.contains(symbol) && magnitude in 2..MAX_CHARGE) {
                    val signText = if (sign > 0) "+" else "-"
                    require(sign > 0 && symbol !in NONMETAL_OR_METALLOID_ELEMENTS) {
                        "离子“$value”无法区分元素式“$withoutSign”与该元素的多价离子，" +
                            "请使用 ^ 明确，例如 $symbol^$magnitude$signText" +
                            " 或 $withoutSign^$signText"
                    }
                    return ChargeResult(symbol, magnitude)
                }
            }
            return ChargeResult(withoutSign, sign)
        }
        return ChargeResult(value, 0)
    }

    private class FormulaParser(private val source: String) {
        private var position = 0
        private var depth = 0

        fun parse(): Map<String, Int> {
            val counts = mutableMapOf<String, Int>()
            addCounts(counts, parseSequence(closing = null), 1)
            while (true) {
                skipWhitespace()
                if (position >= source.length) break
                require(source[position] in HYDRATE_SEPARATORS) {
                    "无法识别位置 ${position + 1} 附近的字符“${source[position]}”"
                }
                require(counts.isNotEmpty()) { "结晶水点号前缺少化学式" }
                position++
                skipWhitespace()
                require(position < source.length) { "结晶水点号后缺少化学式" }
                val multiplier = parseCount()
                require(position < source.length && source[position] !in HYDRATE_SEPARATORS) {
                    "结晶水点号后缺少化学式"
                }
                val hydrateCounts = parseSequence(closing = null)
                require(hydrateCounts.isNotEmpty()) { "结晶水点号后缺少化学式" }
                addCounts(counts, hydrateCounts, multiplier)
            }
            require(counts.isNotEmpty()) { "化学式中没有元素" }
            return counts.toMap()
        }

        private fun parseSequence(closing: Char?): Map<String, Int> {
            val counts = mutableMapOf<String, Int>()
            while (position < source.length) {
                val char = source[position]
                when {
                    char.isWhitespace() -> position++
                    char == closing -> {
                        position++
                        return counts
                    }
                    char == ')' || char == ']' -> {
                        throw IllegalArgumentException("化学式括号不匹配")
                    }
                    char in HYDRATE_SEPARATORS -> {
                        require(closing == null) { "括号内不能使用结晶水点号" }
                        return counts
                    }
                    char == '(' || char == '[' -> {
                        val close = if (char == '(') ')' else ']'
                        position++
                        require(depth < MAX_NESTING_DEPTH) { "化学式括号嵌套层数过多" }
                        depth++
                        val inner = parseSequence(close)
                        depth--
                        require(inner.isNotEmpty()) { "括号内缺少元素" }
                        val multiplier = parseCount()
                        addCounts(counts, inner, multiplier)
                    }
                    char in 'A'..'Z' -> {
                        val start = position++
                        while (position < source.length && source[position] in 'a'..'z') {
                            position++
                        }
                        val symbol = source.substring(start, position)
                        require(VALID_ELEMENTS.contains(symbol)) { "未知元素符号：$symbol" }
                        val count = parseCount()
                        addCounts(counts, mapOf(symbol to count), 1)
                    }
                    char.isDigit() -> {
                        throw IllegalArgumentException("化学式中间存在缺少元素的计数")
                    }
                    else -> throw IllegalArgumentException("不支持的字符：$char")
                }
            }
            require(closing == null) {
                "缺少右括号${closing?.let { "“$it”" }.orEmpty()}"
            }
            return counts
        }

        private fun parseCount(): Int {
            skipWhitespace()
            if (position >= source.length || !source[position].isDigit()) return 1
            val start = position
            while (position < source.length && source[position].isDigit()) position++
            val count = source.substring(start, position).toIntOrNull()
                ?: throw IllegalArgumentException("元素或基团计数过大")
            require(count in 1..MAX_ATOM_COUNT) {
                "元素或基团计数必须在 1 到 $MAX_ATOM_COUNT 之间"
            }
            return count
        }

        private fun skipWhitespace() {
            while (position < source.length && source[position].isWhitespace()) position++
        }

        private fun addCounts(
            target: MutableMap<String, Int>,
            sourceCounts: Map<String, Int>,
            multiplier: Int,
        ) {
            sourceCounts.forEach { (element, count) ->
                val addition = count.toLong() * multiplier
                val total = (target[element] ?: 0).toLong() + addition
                require(total <= MAX_ATOM_COUNT) { "$element 的原子计数过大" }
                target[element] = total.toInt()
            }
        }
    }

    private fun normalizeEquationText(value: String): String {
        val builder = StringBuilder()
        var index = 0
        while (index < value.length) {
            val char = value[index]
            when {
                char in SUPERSCRIPT_DIGITS -> {
                    val start = index
                    while (index < value.length && value[index] in SUPERSCRIPT_DIGITS) index++
                    val digits = value.substring(start, index).map { SUPERSCRIPT_DIGITS.getValue(it) }
                        .joinToString("")
                    val sign = value.getOrNull(index)?.let(::normalizedChargeSign)
                    if (sign != null) {
                        if (builder.lastOrNull() != '^') builder.append('^')
                        builder.append(digits).append(sign)
                        index++
                    } else {
                        builder.append(digits)
                    }
                }
                char == '⁺' -> {
                    appendChargeSign(builder, '+')
                    index++
                }
                char == '⁻' -> {
                    appendChargeSign(builder, '-')
                    index++
                }
                char in SUBSCRIPT_DIGITS -> {
                    builder.append(SUBSCRIPT_DIGITS.getValue(char))
                    index++
                }
                char in '\uFF01'..'\uFF5E' -> {
                    builder.append((char.code - FULLWIDTH_ASCII_OFFSET).toChar())
                    index++
                }
                char == '−' -> {
                    builder.append('-')
                    index++
                }
                char == '﹣' || char == '‑' || char == '–' || char == '—' -> {
                    builder.append('-')
                    index++
                }
                char == '﹢' -> {
                    builder.append('+')
                    index++
                }
                char == '﹙' -> {
                    builder.append('(')
                    index++
                }
                char == '﹚' -> {
                    builder.append(')')
                    index++
                }
                else -> {
                    builder.append(char)
                    index++
                }
            }
        }
        return builder.toString()
            .replace("<-->", "⇌")
            .replace("<==>", "⇌")
            .replace("<->", "⇌")
            .replace("<=>", "⇌")
            .replace('⇄', '⇌')
            .replace('⇋', '⇌')
            .replace('⇆', '⇌')
            .replace('⇔', '⇌')
            .replace('↔', '⇌')
            .replace('⟷', '⇌')
            .replace('⟺', '⇌')
            .replace("-->", "→")
            .replace("==>", "→")
            .replace("->", "→")
            .replace("=>", "→")
            .replace('⟶', '→')
            .replace('⟹', '→')
            .replace('⇒', '→')
            .replace('➔', '→')
            .replace('➜', '→')
            .replace('➝', '→')
            .replace('➞', '→')
            .replace('➡', '→')
            .replace('⇀', '→')
            .replace('⇾', '→')
            .replace('⭢', '→')
    }

    private fun normalizedChargeSign(char: Char): Char? = when (char) {
        '+', '⁺', '＋', '﹢' -> '+'
        '-', '⁻', '−', '－', '﹣', '‑', '–', '—' -> '-'
        else -> null
    }

    private fun appendChargeSign(builder: StringBuilder, sign: Char) {
        var cursor = builder.lastIndex
        if (cursor >= 0 && builder[cursor].isDigit()) {
            cursor--
            while (cursor >= 0 && builder[cursor].isDigit()) cursor--
            if (cursor >= 0 && builder[cursor] == '^') {
                builder.append(sign)
                return
            }
        }
        if (builder.lastOrNull() == '^') {
            builder.append(sign)
        } else {
            builder.append('^').append(sign)
        }
    }

    private fun findArrow(value: String): Triple<Int, Int, EquationArrow>? {
        val candidates = buildList {
            value.forEachIndexed { index, char ->
                when (char) {
                    '→', '=' -> add(Triple(index, index + 1, EquationArrow.FORWARD))
                    '⇌' -> add(Triple(index, index + 1, EquationArrow.REVERSIBLE))
                }
            }
        }
        if (candidates.isNotEmpty()) {
            require(candidates.size == 1) { "化学方程式中只能有一个反应箭头" }
            return candidates.single()
        }
        return null
    }

    private fun nullspace(
        originalRows: List<Array<BigRational>>,
        columns: Int,
    ): NullspaceResult {
        val matrix = originalRows.map { it.copyOf() }.toMutableList()
        var pivotRow = 0
        val pivotColumns = mutableListOf<Int>()
        for (column in 0 until columns) {
            val selected = (pivotRow until matrix.size).firstOrNull {
                !matrix[it][column].isZero()
            } ?: continue
            if (selected != pivotRow) {
                val temporary = matrix[pivotRow]
                matrix[pivotRow] = matrix[selected]
                matrix[selected] = temporary
            }
            val pivot = matrix[pivotRow][column]
            for (index in column until columns) {
                matrix[pivotRow][index] /= pivot
            }
            for (row in matrix.indices) {
                if (row == pivotRow) continue
                val factor = matrix[row][column]
                if (factor.isZero()) continue
                for (index in column until columns) {
                    matrix[row][index] -= factor * matrix[pivotRow][index]
                }
            }
            pivotColumns += column
            pivotRow++
            if (pivotRow == matrix.size) break
        }
        val freeColumns = (0 until columns).filter { it !in pivotColumns }
        return NullspaceResult(
            pivotColumns = pivotColumns,
            freeColumns = freeColumns,
            matrix = matrix,
        )
    }

    private fun integerCoefficients(vector: List<BigRational>): List<Int> {
        require(vector.all { !it.isZero() }) { "配平结果包含零系数" }
        val denominatorLcm = vector.fold(BigInteger.ONE) { current, value ->
            val gcd = current.gcd(value.denominator)
            current / gcd * value.denominator
        }
        val integers = vector.map { value ->
            value.numerator * (denominatorLcm / value.denominator)
        }
        val divisor = integers.fold(BigInteger.ZERO) { current, value ->
            current.gcd(value.abs())
        }.takeIf { it > BigInteger.ZERO } ?: BigInteger.ONE
        val reduced = integers.map { it / divisor }
        reduced.forEach {
            require(it.bitLength() < 31) { "配平系数过大，无法安全显示" }
        }
        return reduced.map { it.toInt() }
    }

    private data class NullspaceResult(
        val pivotColumns: List<Int>,
        val freeColumns: List<Int>,
        val matrix: List<Array<BigRational>>,
    ) {
        val dimension: Int
            get() = freeColumns.size

        val singleVector: List<BigRational>
            get() {
                require(dimension == 1)
                val vector = MutableList(matrix.first().size) { BigRational.ZERO }
                vector[freeColumns.single()] = BigRational.ONE
                pivotColumns.forEachIndexed { row, column ->
                    vector[column] = -matrix[row][freeColumns.single()]
                }
                return vector
            }
    }

    private data class BigRational(
        val numerator: BigInteger,
        val denominator: BigInteger,
    ) {
        init {
            require(denominator != BigInteger.ZERO) { "有理数分母不能为零" }
        }

        fun isZero(): Boolean = numerator == BigInteger.ZERO

        operator fun unaryMinus(): BigRational =
            BigRational(-numerator, denominator)

        operator fun plus(other: BigRational): BigRational =
            of(numerator * other.denominator + other.numerator * denominator, denominator * other.denominator)

        operator fun minus(other: BigRational): BigRational =
            this + -other

        operator fun times(other: BigRational): BigRational =
            of(numerator * other.numerator, denominator * other.denominator)

        operator fun div(other: BigRational): BigRational =
            of(numerator * other.denominator, denominator * other.numerator)

        fun abs(): BigRational = BigRational(numerator.abs(), denominator)

        companion object {
            val ZERO = of(0)
            val ONE = of(1)

            fun of(numerator: Long, denominator: Long = 1L): BigRational =
                of(BigInteger.valueOf(numerator), BigInteger.valueOf(denominator))

            fun of(numerator: BigInteger, denominator: BigInteger): BigRational {
                require(denominator != BigInteger.ZERO) { "有理数分母不能为零" }
                val sign = if (denominator.signum() < 0) BigInteger.valueOf(-1) else BigInteger.ONE
                val normalizedNumerator = numerator * sign
                val normalizedDenominator = denominator * sign
                val gcd = normalizedNumerator.gcd(normalizedDenominator)
                return BigRational(normalizedNumerator / gcd, normalizedDenominator / gcd)
            }
        }
    }

    private val HYDRATE_SEPARATORS = setOf('·', '⋅', '・', '*', '•', '.')
    private const val MAX_NESTING_DEPTH = 20
    private const val FULLWIDTH_ASCII_OFFSET = 0xFEE0
    private val STATE_SYMBOLS = setOf("s", "l", "g", "aq")

    private val SUBSCRIPT_DIGITS = mapOf(
        '₀' to '0', '₁' to '1', '₂' to '2', '₃' to '3', '₄' to '4',
        '₅' to '5', '₆' to '6', '₇' to '7', '₈' to '8', '₉' to '9',
    )
    private val SUPERSCRIPT_DIGITS = mapOf(
        '⁰' to "0", '¹' to "1", '²' to "2", '³' to "3", '⁴' to "4",
        '⁵' to "5", '⁶' to "6", '⁷' to "7", '⁸' to "8", '⁹' to "9",
    )

    private val NONMETAL_OR_METALLOID_ELEMENTS = setOf(
        "H", "He", "B", "C", "N", "O", "F", "Ne", "Si", "P", "S", "Cl",
        "Ar", "Ge", "As", "Se", "Br", "Kr", "Sb", "Te", "I", "Xe", "Po",
        "At", "Rn", "Ts", "Og",
    )

    private val VALID_ELEMENTS = setOf(
        "H", "He", "Li", "Be", "B", "C", "N", "O", "F", "Ne",
        "Na", "Mg", "Al", "Si", "P", "S", "Cl", "Ar", "K", "Ca",
        "Sc", "Ti", "V", "Cr", "Mn", "Fe", "Co", "Ni", "Cu", "Zn",
        "Ga", "Ge", "As", "Se", "Br", "Kr", "Rb", "Sr", "Y", "Zr",
        "Nb", "Mo", "Tc", "Ru", "Rh", "Pd", "Ag", "Cd", "In", "Sn",
        "Sb", "Te", "I", "Xe", "Cs", "Ba", "La", "Ce", "Pr", "Nd",
        "Pm", "Sm", "Eu", "Gd", "Tb", "Dy", "Ho", "Er", "Tm", "Yb",
        "Lu", "Hf", "Ta", "W", "Re", "Os", "Ir", "Pt", "Au", "Hg",
        "Tl", "Pb", "Bi", "Po", "At", "Rn", "Fr", "Ra", "Ac", "Th",
        "Pa", "U", "Np", "Pu", "Am", "Cm", "Bk", "Cf", "Es", "Fm",
        "Md", "No", "Lr", "Rf", "Db", "Sg", "Bh", "Hs", "Mt", "Ds",
        "Rg", "Cn", "Nh", "Fl", "Mc", "Lv", "Ts", "Og",
    )
}
