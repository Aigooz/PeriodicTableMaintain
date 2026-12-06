package io.github.periodictable.maintain.data

import java.text.Normalizer
import java.util.Locale

enum class ChemicalGlossaryCategory(val displayName: String) {
    FUNDAMENTALS("基础概念"),
    ATOMIC_STRUCTURE("原子结构"),
    PERIODICITY("周期律"),
    BONDING("化学键与分子"),
    STATES("状态与物性"),
    REACTIONS("反应与计量"),
    SOLUTIONS("溶液"),
    ACID_BASE("酸碱与滴定"),
    REDOX("氧化还原与电化学"),
    THERMODYNAMICS("热化学"),
    EQUILIBRIUM("平衡与动力学"),
    ORGANIC("有机化学"),
    ANALYTICAL("分析化学"),
    NUCLEAR("核化学"),
    BIOCHEMISTRY("生物化学"),
    ENVIRONMENTAL("环境与绿色化学"),
}

data class ChemicalGlossaryEntry(
    val chineseName: String,
    val englishName: String,
    val definition: String,
    val category: ChemicalGlossaryCategory,
    val aliases: List<String> = emptyList(),
) {
    val id: String = stableGlossaryId(englishName)
}

fun normalizeGlossarySearchText(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFKC)
        .lowercase(Locale.ROOT)
        .replace(Regex("[\\s\\u00A0\\u3000]+"), " ")
        .trim()

fun searchChemicalGlossary(
    query: String,
    entries: List<ChemicalGlossaryEntry> = ChemicalGlossary.entries,
): List<ChemicalGlossaryEntry> {
    val normalizedQuery = normalizeGlossarySearchText(query)
    if (normalizedQuery.isBlank()) return entries
    val tokens = normalizedQuery.split(' ').filter(String::isNotBlank)
    return entries.filter { entry ->
        val haystack = normalizeGlossarySearchText(
            buildString {
                append(entry.chineseName)
                append(' ')
                append(entry.englishName)
                append(' ')
                append(entry.definition)
                append(' ')
                append(entry.category.displayName)
                entry.aliases.forEach { alias ->
                    append(' ')
                    append(alias)
                }
            },
        )
        tokens.all(haystack::contains)
    }
}

fun stableGlossaryId(englishName: String): String =
    normalizeGlossarySearchText(englishName)
        .replace(Regex("[^\\p{L}\\p{N}]+"), "-")
        .trim('-')
        .ifBlank { "term" }

object ChemicalGlossary {
    private val fundamentals = listOf(
        entry(
            "物质",
            "Matter",
            "具有质量和体积、占据空间的客观存在。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
        ),
        entry(
            "纯净物",
            "Pure substance",
            "只由一种化学物种组成、组成固定的物质。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
        ),
        entry(
            "混合物",
            "Mixture",
            "由两种或更多物质混合而成、各组分保持原有性质的体系。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
        ),
        entry(
            "元素",
            "Element",
            "质子数相同的一类原子的总称。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
            aliases = listOf("化学元素"),
        ),
        entry(
            "化合物",
            "Compound",
            "由两种或更多不同元素按确定组成结合形成的纯净物。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
        ),
        entry(
            "原子",
            "Atom",
            "保持元素化学特性的基本粒子，由原子核和核外电子构成。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
        ),
        entry(
            "分子",
            "Molecule",
            "由两个或更多原子通过化学键结合形成的独立粒子。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
        ),
        entry(
            "摩尔",
            "Mole",
            "物质的量的SI单位，1 mol含6.02214076×10²³个基本实体。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
            aliases = listOf("摩尔数", "mol"),
        ),
        entry(
            "离子",
            "Ion",
            "失去或获得电子而带电荷的原子或原子团。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
        ),
        entry(
            "化学式",
            "Chemical formula",
            "用元素符号和数字表示物质组成的式子。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
        ),
        entry(
            "实验式",
            "Empirical formula",
            "表示化合物中各元素原子数最简整数比的化学式。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
            aliases = listOf("最简式"),
        ),
        entry(
            "分子式",
            "Molecular formula",
            "表示一个分子中各元素原子的实际数目的化学式。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
        ),
        entry(
            "结构式",
            "Structural formula",
            "表示分子中原子连接方式和化学键的式子。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
        ),
        entry(
            "物理变化",
            "Physical change",
            "不改变物质化学组成或化学身份的变化。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
        ),
        entry(
            "化学变化",
            "Chemical change",
            "生成化学组成或化学身份不同于原物质的新物质的变化。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
            aliases = listOf("化学反应"),
        ),
        entry(
            "物理性质",
            "Physical property",
            "不改变物质化学身份即可观察或测量的性质。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
        ),
        entry(
            "化学性质",
            "Chemical property",
            "物质在发生化学变化时表现出的性质。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
        ),
    )

    private val atomicStructure = listOf(
        entry(
            "原子核",
            "Atomic nucleus",
            "位于原子中心、由质子和中子组成的带正电结构。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
        ),
        entry(
            "质子",
            "Proton",
            "原子核中带一个单位正电荷的亚原子粒子。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
            aliases = listOf("p"),
        ),
        entry(
            "中子",
            "Neutron",
            "原子核中不带电、质量与质子相近的亚原子粒子。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
            aliases = listOf("n"),
        ),
        entry(
            "电子",
            "Electron",
            "原子核外带一个单位负电荷的基本粒子。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
            aliases = listOf("e⁻"),
        ),
        entry(
            "原子序数",
            "Atomic number",
            "原子核中的质子数，决定元素在周期表中的位置。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
            aliases = listOf("Z"),
        ),
        entry(
            "质量数",
            "Mass number",
            "一个原子核中质子数与中子数的总和。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
            aliases = listOf("A"),
        ),
        entry(
            "核素",
            "Nuclide",
            "具有确定质子数和中子数的一种原子核。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
        ),
        entry(
            "同位素",
            "Isotope",
            "质子数相同、中子数不同的同一元素核素。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
        ),
        entry(
            "同量异位素",
            "Isobar",
            "质量数相同但质子数不同的核素。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
        ),
        entry(
            "同中子异位素",
            "Isotone",
            "中子数相同但质子数不同的核素。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
        ),
        entry(
            "原子质量单位",
            "Atomic mass unit",
            "以碳-12原子质量的十二分之一定义的原子质量单位。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
            aliases = listOf("u", "Da"),
        ),
        entry(
            "原子轨道",
            "Atomic orbital",
            "描述电子在原子核周围空间分布和能量状态的波函数。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
        ),
        entry(
            "电子层",
            "Electron shell",
            "按主量子数划分的电子能量层。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
        ),
        entry(
            "亚层",
            "Subshell",
            "同一电子层内按角量子数划分的电子轨道组。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
            aliases = listOf("能级"),
        ),
        entry(
            "量子数",
            "Quantum number",
            "规定电子量子态的一组整数或半整数参数。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
        ),
        entry(
            "电子排布",
            "Electron configuration",
            "原子或离子中各电子层、亚层和轨道上的电子分布。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
            aliases = listOf("电子构型"),
        ),
        entry(
            "价电子",
            "Valence electron",
            "参与化学键形成和化学反应的最外层或次外层电子。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
        ),
    )

    private val periodicity = listOf(
        entry(
            "周期",
            "Period",
            "元素周期表中按电子层数划分的一行元素。",
            ChemicalGlossaryCategory.PERIODICITY,
        ),
        entry(
            "族",
            "Group",
            "元素周期表中具有相似价电子结构的元素纵列。",
            ChemicalGlossaryCategory.PERIODICITY,
        ),
        entry(
            "主族元素",
            "Main-group element",
            "位于周期表s区和p区的元素。",
            ChemicalGlossaryCategory.PERIODICITY,
            aliases = listOf("典型元素"),
        ),
        entry(
            "过渡金属",
            "Transition metal",
            "位于d区、通常具有多种氧化态的元素。",
            ChemicalGlossaryCategory.PERIODICITY,
        ),
        entry(
            "内过渡元素",
            "Inner transition element",
            "位于f区的镧系和锕系元素。",
            ChemicalGlossaryCategory.PERIODICITY,
        ),
        entry(
            "镧系元素",
            "Lanthanide",
            "原子序数57至71的稀土元素系列。",
            ChemicalGlossaryCategory.PERIODICITY,
        ),
        entry(
            "锕系元素",
            "Actinide",
            "原子序数89至103的放射性元素系列。",
            ChemicalGlossaryCategory.PERIODICITY,
        ),
        entry(
            "碱金属",
            "Alkali metal",
            "第1族中除氢以外的活泼金属元素。",
            ChemicalGlossaryCategory.PERIODICITY,
        ),
        entry(
            "碱土金属",
            "Alkaline earth metal",
            "第2族的活泼金属元素。",
            ChemicalGlossaryCategory.PERIODICITY,
        ),
        entry(
            "卤素",
            "Halogen",
            "第17族元素，包括氟、氯、溴、碘和砹等。",
            ChemicalGlossaryCategory.PERIODICITY,
        ),
        entry(
            "稀有气体",
            "Noble gas",
            "第18族中化学性质很稳定的一组元素。",
            ChemicalGlossaryCategory.PERIODICITY,
            aliases = listOf("惰性气体"),
        ),
        entry(
            "类金属",
            "Metalloid",
            "性质介于金属和非金属之间的元素。",
            ChemicalGlossaryCategory.PERIODICITY,
            aliases = listOf("半金属"),
        ),
        entry(
            "元素周期律",
            "Periodic law",
            "元素性质随原子序数递增呈周期性变化的基本规律。",
            ChemicalGlossaryCategory.PERIODICITY,
        ),
        entry(
            "电负性",
            "Electronegativity",
            "原子在化学键中吸引成键电子的相对能力。",
            ChemicalGlossaryCategory.PERIODICITY,
            aliases = listOf("χ"),
        ),
        entry(
            "镧系收缩",
            "Lanthanide contraction",
            "镧系元素原子半径随原子序数增加而缓慢减小的现象。",
            ChemicalGlossaryCategory.PERIODICITY,
        ),
    )

    private val bonding = listOf(
        entry(
            "化学键",
            "Chemical bond",
            "使原子或离子结合成较稳定整体的相互作用。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "离子键",
            "Ionic bond",
            "带相反电荷的离子之间的静电吸引作用。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "共价键",
            "Covalent bond",
            "原子间通过共用电子对形成的化学键。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "极性共价键",
            "Polar covalent bond",
            "成键电子对偏向电负性较大原子的共价键。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "非极性共价键",
            "Nonpolar covalent bond",
            "成键电子对基本均等共享的共价键。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "配位键",
            "Coordinate bond",
            "由同一原子提供一对电子与另一个原子形成的共价键。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "金属键",
            "Metallic bond",
            "金属阳离子与离域电子之间的吸引作用。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "键级",
            "Bond order",
            "分子轨道理论中成键电子数与反键电子数之差的一半。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "键长",
            "Bond length",
            "两个成键原子核之间的平均距离。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "键角",
            "Bond angle",
            "同一原子相连的两条化学键之间的夹角。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "键能",
            "Bond energy",
            "断裂一摩尔指定化学键所需吸收的平均能量。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "σ键",
            "Sigma bond",
            "电子密度沿键轴呈圆柱形对称分布的共价键。",
            ChemicalGlossaryCategory.BONDING,
            aliases = listOf("sigma bond"),
        ),
        entry(
            "π键",
            "Pi bond",
            "电子密度分布在键轴两侧、由侧向轨道重叠形成的共价键。",
            ChemicalGlossaryCategory.BONDING,
            aliases = listOf("pi bond"),
        ),
        entry(
            "价键理论",
            "Valence bond theory",
            "用原子轨道重叠和电子配对描述共价键形成的理论。",
            ChemicalGlossaryCategory.BONDING,
            aliases = listOf("VB理论"),
        ),
        entry(
            "分子轨道理论",
            "Molecular orbital theory",
            "用整个分子范围内的分子轨道描述电子分布的理论。",
            ChemicalGlossaryCategory.BONDING,
            aliases = listOf("MO理论"),
        ),
        entry(
            "杂化",
            "Hybridization",
            "原子轨道线性组合形成等价新轨道的过程。",
            ChemicalGlossaryCategory.BONDING,
            aliases = listOf("轨道杂化"),
        ),
        entry(
            "价层电子对互斥理论",
            "VSEPR theory",
            "用价层电子对相互排斥来预测分子几何构型的模型。",
            ChemicalGlossaryCategory.BONDING,
            aliases = listOf("VSEPR模型"),
        ),
        entry(
            "孤电子对",
            "Lone pair",
            "未参与成键、集中在同一原子上的价电子对。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "形式电荷",
            "Formal charge",
            "路易斯结构中按约定分配给原子的电子数与中性原子价电子数之差。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "共振",
            "Resonance",
            "用多个路易斯结构共同描述同一离域电子分布的现象。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "偶极矩",
            "Dipole moment",
            "描述分子或化学键电荷分离程度与方向的矢量量。",
            ChemicalGlossaryCategory.BONDING,
            aliases = listOf("μ"),
        ),
        entry(
            "氢键",
            "Hydrogen bond",
            "与电负性原子相连的氢原子同另一电负性原子之间的较强分子间作用。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "伦敦色散力",
            "London dispersion force",
            "由瞬时偶极诱导产生的普遍分子间吸引作用。",
            ChemicalGlossaryCategory.BONDING,
            aliases = listOf("色散力"),
        ),
        entry(
            "范德华力",
            "Van der Waals force",
            "除化学键和氢键外，分子间较弱吸引作用的总称。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "分子间作用力",
            "Intermolecular force",
            "分子之间存在的吸引或排斥作用。",
            ChemicalGlossaryCategory.BONDING,
        ),
    )

    private val states = listOf(
        entry(
            "固态",
            "Solid",
            "原子、离子或分子排列相对紧密、保持确定形状的物态。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "液态",
            "Liquid",
            "具有确定体积但可流动、形状随容器改变的凝聚态。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "气态",
            "Gas",
            "分子间距较大、可自由膨胀并充满容器的物态。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "等离子体",
            "Plasma",
            "含大量自由电子和离子的高度电离气体。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "熔化",
            "Melting",
            "物质由固态转变为液态的过程。",
            ChemicalGlossaryCategory.STATES,
            aliases = listOf("熔融"),
        ),
        entry(
            "凝固",
            "Freezing",
            "物质由液态转变为固态的过程。",
            ChemicalGlossaryCategory.STATES,
            aliases = listOf("结晶固化"),
        ),
        entry(
            "沸腾",
            "Boiling",
            "液体内部和表面同时发生剧烈汽化的现象。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "蒸发",
            "Evaporation",
            "液体表面分子进入气相的汽化过程。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "冷凝",
            "Condensation",
            "物质由气态转变为液态的过程。",
            ChemicalGlossaryCategory.STATES,
            aliases = listOf("液化"),
        ),
        entry(
            "升华",
            "Sublimation",
            "物质不经过液态直接由固态转变为气态的过程。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "熔点",
            "Melting point",
            "晶体在标准压力下固液两相平衡的温度。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "沸点",
            "Boiling point",
            "液体蒸气压等于外界压力时的温度。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "蒸气压",
            "Vapor pressure",
            "密闭体系中液体或固体与其蒸气达到平衡时的蒸气压力。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "相",
            "Phase",
            "体系中物理性质和化学组成均匀一致的部分。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "相平衡",
            "Phase equilibrium",
            "体系各相组成和性质不随时间变化的热力学平衡状态。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "三相点",
            "Triple point",
            "同一物质固、液、气三相共存平衡的特定温度和压力。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "临界点",
            "Critical point",
            "物质气液两相消失分界时的终止温度和压力状态。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "晶体",
            "Crystalline solid",
            "原子、离子或分子按周期性长程有序排列的固体。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "非晶态固体",
            "Amorphous solid",
            "缺少长程周期性结构、呈玻璃态或无序态的固体。",
            ChemicalGlossaryCategory.STATES,
            aliases = listOf("玻璃态固体"),
        ),
        entry(
            "晶胞",
            "Unit cell",
            "构成晶体点阵的最小重复结构单元。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "胶体",
            "Colloid",
            "分散相粒子尺寸介于溶液与粗分散体系之间的多相体系。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "悬浊液",
            "Suspension",
            "不溶性固体粒子悬浮在液体中的粗分散体系。",
            ChemicalGlossaryCategory.STATES,
        ),
    )

    private val reactions = listOf(
        entry(
            "化学反应",
            "Chemical reaction",
            "原子重新组合并生成新化学物质的过程。",
            ChemicalGlossaryCategory.REACTIONS,
            aliases = listOf("反应"),
        ),
        entry(
            "反应物",
            "Reactant",
            "在化学反应中被消耗并转化为产物的物质。",
            ChemicalGlossaryCategory.REACTIONS,
        ),
        entry(
            "生成物",
            "Product",
            "化学反应中由反应物生成的新物质。",
            ChemicalGlossaryCategory.REACTIONS,
            aliases = listOf("产物"),
        ),
        entry(
            "化合反应",
            "Synthesis reaction",
            "两种或更多物质结合生成一种产物的反应。",
            ChemicalGlossaryCategory.REACTIONS,
        ),
        entry(
            "分解反应",
            "Decomposition reaction",
            "一种物质断裂生成两种或更多产物的反应。",
            ChemicalGlossaryCategory.REACTIONS,
        ),
        entry(
            "置换反应",
            "Single replacement reaction",
            "一种单质与一种化合物反应，生成另一种单质和化合物的反应。",
            ChemicalGlossaryCategory.REACTIONS,
        ),
        entry(
            "复分解反应",
            "Double replacement reaction",
            "两种化合物相互交换成分并生成两种新化合物的反应。",
            ChemicalGlossaryCategory.REACTIONS,
        ),
        entry(
            "燃烧",
            "Combustion",
            "可燃物与氧化剂发生快速放热反应，常伴随火焰或发光。",
            ChemicalGlossaryCategory.REACTIONS,
        ),
        entry(
            "沉淀反应",
            "Precipitation reaction",
            "溶液中离子结合生成难溶固体并析出的反应。",
            ChemicalGlossaryCategory.REACTIONS,
        ),
        entry(
            "中和反应",
            "Neutralization",
            "酸与碱作用生成水和盐的反应。",
            ChemicalGlossaryCategory.REACTIONS,
        ),
        entry(
            "可逆反应",
            "Reversible reaction",
            "在相同条件下可同时向正、逆两个方向进行的反应。",
            ChemicalGlossaryCategory.REACTIONS,
        ),
        entry(
            "限量试剂",
            "Limiting reagent",
            "反应中最早被完全消耗、决定理论产物量的反应物。",
            ChemicalGlossaryCategory.REACTIONS,
            aliases = listOf("限制反应物"),
        ),
        entry(
            "过量试剂",
            "Excess reagent",
            "反应结束后仍有剩余的反应物。",
            ChemicalGlossaryCategory.REACTIONS,
            aliases = listOf("过量反应物"),
        ),
        entry(
            "化学计量",
            "Stoichiometry",
            "依据配平方程式计算反应物与产物量的方法。",
            ChemicalGlossaryCategory.REACTIONS,
            aliases = listOf("化学计量学"),
        ),
        entry(
            "理论产量",
            "Theoretical yield",
            "按限量试剂完全反应和化学计量关系计算得到的最大产物量。",
            ChemicalGlossaryCategory.REACTIONS,
        ),
        entry(
            "实际产量",
            "Actual yield",
            "实验或生产过程中实际得到的产物量。",
            ChemicalGlossaryCategory.REACTIONS,
        ),
        entry(
            "百分产率",
            "Percentage yield",
            "实际产量占理论产量的百分比。",
            ChemicalGlossaryCategory.REACTIONS,
        ),
        entry(
            "配平化学方程式",
            "Balanced chemical equation",
            "各元素原子数和电荷数在反应前后均守恒的化学方程式。",
            ChemicalGlossaryCategory.REACTIONS,
        ),
        entry(
            "离子方程式",
            "Net ionic equation",
            "只写出实际参与反应的离子或分子的方程式。",
            ChemicalGlossaryCategory.REACTIONS,
            aliases = listOf("净离子方程式"),
        ),
        entry(
            "旁观离子",
            "Spectator ion",
            "反应前后化学状态未发生净变化的离子。",
            ChemicalGlossaryCategory.REACTIONS,
        ),
    )

    private val solutions = listOf(
        entry(
            "溶液",
            "Solution",
            "溶质均匀分散在溶剂中形成的均相混合物。",
            ChemicalGlossaryCategory.SOLUTIONS,
        ),
        entry(
            "溶质",
            "Solute",
            "在溶液中以较小量存在并被溶剂分散的物质。",
            ChemicalGlossaryCategory.SOLUTIONS,
        ),
        entry(
            "溶剂",
            "Solvent",
            "溶解溶质并通常以较大量存在的组分。",
            ChemicalGlossaryCategory.SOLUTIONS,
        ),
        entry(
            "饱和溶液",
            "Saturated solution",
            "在规定温度和压力下，已溶解的溶质达到溶解平衡的溶液。",
            ChemicalGlossaryCategory.SOLUTIONS,
        ),
        entry(
            "不饱和溶液",
            "Unsaturated solution",
            "在给定条件下仍可继续溶解更多同一溶质的溶液。",
            ChemicalGlossaryCategory.SOLUTIONS,
        ),
        entry(
            "过饱和溶液",
            "Supersaturated solution",
            "溶质含量超过平衡溶解度但暂时保持稳定的溶液。",
            ChemicalGlossaryCategory.SOLUTIONS,
        ),
        entry(
            "溶解度",
            "Solubility",
            "在规定条件下一定量溶剂中最多可溶解的溶质量。",
            ChemicalGlossaryCategory.SOLUTIONS,
            aliases = listOf("s"),
        ),
        entry(
            "溶解",
            "Dissolution",
            "溶质粒子分散到溶剂中形成溶液的过程。",
            ChemicalGlossaryCategory.SOLUTIONS,
        ),
        entry(
            "结晶",
            "Crystallization",
            "从溶液或熔体中形成有序晶体并分离的过程。",
            ChemicalGlossaryCategory.SOLUTIONS,
        ),
        entry(
            "物质的量浓度",
            "Molarity",
            "单位体积溶液中所含溶质的物质的量，常用单位为mol/L。",
            ChemicalGlossaryCategory.SOLUTIONS,
            aliases = listOf("c", "M"),
        ),
        entry(
            "质量摩尔浓度",
            "Molality",
            "单位质量溶剂中所含溶质的物质的量，常用单位为mol/kg。",
            ChemicalGlossaryCategory.SOLUTIONS,
            aliases = listOf("b", "m"),
        ),
        entry(
            "质量浓度",
            "Mass concentration",
            "单位体积溶液中所含溶质的质量。",
            ChemicalGlossaryCategory.SOLUTIONS,
            aliases = listOf("ρB"),
        ),
        entry(
            "摩尔分数",
            "Mole fraction",
            "某一组分的物质的量占体系总物质的量的比例。",
            ChemicalGlossaryCategory.SOLUTIONS,
            aliases = listOf("x"),
        ),
        entry(
            "稀释",
            "Dilution",
            "加入溶剂以降低溶液浓度的过程。",
            ChemicalGlossaryCategory.SOLUTIONS,
        ),
        entry(
            "依数性",
            "Colligative property",
            "只取决于溶质粒子数而不取决于溶质种类稀溶液的性质。",
            ChemicalGlossaryCategory.SOLUTIONS,
            aliases = listOf("依数性质"),
        ),
        entry(
            "渗透",
            "Osmosis",
            "溶剂分子通过半透膜由低溶质浓度侧向高溶质浓度侧迁移的现象。",
            ChemicalGlossaryCategory.SOLUTIONS,
        ),
        entry(
            "渗透压",
            "Osmotic pressure",
            "阻止溶剂经半透膜自发渗透所需施加的最小额外压力。",
            ChemicalGlossaryCategory.SOLUTIONS,
            aliases = listOf("Π"),
        ),
        entry(
            "溶度积",
            "Solubility product",
            "难溶电解质饱和溶液中各离子活度适当幂次乘积的平衡常数。",
            ChemicalGlossaryCategory.SOLUTIONS,
            aliases = listOf("Ksp"),
        ),
        entry(
            "拉乌尔定律",
            "Raoult's law",
            "理想溶液中溶剂蒸气压等于纯溶剂蒸气压乘其摩尔分数。",
            ChemicalGlossaryCategory.SOLUTIONS,
        ),
        entry(
            "亨利定律",
            "Henry's law",
            "稀溶液中挥发性溶质的蒸气压与其液相摩尔分数近似成正比。",
            ChemicalGlossaryCategory.SOLUTIONS,
        ),
    )

    private val acidBase = listOf(
        entry(
            "酸",
            "Acid",
            "能提供质子、接受电子对或在水溶液中增加氢离子活度的物质。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
        entry(
            "碱",
            "Base",
            "能接受质子、提供电子对或在水溶液中增加氢氧根活度的物质。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
        entry(
            "碱类",
            "Alkali",
            "可溶性碱金属或碱土金属氢氧化物等强碱性物质。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
        entry(
            "盐",
            "Salt",
            "由酸和碱反应形成、通常含阳离子和阴离子的离子化合物。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
        entry(
            "pH值",
            "pH",
            "水溶液酸度的常用量度，约等于氢离子活度以10为底的负对数。",
            ChemicalGlossaryCategory.ACID_BASE,
            aliases = listOf("pH值", "氢离子指数"),
        ),
        entry(
            "pOH值",
            "pOH",
            "水溶液碱度的常用量度，约等于氢氧根离子活度以10为底的负对数。",
            ChemicalGlossaryCategory.ACID_BASE,
            aliases = listOf("pOH值", "氢氧根离子指数"),
        ),
        entry(
            "强酸",
            "Strong acid",
            "在水溶液中几乎完全电离的酸。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
        entry(
            "弱酸",
            "Weak acid",
            "在水溶液中只部分电离的酸。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
        entry(
            "强碱",
            "Strong base",
            "在水溶液中几乎完全解离的碱。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
        entry(
            "弱碱",
            "Weak base",
            "在水溶液中只部分解离的碱。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
        entry(
            "共轭酸",
            "Conjugate acid",
            "碱接受一个质子后形成的物种。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
        entry(
            "共轭碱",
            "Conjugate base",
            "酸失去一个质子后形成的物种。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
        entry(
            "酸解离常数",
            "Acid dissociation constant",
            "表示酸在水溶液中解离平衡程度的平衡常数。",
            ChemicalGlossaryCategory.ACID_BASE,
            aliases = listOf("Ka"),
        ),
        entry(
            "碱解离常数",
            "Base dissociation constant",
            "表示碱在水溶液中解离平衡程度的平衡常数。",
            ChemicalGlossaryCategory.ACID_BASE,
            aliases = listOf("Kb"),
        ),
        entry(
            "水的离子积",
            "Ion product of water",
            "水自身电离生成氢离子和氢氧根离子的平衡常数。",
            ChemicalGlossaryCategory.ACID_BASE,
            aliases = listOf("Kw"),
        ),
        entry(
            "缓冲溶液",
            "Buffer solution",
            "加入少量强酸或强碱后仍能较稳定保持pH值的溶液。",
            ChemicalGlossaryCategory.ACID_BASE,
            aliases = listOf("缓冲液"),
        ),
        entry(
            "缓冲容量",
            "Buffer capacity",
            "缓冲溶液抵抗pH值变化的能力量度。",
            ChemicalGlossaryCategory.ACID_BASE,
            aliases = listOf("β"),
        ),
        entry(
            "两性物质",
            "Amphoteric substance",
            "既能与酸反应又能与碱反应、可表现酸性或碱性的物质。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
        entry(
            "滴定",
            "Titration",
            "逐滴加入已知浓度标准溶液以定量测定待测物的方法。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
        entry(
            "等当点",
            "Equivalence point",
            "滴定中按化学计量关系恰好加入所需滴定剂的点。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
        entry(
            "滴定终点",
            "Endpoint",
            "指示剂或仪器给出滴定完成信号的点。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
        entry(
            "酸碱指示剂",
            "Acid-base indicator",
            "随pH值变化呈现不同颜色的弱酸或弱碱。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
        entry(
            "盐的水解",
            "Salt hydrolysis",
            "盐的离子与水作用使溶液呈酸性或碱性的反应。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
    )

    private val redox = listOf(
        entry(
            "氧化",
            "Oxidation",
            "物质失去电子、氧化态升高或与氧结合的过程。",
            ChemicalGlossaryCategory.REDOX,
        ),
        entry(
            "还原",
            "Reduction",
            "物质获得电子、氧化态降低或失去氧的过程。",
            ChemicalGlossaryCategory.REDOX,
        ),
        entry(
            "氧化剂",
            "Oxidizing agent",
            "在反应中获得电子并氧化其他物质的物种。",
            ChemicalGlossaryCategory.REDOX,
        ),
        entry(
            "还原剂",
            "Reducing agent",
            "在反应中失去电子并还原其他物质的物种。",
            ChemicalGlossaryCategory.REDOX,
        ),
        entry(
            "氧化态",
            "Oxidation state",
            "按电负性规则分配的原子形式电荷指标，用于追踪氧化还原电子变化。",
            ChemicalGlossaryCategory.REDOX,
            aliases = listOf("氧化数"),
        ),
        entry(
            "氧化还原反应",
            "Redox reaction",
            "同时发生氧化和还原、总电子数守恒的反应。",
            ChemicalGlossaryCategory.REDOX,
            aliases = listOf("氧化-还原反应"),
        ),
        entry(
            "歧化反应",
            "Disproportionation reaction",
            "同一元素的一部分原子被氧化、另一部分同时被还原的反应。",
            ChemicalGlossaryCategory.REDOX,
        ),
        entry(
            "半反应",
            "Half-reaction",
            "分别表示氧化或还原部分的电子转移反应。",
            ChemicalGlossaryCategory.REDOX,
        ),
        entry(
            "原电池",
            "Galvanic cell",
            "利用自发氧化还原反应将化学能转化为电能的装置。",
            ChemicalGlossaryCategory.REDOX,
            aliases = listOf("伏打电池"),
        ),
        entry(
            "电解池",
            "Electrolytic cell",
            "在外加电源驱动下通过非自发氧化还原反应实现电解的装置。",
            ChemicalGlossaryCategory.REDOX,
        ),
        entry(
            "电极",
            "Electrode",
            "电化学体系中发生电子转移或导电的导体界面。",
            ChemicalGlossaryCategory.REDOX,
        ),
        entry(
            "阳极",
            "Anode",
            "发生氧化反应、电子由体系流出的电极。",
            ChemicalGlossaryCategory.REDOX,
        ),
        entry(
            "阴极",
            "Cathode",
            "发生还原反应、电子流入体系的电极。",
            ChemicalGlossaryCategory.REDOX,
        ),
        entry(
            "电解质",
            "Electrolyte",
            "溶解或熔融后可导电的离子性物质。",
            ChemicalGlossaryCategory.REDOX,
        ),
        entry(
            "盐桥",
            "Salt bridge",
            "连接两个半电池、维持离子导电和电荷平衡的装置。",
            ChemicalGlossaryCategory.REDOX,
        ),
        entry(
            "标准电极电势",
            "Standard electrode potential",
            "标准状态下指定电极反应相对标准氢电极的电势。",
            ChemicalGlossaryCategory.REDOX,
            aliases = listOf("E°", "标准电极电位"),
        ),
        entry(
            "电池电势",
            "Cell potential",
            "原电池两个电极之间由电化学反应产生的电势差。",
            ChemicalGlossaryCategory.REDOX,
            aliases = listOf("Ecell"),
        ),
        entry(
            "电解",
            "Electrolysis",
            "利用外加电流迫使非自发氧化还原反应发生的过程。",
            ChemicalGlossaryCategory.REDOX,
        ),
        entry(
            "法拉第常数",
            "Faraday constant",
            "一摩尔电子所带电荷量，约为96485 C/mol。",
            ChemicalGlossaryCategory.REDOX,
            aliases = listOf("F"),
        ),
        entry(
            "腐蚀",
            "Corrosion",
            "材料与环境发生化学或电化学作用而逐渐劣化的过程。",
            ChemicalGlossaryCategory.REDOX,
        ),
    )

    private val thermodynamics = listOf(
        entry(
            "体系",
            "System",
            "热力学研究中被单独划定、与外界相互作用的部分。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
            aliases = listOf("系统"),
        ),
        entry(
            "环境",
            "Surroundings",
            "体系之外与体系发生物质或能量交换的部分。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
            aliases = listOf("外界"),
        ),
        entry(
            "敞开体系",
            "Open system",
            "可与环境交换物质和能量的热力学体系。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
            aliases = listOf("开放体系"),
        ),
        entry(
            "封闭体系",
            "Closed system",
            "不能与环境交换物质、但可交换能量的热力学体系。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
        ),
        entry(
            "孤立体系",
            "Isolated system",
            "既不与环境交换物质也不交换能量的热力学体系。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
        ),
        entry(
            "状态函数",
            "State function",
            "只由体系当前状态决定、与路径无关的热力学量。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
        ),
        entry(
            "内能",
            "Internal energy",
            "体系内部粒子动能与相互作用势能等能量的总和。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
            aliases = listOf("U"),
        ),
        entry(
            "焓",
            "Enthalpy",
            "定压过程中便于描述热交换的热力学函数，定义为U+pV。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
            aliases = listOf("H"),
        ),
        entry(
            "标准生成焓",
            "Standard enthalpy of formation",
            "由标准状态下的稳定单质生成一摩尔物质时的焓变。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
            aliases = listOf("ΔHf°"),
        ),
        entry(
            "放热反应",
            "Exothermic reaction",
            "向环境释放热量、体系焓变通常为负的反应。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
        ),
        entry(
            "吸热反应",
            "Endothermic reaction",
            "从环境吸收热量、体系焓变通常为正的反应。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
        ),
        entry(
            "量热法",
            "Calorimetry",
            "测量化学反应或物理过程热效应的方法。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
        ),
        entry(
            "盖斯定律",
            "Hess's law",
            "总焓变只取决于初末状态、与反应路径无关的定律。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
        ),
        entry(
            "熵",
            "Entropy",
            "衡量体系微观状态数和能量分散程度的热力学状态函数。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
            aliases = listOf("S"),
        ),
        entry(
            "吉布斯自由能",
            "Gibbs free energy",
            "恒温恒压下判断过程自发性的热力学函数，定义为G=H-TS。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
            aliases = listOf("G", "吉布斯能"),
        ),
        entry(
            "自发过程",
            "Spontaneous process",
            "在给定条件下无须外部持续做功即可发生的过程。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
        ),
        entry(
            "标准状态",
            "Standard state",
            "规定纯物质标准压力并采用约定温度的热力学参考状态。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
        ),
        entry(
            "比热容",
            "Specific heat capacity",
            "单位质量物质温度升高1 K所需吸收的热量。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
            aliases = listOf("c"),
        ),
    )

    private val equilibrium = listOf(
        entry(
            "化学平衡",
            "Chemical equilibrium",
            "可逆反应正逆反应速率相等、各组分浓度宏观上不再改变的状态。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
        ),
        entry(
            "动态平衡",
            "Dynamic equilibrium",
            "正逆过程仍持续进行但净变化为零的平衡状态。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
        ),
        entry(
            "平衡常数",
            "Equilibrium constant",
            "给定温度下平衡时产物与反应物活度适当幂次比的常数。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
            aliases = listOf("K"),
        ),
        entry(
            "反应商",
            "Reaction quotient",
            "任一瞬间按平衡常数表达式计算的产物与反应物活度比。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
            aliases = listOf("Q"),
        ),
        entry(
            "勒夏特列原理",
            "Le Chatelier's principle",
            "改变平衡条件时，体系净反应会向减弱该改变的方向移动。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
            aliases = listOf("平衡移动原理"),
        ),
        entry(
            "均相平衡",
            "Homogeneous equilibrium",
            "所有反应组分处于同一相的化学平衡。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
        ),
        entry(
            "多相平衡",
            "Heterogeneous equilibrium",
            "反应组分存在于两个或更多相中的化学平衡。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
        ),
        entry(
            "反应速率",
            "Reaction rate",
            "单位时间内反应物消耗量或产物生成量的变化。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
            aliases = listOf("v"),
        ),
        entry(
            "速率方程",
            "Rate law",
            "用反应物浓度及速率常数表示反应速率的实验关系式。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
        ),
        entry(
            "速率常数",
            "Rate constant",
            "速率方程中与浓度项分离、在给定温度下反映反应快慢的常数。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
            aliases = listOf("k"),
        ),
        entry(
            "反应级数",
            "Order of reaction",
            "速率方程中某一反应物浓度的指数。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
        ),
        entry(
            "半衰期",
            "Half-life",
            "反应物浓度或放射性核素数量降至初始值一半所需的时间。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
            aliases = listOf("t½"),
        ),
        entry(
            "碰撞理论",
            "Collision theory",
            "用有效碰撞频率和能量解释化学反应速率的模型。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
        ),
        entry(
            "过渡态",
            "Transition state",
            "反应路径中能量最高的瞬时构型。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
        ),
        entry(
            "催化剂",
            "Catalyst",
            "降低反应活化能、加快反应速率而自身在总反应中不被净消耗的物质。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
        ),
        entry(
            "活化能",
            "Activation energy",
            "反应物转化为过渡态所需克服的最低额外能量。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
            aliases = listOf("Ea"),
        ),
        entry(
            "阿伦尼乌斯方程",
            "Arrhenius equation",
            "描述速率常数随温度与活化能指数变化的经验方程。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
        ),
        entry(
            "酶催化",
            "Enzyme catalysis",
            "由酶提供特定活性位点、显著降低反应活化能的生物催化过程。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
        ),
        entry(
            "催化抑制剂",
            "Catalyst inhibitor",
            "能降低或阻止催化剂活性、减慢相应反应速率的物质。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
        ),
    )

    private val organic = listOf(
        entry(
            "有机化学",
            "Organic chemistry",
            "研究碳基化合物结构、性质、反应和合成的化学分支。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "烃",
            "Hydrocarbon",
            "只由碳和氢两种元素组成的有机化合物。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "烷烃",
            "Alkane",
            "碳原子之间只形成单键的饱和烃。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "烯烃",
            "Alkene",
            "含有碳碳双键的不饱和烃。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "炔烃",
            "Alkyne",
            "含有碳碳三键的不饱和烃。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "芳香烃",
            "Aromatic hydrocarbon",
            "含有满足芳香性判据的离域π电子体系的烃。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "苯",
            "Benzene",
            "由六个碳原子构成平面环状共轭体系的芳香烃。",
            ChemicalGlossaryCategory.ORGANIC,
            aliases = listOf("C6H6"),
        ),
        entry(
            "官能团",
            "Functional group",
            "决定有机化合物主要化学性质的原子或原子团。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "烷基",
            "Alkyl group",
            "烷烃失去一个氢原子后形成的一价基团。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "醇",
            "Alcohol",
            "含有一个或多个羟基连接饱和碳原子的有机化合物。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "醚",
            "Ether",
            "两个烃基通过氧原子相连形成的有机化合物。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "醛",
            "Aldehyde",
            "羰基至少与一个氢原子相连的有机化合物。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "酮",
            "Ketone",
            "羰基与两个碳原子相连的有机化合物。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "羧酸",
            "Carboxylic acid",
            "含有羧基的有机化合物。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "酯",
            "Ester",
            "由羧酸与醇缩合形成、含羧酸酯基的有机化合物。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "胺",
            "Amine",
            "由氨衍生、氮原子上连有烃基的有机化合物。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "酰胺",
            "Amide",
            "含羰基与氮原子直接相连结构的有机化合物。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "卤代烃",
            "Halogenated hydrocarbon",
            "烃分子中的一个或多个氢原子被卤素原子取代形成的化合物。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "酚",
            "Phenol",
            "羟基直接连接芳香环碳原子的有机化合物。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "异构体",
            "Isomer",
            "分子式相同但原子连接方式或空间排列不同的化合物。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "构造异构体",
            "Structural isomer",
            "分子式相同但原子连接顺序或位置不同的异构体。",
            ChemicalGlossaryCategory.ORGANIC,
            aliases = listOf("结构异构体"),
        ),
        entry(
            "立体异构体",
            "Stereoisomer",
            "原子连接顺序相同但空间排列不同的异构体。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "对映异构体",
            "Enantiomer",
            "互为不可重叠镜像的两种手性分子。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "手性中心",
            "Chiral center",
            "连接四个不同基团并使分子具有手性的原子。",
            ChemicalGlossaryCategory.ORGANIC,
            aliases = listOf("手性碳"),
        ),
        entry(
            "聚合物",
            "Polymer",
            "由许多重复结构单元通过共价键连接形成的大分子。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "单体",
            "Monomer",
            "能聚合形成聚合物重复结构单元的小分子。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "加聚反应",
            "Addition polymerization",
            "不饱和单体相互加成、通常不释放小分子的聚合方式。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "缩聚反应",
            "Condensation polymerization",
            "单体通过官能团缩合形成聚合物、同时释放小分子的聚合方式。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "酯化反应",
            "Esterification",
            "羧酸与醇反应生成酯和水的缩合反应。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "皂化反应",
            "Saponification",
            "酯在碱作用下水解生成羧酸盐和醇的反应。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "马氏规则",
            "Markovnikov's rule",
            "烯烃与卤化氢加成时，氢原子优先加到含氢较多的双键碳上的经验规律。",
            ChemicalGlossaryCategory.ORGANIC,
            aliases = listOf("马尔科夫尼科夫规则"),
        ),
        entry(
            "亲核试剂",
            "Nucleophile",
            "能提供电子对并攻击缺电子中心的物种。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "亲电试剂",
            "Electrophile",
            "能接受电子对并攻击富电子中心的物种。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "取代反应",
            "Substitution reaction",
            "分子中一个原子或基团被另一个原子或基团替换的反应。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "消除反应",
            "Elimination reaction",
            "从分子中移除原子或基团并在相邻原子间形成多重键的反应。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "加成反应",
            "Addition reaction",
            "两种或更多反应物结合形成一种产物、通常发生于多重键两侧的反应。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "芳香性",
            "Aromaticity",
            "环状共轭体系因满足休克尔规则而产生的特殊稳定性。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
    )

    private val analytical = listOf(
        entry(
            "定性分析",
            "Qualitative analysis",
            "鉴定样品中存在何种元素、离子或化合物的分析方法。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "定量分析",
            "Quantitative analysis",
            "测定样品中一种或多种组分含量的分析方法。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "重量分析",
            "Gravimetric analysis",
            "通过分离并称量恒定组成沉淀或残留物来测定含量的方法。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "容量分析",
            "Volumetric analysis",
            "利用已知浓度溶液消耗的体积进行定量测定的方法。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "标准溶液",
            "Standard solution",
            "浓度已准确知道、用于滴定或校准的溶液。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "基准物质",
            "Primary standard",
            "纯度高、稳定且可按化学计量关系准确称量的校准物质。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "滤液",
            "Filtrate",
            "通过过滤介质后收集到的液体。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "滤渣",
            "Residue",
            "被过滤介质截留的固体。",
            ChemicalGlossaryCategory.ANALYTICAL,
            aliases = listOf("沉淀物"),
        ),
        entry(
            "色谱法",
            "Chromatography",
            "利用组分在固定相和流动相间分配或吸附差异进行分离的方法。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "比移值",
            "Retention factor",
            "薄层色谱中组分迁移距离与流动相前沿迁移距离之比。",
            ChemicalGlossaryCategory.ANALYTICAL,
            aliases = listOf("Rf"),
        ),
        entry(
            "光谱法",
            "Spectroscopy",
            "研究物质与电磁辐射相互作用并据此识别或定量组分的方法。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "比尔-朗伯定律",
            "Beer-Lambert law",
            "稀溶液吸光度与吸光物质浓度和光程长度成正比的关系。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "质谱法",
            "Mass spectrometry",
            "将样品电离后按质荷比分离离子并测定其丰度的方法。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "焰色试验",
            "Flame test",
            "利用金属离子在火焰中产生的特征可见光颜色进行定性识别的方法。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "空白样品",
            "Blank sample",
            "不含待测物但经历相同分析过程的样品，用于评估背景干扰。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "检出限",
            "Limit of detection",
            "分析方法能以规定置信度区分于空白信号的最低待测物量或浓度。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
    )

    private val nuclear = listOf(
        entry(
            "放射性",
            "Radioactivity",
            "不稳定原子核自发衰变并发射电离辐射的性质。",
            ChemicalGlossaryCategory.NUCLEAR,
        ),
        entry(
            "α衰变",
            "Alpha decay",
            "原子核发射一个α粒子并降低质量数和原子序数的放射性衰变。",
            ChemicalGlossaryCategory.NUCLEAR,
            aliases = listOf("alpha decay"),
        ),
        entry(
            "β衰变",
            "Beta decay",
            "原子核通过发射电子或正电子并改变中子质子比例的自发过程。",
            ChemicalGlossaryCategory.NUCLEAR,
            aliases = listOf("beta decay"),
        ),
        entry(
            "γ辐射",
            "Gamma radiation",
            "原子核从激发态退激时发射的高能光子辐射。",
            ChemicalGlossaryCategory.NUCLEAR,
            aliases = listOf("gamma radiation", "γ射线"),
        ),
        entry(
            "核裂变",
            "Nuclear fission",
            "重原子核分裂成两个或多个较轻核并释放能量的过程。",
            ChemicalGlossaryCategory.NUCLEAR,
        ),
        entry(
            "核聚变",
            "Nuclear fusion",
            "较轻原子核结合成较重原子核并释放能量的过程。",
            ChemicalGlossaryCategory.NUCLEAR,
        ),
        entry(
            "链式反应",
            "Chain reaction",
            "一次核裂变释放的中子继续引发更多裂变的自我持续过程。",
            ChemicalGlossaryCategory.NUCLEAR,
        ),
        entry(
            "临界质量",
            "Critical mass",
            "维持自持核链式反应所需的最少易裂变材料质量。",
            ChemicalGlossaryCategory.NUCLEAR,
        ),
        entry(
            "衰变常数",
            "Decay constant",
            "单位时间内单个放射性核素衰变的概率。",
            ChemicalGlossaryCategory.NUCLEAR,
            aliases = listOf("λ"),
        ),
        entry(
            "放射性测年",
            "Radiometric dating",
            "利用已知衰变规律和同位素比例估计样品年龄的方法。",
            ChemicalGlossaryCategory.NUCLEAR,
        ),
        entry(
            "核结合能",
            "Nuclear binding energy",
            "将原子核完全分解为自由核子所需的最小能量。",
            ChemicalGlossaryCategory.NUCLEAR,
        ),
        entry(
            "质量亏损",
            "Mass defect",
            "组成原子核的核子质量之和与原子核实际质量之差。",
            ChemicalGlossaryCategory.NUCLEAR,
        ),
        entry(
            "核嬗变",
            "Transmutation",
            "通过核反应使一种核素转变为另一种核素的过程。",
            ChemicalGlossaryCategory.NUCLEAR,
            aliases = listOf("核转化"),
        ),
    )

    private val biochemistry = listOf(
        entry(
            "碳水化合物",
            "Carbohydrate",
            "由碳、氢、氧组成、包括单糖、寡糖和多糖的一大类生物分子。",
            ChemicalGlossaryCategory.BIOCHEMISTRY,
            aliases = listOf("糖类"),
        ),
        entry(
            "单糖",
            "Monosaccharide",
            "不能再水解为更简单糖分子的糖。",
            ChemicalGlossaryCategory.BIOCHEMISTRY,
        ),
        entry(
            "二糖",
            "Disaccharide",
            "由两个单糖单元通过糖苷键连接形成的糖。",
            ChemicalGlossaryCategory.BIOCHEMISTRY,
        ),
        entry(
            "多糖",
            "Polysaccharide",
            "由许多单糖单元连接形成的大分子碳水化合物。",
            ChemicalGlossaryCategory.BIOCHEMISTRY,
        ),
        entry(
            "脂质",
            "Lipid",
            "通常难溶于水、易溶于非极性有机溶剂的生物分子总称。",
            ChemicalGlossaryCategory.BIOCHEMISTRY,
        ),
        entry(
            "甘油三酯",
            "Triglyceride",
            "甘油与三条脂肪酸通过酯键连接形成的脂质。",
            ChemicalGlossaryCategory.BIOCHEMISTRY,
        ),
        entry(
            "脂肪酸",
            "Fatty acid",
            "具有长烃链和末端羧基的脂肪族羧酸。",
            ChemicalGlossaryCategory.BIOCHEMISTRY,
        ),
        entry(
            "氨基酸",
            "Amino acid",
            "同时含有氨基和羧基、可作为蛋白质构建单元的小分子。",
            ChemicalGlossaryCategory.BIOCHEMISTRY,
        ),
        entry(
            "肽键",
            "Peptide bond",
            "一个氨基酸的羧基与另一个氨基酸的氨基缩合形成的酰胺键。",
            ChemicalGlossaryCategory.BIOCHEMISTRY,
        ),
        entry(
            "蛋白质",
            "Protein",
            "由一条或多条氨基酸链折叠形成、执行多种生物功能的大分子。",
            ChemicalGlossaryCategory.BIOCHEMISTRY,
        ),
        entry(
            "核酸",
            "Nucleic acid",
            "由核苷酸单元连接形成、储存和传递遗传信息的生物大分子。",
            ChemicalGlossaryCategory.BIOCHEMISTRY,
        ),
        entry(
            "核苷酸",
            "Nucleotide",
            "由含氮碱基、戊糖和磷酸基团组成的核酸构建单元。",
            ChemicalGlossaryCategory.BIOCHEMISTRY,
        ),
        entry(
            "脱氧核糖核酸",
            "DNA",
            "以脱氧核糖核苷酸为单元、通常呈双螺旋结构的遗传信息分子。",
            ChemicalGlossaryCategory.BIOCHEMISTRY,
            aliases = listOf("脱氧核糖核酸"),
        ),
        entry(
            "核糖核酸",
            "RNA",
            "以核糖核苷酸为单元、参与遗传信息表达和多种细胞功能的分子。",
            ChemicalGlossaryCategory.BIOCHEMISTRY,
        ),
        entry(
            "三磷酸腺苷",
            "ATP",
            "细胞中常用的能量载体，水解高能磷酸键可释放自由能。",
            ChemicalGlossaryCategory.BIOCHEMISTRY,
            aliases = listOf("三磷酸腺苷"),
        ),
        entry(
            "光合作用",
            "Photosynthesis",
            "生物利用光能将二氧化碳和水等转化为有机物的过程。",
            ChemicalGlossaryCategory.BIOCHEMISTRY,
        ),
        entry(
            "细胞呼吸",
            "Cellular respiration",
            "细胞分解有机物并释放能量供生命活动使用的代谢过程。",
            ChemicalGlossaryCategory.BIOCHEMISTRY,
        ),
        entry(
            "代谢",
            "Metabolism",
            "生物体内所有化学反应的总称，包括合成代谢和分解代谢。",
            ChemicalGlossaryCategory.BIOCHEMISTRY,
        ),
    )

    private val environmental = listOf(
        entry(
            "温室效应",
            "Greenhouse effect",
            "大气中温室气体吸收并再辐射红外能量、使地表增温的效应。",
            ChemicalGlossaryCategory.ENVIRONMENTAL,
        ),
        entry(
            "温室气体",
            "Greenhouse gas",
            "能吸收和再辐射红外辐射、影响地球能量平衡的气体。",
            ChemicalGlossaryCategory.ENVIRONMENTAL,
        ),
        entry(
            "酸雨",
            "Acid rain",
            "pH值明显低于自然降水的雨、雪或其他沉降物。",
            ChemicalGlossaryCategory.ENVIRONMENTAL,
        ),
        entry(
            "富营养化",
            "Eutrophication",
            "水体营养盐过量输入导致藻类繁殖、氧含量下降和水质恶化的过程。",
            ChemicalGlossaryCategory.ENVIRONMENTAL,
        ),
        entry(
            "颗粒物",
            "Particulate matter",
            "悬浮在空气中的固体或液滴微粒。",
            ChemicalGlossaryCategory.ENVIRONMENTAL,
            aliases = listOf("PM"),
        ),
        entry(
            "绿色化学",
            "Green chemistry",
            "在设计化学品和工艺时减少或消除有害物质产生与使用的原则和实践。",
            ChemicalGlossaryCategory.ENVIRONMENTAL,
        ),
        entry(
            "原子经济性",
            "Atom economy",
            "化学计量反应中目标产物质量占全部反应物质量的理论百分比。",
            ChemicalGlossaryCategory.ENVIRONMENTAL,
        ),
        entry(
            "可生物降解",
            "Biodegradable",
            "能在生物作用下逐步分解为较简单物质的特性。",
            ChemicalGlossaryCategory.ENVIRONMENTAL,
        ),
        entry(
            "生物富集",
            "Bioaccumulation",
            "生物体从环境吸收并累积某种物质的速率超过排出速率的现象。",
            ChemicalGlossaryCategory.ENVIRONMENTAL,
        ),
        entry(
            "水硬度",
            "Water hardness",
            "水中钙、镁等离子含量所反映的结垢能力。",
            ChemicalGlossaryCategory.ENVIRONMENTAL,
        ),
        entry(
            "化学需氧量",
            "Chemical oxygen demand",
            "在强氧化条件下氧化水样中可氧化物质所消耗氧化剂的量。",
            ChemicalGlossaryCategory.ENVIRONMENTAL,
            aliases = listOf("COD"),
        ),
        entry(
            "生化需氧量",
            "Biochemical oxygen demand",
            "微生物分解水中有机物所消耗的溶解氧量。",
            ChemicalGlossaryCategory.ENVIRONMENTAL,
            aliases = listOf("BOD"),
        ),
    )

    // Terms exposed by the bundled reference JSON must also be discoverable
    // through the richer glossary screen.
    private val referenceCompatibility = listOf(
        entry(
            "相对原子质量",
            "Relative atomic mass",
            "元素的平均原子质量与碳-12原子质量十二分之一的比值。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
        ),
        entry(
            "阿伏伽德罗常数",
            "Avogadro constant",
            "1 mol物质所含基本实体数，精确值为6.02214076×10²³ mol⁻¹。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
        ),
        entry(
            "摩尔质量",
            "Molar mass",
            "单位物质的量的物质所具有的质量，常用单位为g/mol。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
        ),
        entry(
            "超电势",
            "Overpotential",
            "实际电极电势与平衡电极电势之间的偏离量。",
            ChemicalGlossaryCategory.REDOX,
        ),
        entry(
            "同系物",
            "Homolog",
            "结构相似、组成相差一个或多个CH₂单元的化合物系列。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "分析化学",
            "Analytical chemistry",
            "研究物质组成、结构、含量及测定方法的化学分支。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "摩尔吸光系数",
            "Molar absorptivity",
            "比尔-朗伯定律中表征物质在指定波长吸光能力的比例常数。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "比色法",
            "Colorimetry",
            "依据有色物质对光吸收强弱测定其浓度的方法。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "空白试验",
            "Blank determination",
            "不含待测物的平行试验，用于校正试剂和操作引入的信号。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "电离度",
            "Degree of ionization",
            "已电离的分子数占初始分子数的比率。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
        entry(
            "共沉淀",
            "Coprecipitation",
            "目标微量组分随主体沉淀一起析出的现象，可造成分析误差。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
        entry(
            "同素异形现象",
            "Allotropy",
            "同一元素形成两种或多种结构、性质不同单质的现象。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
        ),
        entry(
            "分子质量",
            "Molecular mass",
            "单个分子中各原子质量的总和；相对分子质量则以碳-12原子质量的十二分之一为基准。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
        ),
        entry(
            "分散系",
            "Dispersion system",
            "一种或多种物质分散在另一种物质中形成的体系，包括溶液、胶体和粗分散系。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
        ),
        entry(
            "卤化物",
            "Halide",
            "卤素与另一种元素形成的二元化合物，如氯化钠和溴化银。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
        ),
        entry(
            "半导体",
            "Semiconductor",
            "导电性介于导体和绝缘体之间的材料，其载流子浓度可受温度、掺杂和光照影响。",
            ChemicalGlossaryCategory.ATOMIC_STRUCTURE,
        ),
        entry(
            "晶格",
            "Crystal lattice",
            "晶体中原子、离子或分子在空间周期性重复排列形成的点阵结构。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "偶极-偶极作用",
            "Dipole-dipole interaction",
            "极性分子永久偶极之间产生的静电吸引作用，是分子间作用力的一种。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "热力学温度",
            "Absolute temperature",
            "以绝对零度为起点、以开尔文为单位的热力学温标所表示的温度。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
        ),
        entry(
            "绝对零度",
            "Absolute zero",
            "热力学温标的最低理论温度，即0 K，约等于零下273.15摄氏度。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
        ),
        entry(
            "化学势",
            "Chemical potential",
            "恒温恒压下系统吉布斯自由能随某组分物质的量变化的偏摩尔量，用来判断物质迁移趋势。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
        ),
        entry(
            "热解",
            "Pyrolysis",
            "在缺氧或有限氧条件下加热使物质发生不可逆化学分解的过程。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
        ),
        entry(
            "相变",
            "Phase transition",
            "物质在固、液、气等相之间转变并伴随结构或能量性质突变的过程。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
        ),
        entry(
            "理想气体",
            "Ideal gas",
            "分子体积和分子间相互作用可忽略、状态服从理想气体状态方程的气体模型。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
        ),
        entry(
            "反应热效应",
            "Reaction thermal effect",
            "化学反应在一定温度和压强下吸收或放出的热量，常以焓变表示。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
        ),
        entry(
            "玻尔兹曼常数",
            "Boltzmann constant",
            "联系温度与微观粒子平均能量的基本常数，符号为k_B。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
        ),
        entry(
            "真空",
            "Vacuum",
            "压强显著低于当地大气压的稀薄气体空间；绝对无物质的理想真空并不存在。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
        ),
        entry(
            "金属活动性顺序",
            "Metal activity series",
            "按金属单质在水溶液中失去电子形成常见离子的趋势由强到弱排列的顺序。",
            ChemicalGlossaryCategory.REDOX,
        ),
        entry(
            "亲水性",
            "Hydrophilicity",
            "分子或表面与水形成有利相互作用、易被水润湿或分散的趋势。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "疏水性",
            "Hydrophobicity",
            "非极性分子或表面排斥与水形成氢键、倾向聚集于非极性环境的性质。",
            ChemicalGlossaryCategory.BONDING,
        ),
        entry(
            "吸湿性",
            "Hygroscopicity",
            "物质从周围空气中吸收水分并发生水合、潮解或润湿的能力。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
        entry(
            "光谱仪",
            "Spectrometer",
            "将光或电磁辐射按波长、频率或能量分离并测量其强度的分析仪器。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "准确度",
            "Accuracy",
            "测量结果或多次测量平均值接近真值或公认参考值的程度。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "精密度",
            "Precision",
            "在规定条件下对同一样品重复测量所得结果之间的一致程度。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "比色计",
            "Colorimeter",
            "通过比较样品对特定波长光的吸收或透射程度来测定有色物质浓度的仪器。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "焓变",
            "Enthalpy change",
            "系统终态焓与始态焓之差；等压且只做体积功时等于热效应。",
            ChemicalGlossaryCategory.THERMODYNAMICS,
        ),
        entry(
            "标准氢电极",
            "Standard hydrogen electrode",
            "以活度为1的氢离子和分压为100 kPa的氢气构成、约定电极电势为零的参比电极。",
            ChemicalGlossaryCategory.REDOX,
        ),
        entry(
            "水解反应",
            "Hydrolysis",
            "化合物与水作用发生分解或官能团转化的反应，常见于盐、酯和卤代烃。",
            ChemicalGlossaryCategory.REACTIONS,
        ),
        entry(
            "聚合反应",
            "Polymerization",
            "单体通过加成或缩合等方式相互连接形成高分子链或网络的反应。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "立体异构",
            "Stereoisomerism",
            "分子组成和原子连接顺序相同、但原子空间排列不同的异构现象。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "手性",
            "Chirality",
            "物体与其镜像不能通过旋转平移完全重合的几何性质。",
            ChemicalGlossaryCategory.ORGANIC,
        ),
        entry(
            "沉淀",
            "Precipitation",
            "溶液中可溶组分反应生成难溶固体并从液相中析出的过程。",
            ChemicalGlossaryCategory.SOLUTIONS,
        ),
        entry(
            "指示剂",
            "Indicator",
            "在滴定终点附近因颜色或性质突变而帮助判断反应终点的物质。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "吸收",
            "Absorption",
            "一种物质进入另一种物质内部并分布其中的传质过程。",
            ChemicalGlossaryCategory.ANALYTICAL,
        ),
        entry(
            "吸附",
            "Adsorption",
            "气体或溶质分子在固体或液体表面富集的现象。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "阳离子",
            "Cation",
            "失去电子而带正电荷的原子或原子团。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
        ),
        entry(
            "阴离子",
            "Anion",
            "获得电子而带负电荷的原子或原子团。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
        ),
        entry(
            "化学元素",
            "Chemical element",
            "质子数相同的一类原子的总称，是组成物质的基本种类。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
            aliases = listOf("元素"),
        ),
        entry(
            "单质",
            "Simple substance",
            "由同一种元素组成的纯净物，如氧气、铁和金刚石。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
        ),
        entry(
            "物态",
            "Aggregate state of matter",
            "物质在给定条件下表现出的固、液、气或等离子体等聚集状态。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "氧化物",
            "Oxide",
            "氧与其他元素以化学键结合形成的二元化合物。",
            ChemicalGlossaryCategory.FUNDAMENTALS,
        ),
        entry(
            "压力",
            "Pressure",
            "单位面积上所受的正压力，国际单位制单位为帕斯卡。",
            ChemicalGlossaryCategory.STATES,
        ),
        entry(
            "催化作用",
            "Catalysis",
            "催化剂改变反应路径和活化能、加快反应速率而自身在总反应中不被消耗的作用。",
            ChemicalGlossaryCategory.EQUILIBRIUM,
        ),
        entry(
            "电离",
            "Ionization",
            "中性原子或分子失去或获得电子而形成离子的过程。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
        entry(
            "浓度",
            "Concentration",
            "单位体积或单位质量体系中某组分含量的量度。",
            ChemicalGlossaryCategory.SOLUTIONS,
        ),
        entry(
            "解离",
            "Dissociation",
            "化合物在溶剂中或受热时分裂成较小离子或分子的过程。",
            ChemicalGlossaryCategory.ACID_BASE,
        ),
    )

    val entries: List<ChemicalGlossaryEntry> =
        fundamentals +
            atomicStructure +
            periodicity +
            bonding +
            states +
            reactions +
            solutions +
            acidBase +
            redox +
            thermodynamics +
            equilibrium +
            organic +
            analytical +
            nuclear +
            biochemistry +
            environmental +
            referenceCompatibility

    private fun entry(
        chineseName: String,
        englishName: String,
        definition: String,
        category: ChemicalGlossaryCategory,
        aliases: List<String> = emptyList(),
    ) = ChemicalGlossaryEntry(
        chineseName = chineseName,
        englishName = englishName,
        definition = definition,
        category = category,
        aliases = aliases,
    )
}
