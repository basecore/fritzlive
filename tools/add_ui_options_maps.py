#!/usr/bin/env python3
from pathlib import Path
import re
root = Path(__file__).resolve().parents[1]
main_path = root / "app/src/main/java/net/fritzlive/viewer/MainActivity.java"
heat_path = root / "app/src/main/java/net/fritzlive/viewer/HeatActivity.java"
m = main_path.read_text(encoding="utf-8")
old = '''        TextView views = tv("Ansicht und ausgeblendete Geräte", 13, MINT);
        views.setPadding(0, dp(12), 0, dp(8));
        views.setOnClickListener(x -> displayOptions());
        box.addView(views);
        return box;'''
new = '''        TextView filter = tv("Geräte filtern", 13, MINT);
        filter.setPadding(0, dp(12), 0, dp(8));
        filter.setOnClickListener(x -> filterDevices());
        box.addView(filter);
        TextView reset = tv("Daten zurücksetzen", 13, RED);
        reset.setPadding(0, dp(8), 0, dp(8));
        reset.setOnClickListener(x -> resetData());
        box.addView(reset);
        TextView views = tv("Weitere Ansichtsoptionen", 13, MINT);
        views.setPadding(0, dp(8), 0, dp(8));
        views.setOnClickListener(x -> displayOptions());
        box.addView(views);
        return box;'''
if old not in m: raise SystemExit("Optionsblock nicht gefunden")
m = m.replace(old, new, 1)
m, n = re.subn(r'''\.setNeutralButton\("Geräte filtern", \(dlg, w\) -> filterDevices\(\)\)\n\s*\.setNegativeButton\("Daten zurücksetzen", \(dlg, w\) -> resetData\(\)\)\n\s*\.setPositiveButton\("Fertig", null\)\.show\(\);''', '.setPositiveButton("Fertig", null).show();', m, count=1)
if n != 1: raise SystemExit("Doppelte Optionen nicht gefunden")
main_path.write_text(m, encoding="utf-8")
h = heat_path.read_text(encoding="utf-8")
if "import android.content.Intent;" not in h: h = h.replace("import android.app.Activity;", "import android.app.Activity;\nimport android.content.Intent;", 1)
if "import android.net.Uri;" not in h: h = h.replace("import android.os.Bundle;", "import android.net.Uri;\nimport android.os.Bundle;", 1)
if "private Button mapBtn;" not in h: h = h.replace("private TextView status, metricBtn;", "private TextView status, metricBtn;\n    private Button mapBtn;", 1)
if "mapBtn = new Button(this);" not in h:
    block = '''        mapBtn = new Button(this);
        mapBtn.setAllCaps(false);
        mapBtn.setText("OpenStreetMap öffnen");
        mapBtn.setTextSize(13);
        mapBtn.setTextColor(DARK);
        mapBtn.setBackground(round(MINT, 10));
        mapBtn.setOnClickListener(v -> {
            String q = adapter.rows.isEmpty() ? "Welt" : adapter.rows.get(0).name;
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.openstreetmap.org/search?query=" + Uri.encode(q)));
            startActivity(i);
        });
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-1, -2);
        mlp.setMargins(0, dp(8), 0, 0);
        root.addView(mapBtn, mlp);
        setContentView(root);'''
    h = h.replace("        setContentView(root);", block, 1)
if 'mapBtn.setText("OpenStreetMap' not in h:
    h = h.replace('        adapter.rows.clear();\n        adapter.rows.addAll(rows);', '        adapter.rows.clear();\n        adapter.rows.addAll(rows);\n        if (mapBtn != null) mapBtn.setText("OpenStreetMap: " + (rows.isEmpty() ? "Welt" : rows.get(0).name));', 1)
heat_path.write_text(h, encoding="utf-8")
print("FritzLive: Optionen entwirrt und OpenStreetMap-Schaltfläche ergänzt.")
