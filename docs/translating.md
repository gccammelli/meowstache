# Translating Meowstache

The English text in the source is the key. Every language is one flat JSON file,
`shared/src/commonMain/composeResources/files/i18n/<code>.json`:

```json
{
  "Clear all": "Tout effacer",
  "Add a pet": "Ajouter un animal"
}
```

- `{0}`, `{1}` … are values the app fills in (a name, a number). Keep them, and move them where your language needs them.
- An empty value, or a missing key, shows the English text.
- `\n` is a line break.

## Plurals

Counts use the CLDR plural categories (`zero`, `one`, `two`, `few`, `many`, `other`), the standard every
platform uses. A text with a count is an object under its English plural text (the `other` form), with one form
per category your language needs; `{0}` is the count:

```json
"{0} visits": { "one": "{0} visite", "other": "{0} visites" }
```

Russian, for example, needs `one`, `few`, `many` and `other`; Japanese only `other`. Which categories a language
needs, and which numbers fall in each, is listed at
https://www.unicode.org/cldr/charts/latest/supplemental/language_plural_rules.html. `tools/i18n.py --new <code>`
creates the right categories for common languages; the rules the app applies are in `PluralRules.kt`, so add
your language there too if it isn't (the default is the English rule). In source code a count is
`tp("{0} visit", "{0} visits", n)`; never build a plural by adding an "s".

## Add a language

1. `python3 tools/i18n.py --new fr` creates `fr.json` with every text and an empty value.
2. Fill in the values.
3. Add the language to `I18n.languages` in `shared/src/commonMain/kotlin/io/github/gccammelli/meowstache/I18n.kt` (`"fr" to "Français"`).
4. Open a pull request. Account › Language lists it, and "System default" picks it when the phone uses that language.

## Keep a language up to date

`python3 tools/i18n.py` shows how much of each file is translated and which texts the app no longer uses;
`--fill` adds new texts (empty) to every file; `--check` fails if a file has unused texts.

Not translated yet: notification channel names and error messages from the servers. Pet and robot names are never translated.
