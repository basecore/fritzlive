#!/usr/bin/env python3
"""Fügt den Tab "Länder" in MainActivity ein, ohne Patch-Kontext."""
import io, sys

PATH = "app/src/main/java/net/fritzlive/viewer/MainActivity.java"

JAVA = r"""
    private static final class Land {
        String cc = "", name = "";
        long reqs, bytes;
        final java.util.LinkedHashSet<String> domains = new java.util.LinkedHashSet<>();
    }

    private void renderLands(Engine.Snap s) {
        Map<String, Land> by = new java.util.LinkedHashMap<>();
        int unknown = 0;
        for (Engine.DomView d : s.doms) {
            if (d.cc == null || d.cc.isEmpty()) { unknown++; continue; }
            Land l = by.get(d.cc);
            if (l == null) {
                l = new Land();
                l.cc = d.cc;
                l.name = d.country == null || d.country.isEmpty()
                        ? new Locale("", d.cc).getDisplayCountry(Locale.GERMAN) : d.country;
                by.put(d.cc, l);
            }
            l.reqs += d.count;
            l.bytes += d.up + d.down;
            l.domains.add(d.domain);
        }
        List<Land> rows = new ArrayList<>(by.values());
        final int m = landMetric;
        java.util.Collections.sort(rows, (a, b) -> m == 0 ? Long.compare(b.reqs, a.reqs) : Long.compare(b.bytes, a.bytes));
        landAdapter.rows.clear();
        landAdapter.rows.addAll(rows);
        landAdapter.notifyDataSetChanged();
        long total = 0;
        for (Land l : rows) total += m == 0 ? l.reqs : l.bytes;
        landMax = rows.isEmpty() ? 1 : Math.max(1, m == 0 ? rows.get(0).reqs : rows.get(0).bytes);
        empty.setText(rows.isEmpty()
                ? "Noch keine Länder bekannt. Läuft der Mitschnitt?"
                : rows.size() + " Länder · " + (m == 0 ? "Heat nach Anfragen"
                        : "Heat nach " + human(total) + " gesamt")
                        + (unknown > 0 ? " · " + unknown + " Domains ohne Land" : ""));
    }

    private long landMax = 1;

    private static int heatColor(double f) {
        f = Math.max(0, Math.min(1, f));
        int a, b;
        double t;
        if (f < 0.5) { a = MINT; b = AMBER; t = f / 0.5; }
        else { a = AMBER; b = RED; t = (f - 0.5) / 0.5; }
        int r = (int) (((a >> 16) & 0xff) + t * (((b >> 16) & 0xff) - ((a >> 16) & 0xff)));
        int g = (int) (((a >> 8) & 0xff) + t * (((b >> 8) & 0xff) - ((a >> 8) & 0xff)));
        int bl = (int) ((a & 0xff) + t * ((b & 0xff) - (a & 0xff)));
        return 0xff000000 | (r << 16) | (g << 8) | bl;
    }

    private final class LandAdapter extends BaseAdapter {
        final List<Land> rows = new ArrayList<>();
        public int getCount() { return rows.size(); }
        public Object getItem(int i) { return rows.get(i); }
        public long getItemId(int i) { return i; }

        public View getView(int i, View v, ViewGroup parent) {
            LinearLayout card;
            TextView[] t;
            if (v == null) {
                card = col();
                card.setPadding(dp(12), dp(9), dp(12), dp(9));
                t = new TextView[]{tv("", 16, TEXT), tv("", 12, SUB), tv("", 13, MINT)};
                t[0].setTypeface(null, Typeface.BOLD);
                for (TextView x : t) card.addView(x);
                card.setTag(t);
            } else {
                card = (LinearLayout) v;
                t = (TextView[]) v.getTag();
            }
            Land l = rows.get(i);
            long val = landMetric == 0 ? l.reqs : l.bytes;
            double f = (double) val / Math.max(1, landMax);
            int col = heatColor(f);
            card.setBackground(round(f > 0.66 ? CARD2 : CARD, 12));
            t[0].setTextColor(col);
            String flag = Geo.flag(l.cc);
            t[0].setText((flag.isEmpty() ? "" : flag + "  ") + (l.name.isEmpty() ? l.cc : l.name) + "  ·  " + l.cc);
            int blocks = (int) Math.round(f * 10);
            StringBuilder bar = new StringBuilder();
            for (int k = 0; k < 10; k++) bar.append(k < blocks ? "█" : "·");
            t[1].setText(l.reqs + " Anfragen  ·  " + l.domains.size() + " Domains  ·  " + human(l.bytes));
            t[2].setTextColor(col);
            t[2].setText(bar + "  " + Math.round(f * 100) + " %  ·  "
                    + (landMetric == 0 ? "Anfragen" : "Daten"));
            return card;
        }
    }
"""

REPLACEMENTS = [
    ('    private final HistAdapter histAdapter = new HistAdapter();',
     '    private final HistAdapter histAdapter = new HistAdapter();\n'
     '    private final LandAdapter landAdapter = new LandAdapter();\n'
     '    private int landMetric = 0;\n'
     '    private TextView tabLands;'),
    ('        tabHistory = tab(tabs, "Verlauf");',
     '        tabHistory = tab(tabs, "Verlauf");\n        tabLands = tab(tabs, "Länder");'),
    ('        tabHistory.setOnClickListener(v -> switchTab(3));',
     '        tabHistory.setOnClickListener(v -> switchTab(3));\n'
     '        tabLands.setOnClickListener(v -> switchTab(4));\n'
     '        tabLands.setOnLongClickListener(v -> {\n'
     '            landMetric = (landMetric + 1) % 2;\n'
     '            toast("Länder: Heat nach " + (landMetric == 0 ? "Anfragen" : "Datenmenge"));\n'
     '            switchTab(4);\n'
     '            return true;\n'
     '        });'),
    ('            if (mode == 2) deviceDialog(devAdapter.rows.get(i));',
     '            if (mode == 4) return;\n'
     '            if (mode == 2) deviceDialog(devAdapter.rows.get(i));'),
    ('        styleTab(tabHistory, m == 3);',
     '        styleTab(tabHistory, m == 3);\n        styleTab(tabLands, m == 4);'),
    ('        filter.setVisibility(m == 2 ? View.GONE : View.VISIBLE);',
     '        filter.setVisibility(m == 2 || m == 4 ? View.GONE : View.VISIBLE);'),
    ('list.setAdapter(m == 0 ? evAdapter : m == 1 ? domAdapter : m == 2 ? devAdapter : histAdapter);',
     'list.setAdapter(m == 0 ? evAdapter : m == 1 ? domAdapter : m == 2 ? devAdapter : m == 4 ? landAdapter : histAdapter);'),
    ('        TextView t = tv(text, 14, TEXT);', '        TextView t = tv(text, 12, TEXT);'),
    ('        tabEvents = tab(tabs, "Ereignisse");', '        tabEvents = tab(tabs, "Events");'),
    ('    private void eventDialog(Engine.Ev e) {', JAVA + '\n    private void eventDialog(Engine.Ev e) {'),
]

with io.open(PATH, encoding="utf-8") as fh:
    src = fh.read()

missing = [a for a, _ in REPLACEMENTS if a not in src]
if missing:
    sys.exit("Anker nicht gefunden: " + " | ".join(m[:60] for m in missing))
if "landAdapter" in src:
    print("Länder-Tab bereits vorhanden")
    sys.exit(0)

for old, new in REPLACEMENTS:
    src = src.replace(old, new, 1)

with io.open(PATH, "w", encoding="utf-8") as fh:
    fh.write(src)
print("Länder-Tab eingefügt")
