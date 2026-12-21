package io.github.gccammelli.meowstache

/**
 * CLDR plural categories ("zero", "one", "two", "few", "many", "other") for a language and a count, from
 * https://www.unicode.org/cldr/charts/latest/supplemental/language_plural_rules.html. Languages not listed use the
 * English rule (one for exactly 1). Add a language here when you add its translation file.
 */
fun pluralCategory(lang: String, n: Double): String {
    val whole = n == kotlin.math.floor(n)
    val i = kotlin.math.floor(kotlin.math.abs(n)).toLong()
    return when (lang) {
        "ja", "zh", "ko", "vi", "th", "id", "ms" -> "other"
        "fr", "pt" -> if (i <= 1) "one" else if (lang == "fr" && whole && i != 0L && i % 1_000_000 == 0L) "many" else "other"
        "ru", "uk" -> when {
            !whole -> "other"
            i % 10 == 1L && i % 100 != 11L -> "one"
            i % 10 in 2..4 && i % 100 !in 12..14 -> "few"
            else -> "many"
        }
        "pl" -> when {
            !whole -> "other"
            i == 1L -> "one"
            i % 10 in 2..4 && i % 100 !in 12..14 -> "few"
            else -> "many"
        }
        "cs", "sk" -> when {
            !whole -> "many"
            i == 1L -> "one"
            i in 2..4 -> "few"
            else -> "other"
        }
        "ar" -> when {
            !whole -> "other"
            i == 0L -> "zero"
            i == 1L -> "one"
            i == 2L -> "two"
            i % 100 in 3..10 -> "few"
            i % 100 in 11..99 -> "many"
            else -> "other"
        }
        "he" -> if (whole && i == 1L) "one" else if (whole && i == 2L) "two" else "other"
        else -> if (whole && i == 1L) "one" else "other"
    }
}
