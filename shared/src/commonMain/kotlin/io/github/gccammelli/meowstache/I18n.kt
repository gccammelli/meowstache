package io.github.gccammelli.meowstache

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
    private var table by mutableStateOf<Map<String, String>>(emptyMap())

    /** The language in use: the choice, else the device's if we have it, else English. */
    val active: String get() = choice.ifEmpty { deviceLanguage() }.takeIf { it in languages } ?: "en"

    suspend fun select(code: String) {
        choice = code
        table = load(active)
    }

    private suspend fun load(code: String): Map<String, String> {
        if (code == "en") return emptyMap()
        val obj = runCatching { Json.parseToJsonElement(Res.readBytes("files/i18n/$code.json").decodeToString()) as JsonObject }
            .getOrNull() ?: return emptyMap()
        return obj.mapNotNull { (k, v) -> (v as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }?.let { k to it } }.toMap()
    }

    fun tr(en: String): String = table[en] ?: en
}

/** [en] in the chosen language, with `{0}`, `{1}`… replaced by [args]. */
fun t(en: String, vararg args: Any?): String {
    var s = I18n.tr(en)
    args.forEachIndexed { i, a -> s = s.replace("{$i}", a.toString()) }
    return s
}
