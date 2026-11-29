package com.chessman.core.localization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class LocalizationResourcesTest {

    private fun resDir(): File {
        val candidates = listOf(
            File("src/main/res"),
            File("app/src/main/res"),
        )
        return candidates.first { it.exists() }
    }

    private fun parseStrings(folder: String): Map<String, String> {
        val file = File(resDir(), "$folder/strings.xml")
        assertTrue("Missing $file", file.exists())
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val map = LinkedHashMap<String, String>(nodes.length)
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as Element
            map[el.getAttribute("name")] = el.textContent
        }
        return map
    }

    private fun parsePlurals(folder: String): Map<String, Map<String, String>> {
        val file = File(resDir(), "$folder/plurals.xml")
        assertTrue("Missing $file", file.exists())
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("plurals")
        val map = LinkedHashMap<String, Map<String, String>>(nodes.length)
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as Element
            val items = el.getElementsByTagName("item")
            val itemMap = LinkedHashMap<String, String>()
            for (j in 0 until items.length) {
                val itemEl = items.item(j) as Element
                itemMap[itemEl.getAttribute("quantity")] = itemEl.textContent
            }
            map[el.getAttribute("name")] = itemMap
        }
        return map
    }

    @Test
    fun `english, uzbek, and russian string resources share exact keys and placeholders`() {
        val en = parseStrings("values")
        val uz = parseStrings("values-uz")
        val ru = parseStrings("values-ru")

        assertEquals("English and Uzbek keys must match", en.keys, uz.keys)
        assertEquals("English and Russian keys must match", en.keys, ru.keys)

        val placeholderRegex = Regex("%\\d+\\$[sd]")
        for (key in en.keys) {
            val enVal = en.getValue(key)
            val uzVal = uz.getValue(key)
            val ruVal = ru.getValue(key)
            assertTrue("Blank EN value for $key", enVal.isNotBlank())
            assertTrue("Blank UZ value for $key", uzVal.isNotBlank())
            assertTrue("Blank RU value for $key", ruVal.isNotBlank())

            val enPlaceholders = placeholderRegex.findAll(enVal).map { it.value }.toSet()
            val uzPlaceholders = placeholderRegex.findAll(uzVal).map { it.value }.toSet()
            val ruPlaceholders = placeholderRegex.findAll(ruVal).map { it.value }.toSet()
            assertEquals("Placeholder mismatch in UZ for $key", enPlaceholders, uzPlaceholders)
            assertEquals("Placeholder mismatch in RU for $key", enPlaceholders, ruPlaceholders)
        }

        // Verify Russian localization uses Cyrillic script
        val cyrillicCount = ru.values.count { value -> value.any { it in '\u0400'..'\u04FF' } }
        assertTrue("Expected Cyrillic translations in values-ru", cyrillicCount > 20)
    }

    @Test
    fun `plural resources define required quantities across all three locales`() {
        val en = parsePlurals("values")
        val uz = parsePlurals("values-uz")
        val ru = parsePlurals("values-ru")

        assertEquals(en.keys, uz.keys)
        assertEquals(en.keys, ru.keys)

        val ruQuantities = ru.getValue("validation_password_min_length").keys
        assertTrue(setOf("one", "few", "many", "other").all { it in ruQuantities })
    }
}
