package io.github.periodictable.maintain.ui

import java.util.Locale

/**
 * Chinese labels for the controlled English vocabulary used by the bundled chemistry data.
 *
 * Whole-value mappings are intentional. They translate known field values without rewriting
 * chemical formulas or English element names that happen to occur inside other text.
 */
internal fun translateChemistryText(value: String): String {
    if (value.isBlank()) return value
    if (looksLikeChemicalFormulaOrElement(value)) return value
    val key = normalizedKey(value)
    genericChemistryTranslations[key]?.let { return it }
    return value
}

internal fun translateChemistryNote(value: String): String {
    if (value.isBlank()) return value
    normalizedKey(value).let { normalized ->
        chemistryNoteTranslations[normalized]?.let { return it }
    }
    var translated = value
    chemistryNotePhrases.forEach { (source, replacement) ->
        translated = translated.replace(source, replacement, ignoreCase = true)
    }
    return translated
}

/**
 * Exact translation for the controlled `structureNote` vocabulary bundled with the app.
 * Unlike the legacy best-effort path, this never returns a half-translated sentence.
 */
internal fun structureNoteZh(value: String): String =
    exactTranslation(structureNoteTranslations, value)

internal fun spectrumSourceZh(value: String): String {
    if (value.isBlank()) return value
    val normalized = normalizedKey(value)
    val symbol = NIST_SPECTRUM_SOURCE.matchEntire(normalized)
        ?.groupValues?.getOrNull(1)
        ?.replaceFirstChar { it.uppercase(Locale.ROOT) }
        ?: return value
    return "NIST 原子光谱数据库 v5.12；$symbol I 在空气中的观测谱线，380–780 nm；DOI 10.18434/T4W30F"
}

internal fun spectrumNoteZh(value: String): String {
    if (value.isBlank()) return value
    spectrumNoteTranslations[normalizedKey(value)]?.let { return it }
    return translateChemistryNote(value)
}

internal fun propertySourceNameZh(id: String, fallbackTitle: String = ""): String {
    propertySourceTranslations[normalizedKey(id)]?.let { return it }
    if (fallbackTitle.isNotBlank()) {
        propertySourceTitleTranslations[normalizedKey(fallbackTitle)]?.let { return it }
    }
    return sourceIdentifierZh(id, fallbackTitle)
}

internal fun propertySourceLicenseZh(value: String): String {
    if (value.isBlank()) return value
    propertySourceLicenseTranslations[normalizedKey(value)]?.let { return it }
    return value
}

internal fun crystalSystemZh(value: String): String =
    exactTranslation(crystalSystemTranslations, value)

internal fun structureTypeZh(value: String): String {
    return exactTranslation(structureTypeTranslations, value)
}

internal fun appearanceZh(value: String): String =
    exactTranslation(appearanceTranslations, value)

internal fun colorZh(value: String): String =
    exactTranslation(colorTranslations, value)

internal fun magneticOrderingZh(value: String): String =
    exactTranslation(magneticOrderingTranslations, value)

internal fun electricalTypeZh(value: String): String =
    exactTranslation(electricalTypeTranslations, value)

internal fun standardStateZh(value: String): String =
    exactTranslation(standardStateTranslations, value)

internal fun imageTitleZh(value: String): String =
    exactTranslation(imageTitleTranslations, value)

/**
 * Localizes attribution prose while preserving author names, license identifiers, and URLs.
 * Those identifiers must remain intact for attribution and verification.
 */
internal fun imageAttributionZh(value: String): String {
    if (value.isBlank()) return value
    var translated = value
    imageAttributionPhrases.forEach { (source, replacement) ->
        translated = translated.replace(source, replacement, ignoreCase = true)
    }
    return translated
        .replace(Regex("""\s+"""), " ")
        .replace("，,", "，")
        .trim()
}

internal fun costZh(value: String): String =
    if (value.isBlank()) {
        value
    } else {
        value.replace("USD/100 g", "美元/100 克", ignoreCase = true)
            .replace("USD / 100 g", "美元/100 克", ignoreCase = true)
    }

internal fun sourceIdentifierZh(id: String, fallbackTitle: String = ""): String {
    val translated = if (fallbackTitle.isNotBlank()) {
        propertySourceTitleTranslations[normalizedKey(fallbackTitle)] ?: fallbackTitle
    } else {
        ""
    }
    return when {
        translated.isBlank() -> "来源标识（$id）"
        normalizedKey(translated) == normalizedKey(id) ->
            "来源：$translated（原始标识 $id）"
        else -> "$translated（原始标识 $id）"
    }
}

internal fun neutronCrossSectionUnitZh(): String = "靶恩（b）"

internal fun liquidDensityZh(value: String): String {
    if (value.isBlank() || value.contains("g/cm³", ignoreCase = true)) return value
    val densityPattern = Regex(
        """([-+]?(?:\d+(?:\.\d*)?|\.\d+)(?:[eE][-+]?\d+)?)\s*kg\s*/\s*m\s*\^?\s*[³3]""",
        RegexOption.IGNORE_CASE,
    )
    val kilogramsPerCubicMetre = densityPattern.find(value)
        ?.groupValues
        ?.getOrNull(1)
        ?.toDoubleOrNull()
        ?: return value
    val gramsPerCubicCentimetre = kilogramsPerCubicMetre / 1000.0
    val converted = String.format(Locale.ROOT, "%.4f", gramsPerCubicCentimetre)
        .trimEnd('0')
        .trimEnd('.')
    val normalized = densityPattern.replace(value, "$1 kg/m³")
    return "$normalized（$converted g/cm³）"
}

internal fun imageLicenseZh(value: String): String {
    if (value.isBlank()) return value
    exactImageLicenseTranslations[normalizedKey(value)]?.let { return it }
    return value
        .replace(
            Regex("""\bCC BY-SA\s*([0-9.]+)""", RegexOption.IGNORE_CASE),
        ) { "知识共享署名-相同方式共享 ${it.groupValues[1]}（CC BY-SA ${it.groupValues[1]}）" }
        .replace(
            Regex("""\bCC BY\s*([0-9.]+)""", RegexOption.IGNORE_CASE),
        ) { "知识共享署名 ${it.groupValues[1]}（CC BY ${it.groupValues[1]}）" }
        .replace("Public domain", "公有领域", ignoreCase = true)
}

internal fun spaceGroupZh(value: String): String =
    if (value.isBlank()) {
        value
    } else {
        value.replace(Regex("""\s*\(No\.\s*(\d+)\)"""), "（编号 $1）")
            .replace(Regex("""\bNo\.\s*(\d+)"""), "编号 $1")
    }

internal fun discovererZh(value: String): String {
    if (value.isBlank()) return value
    discovererTranslations[normalizedKey(value).trimEnd('.')]?.let { return it }
    return value
}

internal fun alternativeNameZh(value: String): String =
    exactTranslation(alternativeNameTranslations, value)

internal fun electronegativityScaleZh(value: String): String =
    exactTranslation(electronegativityScaleTranslations, value)

internal fun phaseZh(value: String): String =
    exactTranslation(phaseTranslations, value)

internal fun atomicRadiusTypeZh(value: String): String =
    exactTranslation(atomicRadiusTypeTranslations, value)

private fun exactTranslation(translations: Map<String, String>, value: String): String =
    translations[normalizedKey(value)] ?: value

private fun normalizedKey(value: String): String =
    value.trim().replace(WHITESPACE, " ").lowercase(Locale.ROOT)

private fun looksLikeChemicalFormulaOrElement(value: String): Boolean {
    val trimmed = value.trim()
    if (trimmed in elementSymbols) return true
    if (normalizedKey(trimmed) in englishElementNames) return true
    return CHEMICAL_FORMULA.matches(trimmed)
}

private fun translationMap(vararg entries: Pair<String, String>): Map<String, String> =
    entries.associate { (source, translated) -> normalizedKey(source) to translated }

private val WHITESPACE = Regex("\\s+")

private val crystalSystemTranslations = translationMap(
    "cubic" to "立方晶系",
    "hexagonal" to "六方晶系",
    "tetragonal" to "四方晶系",
    "orthorhombic" to "正交晶系",
    "trigonal" to "三方晶系",
    "rhombohedral" to "菱方晶系",
    "monoclinic" to "单斜晶系",
    "triclinic" to "三斜晶系",
    "amorphous" to "非晶态",
    "unknown" to "数据未指定",
)

private val structureTypeTranslations = translationMap(
    "simple cubic (sc); 8 corner atoms" to "简单立方（SC）；8 个角原子",
    "body-centered cubic (bcc); 8 corner atoms plus one body-center atom" to
        "体心立方（BCC）；8 个角原子加 1 个体心原子",
    "face-centered cubic (fcc); 8 corner atoms plus six face-center atoms" to
        "面心立方（FCC）；8 个角原子加 6 个面心原子",
    "diamond cubic; face-centered lattice with four additional internal sites" to
        "金刚石立方；面心晶格加 4 个内部占位",
    "hexagonal close-packed (hcp); ABAB stacking" to
        "六方最密堆积（HCP）；ABAB 堆垛",
    "graphite; layered hexagonal sheets" to "石墨；层状六方网面",
    "simple cubic (sc)" to "简单立方（SC）",
    "simple cubic" to "简单立方",
    "sc" to "简单立方（SC）",
    "body-centered cubic (bcc)" to "体心立方（BCC）",
    "body centred cubic (bcc)" to "体心立方（BCC）",
    "body-centered cubic" to "体心立方",
    "bcc" to "体心立方（BCC）",
    "body-centered tetragonal (bct)" to "体心四方（BCT）",
    "bct" to "体心四方（BCT）",
    "face-centered cubic (fcc)" to "面心立方（FCC）",
    "face centred cubic (fcc)" to "面心立方（FCC）",
    "face-centered cubic" to "面心立方",
    "fcc" to "面心立方（FCC）",
    "diamond cubic" to "金刚石立方",
    "diamond structure" to "金刚石结构",
    "hexagonal close-packed (hcp)" to "六方最密堆积（HCP）",
    "hexagonal close packed (hcp)" to "六方最密堆积（HCP）",
    "hexagonal close-packed" to "六方最密堆积",
    "hcp" to "六方最密堆积（HCP）",
    "graphite (standard-state allotrope)" to "石墨（标准状态同素异形体）",
    "graphite" to "石墨层状",
    "rhombohedral lattice" to "菱方晶格",
    "cubic (source does not specify a unique prototype)" to
        "立方（来源未指定唯一原型）",
    "cubic (source-reported reference phase)" to "立方（来源报告的参考相）",
    "hexagonal (source-reported reference phase)" to "六方（来源报告的参考相）",
    "hexagonal lattice (source does not specify hcp)" to
        "六方晶格（来源未明确为 HCP）",
    "monoclinic (source-reported reference phase)" to "单斜（来源报告的参考相）",
    "trigonal (source-reported reference phase)" to "三方（来源报告的参考相）",
    "allotrope-dependent reference phase; source reports a triclinic P-1 structure" to
        "随同素异形体变化的参考相；来源报告三斜 P-1 结构",
    "trigonal chain structure (allotrope-dependent)" to
        "三方链状结构（随同素异形体变化）",
    "cubic" to "立方（未指定原型）",
    "hexagonal" to "六方晶格",
    "tetragonal" to "四方晶格",
    "orthorhombic" to "正交晶格",
    "monoclinic" to "单斜晶格",
    "triclinic" to "三斜晶格",
    "amorphous" to "非晶态结构",
    "unknown" to "数据未指定",
)

private val appearanceTranslations = translationMap(
    "black-brown" to "棕黑色",
    "black, red, and gray (not pictured) allotropes" to
        "黑色、红色和灰色同素异形体（未附图）",
    "blue-silver-grey metal" to "蓝银灰色金属",
    "bright, silvery metallic luster" to "明亮的银白色金属光泽",
    "colorless gas" to "无色气体",
    "colorless gas exhibiting a lilac/violet glow when placed in a high voltage electric field" to
        "无色气体；置于高压电场中呈淡紫/紫色辉光",
    "colorless gas exhibiting an orange-red glow when placed in a high voltage electric field" to
        "无色气体；置于高压电场中呈橙红色辉光",
    "colorless gas, exhibiting a blue glow when placed in a high voltage electric field" to
        "无色气体；置于高压电场中呈蓝色辉光",
    "colorless gas, exhibiting a red-orange glow when placed in a high-voltage electric field" to
        "无色气体；置于高压电场中呈红橙色辉光",
    "colorless gas, exhibiting a whitish glow in a high electric field" to
        "无色气体；置于强电场中呈白色辉光",
    "colorless gas, liquid or solid" to "无色气体、液体或固体",
    "colorless gas, occasionally glows green or red in discharge tubes" to
        "无色气体；放电管中偶发绿色或红色辉光",
    "colourless, waxy white, yellow, scarlet, red, violet, black" to
        "无色、蜡白、黄色、猩红、红色、紫色、黑色",
    "crystalline, reflective with bluish-tinged faces" to
        "晶体状；晶面带蓝色调并具反光",
    "gray blue" to "灰蓝色",
    "gray metallic" to "灰色金属",
    "gray metallic, bluish when oxidized" to "灰色金属；氧化后呈蓝色",
    "grayish white" to "灰白色",
    "grayish white, lustrous" to "灰白色，有光泽",
    "grayish-white" to "灰白色",
    "grey white" to "灰白色",
    "hard lustrous gray metal" to "坚硬、有光泽的灰色金属",
    "lemon yellow sintered microcrystals" to "柠檬黄色烧结微晶",
    "lustrous metallic gray, violet as a gas" to "有光泽的金属灰色；气态时呈紫色",
    "lustrous metallic with a grayish tinge" to "有光泽的金属，略带灰色",
    "lustrous silver" to "有光泽的银色",
    "lustrous white metal" to "有光泽的白色金属",
    "lustrous, metallic, and silver with a gold tinge" to
        "有光泽的银白色金属，略带金色",
    "metallic" to "金属质感",
    "metallic gray" to "金属灰色",
    "metallic grey" to "金属灰色",
    "metallic yellow" to "金属黄色",
    "pale yellow-green gas" to "淡黄绿色气体",
    "red-orange metallic luster" to "红橙色金属光泽",
    "shiny gray metal" to "亮灰色金属",
    "shiny grey solid" to "亮灰色固体",
    "silver-colored" to "银色",
    "silver-gray" to "银灰色",
    "silver-white" to "银白色",
    "silvery" to "银色",
    "silvery bluish-gray metallic" to "银蓝色金属",
    "silvery gold" to "银金色",
    "silvery gray" to "银灰色",
    "silvery gray metallic" to "银灰色金属",
    "silvery grey-white metallic" to "银灰白色金属",
    "silvery lustrous gray" to "有光泽的银灰色",
    "silvery metallic" to "银白色金属",
    "silvery metallic, glows purple in the dark" to "银白色金属；暗处呈紫色辉光",
    "silvery white" to "银白色",
    "silvery white metallic" to "银白色金属",
    "silvery white, tarnishing to dark gray in air" to
        "银白色；在空气中失去光泽而变暗灰",
    "silvery-grayish" to "银灰色",
    "silvery-white" to "银白色",
    "silvery-white (beta, β) or gray (alpha, α)" to "银白色（β）或灰色（α）",
    "silvery, blue cast" to "银色，带蓝色调",
    "silvery, often with black tarnish" to "银色，常带黑色失去光泽层",
    "steel gray" to "钢灰色",
    "unknown, probably metallic" to "未知，可能为金属质感",
    "white-gray metallic" to "白灰色金属",
)

private val colorTranslations = translationMap(
    "black" to "黑色",
    "colorless" to "无色",
    "copper" to "铜色",
    "gold" to "金色",
    "gray" to "灰色",
    "grey" to "灰色",
    "red" to "红色",
    "silver" to "银色",
    "slategray" to "石板灰",
    "white" to "白色",
    "yellow" to "黄色",
)

private val magneticOrderingTranslations = translationMap(
    "antiferromagnetic" to "反铁磁性",
    "diamagnetic" to "抗磁性",
    "ferrimagnetic" to "亚铁磁性",
    "ferromagnetic" to "铁磁性",
    "paramagnetic" to "顺磁性",
    "nonmagnetic" to "无磁性",
    "long-range magnetic order; null because no uniform licensed source was selected." to
        "存在长程磁有序；所选数据源未提供统一许可的磁性分类，故未填写具体类型",
)

private val electricalTypeTranslations = translationMap(
    "conductor" to "导体",
    "insulator" to "绝缘体",
    "semiconductor" to "半导体",
    "superconductor" to "超导体",
)

private val standardStateTranslations = translationMap(
    "gas" to "气态",
    "liquid" to "液态",
    "solid" to "固态",
    "expected to be a gas" to "预计为气态",
    "expected to be a liquid" to "预计为液态",
    "expected to be a solid" to "预计为固态",
    "unknown" to "未指定",
)

private val imageTitleTranslations = translationMap(
    "Vial of glowing ultrapure hydrogen, H2. Original size in cm: 1 x 5" to
        "装有发光超纯氢的样品瓶，H₂。原图尺寸：1 × 5 cm",
    "Vial of glowing ultrapure helium. Original size in cm: 1 x 5" to
        "装有发光超纯氦的样品瓶。原图尺寸：1 × 5 cm",
    "0.5 Grams Lithium under Argon. Original size of the largest piece in cm: 0.3 x 4" to
        "0.5 克锂，氩气保护。最大块原图尺寸：0.3 × 4 cm",
    "Beryllium" to "铍",
    "Pure Crystalline Boron, front and back side. Original size in cm: 2 x 3" to
        "纯结晶硼的正反面。原图尺寸：2 × 3 cm",
    "Element 6 - Carbon" to "6 号元素：碳",
    "Nitrogen" to "氮",
    "Liquid Oxygen in a Beaker" to "烧杯中的液态氧",
    "Liquid Fluorine at -196°C" to "-196°C 的液态氟",
    "Vial of Glowing Ultrapure neon. Original size in cm: 1 x 5" to
        "装有发光超纯氖的样品瓶。原图尺寸：1 × 5 cm",
    "Sodium" to "钠",
    "Magnesium crystals" to "镁晶体",
    "Aluminium" to "铝",
    "Chunk of Ultrapure Silicon, 2 x 2 cm" to "超纯硅块，2 × 2 cm",
    "Purple Phosphorus" to "紫磷",
    "Native Sulfur From Russia" to "俄罗斯产天然硫",
    "A Sample of Chlorine" to "氯样品",
    "Vial of glowing ultrapure argon. Original size in cm: 1 x 5" to
        "装有发光超纯氩的样品瓶。原图尺寸：1 × 5 cm",
    "Potassium" to "钾",
    "Calcium Grains, grain size about 1 mm" to "钙颗粒，粒径约 1 mm",
    "Scandium" to "钪",
    "Titanium Crystal made with the van Arkel-de Booer Process. 87 grams, Original size in cm: 2.5 x 4" to
        "采用范阿克尔-德布尔法制备的钛晶体，87 克。原图尺寸：2.5 × 4 cm",
    "Pieces of Pure Vanadium with Oxide Layer" to "带氧化层的纯钒碎块",
    "Piece of Chromium Metal" to "金属铬块",
    "Manganese with crystals" to "带晶体的锰",
    "Fragments of an iron meteorite, about 92% iron. Original size of the single pieces in cm: 0.4 - 0.8" to
        "铁陨石碎片，含铁约 92%。单块原图尺寸：0.4–0.8 cm",
    "Cobalt" to "钴",
    "Nickel Chunk" to "镍块",
    "Macro of Native Copper about 1 ½ inches (4 cm) in size" to
        "天然铜微距照片，尺寸约 1½ 英寸（4 cm）",
    "30 grams Zinc, front and back side. Original size in cm: 3" to
        "30 克锌的正反面。原图尺寸：3 cm",
    "Solid gallium, fresh and after some time (2 months) at room temperature" to
        "固态镓：刚凝固时与室温放置约 2 个月后的状态",
    "12 Grams Polycrystalline Germanium, 2*3 cm" to "12 克多晶锗，2 × 3 cm",
    "Ultrapure Metallic Arsenic under Argon, 1 - 2 grams. Original size of each piece in cm: 0.5 x 1" to
        "氩气保护的超纯金属砷，1–2 克。单块原图尺寸：0.5 × 1 cm",
    "Selenium" to "硒",
    "Bromine" to "溴",
    "Vial of Glowing Ultrapure Krypton. Original size in cm: 1 x 5." to
        "装有发光超纯氪的样品瓶。原图尺寸：1 × 5 cm",
    "Rubidium" to "铷",
    "Strontium" to "锶",
    "Yttrium front" to "钇的正面",
    "Two pieces of Zirconium, 1 cm each." to "两块锆，各约 1 cm",
    "Niobium" to "铌",
    "Molybdenum crystal" to "钼晶体",
    "Technetium" to "锝",
    "Ruthenium front" to "钌的正面",
    "Pure Rhodium Bead, 1 gram. Original size in cm: 0.5" to
        "纯铑珠，1 克。原图尺寸：0.5 cm",
    "Palladium Crystal, about 1 gram. Original size in cm: 0.5 x 1" to
        "钯晶体，约 1 克。原图尺寸：0.5 × 1 cm",
    "Natural silver nugget, 1 cm long." to "天然银块，长约 1 cm",
    "48 Cd Cadmium" to "48 号元素镉",
    "1.5 x 1.5 cm liquid indium" to "液态铟，1.5 × 1.5 cm",
    "Tin blob" to "锡滴",
    "Antimony crystal, 2 grams, 1 cm" to "锑晶体，2 克，1 cm",
    "Metallic tellurium, diameter 3.5 cm" to "金属碲，直径 3.5 cm",
    "Iodine Sample" to "碘样品",
    "Xenon" to "氙",
    "Caesium 4 images" to "铯（4 幅图像）",
    "Barium" to "钡",
    "1 cm Big Piece of Pure Lanthanum" to "约 1 cm 的纯镧块",
    "Cerium" to "铈",
    "1.5 Grams Praseodymium under Argon, 0.5 cm big pieces" to
        "氩气保护的镨，1.5 克，块径约 0.5 cm",
    "Neodymium" to "钕",
    "Promethium" to "钷",
    "Ultrapure Sublimated Samarium, 2 grams. Original size in cm: 0.8 x 1.5" to
        "超纯升华钐，2 克。原图尺寸：0.8 × 1.5 cm",
    "Weakly Oxidized Europium, hence slightly yellowish. 1.5 grams, large piece 0.6 x 1.6 cm." to
        "轻度氧化的铕，因而略显黄色。1.5 克，大块尺寸 0.6 × 1.6 cm",
    "Pure (99.95%) Amorphous Gadolinium, about 12 grams, 2 × 1.5 × 0.5 cm, cast in acrylic glass" to
        "纯度为 99.95% 的非晶钆，约 12 克，2 × 1.5 × 0.5 cm，封铸于亚克力中",
    "Pure Terbium, 3 grams. Original size: 1 cm" to "纯铽，3 克。原图尺寸：1 cm",
    "Pure Dysprosium Dendrites" to "纯镝枝晶",
    "Ultrapure Holmium, 17 grams. Original size in cm: 1.5 x 2.5" to
        "超纯钬，17 克。原图尺寸：1.5 × 2.5 cm",
    "9.5 Gramms Pure Erbium, 2 x 2 cm" to "9.5 克纯铒，2 × 2 cm",
    "Thulium front" to "铥的正面",
    "Ytterbium, 0.5 x 1 cm" to "镱，0.5 × 1 cm",
    "Lutetium" to "镥",
    "Hafnium" to "铪",
    "Tantalum" to "钽",
    "Tungsten rod with oxidised surface, 80 grams. Original size in cm: 1.3 x 3" to
        "表面氧化的钨棒，80 克。原图尺寸：1.3 × 3 cm",
    "Rhenium" to "铼",
    "Osmium " to "锇",
    "Pieces of Pure Iridium, 1 gram. Original size: 0.1 - 0.3 cm each" to
        "纯铱碎块，1 克。单块原图尺寸：0.1–0.3 cm",
    "Crystals of Pure Platinum grown by gas phase transport" to
        "气相输运法生长的纯铂晶体",
    "Ultrapure Gold Leaf" to "超纯金箔",
    "6 grams pure mercury. Diameter of the inner disc: 2 cm" to
        "6 克纯汞。内部圆盘直径：2 cm",
    "8 grams pure thallium under argon. Original size in cm: 0.7 x 1.5" to
        "氩气保护的纯铊，8 克。原图尺寸：0.7 × 1.5 cm",
    "Ultrapure Lead Bead from two sides. Original size in cm: 1.5 x 2" to
        "超纯铅珠的正反面。原图尺寸：1.5 × 2 cm",
    "Bismuth" to "铋",
    "This is only an illustration, not polonium itself. A silvery, radioactive metal, producing so much heat that it gets liquid and ionizes the surrounding air" to
        "仅为示意图，并非钋实物。钋是一种银色放射性金属，放热极强，会熔融并电离周围空气",
    "This is only an illustration, not astatine itself. Crystals similar to iodine, but darker in color than these, which due to the extreme radioactivity glow blue and evaporate to dark purple gas" to
        "仅为示意图，并非砹实物。其晶体类似碘但颜色更深；极强放射性使晶体发出蓝光并蒸发为深紫色气体",
    "This is only an illustration, not radon itself. Radon is said to glow red in discharge tubes, although it practically is never used for this, due to its strong radioactivity." to
        "仅为示意图，并非氡实物。据说氡在放电管中呈红色辉光，但因放射性很强，实际几乎不会这样使用",
    "This is only an illustration, not francium itself." to "仅为示意图，并非钫实物",
    "Radium electroplated on a very small sample of copper foil and covered with polyurethane to prevent reaction with the air" to
        "电镀在极小块铜箔上的镭，并覆有聚氨酯层以防与空气反应",
    "Actinium 225" to "锕-225",
    "Thorium" to "钍",
    "Protactinium" to "镤",
    "A biscuit of uranium metal after reduction via the Ames Process. c.1943." to
        "经艾姆斯法还原得到的铀金属饼，约 1943 年",
    "Neptunium 237 sphere (6 kg)" to "镎-237 球体（6 kg）",
    "Plutonium" to "钚",
    "A small disc of Am-241 under the microscope." to "显微镜下的微量镅-241 圆片",
    "A piece of curium, which emitts strong radiation that makes it glow" to
        "一块锔，其强烈辐射使样品发光",
    "It took 250 days to make enough berkelium, shown here (in dissolved state), to synthesize element 117" to
        "制备足以合成 117 号元素的锫耗时 250 天；图中为溶解状态的锫",
    "A disc of californium metal (249Cf, 10 mg). The source implies that the disc has a diameter about twice the thickness of a typical pin, or on the order of 1 mm" to
        "金属锎圆片（²⁴⁹Cf，10 mg）。来源说明其直径约为普通大头针粗细的两倍，即约 1 mm",
    "300 micrograms of Einsteinium 253, which has a half-life of 20 days." to
        "300 微克锿-253，其半衰期为 20 天",
    "Fermium was first observed in the fallout from the Ivy Mike nuclear test." to
        "镄最初在“常春藤麦克”核试验的沉降物中被观察到",
    "This is only an illustration, not mendelevium itself. Chemically similar to Thulium, the highly radioactive heavy metal emits very energetic α-radiation." to
        "仅为示意图，并非钔实物。这种高放射性重金属的化学性质类似铥，会释放高能 α 辐射",
    "This is only an illustration, not nobelium itself. Nobelium can only be made in very small amounts and emits strong radiation of various kinds." to
        "仅为示意图，并非锘实物。锘只能以极微量制得，并释放多种强辐射",
    "This is only an illustration, not lawrencium itself. Lawrencium can only be made in very small amounts and emits strong radiation" to
        "仅为示意图，并非铹实物。铹只能以极微量制得，并释放强辐射",
    "Decay traces in a spark chamber, not of rutherfordium, but of a pion. This is a completely different, unrelated particle, but the decay of rutherfordium would make streaks there, too." to
        "火花室中的衰变径迹；这些径迹来自 π 介子而非𬬻，二者并不相关，不过𬬻衰变也会产生类似条痕",
    "No public sample photograph" to "暂无公开样品照片",
)

private val discovererTranslations = translationMap(
    "a. crawford" to "A. 克劳福德",
    "a. ghiorso, et al" to "阿尔伯特·吉奥索等",
    "a.ghiorso, t.sikkeland, a.e.larsh, r.m.latimer" to
        "阿尔伯特·吉奥索、T. 西克兰、A. E. 拉什、R. M. 拉蒂默",
    "anders ekeberg" to "安德斯·埃克伯格",
    "andré debierne" to "安德烈·德比尔纳",
    "antoine j. balard" to "安托万·J. 巴拉尔",
    "axel cronstedt" to "阿克塞尔·克龙斯泰特",
    "bernard courtois" to "贝尔纳·库尔图瓦",
    "c.f. aver von welsbach" to "卡尔·奥尔·冯·韦尔斯巴赫",
    "carl mosander" to "卡尔·莫桑德",
    "carl wilhelm scheele" to "卡尔·威廉·舍勒",
    "carlo perrier, émillo segrè" to "卡洛·佩里耶、埃米利奥·塞格雷",
    "charles hatchet" to "查尔斯·哈切特",
    "clemens winkler" to "克莱门斯·温克勒",
    "d.r.corson, k.r.mackenzie, e.segré" to
        "D. R. 科森、K. R. 麦肯齐、E. 塞格雷",
    "daniel rutherford" to "丹尼尔·卢瑟福",
    "dirk coster, georg von hevesy" to "迪尔克·科斯特、乔治·冯·海韦西",
    "e.m. mcmillan, p.h. abelson" to "E. M. 麦克米伦、P. H. 阿贝尔森",
    "eugène demarçay" to "欧仁·德马尔赛",
    "fausto and juan josé de elhuyar" to
        "福斯托·德埃尔胡亚尔、胡安·何塞·德埃尔胡亚尔",
    "ferdinand reich, t. richter" to "费迪南德·赖希、T. 里希特",
    "franz müller von reichenstein" to "弗朗茨·米勒·冯·赖兴施泰因",
    "fredrich ernst dorn" to "弗里德里希·恩斯特·多恩",
    "fredrich soddy, john cranston, otto hahn, lise meitner" to
        "弗雷德里克·索迪、约翰·克兰斯顿、奥托·哈恩、莉泽·迈特纳",
    "fredrich stromeyer" to "弗里德里希·施特罗迈尔",
    "fredrich wöhler, a.a.bussy" to "弗里德里希·维勒、A. A. 比西",
    "g.t.seaborg, j.w.kennedy, e.m.mcmillan, a.c.wohl" to
        "格伦·T. 西博格、J. W. 肯尼迪、E. M. 麦克米伦、A. C. 沃尔",
    "g.t.seaborg, r.a.james, a.ghiorso" to
        "格伦·T. 西博格、R. A. 詹姆斯、阿尔伯特·吉奥索",
    "g.t.seaborg, r.a.james, l.o.morgan, a.ghiorso" to
        "格伦·T. 西博格、R. A. 詹姆斯、L. O. 摩根、阿尔伯特·吉奥索",
    "g.t.seaborg, s.g.tompson, a.ghiorso" to
        "格伦·T. 西博格、S. G. 汤普森、阿尔伯特·吉奥索",
    "g.t.seaborg, s.g.tompson, a.ghiorso, k.street jr" to
        "格伦·T. 西博格、S. G. 汤普森、阿尔伯特·吉奥索、K. 斯特里特二世",
    "george brandt" to "格奥尔格·布兰特",
    "georges urbain" to "乔治·于尔班",
    "gustov kirchoff, robert bunsen" to "古斯塔夫·基尔霍夫、罗伯特·本生",
    "hans christian oersted" to "汉斯·克里斯蒂安·奥斯特",
    "hennig brand" to "亨宁·布兰德",
    "henri moissan" to "亨利·莫瓦桑",
    "henry cavendish" to "亨利·卡文迪什",
    "j.a. marinsky, l.e. glendenin, c.d. coryell" to
        "J. A. 马里恩斯基、L. E. 格伦德宁、C. D. 科里尔",
    "j.l. soret" to "J. L. 索雷",
    "jean de marignac" to "让·德马里尼亚克",
    "johann arfwedson" to "约翰·阿夫韦德松",
    "johann gadolin" to "约翰·加多林",
    "johann gahn" to "约翰·盖恩",
    "jöns berzelius" to "约恩斯·贝采利乌斯",
    "joseph priestly, carl wilhelm scheele" to
        "约瑟夫·普里斯特利、卡尔·威廉·舍勒",
    "julius scaliger" to "尤利乌斯·斯卡利杰",
    "karl klaus" to "卡尔·克劳斯",
    "lars nilson" to "拉尔斯·尼尔松",
    "louis vauquelin" to "路易·沃克兰",
    "marguerite derey" to "玛格丽特·德雷",
    "martin klaproth" to "马丁·克拉普罗特",
    "nils sefström" to "尼尔斯·塞夫斯特伦",
    "paul émile lecoq de boisbaudran" to
        "保罗·埃米尔·勒科克·德布瓦博德朗",
    "per theodor cleve" to "佩尔·特奥多尔·克莱韦",
    "pierre and marie curie" to "皮埃尔·居里、玛丽·居里",
    "r. bunsen, g. kirchoff" to "罗伯特·本生、古斯塔夫·基尔霍夫",
    "s.tenant, a.f.fourcory, l.n.vauquelin, h.v.collet-descoltils" to
        "史密森·坦南特、A. F. 富尔克鲁瓦、L. N. 沃克兰、H. V. 科莱-德斯科蒂尔",
    "sir h. davy, j.l. gay-lussac, l.j. thénard" to
        "汉弗莱·戴维爵士、J. L. 盖-吕萨克、L. J. 泰纳尔",
    "sir humphrey davy" to "汉弗莱·戴维爵士",
    "sir william crookes" to "威廉·克鲁克斯爵士",
    "sir william ramsay; m. w. travers" to
        "威廉·拉姆齐爵士、M. W. 特拉弗斯",
    "sir william ramsey, baron rayleigh" to "威廉·拉姆齐爵士、瑞利男爵",
    "sir william ramsey, m.w. travers" to "威廉·拉姆齐爵士、M. W. 特拉弗斯",
    "sir william ramsey, nils langet, p.t.cleve" to
        "威廉·拉姆齐爵士、尼尔斯·朗勒特、P. T. 克莱韦",
    "smithson tenant" to "史密森·坦南特",
    "w. von hisinger, j. berzelius, m. klaproth" to
        "W. 冯·希辛格、约恩斯·贝采利乌斯、马丁·克拉普罗特",
    "walter noddack, ida tacke, otto berg" to
        "瓦尔特·诺达克、伊达·塔克、奥托·贝格",
    "william gregor" to "威廉·格雷戈尔",
    "william wollaston" to "威廉·沃拉斯顿",
    "known to the ancients" to "古代即已为人们所知",
    "argonne, los alamos, u of calif" to "阿贡国家实验室、洛斯阿拉莫斯国家实验室、加利福尼亚大学",
    "gsi helmholtz centre for heavy ion research" to "GSI 亥姆霍兹重离子研究中心",
    "heavy ion research laboratory (hirl)" to "重离子研究实验室（HIRL）",
    "joint institute for nuclear research" to "联合核研究所",
    "joint institute for nuclear research/oak ridge national laboratory" to
        "联合核研究所 / 橡树岭国家实验室",
    "lawrence livermore national laboratory" to "劳伦斯·利弗莫尔国家实验室",
    "nobel institute for physics" to "诺贝尔物理研究所",
    "riken" to "理化学研究所（RIKEN）",
    "soviet nuclear research/ u. of cal at berkeley" to
        "苏联核研究团队 / 加利福尼亚大学伯克利分校",
)

private val alternativeNameTranslations = translationMap(
    "aluminium" to "铝",
    "argentum" to "银（拉丁名）",
    "aurum" to "金（拉丁名）",
    "caesium" to "铯",
    "cuprum" to "铜（拉丁名）",
    "ferrum" to "铁（拉丁名）",
    "hydrargyrum" to "汞（拉丁名）",
    "kalium" to "钾（拉丁名）",
    "natrium" to "钠（拉丁名）",
    "plumbum" to "铅（拉丁名）",
    "stannum" to "锡（拉丁名）",
    "stibium" to "锑（拉丁名）",
    "sulphur" to "硫",
    "wolfram" to "钨",
)

private val electronegativityScaleTranslations = translationMap(
    "pauling" to "鲍林标度",
    "mulliken" to "马利肯标度",
    "allred-rochow" to "阿尔雷德-罗乔标度",
)

private val phaseTranslations = translationMap(
    "gas" to "气相",
    "gaseous" to "气相",
    "liquid" to "液相",
    "solid" to "固相",
    "plasma" to "等离子体",
    "unknown" to "未指定",
)

private val atomicRadiusTypeTranslations = translationMap(
    "empirical (slater 1964)" to "经验值（Slater 1964）",
    "covalent (cordero 2008)" to "共价半径（Cordero 2008）",
    "van der waals (crc)" to "范德华半径（CRC）",
    "empirical" to "经验值",
    "covalent" to "共价半径",
    "van der waals" to "范德华半径",
    "calculated" to "计算值",
)

private val genericChemistryTranslations = buildMap {
    putAll(crystalSystemTranslations)
    putAll(structureTypeTranslations)
    putAll(appearanceTranslations)
    putAll(magneticOrderingTranslations)
    putAll(electricalTypeTranslations)
    putAll(standardStateTranslations)
    putAll(imageTitleTranslations)
    putAll(phaseTranslations)
    putAll(atomicRadiusTypeTranslations)
    // Copper, Gold and Silver are also English element names, so ambiguous color words are
    // deliberately available only through colorZh().
    translationMap(
        "black" to "黑色",
        "colorless" to "无色",
        "gray" to "灰色",
        "grey" to "灰色",
        "red" to "红色",
        "slategray" to "石板灰",
        "white" to "白色",
        "yellow" to "黄色",
    ).forEach { (key, translated) -> put(key, translated) }
}

private val chemistryNoteTranslations = translationMap(
    "fields describe the selected source-reported representative solid phase; " +
        "allotrope, temperature, and pressure can change the crystal structure." to
        "字段描述来源所选的代表性固相；同素异形体、温度和压力均可能改变晶体结构。",
    "for non-cubic cells, latticeparameters lists only the axes supplied by the " +
        "selected source; omitted axes and angles are not inferred. solid phosphorus " +
        "is allotrope-dependent; the selected source reports a triclinic p-1 reference " +
        "phase, not a unique standard-state structure." to
        "非立方晶胞仅列出数据源提供的晶轴，未给出的轴长和夹角不作推断。" +
        "固态磷随同素异形体变化；所选来源报告的是三斜 P-1 参考相，并非唯一标准状态结构。",
    "for non-cubic cells, latticeparameters lists only the axes supplied by the " +
        "selected source; omitted axes and angles are not inferred. selenium and " +
        "tellurium have allotrope-dependent chain structures; the selected source " +
        "reports a trigonal reference phase." to
        "非立方晶胞仅列出数据源提供的晶轴，未给出的轴长和夹角不作推断。" +
        "硒和碲具有随同素异形体变化的链状结构；所选来源报告三方参考相。",
    "graphite is used for the standard-state allotrope. diamond is not substituted." to
        "此处采用标准状态同素异形体石墨，不替换为金刚石。",
)

private val structureNoteTranslations = translationMap(
    "The standard-state phase is not solid; these fields describe a low-temperature " +
        "solid-phase reference and must not be read as the ambient standard-state lattice." to
        "标准状态下并非固态；以下字段描述低温固相参考，不应视为常温常压标准状态的晶格。",
    "Fields describe the selected source-reported representative solid phase; allotrope, " +
        "temperature, and pressure can change the crystal structure." to
        "以下字段描述数据源给出的代表性固相；同素异形体、温度与压力都可能改变晶体结构。",
    "For non-cubic cells, latticeParameters lists only the axes supplied by the selected " +
        "source; omitted axes and angles are not inferred." to
        "非立方晶胞仅列出数据源提供的晶轴；未列出的轴长和夹角不作推断。",
    "Graphite is used for the standard-state allotrope. Diamond is not substituted." to
        "标准状态采用石墨同素异形体；未以金刚石替代。",
    "The standard-state phase is not solid; these fields describe a low-temperature " +
        "solid-phase reference and must not be read as the ambient standard-state lattice. " +
        "For non-cubic cells, latticeParameters lists only the axes supplied by the selected " +
        "source; omitted axes and angles are not inferred." to
        "标准状态下并非固态；以下字段描述低温固相参考，不应视为常温常压标准状态的晶格。" +
        "非立方晶胞仅列出数据源提供的晶轴；未列出的轴长和夹角不作推断。",
    "For non-cubic cells, latticeParameters lists only the axes supplied by the selected " +
        "source; omitted axes and angles are not inferred. Solid phosphorus is " +
        "allotrope-dependent; the selected source reports a triclinic P-1 reference phase, " +
        "not a unique standard-state structure." to
        "非立方晶胞仅列出数据源提供的晶轴；未列出的轴长和夹角不作推断。" +
        "固态磷的结构随同素异形体变化；数据源给出三斜 P-1 参考相，并非唯一的标准状态结构。",
    "For non-cubic cells, latticeParameters lists only the axes supplied by the selected " +
        "source; omitted axes and angles are not inferred. Selenium and tellurium have " +
        "allotrope-dependent chain structures; the selected source reports a trigonal " +
        "reference phase." to
        "非立方晶胞仅列出数据源提供的晶轴；未列出的轴长和夹角不作推断。" +
        "硒和碲具有随同素异形体变化的链状结构；数据源给出三方参考相。",
    "Crystal data are absent from the selected sources and are not inferred." to
        "所选数据源未收录晶体数据，本应用未作推断。",
    "Standard state is predicted to be solid; crystal data are unknown from the selected " +
        "sources and are not inferred." to
        "标准状态预计为固态；所选数据源未提供晶体数据，本应用未作推断。",
    "Standard state is predicted to be gaseous; no solid-phase crystal data are available " +
        "from the selected sources." to
        "标准状态预计为气态；所选数据源未提供固相晶体数据。",
)

private val spectrumNoteTranslations = translationMap(
    "Up to 12 strongest experimentally observed neutral-atom lines were retained from the " +
        "NIST ASD query; relative intensities are selection metadata and are not stored in " +
        "this field." to
        "从 NIST ASD 查询中保留最多 12 条实验观测到的中性原子最强谱线；相对强度属于筛选元数据，未存入本字段。",
    "The NIST ASD neutral-atom query returned no suitable experimentally observed lines in " +
        "380-780 nm." to
        "NIST ASD 中性原子查询在 380–780 nm 范围内未返回合适的实验观测谱线。",
)

private val propertySourceTranslations = translationMap(
    "pubchem-pug-periodictable" to "PubChem 元素周期表数据",
    "pubchem-pug-view" to "PubChem 单元素详情记录",
    "pubchem-pug-rest" to "PubChem PUG REST 元素数据",
    "mendeleev-elements-db" to "Mendeleev 元素数据库",
    "taha-elements-ccby" to "元素性质数据集（Taha Ahmed）",
    "ase-reference-states" to "ASE 元素参考晶态与磁矩",
    "wikimedia-commons-images" to "维基共享资源元素图像",
    "bowser-image-index" to "Periodic-Table-JSON 图像索引",
    "bowser-periodic-table-json" to "Periodic-Table-JSON 元素性质数据",
    "nist-asd" to "NIST 原子光谱数据库",
    "wikipedia-graphite" to "维基百科：石墨",
    "wikipedia-space-groups" to "维基百科：空间群列表",
    "apk / ciaaw 2024 / pubchem" to "原始安装包快照 / IUPAC-CIAAW 2024 原子量 / PubChem",
)

private val propertySourceTitleTranslations = translationMap(
    "PubChem PUG REST Periodic Table" to "PubChem PUG REST 元素周期表",
    "PubChem PUG View per-element records (URL template)" to
        "PubChem 单元素 PUG View 记录（URL 模板）",
    "Mendeleev open element database; embedded citations include CRC Handbook, " +
        "Slater 1964, and Cordero 2008" to
        "Mendeleev 开放元素数据库；内嵌引用包括 CRC 手册、Slater 1964 与 Cordero 2008",
    "Properties of the elements (Taha Ahmed, pinned CSV snapshot archived at a GitHub " +
        "commit)" to
        "元素性质（Taha Ahmed，存档于 GitHub 提交的固定 CSV 快照）",
    "ASE elemental reference crystal states and ground-state magnetic moments" to
        "ASE 元素参考晶态与基态磁矩",
    "Public element-image URLs and per-file attribution (Wikimedia Commons and image " +
        "museum)" to
        "元素图像公开 URL 与逐文件署名（维基共享资源及图像博物馆）",
    "Periodic-Table-JSON image metadata index (attribution retained verbatim)" to
        "Periodic-Table-JSON 图像元数据索引（保留原始署名）",
    "Graphite: standard-state allotrope, space group, and lattice parameters" to
        "石墨：标准状态同素异形体、空间群与晶格参数",
    "List of space groups: conventional symbols and numbers" to
        "空间群列表：惯用符号与编号",
)

private val propertySourceLicenseTranslations = translationMap(
    "PubChem Terms of Use: https://pubchem.ncbi.nlm.nih.gov/docs/terms-of-use" to
        "PubChem 使用条款：https://pubchem.ncbi.nlm.nih.gov/docs/terms-of-use",
    "MIT; repository: https://github.com/lmmentel/mendeleev" to
        "MIT 许可；仓库：https://github.com/lmmentel/mendeleev",
    "CC BY 4.0: https://creativecommons.org/licenses/by/4.0/" to
        "CC BY 4.0：https://creativecommons.org/licenses/by/4.0/",
    "LGPL-2.1-or-later; repository: https://gitlab.com/ase/ase" to
        "LGPL-2.1-or-later 许可；仓库：https://gitlab.com/ase/ase",
    "Mixed per-file CC BY, CC BY-SA, public domain, or GFDL; the exact terms are retained " +
        "in imageAttribution" to
        "逐文件混合许可：CC BY、CC BY-SA、公有领域或 GFDL；具体条款保留在图像署名中",
    "Index only; image licenses are the per-file Commons terms retained in " +
        "imageAttribution" to
        "仅图像索引；图像许可以保留在图像署名中的逐文件共享资源条款为准",
)

private val exactImageLicenseTranslations = translationMap(
    "public domain" to "公有领域",
    "attribution" to "署名许可",
    "gfdl" to "GNU 自由文档许可（GFDL）",
)

private val imageAttributionPhrases = listOf(
    "Chemical Elements A Virtual Museum under a Creative Commons Attribution 3.0 Unported License" to
        "《化学元素虚拟博物馆》，采用知识共享署名 3.0 未本地化许可",
    "Chemical ELements A Virtual Museum" to "《化学元素虚拟博物馆》",
    "Chemical Elements A Virtual Museum" to "《化学元素虚拟博物馆》",
    "Hi-Res Images ofChemical Elements" to "《高清化学元素图像》",
    "Hi-Res Images of Chemical Elements" to "《高清化学元素图像》",
    "Images of Elements" to "《元素图像》",
    "Chemical Elements, CC BY 3.0" to "《化学元素》，知识共享署名 3.0（CC BY 3.0）",
    "upstream image record" to "上游署名记录",
    "Unknown authorUnknown author" to "作者不详",
    "The original uploader was " to "原上传者：",
    " at English Wikipedia." to "（英语维基百科）。",
    " at en.wikipedia." to "（英语维基百科）。",
    "Contact email" to "联系邮箱",
    "U.S. Air Force" to "美国空军",
    "US Department of Energy" to "美国能源部",
    "U.S. Department of Energy" to "美国能源部",
    "United States Department of Energy" to "美国能源部",
    "Department of Energy" to "能源部",
    "Lawrence Livermore National Laboratory" to "劳伦斯·利弗莫尔国家实验室",
    "Los Alamos National Laboratory" to "洛斯阿拉莫斯国家实验室",
    "Oak Ridge National Laboratory" to "橡树岭国家实验室",
    "European Union" to "欧洲联盟",
    "Institute for Transuranium Elements" to "超铀元素研究所",
    "Touched up by " to "修图：",
    "derivative work" to "衍生作品",
    "Unknown author" to "作者不详",
    "Public domain" to "公有领域",
    "via Wikimedia Commons" to "来自维基共享资源",
    "source:" to "图像来源：",
    "Image ©" to "图像 ©",
    "User:" to "用户：",
    "self-published work" to "自主发布作品",
    "own work" to "本人作品",
    "Transferred from" to "转自",
    "Original upload log" to "原始上传记录",
    "all following user names refer to" to "以下用户名均指",
    "en.wikipedia project" to "英语维基百科项目",
    "released into the public domain" to "释入公有领域",
    "with no conditions" to "且不附加条件",
    "except as noted below" to "除下文另有说明",
    "all rights reserved" to "保留所有权利",
    "copyright holder" to "版权持有人",
    "used with permission" to "经许可使用",
    "cropped" to "已裁剪",
    "color corrected" to "已校正颜色",
    "retouched" to "已修图",
    "Laboratory" to "实验室",
    "University" to "大学",
    "National" to "国家",
    "Research" to "研究",
    "Institute" to "研究所",
    "Center" to "中心",
    "Centre" to "中心",
    "Wikimedia" to "维基媒体",
    "The original" to "原始图像",
    "This image" to "本图像",
    "This file" to "本文件",
    "available under" to "依据以下许可提供：",
    "licensed under" to "依据以下许可授权：",
    "Creative Commons" to "知识共享",
    "Attribution" to "署名",
    "ShareAlike" to "相同方式共享",
)

private val chemistryNotePhrases = listOf(
    "Fields describe the selected source-reported representative solid phase" to
        "字段描述所选来源报告的代表性固相",
    "allotrope, temperature, and pressure can change the crystal structure" to
        "同素异形体、温度和压力均可能改变晶体结构",
    "For non-cubic cells, latticeParameters lists only the axes supplied by the selected source" to
        "非立方晶胞仅列出数据源提供的晶轴",
    "omitted axes and angles are not inferred" to "未给出的轴长和夹角不作推断",
    "source does not specify" to "来源未指定",
    "source-reported reference phase" to "来源报告的参考相",
    "allotrope-dependent" to "随同素异形体变化",
    "standard-state allotrope" to "标准状态同素异形体",
    "space group" to "空间群",
    "lattice parameters" to "晶格参数",
    "crystal structure" to "晶体结构",
)

private val CHEMICAL_FORMULA = Regex(
    """^(?:\d+|[A-Z][a-z]?\d*|\([A-Za-z0-9]+\)\d*|\[[A-Za-z0-9]+\]\d*|·|\.)+$""",
)

private val NIST_SPECTRUM_SOURCE = Regex(
    """nist asd v5\.12, ([a-z]{1,2}) i observed lines in air, 380-780 nm; doi 10\.18434/t4w30f""",
)

private val elementSymbols = """
    H He Li Be B C N O F Ne Na Mg Al Si P S Cl Ar K Ca Sc Ti V Cr Mn Fe Co Ni Cu Zn
    Ga Ge As Se Br Kr Rb Sr Y Zr Nb Mo Tc Ru Rh Pd Ag Cd In Sn Sb Te I Xe Cs Ba La Ce
    Pr Nd Pm Sm Eu Gd Tb Dy Ho Er Tm Yb Lu Hf Ta W Re Os Ir Pt Au Hg Tl Pb Bi Po At Rn
    Fr Ra Ac Th Pa U Np Pu Am Cm Bk Cf Es Fm Md No Lr Rf Db Sg Bh Hs Mt Ds Rg Cn Nh
    Fl Mc Lv Ts Og
""".trim().split(WHITESPACE).toSet()

private val englishElementNames = """
    hydrogen helium lithium beryllium boron carbon nitrogen oxygen fluorine neon sodium
    magnesium aluminium aluminum silicon phosphorus sulfur sulphur chlorine argon potassium
    calcium scandium titanium vanadium chromium manganese iron cobalt nickel copper zinc
    gallium germanium arsenic selenium bromine krypton rubidium strontium yttrium zirconium
    niobium molybdenum technetium ruthenium rhodium palladium silver cadmium indium tin
    antimony tellurium iodine xenon caesium cesium barium lanthanum cerium praseodymium
    neodymium promethium samarium europium gadolinium terbium dysprosium holmium erbium
    thulium ytterbium lutetium hafnium tantalum tungsten rhenium osmium iridium platinum
    gold mercury thallium lead bismuth polonium astatine radon francium radium actinium
    thorium protactinium uranium neptunium plutonium americium curium berkelium californium
    einsteinium fermium mendelevium nobelium lawrencium rutherfordium dubnium seaborgium
    bohrium hassium meitnerium darmstadtium roentgenium copernicium nihonium flerovium
    moscovium livermorium tennessine oganesson
""".trim().split(WHITESPACE).toSet()
