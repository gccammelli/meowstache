package io.github.gccammelli.meowstache

import platform.Foundation.NSLocale
import platform.Foundation.preferredLanguages
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeviceLanguageTest {
    /** French is not declared by the app bundle, so NSLocale.currentLocale would not offer it. */
    @Test fun theFirstPreferredLanguageIsUsedWithoutItsRegionOrScript() {
        assertEquals("fr", firstLanguage(listOf("fr-FR", "en-GB")))
        assertEquals("zh", firstLanguage(listOf("zh-Hant-TW")))
        assertEquals("pt", firstLanguage(listOf("pt_BR")))
        assertEquals("de", firstLanguage(listOf("de")))
        assertNull(firstLanguage(emptyList<String>()))
    }

    @Test fun theDeviceLanguageComesFromThePreferredLanguages() =
        assertEquals(firstLanguage(NSLocale.preferredLanguages), deviceLanguage())
}
