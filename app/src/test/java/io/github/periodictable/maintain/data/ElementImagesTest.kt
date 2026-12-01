package io.github.periodictable.maintain.data

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ElementImagesTest {
    @Test
    fun bundledImageMetadataCoversEveryElementOnce() {
        val json = locateAsset("element_images.json").readText()
        val records = JsonParser.parseString(json).asJsonObject
            .getAsJsonArray("elements")
        assertEquals(118, records.size())

        val parsed = ElementImageParser.parse(json)
        assertEquals(118, parsed.byElement.size)
        assertEquals((1..118).toSet(), parsed.byElement.keys)
        assertEquals((1..104).toSet(), parsed.byElement.filterValues { it.hasSampleImage }.keys)
        assertEquals((105..118).toSet(), parsed.byElement.filterValues { !it.hasSampleImage }.keys)
    }

    @Test
    fun everyBundledImagePathResolvesToAWebpAsset() {
        val parsed = ElementImageParser.parse(locateAsset("element_images.json").readText())
        val assetRoot = locateAsset("elements_base.json").parentFile

        parsed.byElement.values.filter { it.hasSampleImage }.forEach { image ->
            val file = File(assetRoot, image.assetPath)
            assertTrue("Missing image asset for #${image.atomicNumber}: ${image.assetPath}", file.isFile)
            val header = file.inputStream().use { stream ->
                ByteArray(12).also { bytes -> assertEquals(12, stream.read(bytes)) }
            }
            assertEquals("RIFF", header.copyOfRange(0, 4).toString(Charsets.US_ASCII))
            assertEquals("WEBP", header.copyOfRange(8, 12).toString(Charsets.US_ASCII))
        }
    }

    @Test
    fun noPhotoRecordKeepsAttributionWithoutPretendingAnImageExists() {
        val image = ElementImage(
            atomicNumber = 105,
            assetPath = "",
            title = "No public sample photograph",
            attribution = "attribution",
            sourceUrl = "https://example.invalid/source",
            license = "CC BY 3.0",
        )
        assertFalse(image.hasSampleImage)
        assertEquals("", image.assetPath)
    }

    private fun locateAsset(name: String): File {
        val candidates = listOf(
            File("src/main/assets/$name"),
            File("app/src/main/assets/$name"),
            File("../app/src/main/assets/$name"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: throw AssertionError("Cannot locate $name from ${File(".").absolutePath}")
    }
}
