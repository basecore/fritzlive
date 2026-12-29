#!/usr/bin/env python3
"""Ergänzt den Länder-Tab: render-Zweig, Domaindaten, Statuszeile."""
import io, sys

PATH = "app/src/main/java/net/fritzlive/viewer/MainActivity.java"

REPL = [
    ('    private void render() {\n',
     '    private void render() {\n        if (mode == 4) {\n            renderLands(last);\n            return;\n        }\n'),
    ('Engine.I.snapshot(mode == 1 ? 400 : 0,',
     'Engine.I.snapshot(mode == 4 ? 1000 : mode == 1 ? 400 : 0,'),
    ('Engine.I.snapshot(m == 1 ? 400 : 0,',
     'Engine.I.snapshot(m == 4 ? 1000 : m == 1 ? 400 : 0,'),
    ('btnSort.setVisibility(m == 0 ? View.GONE : View.VISIBLE);',
     'btnSort.setVisibility(m == 0 || m == 4 ? View.GONE : View.VISIBLE);'),
    ('geoStatus.setVisibility(m == 1 ? View.VISIBLE : View.GONE);',
     'geoStatus.setVisibility(m == 1 || m == 4 ? View.VISIBLE : View.GONE);'),
    ('        landMax = rows.isEmpty() ? 1 : Math.max(1, m == 0 ? rows.get(0).reqs : rows.get(0).bytes);\n',
     '        landMax = rows.isEmpty() ? 1 : Math.max(1, m == 0 ? rows.get(0).reqs : rows.get(0).bytes);\n'
     '        geoStatus.setText(rows.size() + " Länder · "\n'
     '                + (m == 0 ? "Heat nach Anfragen" : "Heat nach Datenmenge (" + human(total) + ")")\n'
     '                + (unknown > 0 ? " · " + unknown + " Domains ohne Land" : "") + "\\n" + Geo.I.diagnostic());\n'),
]

with io.open(PATH, encoding="utf-8") as fh:
    src = fh.read()
if "renderLands(last)" in src:
    print("Korrektur bereits vorhanden")
    sys.exit(0)
missing = [a for a, _ in REPL if a not in src]
if missing:
    sys.exit("Anker nicht gefunden: " + " | ".join(m.strip()[:70] for m in missing))
for old, new in REPL:
    src = src.replace(old, new, 1)
with io.open(PATH, "w", encoding="utf-8") as fh:
    fh.write(src)
print("Länder-Korrektur eingefügt")
