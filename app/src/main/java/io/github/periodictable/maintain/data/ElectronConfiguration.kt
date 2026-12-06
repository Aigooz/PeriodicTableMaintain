package io.github.periodictable.maintain.data

object ElectronConfiguration {
    private data class Core(val electronCount: Int, val configuration: String)

    private val nobleGasCores = mapOf(
        "He" to Core(2, "1s2"),
        "Ne" to Core(10, "1s2 2s2 2p6"),
        "Ar" to Core(18, "1s2 2s2 2p6 3s2 3p6"),
        "Kr" to Core(36, "1s2 2s2 2p6 3s2 3p6 4s2 3d10 4p6"),
        "Xe" to Core(54, "1s2 2s2 2p6 3s2 3p6 4s2 3d10 4p6 5s2 4d10 5p6"),
        "Rn" to Core(
            86,
            "1s2 2s2 2p6 3s2 3p6 4s2 3d10 4p6 5s2 4d10 5p6 " +
                "6s2 4f14 5d10 6p6",
        ),
    )

    private val orbital = Regex("""([1-9])([spdfg])(\d+)""", RegexOption.IGNORE_CASE)
    private val qualifier = Regex("""\((predicted|calculated)\)""", RegexOption.IGNORE_CASE)

    fun shells(configuration: String, expectedElectronCount: Int? = null): List<Int> {
        val compact = configuration.substringBefore('(').trim()
        if (compact.isBlank()) return emptyList()

        val expanded = if (compact.startsWith('[')) {
            val close = compact.indexOf(']')
            if (close < 1) return emptyList()
            val coreSymbol = compact.substring(1, close)
            val core = nobleGasCores[coreSymbol] ?: return emptyList()
            "${core.configuration} ${compact.substring(close + 1).trim()}"
        } else {
            compact
        }

        val counts = linkedMapOf<Int, Int>()
        orbital.findAll(expanded).forEach { match ->
            val principal = match.groupValues[1].toInt()
            val electrons = match.groupValues[3].toInt()
            counts[principal] = counts.getValueOrZero(principal) + electrons
        }
        if (counts.isEmpty()) return emptyList()
        if (expectedElectronCount != null && counts.values.sum() != expectedElectronCount) {
            return emptyList()
        }

        val lastShell = counts.keys.max()
        return (1..lastShell).map { counts.getValueOrZero(it) }.dropLastWhile { it == 0 }
    }

    fun qualifier(configuration: String): String? {
        val match = qualifier.find(configuration) ?: return null
        return when (match.groupValues[1].lowercase()) {
            "predicted" -> "预测值"
            "calculated" -> "计算值"
            else -> null
        }
    }

    fun compactConfiguration(configuration: String): String =
        configuration
            .replace(qualifier, "")
            .replace(Regex("""\s+"""), " ")
            .trim()

    fun displayConfiguration(
        configuration: String,
        includeQualifier: Boolean = true,
    ): String {
        val formatted = compactConfiguration(configuration).replace(
            Regex("""(?<=[spdfg])\d+""", RegexOption.IGNORE_CASE),
        ) { match ->
            match.value.map { digit -> SUPERSCRIPT_DIGITS[digit.digitToInt()] }.joinToString("")
        }
        val qualifierLabel = qualifier(configuration)
        return if (includeQualifier && qualifierLabel != null) {
            "$formatted（$qualifierLabel）"
        } else {
            formatted
        }
    }

    fun shellLabel(index: Int): String = when (index) {
        0 -> "K"
        1 -> "L"
        2 -> "M"
        3 -> "N"
        4 -> "O"
        5 -> "P"
        6 -> "Q"
        else -> "${index + 1}"
    }

    private fun Map<Int, Int>.getValueOrZero(key: Int): Int = this[key] ?: 0

    private val SUPERSCRIPT_DIGITS = listOf('⁰', '¹', '²', '³', '⁴', '⁵', '⁶', '⁷', '⁸', '⁹')
}
