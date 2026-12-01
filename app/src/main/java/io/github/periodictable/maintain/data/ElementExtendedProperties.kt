package io.github.periodictable.maintain.data

import com.google.gson.JsonObject
import com.google.gson.JsonParser

data class ElementExtendedProperties(
    val atomicNumber: Int,
    val symbol: String,
    val name: String,
    val emissionLinesNm: List<Double> = emptyList(),
    val emissionSpectrumSource: String = "",
    val emissionSpectrumNote: String = "",
    val valenceElectrons: Int? = null,
    val magneticSusceptibilityVolume: String = "",
    val magneticSusceptibilityMass: String = "",
    val magneticSusceptibilityMolar: String = "",
    val liquidDensity: String = "",
    val molarVolume: String = "",
    val refractiveIndex: Double? = null,
    val mohsHardness: Double? = null,
    val brinellHardnessMpa: Double? = null,
    val vickersHardnessMpa: Double? = null,
    val bulkModulusGpa: Double? = null,
    val youngModulusGpa: Double? = null,
    val shearModulusGpa: Double? = null,
    val poissonRatio: Double? = null,
    val speedOfSoundMs: Double? = null,
    val costPer100g: String = "",
    val pricePerKgUsd: Double? = null,
    val pubchemCid: Int? = null,
    val rtecs: String = "",
    val nfpaHealth: Int? = null,
    val nfpaFlammability: Int? = null,
    val nfpaInstability: Int? = null,
    val nfpaSpecial: String? = null,
    val neutronCrossSectionBarns: Double? = null,
    val halfLife: String = "",
    val halfLifeSeconds: Double? = null,
    val radioactive: Boolean = false,
    val universeAbundance: String = "",
    val solarAbundance: String = "",
    val crustAbundance: String = "",
    val oceanAbundance: String = "",
    val meteoriteAbundance: String = "",
    val humanAbundance: String = "",
    val alternativeNames: List<String> = emptyList(),
    val casNumber: String = "",
    val appearance: String = "",
    val color: String = "",
    val gasPhase: String = "",
    val electricalType: String = "",
    val electricalConductivity: Double? = null,
    val resistivity: Double? = null,
    val superconductingPoint: Double? = null,
    val magneticOrdering: String = "",
    val curiePoint: Double? = null,
    val neelPoint: Double? = null,
    val criticalTemperature: Double? = null,
    val criticalPressure: Double? = null,
    val autoignitionPoint: Double? = null,
    val flashPoint: Double? = null,
    val dotHazardClass: String = "",
    val latinName: String = "",
    val discoverer: String = "",
    val predictionFlags: List<String> = emptyList(),
    val sourceIds: List<String> = emptyList(),
)

data class ElementExtendedPropertyData(
    val byElement: Map<Int, ElementExtendedProperties> = emptyMap(),
)

object ElementExtendedPropertiesParser {
    fun parse(json: String): ElementExtendedPropertyData {
        val root = JsonParser.parseString(json).asJsonObject
        val byElement = root.getAsJsonArray("elements")
            ?.mapNotNull { element ->
                runCatching {
                    val item = element.asJsonObject
                    val atomicNumber = item.requiredInt("atomicNumber")
                    require(atomicNumber in 1..118) { "atomicNumber must be in 1..118" }
                    atomicNumber to ElementExtendedProperties(
                        atomicNumber = atomicNumber,
                        symbol = item.requiredString("symbol"),
                        name = item.requiredString("name"),
                        emissionLinesNm = item.doubleArray("emissionLinesNm"),
                        emissionSpectrumSource = item.optString("emissionSpectrumSource"),
                        emissionSpectrumNote = item.optString("emissionSpectrumNote"),
                        valenceElectrons = item.optionalInt("valenceElectrons"),
                        magneticSusceptibilityVolume =
                            item.optString("magneticSusceptibilityVolume"),
                        magneticSusceptibilityMass = item.optString("magneticSusceptibilityMass"),
                        magneticSusceptibilityMolar = item.optString("magneticSusceptibilityMolar"),
                        liquidDensity = item.optString("liquidDensity"),
                        molarVolume = item.optString("molarVolume"),
                        refractiveIndex = item.optionalFiniteDouble("refractiveIndex"),
                        mohsHardness = item.optionalFiniteDouble("mohsHardness"),
                        brinellHardnessMpa = item.optionalFiniteDouble("brinellHardnessMpa"),
                        vickersHardnessMpa = item.optionalFiniteDouble("vickersHardnessMpa"),
                        bulkModulusGpa = item.optionalFiniteDouble("bulkModulusGpa"),
                        youngModulusGpa = item.optionalFiniteDouble("youngModulusGpa"),
                        shearModulusGpa = item.optionalFiniteDouble("shearModulusGpa"),
                        poissonRatio = item.optionalFiniteDouble("poissonRatio"),
                        speedOfSoundMs = item.optionalFiniteDouble("speedOfSoundMs"),
                        costPer100g = item.optString("costPer100g"),
                        pricePerKgUsd = item.optionalFiniteDouble("pricePerKgUsd"),
                        pubchemCid = item.optionalInt("pubchemCid"),
                        rtecs = item.optString("rtecs"),
                        nfpaHealth = item.optionalInt("nfpaHealth"),
                        nfpaFlammability = item.optionalInt("nfpaFlammability"),
                        nfpaInstability = item.optionalInt("nfpaInstability"),
                        nfpaSpecial = item.optionalNullableString("nfpaSpecial"),
                        neutronCrossSectionBarns =
                            item.optionalFiniteDouble("neutronCrossSectionBarns"),
                        halfLife = item.optString("halfLife"),
                        halfLifeSeconds = item.optionalFiniteDouble("halfLifeSeconds"),
                        radioactive = item.requiredBoolean("radioactive"),
                        universeAbundance = item.optString("universeAbundance"),
                        solarAbundance = item.optString("solarAbundance"),
                        crustAbundance = item.optString("crustAbundance"),
                        oceanAbundance = item.optString("oceanAbundance"),
                        meteoriteAbundance = item.optString("meteoriteAbundance"),
                        humanAbundance = item.optString("humanAbundance"),
                        alternativeNames = item.stringArray("alternativeNames"),
                        casNumber = item.optString("casNumber"),
                        appearance = item.optString("appearance"),
                        color = item.optString("color"),
                        gasPhase = item.optString("gasPhase"),
                        electricalType = item.optString("electricalType"),
                        electricalConductivity =
                            item.optionalFiniteDouble("electricalConductivity"),
                        resistivity = item.optionalFiniteDouble("resistivity"),
                        superconductingPoint =
                            item.optionalFiniteDouble("superconductingPoint"),
                        magneticOrdering = item.optString("magneticOrdering"),
                        curiePoint = item.optionalFiniteDouble("curiePoint"),
                        neelPoint = item.optionalFiniteDouble("neelPoint"),
                        criticalTemperature = item.optionalFiniteDouble("criticalTemperature"),
                        criticalPressure = item.optionalFiniteDouble("criticalPressure"),
                        autoignitionPoint = item.optionalFiniteDouble("autoignitionPoint"),
                        flashPoint = item.optionalFiniteDouble("flashPoint"),
                        dotHazardClass = item.optString("dotHazardClass"),
                        latinName = item.optString("latinName"),
                        discoverer = item.optString("discoverer"),
                        predictionFlags = item.stringArray("predictionFlags"),
                        sourceIds = item.stringArray("sourceIds"),
                    )
                }.getOrNull()
            }
            ?.toMap()
            .orEmpty()
        return ElementExtendedPropertyData(byElement = byElement)
    }

    private fun JsonObject.requiredString(key: String): String =
        optString(key).takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("missing non-blank JSON string: $key")

    private fun JsonObject.optString(key: String): String {
        val value = get(key) ?: return ""
        if (value.isJsonNull) return ""
        require(value.isJsonPrimitive && value.asJsonPrimitive.isString) {
            "$key must be a string or null"
        }
        return value.asString
    }

    private fun JsonObject.optionalNullableString(key: String): String? {
        val value = get(key) ?: return null
        if (value.isJsonNull) return null
        require(value.isJsonPrimitive && value.asJsonPrimitive.isString) {
            "$key must be a string or null"
        }
        return value.asString.trim().takeIf { it.isNotEmpty() }
    }

    private fun JsonObject.requiredInt(key: String): Int =
        optionalInt(key) ?: throw IllegalArgumentException("missing JSON integer: $key")

    private fun JsonObject.optionalInt(key: String): Int? {
        val value = get(key) ?: return null
        if (value.isJsonNull) return null
        require(value.isJsonPrimitive && value.asJsonPrimitive.isNumber) {
            "$key must be an integer or null"
        }
        val number = value.asDouble
        require(number.isFinite() && number % 1.0 == 0.0) {
            "$key must be an integer or null"
        }
        return number.toInt()
    }

    private fun JsonObject.requiredBoolean(key: String): Boolean {
        val value = get(key)
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }
            ?: throw IllegalArgumentException("missing JSON boolean: $key")
        return value.asBoolean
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
        return value.asJsonArray.mapIndexed { index, item ->
            require(item.isJsonPrimitive && item.asJsonPrimitive.isString) {
                "$key[$index] must be a string"
            }
            item.asString
        }
    }

    private fun JsonObject.doubleArray(key: String): List<Double> {
        val value = get(key) ?: return emptyList()
        if (value.isJsonNull) return emptyList()
        require(value.isJsonArray) { "$key must be an array or null" }
        return value.asJsonArray.mapIndexed { index, item ->
            require(item.isJsonPrimitive && item.asJsonPrimitive.isNumber) {
                "$key[$index] must be a number"
            }
            item.asDouble.also { number ->
                require(number.isFinite() && number in 380.0..780.0) {
                    "$key[$index] must be a visible-light wavelength in nanometres"
                }
            }
        }
    }
}
