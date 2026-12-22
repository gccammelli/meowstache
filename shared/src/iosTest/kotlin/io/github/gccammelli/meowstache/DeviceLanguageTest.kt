package io.github.gccammelli.meowstache

import kotlin.test.Test
import kotlin.test.assertEquals

class DeviceLanguageTest {
    /** The locale is English when the app bundle doesn't declare the phone's language; the preference must win. */
    @Test fun theFirstPreferredLanguageWinsOverTheLocale() {
        assertEquals("fr", deviceLanguage(listOf("fr-FR", "en-GB"), "en"))
        assertEquals("zh", deviceLanguage(listOf("zh-Hant-TW"), "en"))
        assertEquals("pt", deviceLanguage(listOf("pt_BR"), "en"))
        assertEquals("de", deviceLanguage(listOf("de"), "en"))
    }

    @Test fun theLocaleIsUsedOnlyWithoutAPreference() {
        assertEquals("it", deviceLanguage(emptyList<String>(), "it"))
        assertEquals("", deviceLanguage(emptyList<String>(), null))
    }
}
