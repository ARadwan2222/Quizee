package com.example.vocards.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ImportNamingTest {
    @Test fun fileNameDropsExtension() = assertEquals("My Words", ImportNaming.fromFileName("My Words.pdf"))
    @Test fun fileNameKeepsInnerDots() = assertEquals("list.v2", ImportNaming.fromFileName("list.v2.txt"))
    @Test fun fileNameStripsPath() = assertEquals("animals", ImportNaming.fromFileName("/docs/sub/animals.docx"))
    @Test fun blankFileNameFallsBack() = assertEquals(ImportNaming.DEFAULT_FILE, ImportNaming.fromFileName("  "))
    @Test fun nullFileNameFallsBack() = assertEquals(ImportNaming.DEFAULT_FILE, ImportNaming.fromFileName(null))
    @Test fun urlUsesLastSegment() = assertEquals("animals", ImportNaming.fromUrl("https://site.com/lists/animals.txt"))
    @Test fun urlDecodesSegment() = assertEquals("my list", ImportNaming.fromUrl("https://site.com/my%20list.txt"))
    @Test fun urlWithoutPathUsesHost() = assertEquals("site.com", ImportNaming.fromUrl("https://www.site.com/"))
    @Test fun badUrlFallsBack() = assertEquals(ImportNaming.DEFAULT_URL, ImportNaming.fromUrl("https://bad host/"))
    @Test fun longNamesAreTrimmed() = assertEquals(80, ImportNaming.fromFileName("a".repeat(200) + ".txt").length)
}
