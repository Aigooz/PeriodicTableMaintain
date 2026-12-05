package io.github.periodictable.maintain.data

import com.google.gson.JsonParser

enum class DipoleMethod(val marker: String, val displayName: String) {
    EXPERIMENTAL("experimental", "实验值"),
    COMPUTED("computed", "计算值"),
    ;

    companion object {
        fun fromMarker(marker: String): DipoleMethod? =
            entries.firstOrNull { it.marker == marker }
    }
}

data class MolecularDipole(
    val id: String,
    val nameZh: String,
    val nameEn: String,
    val formula: String,
    val dipoleDebye: Double,
    val method: DipoleMethod,
    val phase: String,
    val note: String = "",
) {
    val dipoleCoulombMetre: Double
        get() = dipoleDebye * MolecularDipoleData.DEBYE_TO_COULOMB_METRE
}

data class MolecularDipoleData(
    val molecules: List<MolecularDipole> = emptyList(),
    val rejectedRecords: Int = 0,
    val sourceLabel: String = "NIST CCCBDB SRD 101, Release 22 (2022-05)",
) {
    companion object {
        const val DEBYE_TO_COULOMB_METRE = 3.335641e-30
    }
}

object MolecularDipoleParser {
    fun parse(json: String): MolecularDipoleData {
        val root = JsonParser.parseString(json).asJsonObject
        val sourceLabel = root.getAsJsonObject("metadata")
            ?.get("sourceLabel")
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
            ?.asString
            ?.takeIf { it.isNotBlank() }
            ?: "NIST CCCBDB SRD 101, Release 22 (2022-05)"
        val records = root.getAsJsonArray("molecules")
            ?: throw IllegalArgumentException("molecular_dipoles.json 缺少 molecules 数组")
        var rejected = 0
        val ids = mutableSetOf<String>()
        val molecules = records.mapNotNull { raw ->
            runCatching {
                val item = raw.asJsonObject
                val id = item.requiredString("id")
                require(id.matches(Regex("[a-z0-9-]+"))) { "偶极矩记录 id 格式无效：$id" }
                require(ids.add(id)) { "偶极矩记录 id 重复：$id" }
                val value = item.requiredDouble("dipoleDebye")
                require(value >= 0.0) { "偶极矩不能为负数：$id" }
                val methodMarker = item.requiredString("method")
                val method = DipoleMethod.fromMarker(methodMarker)
                    ?: throw IllegalArgumentException("未知偶极矩数据类型：$methodMarker")
                MolecularDipole(
                    id = id,
                    nameZh = item.requiredString("nameZh"),
                    nameEn = item.requiredString("nameEn"),
                    formula = item.requiredString("formula"),
                    dipoleDebye = value,
                    method = method,
                    phase = item.requiredString("phase"),
                    note = item.optionalString("note"),
                )
            }.getOrNull().also { if (it == null) rejected++ }
        }
        return MolecularDipoleData(
            molecules = molecules,
            rejectedRecords = rejected,
            sourceLabel = sourceLabel,
        )
    }

    private fun com.google.gson.JsonObject.requiredString(key: String): String =
        optionalString(key).takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("缺少非空字段 $key")

    private fun com.google.gson.JsonObject.optionalString(key: String): String {
        val value = get(key) ?: return ""
        if (value.isJsonNull) return ""
        require(value.isJsonPrimitive && value.asJsonPrimitive.isString) {
            "$key 必须是字符串"
        }
        return value.asString
    }

    private fun com.google.gson.JsonObject.requiredDouble(key: String): Double {
        val value = get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }
            ?: throw IllegalArgumentException("$key 必须是数字")
        return value.asDouble.also { require(it.isFinite()) { "$key 必须是有限数值" } }
    }
}
