#!/usr/bin/env python3
"""Keeps translation files in step with the source.

  tools/i18n.py            show how much of each language is translated and what is no longer used
  tools/i18n.py --new fr   start a language file (every text, empty)
  tools/i18n.py --fill     add missing texts (empty) to every language file, and missing plural forms
  tools/i18n.py --check    exit 1 if a language file has a text that is no longer in the source

Texts are `t("English")` (a string value) or `tp("one", "other", n)` (an object keyed by CLDR plural
category, under the English "other" text): {"{0} visits": {"one": "...", "other": "..."}}.
"""
import json, re, sys, pathlib
root = pathlib.Path(__file__).resolve().parent.parent
srcs = [root / "shared/src/commonMain/kotlin", root / "app/src/main"]
dest = root / "shared/src/commonMain/composeResources/files/i18n"

# CLDR plural categories each language needs (keep in step with pluralCategory in PluralRules.kt).
CATEGORIES = {
    "ja": ["other"], "zh": ["other"], "ko": ["other"], "vi": ["other"], "th": ["other"], "id": ["other"], "ms": ["other"],
    "fr": ["one", "many", "other"], "pt": ["one", "many", "other"],
    "ru": ["one", "few", "many", "other"], "uk": ["one", "few", "many", "other"], "pl": ["one", "few", "many", "other"],
    "cs": ["one", "few", "many", "other"], "sk": ["one", "few", "many", "other"],
    "ar": ["zero", "one", "two", "few", "many", "other"], "he": ["one", "two", "other"],
}
def categories(lang): return CATEGORIES.get(lang, ["one", "other"])

STR = r'"((?:[^"\\]|\\.)*)"'
def unesc(s):
    return re.sub(r'\\(.)', lambda m: {'n': '\n'}.get(m.group(1), m.group(1)), s)

def keys():
    """(texts, plurals): plain texts, and plural texts keyed by their English 'other' form."""
    texts, plurals = set(), set()
    for f in [f for d in srcs for f in d.rglob("*.kt")]:
        src = re.sub(r'/\*.*?\*/|(?<!:)//[^\n]*', '', f.read_text(encoding="utf-8"), flags=re.S)
        for m in re.finditer(r'\btp\(\s*' + STR + r'\s*,\s*' + STR, src): plurals.add(unesc(m.group(2)))
        for m in re.finditer(r'\bt\(' + STR, src): texts.add(unesc(m.group(1)))
    return texts, plurals

def filled(value): return isinstance(value, str) and bool(value.strip())

def done(value, lang, plural):
    """Whether the app can use this entry (as I18n.parse reads it): the right type for its key, and no blank text."""
    if plural: return isinstance(value, dict) and all(filled(value.get(c)) for c in categories(lang))
    return filled(value)

def empty(lang, plural):
    return {c: "" for c in categories(lang)} if plural else ""

def main():
    texts, plurals = keys()
    everything = texts | plurals
    if "--new" in sys.argv:
        code = sys.argv[sys.argv.index("--new") + 1]
        dest.mkdir(parents=True, exist_ok=True)
        f = dest / f"{code}.json"
        if f.exists(): sys.exit(f"{f} exists; use --fill")
        f.write_text(json.dumps({x: empty(code, x in plurals) for x in sorted(everything)}, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print("created", f); return
    bad = False
    for f in sorted(dest.glob("*.json")):
        lang = f.stem
        d = json.loads(f.read_text(encoding="utf-8"))
        extra = sorted(d.keys() - everything)
        if "--fill" in sys.argv:
            for k in everything:
                if k not in d: d[k] = empty(lang, k in plurals)
                elif k in plurals and isinstance(d[k], dict):
                    for c in categories(lang): d[k].setdefault(c, "")
            f.write_text(json.dumps(dict(sorted(d.items())), ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        todo = [k for k in everything if not done(d.get(k), lang, k in plurals)]
        print(f"{lang}: {len(everything) - len(todo)}/{len(everything)} translated, {len(extra)} no longer used")
        for e in extra: print("  unused:", repr(e))
        if extra: bad = True
    if "--check" in sys.argv and bad: sys.exit(1)

if __name__ == "__main__": main()
