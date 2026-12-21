#!/usr/bin/env python3
"""Keeps translation files in step with the source.

  tools/i18n.py            list the texts each language is missing / has left over
  tools/i18n.py --fill     add missing texts to every language file with an empty value (untranslated = English)
  tools/i18n.py --new fr   start a language file (every text, empty)
  tools/i18n.py --check    exit 1 if a language file has a text that is no longer in the source
"""
import json, re, sys, pathlib
root = pathlib.Path(__file__).resolve().parent.parent
srcs = [root / "shared/src/commonMain/kotlin", root / "app/src/main"]
dest = root / "shared/src/commonMain/composeResources/files/i18n"

def unesc(s):
    return re.sub(r'\\(.)', lambda m: {'n': '\n'}.get(m.group(1), m.group(1)), s)

def keys():
    found = set()
    for f in [f for d in srcs for f in d.rglob("*.kt")]:
        for m in re.finditer(r'\bt\("((?:[^"\\]|\\.)*)"', f.read_text()):
            found.add(unesc(m.group(1)))
    return found

def main():
    k = keys()
    if "--new" in sys.argv:
        code = sys.argv[sys.argv.index("--new") + 1]
        dest.mkdir(parents=True, exist_ok=True)
        f = dest / f"{code}.json"
        if f.exists(): sys.exit(f"{f} exists; use --fill")
        f.write_text(json.dumps({x: "" for x in sorted(k)}, ensure_ascii=False, indent=2) + "\n")
        print("created", f); return
    bad = False
    for f in sorted(dest.glob("*.json")):
        d = json.loads(f.read_text())
        missing = sorted(k - d.keys()); extra = sorted(d.keys() - k)
        if "--fill" in sys.argv:
            for m in missing: d[m] = ""
            f.write_text(json.dumps(dict(sorted(d.items())), ensure_ascii=False, indent=2) + "\n")
        todo = [m for m in k if not d.get(m)]
        print(f"{f.stem}: {len(k) - len(todo)}/{len(k)} translated, {len(extra)} no longer used")
        for e in extra: print("  unused:", repr(e))
        if extra: bad = True
    if "--check" in sys.argv and bad: sys.exit(1)

main()
