package com.gramm.app.localization

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class LocalizationAuditTest {

    private fun parseStringKeys(xmlFile: File): Map<String, String> {
        assertTrue("Missing resource file: ${xmlFile.absolutePath}", xmlFile.exists())
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xmlFile)
        val nodes = doc.getElementsByTagName("string")
        val map = linkedMapOf<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i)
            val name = el.attributes.getNamedItem("name").nodeValue
            val value = el.textContent.orEmpty()
            map[name] = value
        }
        return map
    }

    private fun projectResDir(): File {
        val candidates = listOf(
            File("src/main/res"),
            File("app/src/main/res")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate src/main/res from ${File(".").absolutePath}")
    }

    @Test
    fun `values, values-en, and values-ru have 100 percent key parity and non-empty translations`() {
        val resDir = projectResDir()
        val defaultMap = parseStringKeys(File(resDir, "values/strings.xml"))
        val enMap = parseStringKeys(File(resDir, "values-en/strings.xml"))
        val ruMap = parseStringKeys(File(resDir, "values-ru/strings.xml"))

        assertTrue("Expected at least 350 localized keys", defaultMap.size >= 350)
        assertEquals("values/ and values-en/ keys mismatch", defaultMap.keys, enMap.keys)
        assertEquals("values/ and values-ru/ keys mismatch", defaultMap.keys, ruMap.keys)

        defaultMap.forEach { (k, v) -> assertTrue("Empty default value for $k", v.isNotBlank()) }
        enMap.forEach { (k, v) -> assertTrue("Empty EN value for $k", v.isNotBlank()) }
        ruMap.forEach { (k, v) -> assertTrue("Empty RU value for $k", v.isNotBlank()) }
    }

    @Test
    fun `no mixed-language bilingual slash literals remain in UI screens`() {
        val srcRoot = File(projectResDir().parentFile, "java/com/gramm/app")
        val uiDirs = listOf(File(srcRoot, "features"), File(srcRoot, "presentation"))
        val forbiddenSnippets = listOf(
            "\"Goal / Цель\"",
            "\"Name / Название\"",
            "\"Keystore OK\"",
            "\"All local user logs cleared\"",
            "\"7-day trend ("
        )
        val violations = mutableListOf<String>()
        uiDirs.forEach { dir ->
            dir.walkTopDown().filter { it.extension == "kt" }.forEach { file ->
                val text = file.readText()
                forbiddenSnippets.forEach { bad ->
                    if (text.contains(bad)) {
                        violations.add("${file.name} contains $bad")
                    }
                }
            }
        }
        assertTrue("Hardcoded mixed-language UI literals found: $violations", violations.isEmpty())
    }
}
