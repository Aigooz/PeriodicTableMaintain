package io.github.periodictable.maintain.data

data class MolarMassResult(
    val massMin: Double,
    val massMax: Double,
    val atoms: Map<String, Double>,
    val formula: String,
    val representativeIsotopeMassNumbers: Map<String, Int> = emptyMap(),
) {
    /**
     * Molar mass suitable for a downstream single-value calculation.
     *
     * Atomic-weight intervals do not define one molar mass, so this is null
     * instead of silently selecting [midpointMass].
     */
    val singleValueMass: Double?
        get() = massMin.takeUnless { hasMassRange }

    /**
     * Explicit midpoint of an interval, for display or interval-aware analysis.
     * Do not use this as the molar mass in a downstream single-value calculation.
     */
    val midpointMass: Double
        get() = (massMin + massMax) / 2.0

    val mass: Double
        get() = midpointMass

    val hasMassRange: Boolean
        get() = kotlin.math.abs(massMax - massMin) > 1e-9

    /**
     * True when at least one atom used a conventional representative-isotope
     * mass number because CIAAW does not assign a standard atomic weight.
     */
    val isApproximateMass: Boolean
        get() = representativeIsotopeMassNumbers.isNotEmpty()
}

object MolarMassCalculator {
    const val MAX_FORMULA_LENGTH = 512

    fun normalizeForInput(formula: String): String =
        formula
            .normalizeSubscripts()
            .normalizeDecimalCommas()
            .normalizeAsciiHydrateDots()

    fun calculate(formula: String, elements: List<Element>): Result<MolarMassResult> = runCatching {
        require(formula.isNotBlank()) { "请输入化学式" }
        require(formula.length <= MAX_FORMULA_LENGTH) {
            "化学式过长（最多 $MAX_FORMULA_LENGTH 个字符）"
        }
        val normalized = normalizeForInput(formula.trim())
        val knownSymbols = elements.mapTo(mutableSetOf()) { it.symbol }
        val weights = mutableMapOf<String, AtomicWeightRange>()
        val representativeMassNumbers = mutableMapOf<String, Int>()
        elements.forEach { element ->
            val standardWeight = parseAtomicWeight(element.atomicMass)
            if (standardWeight != null) {
                weights[element.symbol] = standardWeight
                return@forEach
            }
            val representativeMass = representativeAtomicMass(element)
            if (representativeMass != null) {
                weights[element.symbol] = AtomicWeightRange(
                    min = representativeMass.massNumber.toDouble(),
                    max = representativeMass.massNumber.toDouble(),
                )
                representativeMassNumbers[element.symbol] = representativeMass.massNumber
            }
        }
        val parsed = FormulaParser(normalized, weights, knownSymbols).parse()
        MolarMassResult(
            massMin = parsed.mass.min,
            massMax = parsed.mass.max,
            atoms = parsed.atoms.toSortedMap(),
            formula = formula.trim(),
            representativeIsotopeMassNumbers = representativeMassNumbers
                .filterKeys { it in parsed.atoms }
                .toSortedMap(),
        )
    }
}

private class FormulaParser(
    private val source: String,
    private val weights: Map<String, AtomicWeightRange>,
    private val knownSymbols: Set<String>,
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
                    require(symbol in knownSymbols) { "未知元素符号：$symbol" }
                    require(symbol in weights) {
                        "元素 $symbol 缺少可用的相对原子质量，暂不支持摩尔质量计算"
                    }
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
        if (first != null && second != null && first.isFinite() && second.isFinite() &&
            first > 0.0 && first < 400.0 && second >= first && second < 400.0
        ) {
            return AtomicWeightRange(min = first, max = second)
        }
        return null
    }
    val single = SINGLE_WEIGHT_RE.matchEntire(value.trim())?.groupValues?.get(1)?.toDoubleOrNull()
    return single?.takeIf { it.isFinite() && it > 0.0 && it < 400.0 }
        ?.let { AtomicWeightRange(min = it, max = it) }
}

private data class RepresentativeAtomicMass(
    val atomicNumber: Int,
    val massNumber: Int,
)

private fun representativeAtomicMass(element: Element): RepresentativeAtomicMass? {
    if (element.atomicMass.isNotBlank()) return null
    return REPRESENTATIVE_ATOMIC_MASSES[element.symbol]
        ?.takeIf { it.atomicNumber == element.atomicNumber }
}

// IUPAC mass numbers for conventional representative isotopes. These are
// intentionally integer approximations, used only where CIAAW assigns no
// standard atomic weight, and are exposed through MolarMassResult.
private val REPRESENTATIVE_ATOMIC_MASSES = mapOf(
    "Tc" to RepresentativeAtomicMass(43, 98),
    "Pm" to RepresentativeAtomicMass(61, 145),
    "Po" to RepresentativeAtomicMass(84, 209),
    "At" to RepresentativeAtomicMass(85, 210),
    "Rn" to RepresentativeAtomicMass(86, 222),
    "Fr" to RepresentativeAtomicMass(87, 223),
    "Ra" to RepresentativeAtomicMass(88, 226),
    "Ac" to RepresentativeAtomicMass(89, 227),
    "Np" to RepresentativeAtomicMass(93, 237),
    "Pu" to RepresentativeAtomicMass(94, 244),
    "Am" to RepresentativeAtomicMass(95, 243),
    "Cm" to RepresentativeAtomicMass(96, 247),
    "Bk" to RepresentativeAtomicMass(97, 247),
    "Cf" to RepresentativeAtomicMass(98, 251),
    "Es" to RepresentativeAtomicMass(99, 252),
    "Fm" to RepresentativeAtomicMass(100, 257),
    "Md" to RepresentativeAtomicMass(101, 258),
    "No" to RepresentativeAtomicMass(102, 259),
    "Lr" to RepresentativeAtomicMass(103, 266),
    "Rf" to RepresentativeAtomicMass(104, 267),
    "Db" to RepresentativeAtomicMass(105, 268),
    "Sg" to RepresentativeAtomicMass(106, 269),
    "Bh" to RepresentativeAtomicMass(107, 270),
    "Hs" to RepresentativeAtomicMass(108, 269),
    "Mt" to RepresentativeAtomicMass(109, 278),
    "Ds" to RepresentativeAtomicMass(110, 281),
    "Rg" to RepresentativeAtomicMass(111, 282),
    "Cn" to RepresentativeAtomicMass(112, 285),
    "Nh" to RepresentativeAtomicMass(113, 286),
    "Fl" to RepresentativeAtomicMass(114, 289),
    "Mc" to RepresentativeAtomicMass(115, 290),
    "Lv" to RepresentativeAtomicMass(116, 293),
    "Ts" to RepresentativeAtomicMass(117, 294),
    "Og" to RepresentativeAtomicMass(118, 294),
)

private val INTERVAL_WEIGHT_RE =
    Regex("""^\[\s*(\d+(?:\.\d+)?)\s*,\s*(\d+(?:\.\d+)?)\s*]$""")
private val SINGLE_WEIGHT_RE = Regex("""^(\d+(?:\.\d+)?)(?:\(\d+\))?$""")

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

private fun String.normalizeDecimalCommas(): String = replace('，', '.')

private fun String.normalizeAsciiHydrateDots(): String = buildString(length) {
    var segmentStart = 0
    this@normalizeAsciiHydrateDots.forEachIndexed { index, char ->
        if (char !in HYDRATE_SEPARATORS && char != '.') {
            append(char)
            return@forEachIndexed
        }
        val segment = substring(segmentStart, index).trim()
        val coefficientOnly = segment.isNotEmpty() &&
            segment.all { it.isDigit() || it == '.' }
        append(if (char == '.' && !coefficientOnly) '·' else char)
        segmentStart = index + 1
    }
}

private val HYDRATE_SEPARATORS = setOf('·', '*', '•')
