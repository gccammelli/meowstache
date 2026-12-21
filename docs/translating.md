# Translating Meowstache

The English text in the source is the key. Every language is one flat JSON file,
`shared/src/commonMain/composeResources/files/i18n/<code>.json`:

```json
{
  "Clear all": "Tout effacer",
  "{0} visits": "{0} visites"
}
```

- `{0}`, `{1}` … are values the app fills in (a name, a number). Keep them, and move them where your language needs them.
- An empty value, or a missing key, shows the English text.
- `\n` is a line break.

## Add a language

1. `python3 tools/i18n.py --new fr` creates `fr.json` with every text and an empty value.
2. Fill in the values.
3. Add the language to `I18n.languages` in `shared/src/commonMain/kotlin/io/github/gccammelli/meowstache/I18n.kt` (`"fr" to "Français"`).
4. Open a pull request. Account › Language lists it, and "System default" picks it when the phone uses that language.

## Keep a language up to date

`python3 tools/i18n.py` shows how much of each file is translated and which texts the app no longer uses;
`--fill` adds new texts (empty) to every file; `--check` fails if a file has unused texts.

Not translated yet: some app-wide notification channel names, error messages from the servers, and plurals
(English "s" endings). Pet and robot names are never translated.
