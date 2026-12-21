package io.github.gccammelli.meowstache

import kotlin.test.Test
import kotlin.test.assertEquals

class I18nTest {
    @Test fun fillsValuesIntoEnglishText() {
        assertEquals("Mochi visited Robbie 3 times", t("{0} visited {1} {2} times", "Mochi", "Robbie", 3))
        assertEquals("Clear all", t("Clear all"))
    }
}

class PluralTest {
    private fun cats(lang: String, vararg n: Double) = n.map { pluralCategory(lang, it) }

    @Test fun english() = assertEquals(listOf("other", "one", "other", "other"), cats("en", 0.0, 1.0, 2.0, 1.5))
    @Test fun french() = assertEquals(listOf("one", "one", "other", "other"), cats("fr", 0.0, 1.0, 2.0, 1_000_000.5))
    @Test fun frenchMillions() = assertEquals("many", pluralCategory("fr", 1_000_000.0))
    @Test fun russian() = assertEquals(listOf("one", "few", "many", "many", "one", "many", "few"), cats("ru", 1.0, 2.0, 5.0, 11.0, 21.0, 12.0, 23.0).let { listOf(it[0], it[1], it[2], it[3], it[4], it[5], it[6]) })
    @Test fun polish() = assertEquals(listOf("one", "few", "many", "many"), cats("pl", 1.0, 3.0, 5.0, 12.0))
    @Test fun czech() = assertEquals(listOf("one", "few", "other", "many"), cats("cs", 1.0, 3.0, 5.0, 1.5))
    @Test fun arabic() = assertEquals(listOf("zero", "one", "two", "few", "many", "other"), cats("ar", 0.0, 1.0, 2.0, 5.0, 11.0, 100.0))
    @Test fun japaneseHasOnlyOther() = assertEquals(listOf("other", "other"), cats("ja", 1.0, 2.0))

    @Test fun englishPlurals() {
        assertEquals("1 visit", tp("{0} visit", "{0} visits", 1))
        assertEquals("3 visits", tp("{0} visit", "{0} visits", 3))
        assertEquals("1.5 days", tp("{0} day", "{0} days", 1.5))
        assertEquals("1 day: Mochi", tp("{0} day: {1}", "{0} days: {1}", 1.0, "Mochi"))
    }
}
