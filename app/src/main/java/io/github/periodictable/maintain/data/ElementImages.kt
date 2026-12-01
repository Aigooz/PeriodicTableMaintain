package io.github.periodictable.maintain.data

import android.content.Context
import com.google.gson.JsonParser

data class ElementImage(
    val atomicNumber: Int,
    val assetPath: String,
    val title: String,
    val attribution: String,
    val sourceUrl: String,
    val license: String,
) {
    val hasSampleImage: Boolean
        get() = assetPath.isNotBlank()
}

data class ElementImageData(
    val byElement: Map<Int, ElementImage> = emptyMap(),
)

object ElementImageParser {
    fun parse(json: String): ElementImageData {
        val root = JsonParser.parseString(json).asJsonObject
        val byElement = root.getAsJsonArray("elements")
            ?.mapNotNull { element ->
                runCatching {
                    val item = element.asJsonObject
                    val atomicNumber = item.requiredInt("atomicNumber")
                    require(atomicNumber in 1..118) { "atomicNumber must be in 1..118" }
                    atomicNumber to ElementImage(
                        atomicNumber = atomicNumber,
                        assetPath = item.string("assetPath"),
                        title = item.requiredString("title"),
                        attribution = item.requiredString("attribution"),
                        sourceUrl = item.requiredString("sourceUrl"),
                        license = item.requiredString("license"),
                    )
                }.getOrNull()
            }
            ?.toMap()
            .orEmpty()
        return ElementImageData(byElement = byElement)
    }

    private fun com.google.gson.JsonObject.requiredString(key: String): String =
        string(key).takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("missing non-blank JSON string: $key")

    private fun com.google.gson.JsonObject.string(key: String): String =
        get(key)
            ?.takeIf { value ->
                value.isJsonPrimitive &&
                    value.asJsonPrimitive.isString
            }
            ?.asString
            ?: throw IllegalArgumentException("missing JSON string: $key")

    private fun com.google.gson.JsonObject.requiredInt(key: String): Int {
        val value = get(key)
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }
            ?: throw IllegalArgumentException("missing JSON integer: $key")
        val number = value.asDouble
        require(number.isFinite() && number % 1.0 == 0.0) {
            "$key must be an integer"
        }
        return number.toInt()
    }
}

object ElementImageRepository {
    @Volatile
    private var cached: ElementImageData? = null

    fun load(context: Context): ElementImageData {
        cached?.let { return it }
        return synchronized(this) {
            cached ?: runCatching {
                val json = context.assets
                    .open("element_images.json")
                    .bufferedReader()
                    .use { it.readText() }
                ElementImageParser.parse(json)
            }.getOrDefault(ElementImageData()).also { cached = it }
        }
    }
}
