package io.github.periodictable.maintain.data

import com.google.gson.JsonObject
import com.google.gson.JsonParser

data class ElementPropertySource(
    val id: String,
    val title: String,
    val url: String,
    val license: String,
)

data class ElementProperties(
    val atomicNumber: Int,
    val crystalSystem: String = "",
    val structureType: String = "",
    val spaceGroup: String = "",
    val spaceGroupNumber: Int? = null,
    val latticeParameters: String = "",
    val latticeParameterPm: Double? = null,
    val axisRatio: String = "",
    val debyeTemperature: String = "",
    val atomicRadiusPm: Int? = null,
    val atomicRadiusType: String = "",
    val calculatedRadiusPm: Int? = null,
    val covalentRadiusPm: Int? = null,
    val vanDerWaalsRadiusPm: Int? = null,
    val oxidationStates: String = "",
    val ionCharge: String = "",
    val standardElectrodePotential: String = "",
    val firstIonizationEv: Double? = null,
    val electronAffinityEv: Double? = null,
    val naturalAbundance: String = "",
    val magneticOrdering: String = "",
    val groundStateMagneticMomentBm: Double? = null,
    val thermalConductivity: String = "",
    val molarHeatCapacity: String = "",
    val specificHeat: String = "",
    val fusionHeat: String = "",
    val vaporizationHeat: String = "",
    val thermalExpansion: String = "",
    val electricalConductivity: String = "",
    val electricalType: String = "",
    val resistivity: String = "",
    val superconductingPoint: String = "",
    val appearance: String = "",
    val color: String = "",
    val standardState: String = "",
    val discoveredBy: String = "",
    val latinName: String = "",
    val casNumber: String = "",
    val emissionLinesNm: List<Double> = emptyList(),
    val spectrumSource: String = "",
    val structureNote: String = "",
    val predictionFlags: List<String> = emptyList(),
    val sourceIds: List<String> = emptyList(),
)

data class ElementPropertyData(
    val byElement: Map<Int, ElementProperties> = emptyMap(),
    val sources: Map<String, ElementPropertySource> = emptyMap(),
)

object ElementPropertiesParser {
    fun parse(json: String): ElementPropertyData {
        val root = JsonParser.parseString(json).asJsonObject
        val sources = root.getAsJsonObject("metadata")
            ?.getAsJsonArray("sources")
            ?.mapNotNull { source ->
                runCatching {
                    val item = source.asJsonObject
                    ElementPropertySource(
                        id = item.string("id"),
                        title = item.string("title"),
                        url = item.string("url"),
                        license = item.optString("license"),
                    )
                }.getOrNull()
            }
            ?.associateBy { it.id }
            .orEmpty()

        val byElement = root.getAsJsonArray("elements")
            ?.mapNotNull { element ->
                runCatching {
                    val item = element.asJsonObject
                    val atomicNumber = item.int("atomicNumber")
                    require(atomicNumber in 1..118) { "atomicNumber must be in 1..118" }
                    atomicNumber to ElementProperties(
                        atomicNumber = atomicNumber,
                        crystalSystem = item.optString("crystalSystem"),
                        structureType = item.optString("structureType"),
                        spaceGroup = item.optString("spaceGroup"),
                        spaceGroupNumber = item.optionalInt("spaceGroupNumber")
                            ?: item.spaceGroupNumber(),
                        latticeParameters = item.optScalarText("latticeParameters"),
                        latticeParameterPm = item.optionalFiniteDouble("latticeParameterPm"),
                        axisRatio = item.optScalarText("axisRatio"),
                        debyeTemperature = item.optScalarText("debyeTemperature"),
                        atomicRadiusPm = item.optionalInt("atomicRadiusPm"),
                        atomicRadiusType = item.optString("atomicRadiusType"),
                        calculatedRadiusPm = item.optionalInt("calculatedRadiusPm"),
                        covalentRadiusPm = item.optionalInt("covalentRadiusPm"),
                        vanDerWaalsRadiusPm = item.optionalInt("vanDerWaalsRadiusPm"),
                        oxidationStates = item.optString("oxidationStates"),
                        ionCharge = item.optString("ionCharge"),
                        standardElectrodePotential = item.optString("standardElectrodePotential"),
                        firstIonizationEv = item.optionalFiniteDouble("firstIonizationEv"),
                        electronAffinityEv = item.optionalFiniteDouble("electronAffinityEv"),
                        naturalAbundance = item.optString("naturalAbundance"),
                        magneticOrdering = item.optString("magneticOrdering"),
                        groundStateMagneticMomentBm =
                            item.optionalFiniteDouble("groundStateMagneticMomentBm"),
                        thermalConductivity = item.optScalarText("thermalConductivity"),
                        molarHeatCapacity = item.optScalarText("molarHeatCapacity"),
                        specificHeat = item.optScalarText("specificHeat"),
                        fusionHeat = item.optScalarText("fusionHeat"),
                        vaporizationHeat = item.optScalarText("vaporizationHeat"),
                        thermalExpansion = item.optScalarText("thermalExpansion"),
                        electricalConductivity = item.optScalarText("electricalConductivity"),
                        electricalType = item.optString("electricalType"),
                        resistivity = item.optScalarText("resistivity"),
                        superconductingPoint = item.optScalarText("superconductingPoint"),
                        appearance = item.optString("appearance"),
                        color = item.optString("color"),
                        standardState = item.optString("standardState"),
                        discoveredBy = item.optString("discoveredBy"),
                        latinName = item.optString("latinName"),
                        casNumber = item.optString("casNumber"),
                        emissionLinesNm = item.doubleArray("emissionLinesNm"),
                        spectrumSource = item.optString("spectrumSource"),
                        structureNote = item.optString("structureNote"),
                        predictionFlags = item.stringArray("predictionFlags"),
                        sourceIds = item.stringArray("sourceIds"),
                    )
                }.getOrNull()
            }
            ?.toMap()
            .orEmpty()

        return ElementPropertyData(byElement = byElement, sources = sources)
    }

    private fun JsonObject.string(key: String): String =
        get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString
            ?: throw IllegalArgumentException("missing JSON string: $key")

    private fun JsonObject.optString(key: String): String =
        get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString.orEmpty()

    private fun JsonObject.optScalarText(key: String): String {
        val value = get(key) ?: return ""
        if (value.isJsonNull) return ""
        require(value.isJsonPrimitive && (value.asJsonPrimitive.isString || value.asJsonPrimitive.isNumber)) {
            "$key must be a string, number or null"
        }
        return value.asString
    }

    private fun JsonObject.int(key: String): Int {
        val value = get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }
            ?: throw IllegalArgumentException("missing JSON integer: $key")
        val number = value.asDouble
        require(number.isFinite() && number % 1.0 == 0.0) { "$key must be an integer" }
        return number.toInt()
    }

    private fun JsonObject.optionalInt(key: String): Int? {
        val value = get(key) ?: return null
        if (value.isJsonNull) return null
        require(value.isJsonPrimitive && value.asJsonPrimitive.isNumber) {
            "$key must be a number or null"
        }
        val number = value.asDouble
        require(number.isFinite() && number % 1.0 == 0.0) { "$key must be an integer or null" }
        return number.toInt()
    }

    private fun JsonObject.spaceGroupNumber(): Int? {
        val value = optString("spaceGroup")
        return SPACE_GROUP_NUMBER.find(value)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    private fun JsonObject.optionalFiniteDouble(key: String): Double? {
        val value = get(key) ?: return null
        if (value.isJsonNull) return null
        require(value.isJsonPrimitive && value.asJsonPrimitive.isNumber) {
            "$key must be a number or null"
        }
        return value.asDouble.also { require(it.isFinite()) { "$key must be finite" } }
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

    private fun JsonObject.doubleArray(key: String): List<Double> {
        val value = get(key) ?: return emptyList()
        if (value.isJsonNull) return emptyList()
        require(value.isJsonArray) { "$key must be an array or null" }
        return value.asJsonArray.mapIndexed { index, element ->
            require(element.isJsonPrimitive && element.asJsonPrimitive.isNumber) {
                "$key[$index] must be a number"
            }
            element.asDouble.also { number ->
                require(number.isFinite() && number in 1.0..3000.0) {
                    "$key[$index] must be a finite wavelength in nanometres"
                }
            }
        }
    }

    private val SPACE_GROUP_NUMBER = Regex("""\(No\.\s*(\d{1,3})\)""")
}
