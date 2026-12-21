package io.github.gccammelli.meowstache

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import io.github.gccammelli.meowstache.res.Res

/**
 * Translations. The English text in the source is the key: `t("Clear all")`, with `{0}`, `{1}`… for values
 * (`t("{0} visits", n)`), so translators can reorder them. A language is one flat JSON file,
 * `composeResources/files/i18n/<code>.json` (`{"Clear all": "Tout effacer"}`); a missing key shows the English.
 * Add a language by adding its file and one line to [languages]; see `docs/translating.md`.
 */
object I18n {
    /** Language code to its own name; English has no file. */
    val languages = linkedMapOf("en" to "English")

    /** "" = follow the device. */
    var choice by mutableStateOf("")
        private set
    /** The language whose file is in [table]; picks the plural rules. */
    private var loaded = "en"
    private var table by mutableStateOf<Map<String, String>>(emptyMap())
    /** Plural entries: the English "other" text to its forms by CLDR category. */
    private var plurals by mutableStateOf<Map<String, Map<String, String>>>(emptyMap())

    /** The language in use: the choice, else the device's if we have it, else English. */
    val active: String get() = choice.ifEmpty { deviceLanguage() }.takeIf { it in languages } ?: "en"

    /** Installs a ready-made table (tests and previews); [select] replaces it. */
    fun install(code: String, strings: Map<String, String>, forms: Map<String, Map<String, String>> = emptyMap()) {
        generation++; choice = code; loaded = code; table = strings; plurals = forms
    }

    private var generation = 0
    private val publish = kotlinx.coroutines.sync.Mutex()
    private var forceEnglish = false

    /** Runs [block] with the English texts whatever the language, for text that leaves the app (CSV exports). */
    fun <T> english(block: () -> T): T {
        val before = forceEnglish
        forceEnglish = true
        try { return block() } finally { forceEnglish = before }
    }

    /** Reads a language file; replaced in tests. */
    internal var loader: suspend (String) -> Pair<Map<String, String>, Map<String, Map<String, String>>> = ::load

    suspend fun select(code: String) {
        val mine = publish.withLock { ++generation }
        choice = code
        val language = active
        val (strings, forms) = loader(language)
        publish.withLock {
            if (mine != generation) return // a newer choice arrived while this file was loading
            loaded = language
            table = strings
            plurals = forms
        }
    }

    private suspend fun load(code: String): Pair<Map<String, String>, Map<String, Map<String, String>>> {
        val none = emptyMap<String, String>() to emptyMap<String, Map<String, String>>()
        if (code == "en") return none
        return runCatching { parse(Res.readBytes("files/i18n/$code.json").decodeToString()) }.getOrDefault(none)
    }

    /** A language file: plain texts, and plural texts as objects by category; blank values are ignored. */
    fun parse(json: String): Pair<Map<String, String>, Map<String, Map<String, String>>> {
        val obj = Json.parseToJsonElement(json) as JsonObject
        val strings = obj.mapNotNull { (k, v) -> (v as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }?.let { k to it } }.toMap()
        val forms = obj.mapNotNull { (k, v) ->
            (v as? JsonObject)?.mapNotNull { (c, f) -> (f as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotBlank() }?.let { c to it } }
                ?.toMap()?.takeIf { it.isNotEmpty() }?.let { k to it }
        }.toMap()
        return strings to forms
    }

    /** The form of [other] for [n]; falls back to the entry's "other", then to English. */
    fun plural(one: String, other: String, n: Double): String {
        if (forceEnglish) return if (pluralCategory("en", n) == "one") one else other
        val forms = plurals[other]
        val category = pluralCategory(loaded, n)
        return forms?.get(category) ?: forms?.get("other") ?: if (pluralCategory("en", n) == "one") one else other
    }

    fun tr(en: String): String = if (forceEnglish) en else table[en] ?: en
}

/** [en] in the chosen language, with `{0}`, `{1}`… replaced by [args]. */
fun t(en: String, vararg args: Any?): String = fill(I18n.tr(en), args)

private val PLACEHOLDER = Regex("""\{(\d+)\}""")

private fun fill(text: String, args: Array<out Any?>): String {
    // One pass, so a value that itself contains "{1}" (a pet's name, a server message) is never substituted again.
    return PLACEHOLDER.replace(text) { m ->
        val i = m.groupValues[1].toIntOrNull()
        if (i != null && i < args.size) args[i].toString() else m.value // a missing value keeps its placeholder; a null shows as "null"
    }
}

/**
 * A text that depends on a count, in the plural form of the chosen language. [one] and [other] are the English
 * forms; `{0}` is [n] and [args] are `{1}`, `{2}`…. The translation file keys it by [other], with the CLDR categories
 * the language needs: `"{0} visits": {"one": "{0} visite", "other": "{0} visites"}`.
 */
fun tp(one: String, other: String, n: Number, vararg args: Any?): String {
    val d = n.toDouble()
    val shown = if (d == kotlin.math.floor(d)) d.toLong().toString() else d.toString()
    return fill(I18n.plural(one, other, d), arrayOf(shown, *args))
}
