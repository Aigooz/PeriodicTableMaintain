package io.github.periodictable.maintain.data

import androidx.compose.ui.graphics.Color

/**
 * Category fill colors mirror the reference app's legend palette
 * (`cd/u1.java t(Context)` -> `R.color.cat1..cat11`, decoded from the shipped
 * `colors.xml`). Using the original hues keeps the periodic grid recognisable
 * while the rest of the app stays near-monochrome.
 */
enum class ElementCategory(
    val displayName: String,
    val shortLabel: String,
    val color: Color,
) {
    ALKALI_METAL("碱金属", "碱金", Color(0xFFCE2D4F)),          // cat3
    ALKALINE_EARTH_METAL("碱土金属", "碱土", Color(0xFF20A4F3)), // cat1
    TRANSITION_METAL("过渡金属", "过渡", Color(0xFFFF8600)),      // cat5
    POST_TRANSITION_METAL("后过渡金属", "后过", Color(0xFF006DA1)), // cat7
    METALLOID("类金属", "类金", Color(0xFFC41E3D)),              // cat9
    REACTIVE_NONMETAL("非金属", "非金", Color(0xFFFAA916)),      // cat2
    NOBLE_GAS("稀有气体", "稀有", Color(0xFF662E9B)),           // cat6
    LANTHANIDE("镧系元素", "镧系", Color(0xFFD84A05)),           // cat8
    ACTINIDE("锕系元素", "锕系", Color(0xFF52713F)),             // cat10
    UNKNOWN("性质待定", "待定", Color(0xFF717886)),             // cat20 neutral
    ;

    companion object {
        fun fromId(id: String?): ElementCategory = entries.firstOrNull { it.name == id } ?: UNKNOWN
    }
}

data class Element(
    val atomicNumber: Int,
    val symbol: String,
    val nameZh: String,
    val nameEn: String,
    val atomicMass: String,
    val atomicMassStatus: String = "standard",
    val atomicMassRange: List<Double> = emptyList(),
    val atomicMassReferenceYear: Int? = null,
    val atomicMassNote: String = "",
    val nameZhNote: String = "",
    val category: ElementCategory,
    val period: Int,
    val group: Int?,
    val block: String,
    val fBlockSeries: String = "",
    val electronConfiguration: String,
    val description: String,
    val discoveryYear: String = "",
    val source: String = "IUPAC/CIAAW",
    val sourceIds: List<String> = emptyList(),
    val standardState: String = "",
    val isRadioactive: Boolean = false,
    val isSynthetic: Boolean = false,
    val density: String = "",
    val meltingPoint: String = "",
    val boilingPoint: String = "",
    val electronegativity: String = "",
    val electronegativityScale: String = "",
) {
    val atomicMassDisplay: String
        get() = when {
            atomicMass.isNotBlank() -> atomicMass
            atomicMassStatus == "notAssigned" -> "未分配标准原子量"
            else -> "暂无可靠数据"
        }

    val gridColumn: Int
        get() = when {
            atomicNumber in 57..71 -> atomicNumber - 57 + 3
            atomicNumber in 89..103 -> atomicNumber - 89 + 3
            else -> group ?: 3
        }

    val gridRow: Int
        get() = when (atomicNumber) {
            in 57..71 -> 8
            in 89..103 -> 9
            else -> period
        }

    val electronShells: List<Int>
        get() = ElectronConfiguration.shells(electronConfiguration, atomicNumber)

    val electronConfigurationQualifier: String?
        get() = ElectronConfiguration.qualifier(electronConfiguration)

    val standardStateZh: String
        get() = when (standardState.lowercase()) {
            "gas" -> "气态"
            "liquid" -> "液态"
            "solid" -> "固态"
            "expected to be a gas" -> "预计为气态"
            "expected to be a liquid" -> "预计为液态"
            "expected to be a solid" -> "预计为固态"
            else -> standardState.ifBlank { "暂无可靠数据" }
        }

    val groupDisplay: String
        get() = when {
            fBlockSeries.equals("lanthanide", ignoreCase = true) -> "镧系"
            fBlockSeries.equals("actinide", ignoreCase = true) -> "锕系"
            group != null -> "第 $group 族"
            else -> "未指定"
        }

    val blockDisplay: String
        get() = when (block.lowercase()) {
            "s" -> "s 区"
            "p" -> "p 区"
            "d" -> "d 区"
            "f" -> "f 区"
            "g" -> "g 区"
            else -> block.ifBlank { "暂无数据" }
        }
}
