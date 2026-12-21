package io.github.gccammelli.meowstache

import kotlin.test.Test
import kotlin.test.assertEquals

class I18nTest {
    @Test fun parsesPlainAndPluralEntriesAndIgnoresBlanks() {
        val (strings, forms) = I18n.parse("""{"Clear all": "Tout effacer", "Empty": "", "{0} visits": {"one": "{0} visite", "other": "{0} visites", "few": ""}, "{0} days": {"one": ""}}""")
        assertEquals(mapOf("Clear all" to "Tout effacer"), strings)
        assertEquals(mapOf("{0} visits" to mapOf("one" to "{0} visite", "other" to "{0} visites")), forms)
    }

    @Test fun valuesAreNeverSubstitutedTwiceAndUnknownPlaceholdersStay() {
        assertEquals("{1} and B", t("{0} and {1}", "{1}", "B"))
        assertEquals("A {5}", t("{0} {5}", "A"))
    }

    @Test fun nullValuesShowAsNullAndMissingOnesKeepTheirPlaceholder() {
        assertEquals("ESP null / {1}", t("ESP {0} / {1}", null))
        assertEquals("{99999999999}", t("{99999999999}", "x"))
    }

    @Test fun englishBlockIgnoresTheChosenLanguage() {
        I18n.install("fr", mapOf("Clear all" to "Tout effacer"), mapOf("{0} visits" to mapOf("one" to "{0} visite", "other" to "{0} visites")))
        try {
            assertEquals("English", I18n.english { "English" })
            assertEquals("Clear all", I18n.english { t("Clear all") })
            assertEquals("1 visit", I18n.english { tp("{0} visit", "{0} visits", 1) })
            assertEquals("2 visits", I18n.english { tp("{0} visit", "{0} visits", 2) })
            assertEquals("Tout effacer", t("Clear all"))
            assertEquals("1 visite", tp("{0} visit", "{0} visits", 1))
        } finally { I18n.install("en", emptyMap()) }
    }

    @Test fun hebrewFractionsBelowOneAreOne() = assertEquals(listOf("one", "other", "one", "two"), cats0("he", 0.5, 1.5, 1.0, 2.0))
    private fun cats0(lang: String, vararg n: Double) = n.map { pluralCategory(lang, it) }

    @Test fun nonStringJsonValuesAreIgnored() {
        val (strings, forms) = I18n.parse("""{"A": null, "B": 3, "C": true, "D": "ok", "E": {"one": null, "other": "x"}}""")
        assertEquals(mapOf("D" to "ok"), strings)
        assertEquals(mapOf("E" to mapOf("other" to "x")), forms)
    }

    @Test fun translatesWithTheInstalledTableAndFallsBackToEnglish() {
        I18n.install("fr", mapOf("Clear all" to "Tout effacer", "{0} left" to "{0} restant"))
        try {
            assertEquals("Tout effacer", t("Clear all"))
            assertEquals("3 restant", t("{0} left", 3))
            assertEquals("Not translated", t("Not translated"))
        } finally { I18n.install("en", emptyMap()) }
    }

    @Test fun pluralsUseTheLanguagesCategoriesThenOtherThenEnglish() {
        val forms = mapOf("{0} visits" to mapOf("one" to "{0} visite", "few" to "{0} visity", "other" to "{0} visites"))
        I18n.install("ru", emptyMap(), forms)
        try {
            assertEquals("1 visite", tp("{0} visit", "{0} visits", 1))
            assertEquals("3 visity", tp("{0} visit", "{0} visits", 3))
            assertEquals("5 visites", tp("{0} visit", "{0} visits", 5)) // "many" missing: uses "other"
            assertEquals("5 days", tp("{0} day", "{0} days", 5)) // no entry: English
            assertEquals("1 day", tp("{0} day", "{0} days", 1))
        } finally { I18n.install("en", emptyMap()) }
    }

    @Test fun fillsValuesIntoEnglishText() {
        assertEquals("Mochi visited Robbie 3 times", t("{0} visited {1} {2} times", "Mochi", "Robbie", 3))
        assertEquals("Clear all", t("Clear all"))
    }
}

class PluralTest {
    private fun cats(lang: String, vararg n: Double) = n.map { pluralCategory(lang, it) }

    @Test fun english() = assertEquals(listOf("other", "one", "other", "other"), cats("en", 0.0, 1.0, 2.0, 1.5))
    @Test fun french() = assertEquals(listOf("one", "one", "other", "other"), cats("fr", 0.0, 1.0, 2.0, 1_000_000.5))
    @Test fun portuguese() = assertEquals(listOf("one", "one", "other"), cats("pt", 0.0, 1.0, 2.0))
    @Test fun slovak() = assertEquals(listOf("one", "few", "other", "many"), cats("sk", 1.0, 4.0, 5.0, 2.5))
    @Test fun hebrew() = assertEquals(listOf("one", "two", "other"), cats("he", 1.0, 2.0, 3.0))
    @Test fun fractionsAreOtherInRussianPolishArabic() = assertEquals(listOf("other", "other", "other"), cats("ru", 1.5) + cats("pl", 1.5) + cats("ar", 1.5))
    @Test fun russianTeens() = assertEquals(listOf("many", "many", "many", "few", "one"), cats("ru", 11.0, 12.0, 14.0, 22.0, 101.0))
    @Test fun polishTeens() = assertEquals(listOf("many", "many", "few", "one", "many"), cats("pl", 11.0, 14.0, 22.0, 1.0, 21.0))
    @Test fun arabicHundreds() = assertEquals(listOf("few", "many", "other"), cats("ar", 103.0, 111.0, 100.0))
    @Test fun frenchNonMillion() = assertEquals(listOf("other", "other"), cats("fr", 1_000_001.0, 2.0))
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

class DateNamesAndGreetingTest {
    @Test fun monthAndDayNamesInEnglish() {
        val months = kotlinx.datetime.Month.entries
        assertEquals(listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"), months.map { it.shortName() })
        assertEquals("January", months.first().fullName()); assertEquals("December", months.last().fullName())
        assertEquals(12, months.map { it.fullName() }.toSet().size)
        assertEquals(listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"), kotlinx.datetime.DayOfWeek.entries.map { it.shortName() })
    }

    @Test fun translatedMonthAndDayNames() {
        I18n.install("fr", mapOf("Mon" to "lun.", "Feb" to "févr.", "February" to "février"))
        try {
            assertEquals("lun.", kotlinx.datetime.DayOfWeek.MONDAY.shortName())
            assertEquals("févr.", kotlinx.datetime.Month.FEBRUARY.shortName())
            assertEquals("février", kotlinx.datetime.Month.FEBRUARY.fullName())
            assertEquals("Tue", kotlinx.datetime.DayOfWeek.TUESDAY.shortName())
        } finally { I18n.install("en", emptyMap()) }
    }

    @Test fun everyPluralRuleAnswersWithAKnownCategoryForManyCounts() {
        val known = setOf("zero", "one", "two", "few", "many", "other")
        val counts = (0..130).map { it.toDouble() } + listOf(0.5, 1.5, 2.5, 1_000_000.0, 1_000_001.0, 2_000_000.0, 1_000_000.5)
        for (lang in listOf("en", "de", "fr", "pt", "ru", "uk", "pl", "cs", "sk", "ar", "he", "ja", "zh"))
            for (n in counts) kotlin.test.assertTrue(pluralCategory(lang, n) in known, "$lang $n")
        assertEquals("many", pluralCategory("pt", 1_000_000.0))
        assertEquals(listOf("few", "few", "many", "many", "other"), listOf(3.0, 10.0, 11.0, 99.0, 100.0).map { pluralCategory("ar", it) })
        assertEquals("many", pluralCategory("fr", 2_000_000.0))
    }
}
