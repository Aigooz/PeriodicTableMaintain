package io.github.periodictable.maintain.data

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlin.math.abs

data class IsotopeParseResult(
    val byElement: Map<Int, List<Isotope>>,
    val rejectedRecords: Int,
)

object ElementJsonParser {
    fun parse(json: String): List<Element> {
        val array = JsonParser.parseString(json).asJsonArray
        return array.map { element ->
            val item = element.asJsonObject
            Element(
                atomicNumber = item.int("atomicNumber"),
                symbol = item.string("symbol"),
                nameZh = item.string("nameZh"),
                nameEn = item.string("nameEn"),
                atomicMass = item.optString("atomicMass"),
                atomicMassStatus = item.optString("atomicMassStatus", "standard"),
                atomicMassRange = item.optionalDoubleArray("atomicMassRange"),
                atomicMassReferenceYear = item.optionalInt("atomicMassReferenceYear"),
                atomicMassNote = item.optString("atomicMassNote"),
                nameZhNote = item.optString("nameZhNote"),
                category = ElementCategory.fromId(item.optString("category")),
                period = item.int("period"),
                group = item.optionalInt("group"),
                block = item.optString("block", "-"),
                fBlockSeries = item.optString("fBlockSeries"),
                electronConfiguration = item.optString("electronConfiguration", "-"),
                description = item.optString("description", ""),
                discoveryYear = item.optString("discoveryYear", ""),
                source = item.optString("source", "IUPAC/CIAAW"),
                sourceIds = item.stringArray("sourceIds"),
                standardState = item.optString("standardState"),
                isRadioactive = item.optBoolean("isRadioactive"),
                isSynthetic = item.optBoolean("isSynthetic"),
                density = item.optString("density", ""),
                meltingPoint = item.optString("meltingPoint", ""),
                boilingPoint = item.optString("boilingPoint", ""),
                electronegativity = item.optString("electronegativity", ""),
                electronegativityScale = item.optString("electronegativityScale"),
            )
        }
    }

    fun validate(elements: List<Element>): List<String> {
        val issues = mutableListOf<String>()
        if (elements.map { it.atomicNumber } != (1..118).toList()) {
            issues += "原子序数必须从 1 到 118 连续且唯一"
        }
        if (elements.map { it.symbol }.distinct().size != elements.size) {
            issues += "元素符号必须唯一"
        }
        elements.forEach { element ->
            if (element.symbol.isBlank() || element.nameZh.isBlank() || element.nameEn.isBlank()) {
                issues += "元素 ${element.atomicNumber} 存在空名称或空符号"
            }
            if (element.category == ElementCategory.UNKNOWN) {
                issues += "元素 ${element.atomicNumber} 缺少可识别分类"
            }
        }
        return issues
    }

    fun parseIsotopes(json: String, elements: List<Element>): IsotopeParseResult {
        val root = JsonParser.parseString(json).asJsonObject
        val isotopes = root.get("isotopes")?.asJsonArray ?: return IsotopeParseResult(emptyMap(), 0)
        var rejected = 0
        val elementsByNumber = elements.associateBy { it.atomicNumber }
        val allowedUnits = setOf(
            "year", "day", "hour", "minute", "second",
            "millisecond", "microsecond", "nanosecond", "picosecond",
            "attosecond", "zeptosecond", "yoctosecond", "stable", "unknown",
        )
        val allowedQualifiers = setOf("<", ">", ">=", "~")
        val seenNuclides = mutableSetOf<Pair<Int, String>>()
        val parsed = isotopes.mapNotNull { isotope ->
            runCatching {
                val item = isotope.asJsonObject
                val elementNumber = item.int("elementNumber")
                val expectedSymbol = elementsByNumber[elementNumber]?.symbol
                    ?: throw IllegalArgumentException("unknown element number")
                val symbol = item.string("symbol")
                val mass = item.optionalFiniteDouble("mass")
                require(mass == null || mass in 0.0..400.0) { "mass is outside the allowed range" }
                val periodUnit = item.string("periodUnit")
                val periodUnitLabel = item.string("periodUnitLabel")
                require(periodUnitLabel.isNotBlank()) { "periodUnitLabel is blank" }
                val period = item.optionalFiniteDouble("period")
                require(period == null || period > 0.0) { "period must be positive" }
                val periodQualifier = item.optionalString("periodQualifier")
                    ?.let { if (it == "≥") ">=" else it }
                val stableElement = item.get("stable")
                require(
                    stableElement != null &&
                        !stableElement.isJsonNull &&
                        stableElement.isJsonPrimitive &&
                        stableElement.asJsonPrimitive.isBoolean
                ) {
                    "stable must be a boolean"
                }
                val stable = stableElement.asBoolean
                val nucleid = item.string("nucleid")
                val nucleidMatch = Regex("""^(\d+)([a-z]?)$""").matchEntire(nucleid)
                    ?: throw IllegalArgumentException("nucleid has an unsupported format")
                val massNumber = nucleidMatch.groupValues[1].toIntOrNull()
                    ?.takeIf { it in 1..400 }
                    ?: throw IllegalArgumentException("nucleid mass number is invalid")
                require(nucleidMatch.groupValues[1] == massNumber.toString()) {
                    "nucleid mass number is not canonical"
                }
                val unitAndMassAreConsistent = (periodUnit == "stable") == stable &&
                    (!stable || mass != null) && periodUnit in allowedUnits &&
                    (periodQualifier == null || periodQualifier in allowedQualifiers) &&
                    (periodQualifier == null || period != null) &&
                    (stable || periodUnit == "unknown" || period != null) &&
                    (periodUnit != "unknown" || (period == null && periodQualifier == null)) &&
                    (!stable || (period == null && periodQualifier == null))
                require(unitAndMassAreConsistent) { "stable flag and period unit are inconsistent" }
                require(mass == null || abs(mass - massNumber) <= 0.35) {
                    "mass is implausibly far from the mass number"
                }
                val parsedIsotope = Isotope(
                    elementNumber = elementNumber,
                    symbol = symbol,
                    nucleid = nucleid,
                    mass = mass,
                    period = period,
                    periodUnit = periodUnit,
                    periodUnitLabel = periodUnitLabel,
                    periodQualifier = periodQualifier,
                    stable = stable,
                    spin = item.optString("spin", ""),
                )
                require(
                    parsedIsotope.elementNumber in 1..118 &&
                        parsedIsotope.symbol == expectedSymbol,
                ) { "element number and symbol do not match" }
                require(seenNuclides.add(elementNumber to nucleid)) {
                    "duplicate nuclide identity"
                }
                parsedIsotope
            }.getOrNull().also { if (it == null) rejected++ }
        }
        return IsotopeParseResult(parsed.groupBy { it.elementNumber }, rejected)
    }

    private fun JsonObject.string(key: String): String =
        get(key)?.let { value ->
            require(
                !value.isJsonNull &&
                    value.isJsonPrimitive &&
                    value.asJsonPrimitive.isString,
            ) { "$key must be a string" }
            value.asString
        } ?: throw IllegalArgumentException("missing JSON field: $key")

    private fun JsonObject.optString(key: String, fallback: String = ""): String =
        get(key)?.let { value ->
            if (value.isJsonNull) return@let null
            require(value.isJsonPrimitive && value.asJsonPrimitive.isString) {
                "$key must be a string or null"
            }
            value.asString
        } ?: fallback

    private fun JsonObject.int(key: String): Int {
        val value = get(key) ?: throw IllegalArgumentException("missing JSON field: $key")
        require(value.isJsonPrimitive && value.asJsonPrimitive.isNumber) {
            "$key must be an integer"
        }
        val number = value.asDouble
        require(
            number.isFinite() &&
                number % 1.0 == 0.0 &&
                number >= Int.MIN_VALUE.toDouble() &&
                number <= Int.MAX_VALUE.toDouble(),
        ) {
            "$key must be an integer"
        }
        return number.toInt()
    }

    private fun JsonObject.optionalInt(key: String): Int? {
        val value = get(key) ?: return null
        if (value.isJsonNull) return null
        require(value.isJsonPrimitive && value.asJsonPrimitive.isNumber) {
            "$key must be an integer or null"
        }
        val number = value.asDouble
        require(
            number.isFinite() &&
                number % 1.0 == 0.0 &&
                number >= Int.MIN_VALUE.toDouble() &&
                number <= Int.MAX_VALUE.toDouble(),
        ) {
            "$key must be an integer or null"
        }
        return number.toInt()
    }

    private fun JsonObject.optionalFiniteDouble(key: String): Double? {
        val value = get(key) ?: return null
        if (value.isJsonNull) return null
        require(value.isJsonPrimitive && value.asJsonPrimitive.isNumber) {
            "$key must be a number or null"
        }
        return value.asDouble.also { require(it.isFinite()) { "$key must be finite" } }
    }

    private fun JsonObject.optionalDoubleArray(key: String): List<Double> {
        val value = get(key) ?: return emptyList()
        if (value.isJsonNull) return emptyList()
        require(value.isJsonArray) { "$key must be an array or null" }
        return value.asJsonArray.mapIndexed { index, element ->
            require(element.isJsonPrimitive && element.asJsonPrimitive.isNumber) {
                "$key[$index] must be a number"
            }
            element.asDouble.also {
                require(it.isFinite()) { "$key[$index] must be finite" }
            }
        }
    }

    private fun JsonObject.optBoolean(key: String, fallback: Boolean = false): Boolean {
        val value = get(key) ?: return fallback
        if (value.isJsonNull) return fallback
        require(value.isJsonPrimitive && value.asJsonPrimitive.isBoolean) {
            "$key must be a boolean or null"
        }
        return value.asBoolean
    }

    private fun JsonObject.stringArray(key: String): List<String> {
        val value = get(key) ?: return emptyList()
        if (value.isJsonNull) return emptyList()
        require(value.isJsonArray) { "$key must be an array or null" }
        return value.asJsonArray.mapIndexed { index, element ->
            require(element.isJsonPrimitive && element.asJsonPrimitive.isString) {
                "$key[$index] must be a string"
            }
            element.asString
        }
    }

    private fun JsonObject.optionalString(key: String): String? {
        val value = get(key) ?: return null
        if (value.isJsonNull) return null
        require(value.isJsonPrimitive && value.asJsonPrimitive.isString) {
            "$key must be a string or null"
        }
        return value.asString.takeIf { it.isNotBlank() }
    }
}

data class Isotope(
    val elementNumber: Int,
    val symbol: String,
    val nucleid: String,
    val mass: Double?,
    val period: Double?,
    val periodUnit: String,
    val periodUnitLabel: String,
    val periodQualifier: String? = null,
    val stable: Boolean,
    val spin: String,
)
