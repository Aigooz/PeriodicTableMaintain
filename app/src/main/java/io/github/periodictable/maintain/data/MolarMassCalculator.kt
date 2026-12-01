package io.github.periodictable.maintain.data

data class MolarMassResult(
    val massMin: Double,
    val massMax: Double,
    val atoms: Map<String, Double>,
    val formula: String,
) {
    val mass: Double
        get() = (massMin + massMax) / 2.0

    val hasMassRange: Boolean
        get() = kotlin.math.abs(massMax - massMin) > 1e-9
}

object MolarMassCalculator {
    const val MAX_FORMULA_LENGTH = 512

    fun normalizeForInput(formula: String): String = formula.normalizeSubscripts()

    fun calculate(formula: String, elements: List<Element>): Result<MolarMassResult> = runCatching {
        require(formula.isNotBlank()) { "请输入化学式" }
        require(formula.length <= MAX_FORMULA_LENGTH) {
            "化学式过长（最多 $MAX_FORMULA_LENGTH 个字符）"
        }
        val normalized = formula.trim().normalizeSubscripts()
        val weights = elements.mapNotNull { element ->
            parseAtomicWeight(element.atomicMass)?.let { element.symbol to it }
        }.toMap()
        val parsed = FormulaParser(normalized, weights).parse()
        MolarMassResult(
            massMin = parsed.mass.min,
            massMax = parsed.mass.max,
            atoms = parsed.atoms.toSortedMap(),
            formula = formula.trim(),
        )
    }
}

private class FormulaParser(
    private val source: String,
    private val weights: Map<String, AtomicWeightRange>,
) {
    private var position = 0
    private var depth = 0

    fun parse(): ParsedFormula {
        val nodes = parseNodeSequence(closing = null).toMutableList()
        while (true) {
            skipWhitespace()
            if (position >= source.length) break
            require(source[position] in HYDRATE_SEPARATORS) {
                "无法识别位置 ${position + 1} 附近的字符“${source[position]}”"
            }
            require(nodes.isNotEmpty()) { "点号前缺少化学式" }
            position++
            skipWhitespace()
            require(position < source.length) { "点号后缺少化学式" }
            val coefficient = parseCount()
            require(position < source.length && source[position] !in HYDRATE_SEPARATORS) {
                "点号后缺少化学式"
            }
            val segment = parseNodeSequence(closing = null)
            require(segment.isNotEmpty()) { "点号后缺少化学式" }
            nodes += GroupNode(children = segment, multiplier = coefficient)
        }
        val atoms = mergeAtomCounts(nodes, multiplier = 1.0)
        require(atoms.isNotEmpty()) { "化学式中没有元素" }
        val mass = nodes.fold(AtomicWeightRange(0.0, 0.0)) { total, node ->
            total + node.mass(weights)
        }
        return ParsedFormula(mass = mass, atoms = atoms)
    }

    private fun parseNodeSequence(closing: Char?): List<FormulaNode> {
        val nodes = mutableListOf<FormulaNode>()
        while (position < source.length) {
            when (val char = source[position]) {
                ' ', '\t', '\n', '\r' -> position++
                closing -> {
                    position++
                    return nodes
                }
                ')', ']' -> throw IllegalArgumentException("括号不匹配")
                in HYDRATE_SEPARATORS -> {
                    require(closing == null) { "括号内不能使用结晶水点号" }
                    return nodes
                }
                '(' -> {
                    position++
                    require(depth < MAX_NESTING_DEPTH) { "化学式嵌套层数过多" }
                    depth++
                    val inner = parseNodeSequence(closing = ')')
                    depth--
                    require(inner.isNotEmpty()) { "括号内缺少元素" }
                    val count = parseCount()
                    nodes += GroupNode(children = inner, multiplier = count)
                }
                '[' -> {
                    position++
                    require(depth < MAX_NESTING_DEPTH) { "化学式嵌套层数过多" }
                    depth++
                    val inner = parseNodeSequence(closing = ']')
                    depth--
                    require(inner.isNotEmpty()) { "括号内缺少元素" }
                    val count = parseCount()
                    nodes += GroupNode(children = inner, multiplier = count)
                }
                in 'A'..'Z' -> {
                    val symbolStart = position++
                    while (position < source.length && source[position].isLetter() &&
                        source[position].isLowerCase()
                    ) {
                        position++
                    }
                    val symbol = source.substring(symbolStart, position)
                    require(symbol in weights) { "未知元素符号或缺少原子量：$symbol" }
                    val count = parseCount()
                    nodes += AtomNode(symbol = symbol, count = count)
                }
                else -> throw IllegalArgumentException("不支持的字符：$char")
            }
        }
        require(closing == null) {
            "缺少右括号${closing?.let { "“$it”" }.orEmpty()}"
        }
        return nodes
    }

    private fun parseCount(): Double {
        skipWhitespace()
        if (position >= source.length || !source[position].isDigit()) return 1.0
        val start = position
        while (position < source.length && source[position].isDigit()) position++
        if (position < source.length && source[position] == '.') {
            position++
            val fractionStart = position
            while (position < source.length && source[position].isDigit()) position++
            require(position > fractionStart) { "小数点后缺少数字" }
        }
        val count = source.substring(start, position).toDoubleOrNull()
            ?: throw IllegalArgumentException("无法解析计数")
        require(count > 0.0 && count <= 9999.0) { "元素计数必须大于 0 且不超过 9999" }
        return count
    }

    private fun skipWhitespace() {
        while (position < source.length && source[position].isWhitespace()) position++
    }

    private companion object {
        val HYDRATE_SEPARATORS = setOf('·', '*', '•')
        const val MAX_NESTING_DEPTH = 32
    }
}

private data class ParsedFormula(
    val mass: AtomicWeightRange,
    val atoms: Map<String, Double>,
)

private sealed interface FormulaNode {
    val atomCounts: Map<String, Double>

    fun mass(weights: Map<String, AtomicWeightRange>): AtomicWeightRange
}

private data class AtomNode(
    val symbol: String,
    val count: Double,
) : FormulaNode {
    override val atomCounts: Map<String, Double>
        get() = mapOf(symbol to count)

    override fun mass(weights: Map<String, AtomicWeightRange>): AtomicWeightRange =
        weights.getValue(symbol) * count
}

private data class GroupNode(
    val children: List<FormulaNode>,
    val multiplier: Double,
) : FormulaNode {
    override val atomCounts: Map<String, Double>
        get() = mergeAtomCounts(children, multiplier)

    override fun mass(weights: Map<String, AtomicWeightRange>): AtomicWeightRange =
        children.fold(AtomicWeightRange(0.0, 0.0)) { total, child ->
            total + child.mass(weights)
        } * multiplier
}

private data class AtomicWeightRange(
    val min: Double,
    val max: Double,
) {
    operator fun plus(other: AtomicWeightRange): AtomicWeightRange =
        AtomicWeightRange(min = min + other.min, max = max + other.max)

    operator fun times(multiplier: Double): AtomicWeightRange =
        AtomicWeightRange(min = min * multiplier, max = max * multiplier)
}

private fun mergeAtomCounts(
    nodes: List<FormulaNode>,
    multiplier: Double,
): Map<String, Double> = buildMap {
    nodes.forEach { node ->
        node.atomCounts.forEach { (symbol, count) ->
            put(symbol, (get(symbol) ?: 0.0) + count * multiplier)
        }
    }
}

private fun parseAtomicWeight(value: String): AtomicWeightRange? {
    val interval = INTERVAL_WEIGHT_RE.matchEntire(value.trim())
    if (interval != null) {
        val first = interval.groupValues[1].toDoubleOrNull()
        val second = interval.groupValues[2].toDoubleOrNull()
        if (first != null && second != null && first > 0.0 && first < 400.0 &&
            second >= first && second < 400.0
        ) {
            return AtomicWeightRange(min = first, max = second)
        }
        return null
    }
    val single = SINGLE_WEIGHT_RE.find(value)?.groupValues?.get(1)?.toDoubleOrNull()
    return single?.takeIf { it > 0.0 && it < 400.0 }
        ?.let { AtomicWeightRange(min = it, max = it) }
}

private val INTERVAL_WEIGHT_RE =
    Regex("""^\[\s*(\d+(?:\.\d+)?)\s*,\s*(\d+(?:\.\d+)?)\s*]$""")
private val SINGLE_WEIGHT_RE = Regex("""^\s*(\d+(?:\.\d+)?)""")

private fun String.normalizeSubscripts(): String =
    map { char ->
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
    }.joinToString("")
