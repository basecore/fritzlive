#!/usr/bin/env python3
"""Länder-Details, Gesamt-Traffic und zusätzliche Sortierungen."""
import io, sys

PATH = "app/src/main/java/net/fritzlive/viewer/MainActivity.java"

METHODS = r"""
    private void landDialog(Land l) {
        long up = 0, down = 0;
        for (Engine.DomView d : l.doms) { up += d.up; down += d.down; }
        List<Engine.DomView> byReq = new ArrayList<>(l.doms);
        java.util.Collections.sort(byReq, (a, b) -> Long.compare(b.count, a.count));
        List<Engine.DomView> byTraffic = new ArrayList<>(l.doms);
        java.util.Collections.sort(byTraffic, (a, b) -> Long.compare(b.up + b.down, a.up + a.down));
        StringBuilder sb = new StringBuilder();
        sb.append(l.reqs).append(" Anfragen · ").append(l.doms.size()).append(" Domains\n")
                .append("↑").append(human(up)).append("  ↓").append(human(down)).append("\n\nMeiste Anfragen\n");
        for (int i = 0; i < byReq.size() && i < 10; i++) {
            Engine.DomView d = byReq.get(i);
            sb.append(i + 1).append(". ").append(d.domain).append("\n    ×").append(d.count)
                    .append(" · ").append(human(d.up + d.down)).append("\n");
        }
        sb.append("\nMeister Traffic\n");
        for (int i = 0; i < byTraffic.size() && i < 10; i++) {
            Engine.DomView d = byTraffic.get(i);
            sb.append(i + 1).append(". ").append(d.domain).append("\n    ↑").append(human(d.up))
                    .append(" ↓").append(human(d.down)).append(" · ×").append(d.count).append("\n");
        }
        String flag = Geo.flag(l.cc);
        new AlertDialog.Builder(this)
                .setTitle((flag.isEmpty() ? "" : flag + " ") + (l.name.isEmpty() ? l.cc : l.name))
                .setMessage(sb.toString()).setPositiveButton("Schließen", null).show();
    }

    private void showSort2() {
        final int tab = mode;
        final String[] options;
        final int selected;
        if (tab == 0) {
            options = new String[]{"Neueste zuerst", "Älteste zuerst", "Häufigste zuerst", "Domain A–Z"};
            selected = sortEv;
        } else if (tab == 1) {
            options = new String[]{"Anzahl der Anfragen", "Datenmenge gesamt", "Domain A–Z", "Zuletzt aufgerufen", "Upload", "Download"};
            selected = sortDom;
        } else if (tab == 2) {
            options = new String[]{"Paketanzahl", "Datenmenge gesamt", "Gerätename A–Z", "Upload", "Download", "Zuletzt aktiv"};
            selected = sortDev;
        } else if (tab == 3) {
            options = new String[]{"Neueste zuerst", "Älteste zuerst", "Domain A–Z"};
            selected = sortHist;
        } else {
            options = new String[]{"Anfragen (Heat)", "Traffic (Heat)", "Zuletzt aktiv", "Land A–Z"};
            selected = landSort;
        }
        new AlertDialog.Builder(this).setTitle("Sortieren nach")
                .setSingleChoiceItems(options, selected, (dialog, i) -> {
                    if (tab == 0) sortEv = i;
                    else if (tab == 1) sortDom = i;
                    else if (tab == 2) sortDev = i;
                    else if (tab == 3) sortHist = i;
                    else { landSort = i; landMetric = i == 1 ? 1 : 0; }
                    dialog.dismiss();
                    switchTab(tab);
                }).setNegativeButton("Abbrechen", null).show();
    }

"""

# (alt, neu, alle Vorkommen ersetzen?)
REPL = [
    ('    private int landMetric = 0;',
     '    private int landMetric = 0, landSort = 0, sortEv = 0;', False),
    ('        final java.util.LinkedHashSet<String> domains = new java.util.LinkedHashSet<>();',
     '        final java.util.LinkedHashSet<String> domains = new java.util.LinkedHashSet<>();\n'
     '        String last = "";\n'
     '        final List<Engine.DomView> doms = new ArrayList<>();', False),
    ('            l.domains.add(d.domain);',
     '            l.domains.add(d.domain);\n'
     '            l.doms.add(d);\n'
     '            if (d.last != null && d.last.compareTo(l.last) > 0) l.last = d.last;', False),
    ('        java.util.Collections.sort(rows, (a, b) -> m == 0 ? Long.compare(b.reqs, a.reqs) : Long.compare(b.bytes, a.bytes));',
     '        java.util.Collections.sort(rows, (a, b) -> {\n'
     '            if (landSort == 2) return b.last.compareTo(a.last);\n'
     '            if (landSort == 3) return a.name.compareToIgnoreCase(b.name);\n'
     '            return m == 0 ? Long.compare(b.reqs, a.reqs) : Long.compare(b.bytes, a.bytes);\n'
     '        });', False),
    ('        landMax = rows.isEmpty() ? 1 : Math.max(1, m == 0 ? rows.get(0).reqs : rows.get(0).bytes);',
     '        landMax = 1;\n'
     '        for (Land x : rows) landMax = Math.max(landMax, m == 0 ? x.reqs : x.bytes);', False),
    ('            landMetric = (landMetric + 1) % 2;\n',
     '            landMetric = (landMetric + 1) % 2;\n            landSort = landMetric;\n', False),
    ('            if (mode == 4) return;\n',
     '            if (mode == 4) {\n                landDialog(landAdapter.rows.get(i));\n                return;\n            }\n', False),
    ('btnSort.setOnClickListener(v -> showSort());',
     'btnSort.setOnClickListener(v -> showSort2());', False),
    ('btnSort.setVisibility(m == 0 || m == 4 ? View.GONE : View.VISIBLE);',
     'btnSort.setVisibility(View.VISIBLE);', False),
    ('    private void render() {\n        if (mode == 4) {\n            renderLands(last);\n            return;\n        }\n',
     '    private void render() {\n', False),
    ('        String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);\n',
     '        if (mode == 4) {\n            renderLands(s);\n            return;\n        }\n'
     '        String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);\n', False),
    ('deviceScope.setVisibility(mode == 1 ? View.GONE : View.VISIBLE);',
     'deviceScope.setVisibility(mode == 1 || mode == 4 ? View.GONE : View.VISIBLE);', False),
    ('        statPk.setText(String.valueOf(s.packets));\n',
     '        long totUp = 0, totDown = 0;\n'
     '        for (Engine.DevView dv : s.devs) { totUp += dv.up; totDown += dv.down; }\n'
     '        statusTv.append("\\nTraffic gesamt: ↑" + human(totUp) + " ↓" + human(totDown));\n'
     '        statPk.setText(String.valueOf(s.packets));\n', False),
    ('mode == 4 ? 1000 : mode == 1 ? 400 : 0', 'mode == 4 || mode == 1 ? 1000 : 0', True),
    ('m == 4 ? 1000 : m == 1 ? 400 : 0', 'm == 4 || m == 1 ? 1000 : 0', True),
    ('            evAdapter.notifyDataSetChanged();',
     '            if (sortEv == 1) java.util.Collections.reverse(evAdapter.rows);\n'
     '            else if (sortEv == 2) java.util.Collections.sort(evAdapter.rows, (a, b) -> Integer.compare(b.count, a.count));\n'
     '            else if (sortEv == 3) java.util.Collections.sort(evAdapter.rows, (a, b) -> a.domain.compareToIgnoreCase(b.domain));\n'
     '            evAdapter.notifyDataSetChanged();', False),
    ('            if (sortDom == 2) java.util.Collections.sort(domAdapter.rows, (a, b) -> a.domain.compareToIgnoreCase(b.domain));',
     '            if (sortDom == 2) java.util.Collections.sort(domAdapter.rows, (a, b) -> a.domain.compareToIgnoreCase(b.domain));\n'
     '            else if (sortDom == 3) java.util.Collections.sort(domAdapter.rows, (a, b) -> b.last.compareTo(a.last));\n'
     '            else if (sortDom == 4) java.util.Collections.sort(domAdapter.rows, (a, b) -> Long.compare(b.up, a.up));\n'
     '            else if (sortDom == 5) java.util.Collections.sort(domAdapter.rows, (a, b) -> Long.compare(b.down, a.down));', False),
    ('            else if (sortDev == 2) java.util.Collections.sort(devAdapter.rows, (a, b) -> a.name.compareToIgnoreCase(b.name));',
     '            else if (sortDev == 2) java.util.Collections.sort(devAdapter.rows, (a, b) -> a.name.compareToIgnoreCase(b.name));\n'
     '            else if (sortDev == 3) java.util.Collections.sort(devAdapter.rows, (a, b) -> Long.compare(b.up, a.up));\n'
     '            else if (sortDev == 4) java.util.Collections.sort(devAdapter.rows, (a, b) -> Long.compare(b.down, a.down));\n'
     '            else if (sortDev == 5) java.util.Collections.sort(devAdapter.rows, (a, b) -> b.last.compareTo(a.last));', False),
    ('            if (sortHist == 1) java.util.Collections.reverse(histAdapter.rows);',
     '            if (sortHist == 1) java.util.Collections.reverse(histAdapter.rows);\n'
     '            else if (sortHist == 2) java.util.Collections.sort(histAdapter.rows, (a, b) -> a.domain.compareToIgnoreCase(b.domain));', False),
    ('    private void eventDialog(Engine.Ev e) {',
     METHODS + '    private void eventDialog(Engine.Ev e) {', False),
]

with io.open(PATH, encoding="utf-8") as fh:
    src = fh.read()
if "landDialog(" in src:
    print("Länder-Details bereits vorhanden")
    sys.exit(0)
missing = [a for a, _, _ in REPL if a not in src]
if missing:
    sys.exit("Anker nicht gefunden: " + " | ".join(m.strip()[:80] for m in missing))
for old, new, every in REPL:
    src = src.replace(old, new) if every else src.replace(old, new, 1)
with io.open(PATH, "w", encoding="utf-8") as fh:
    fh.write(src)
print("Länder-Details eingefügt")
