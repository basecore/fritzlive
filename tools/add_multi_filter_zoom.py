#!/usr/bin/env python3
# Mehrfachauswahl im Geraetefilter und Karten-Zoom auf alle verwendeten Laender.
import io, re, sys

BASE = "app/src/main/java/net/fritzlive/viewer/"
MAIN = BASE + "MainActivity.java"
MAP = BASE + "MapActivity.java"

INCLUDED = """    private boolean included(String mac) {
        return !hidden(mac) && (focusSet.isEmpty() || (mac != null && focusSet.contains(mac.toLowerCase(Locale.ROOT))));
    }"""

FOCUS = """    private void focusDevice(Engine.DevView device) {
        focusSet.clear();
        if (device != null) focusSet.add(device.mac.toLowerCase(Locale.ROOT));
        syncFocus();
        render();
    }

    private void syncFocus() {
        focusedMac = focusSet.isEmpty() ? "" : focusSet.iterator().next();
        focusedName = focusSet.size() > 1 ? focusSet.size() + " Geräte" : focusedMac;
        prefs.edit().putString("focus_macs", String.join(",", focusSet)).apply();
    }

    private String scopeLabel() {
        if (focusSet.isEmpty()) return "Gerätefilter: Alle sichtbaren Geräte";
        List<String> names = new ArrayList<>();
        for (String mac : focusSet) {
            String nm = mac;
            for (Engine.DevView d : last.devs) {
                if (d.mac.equalsIgnoreCase(mac)) { nm = d.name; break; }
            }
            names.add(nm);
        }
        String joined = String.join(", ", names);
        if (joined.length() > 60) joined = joined.substring(0, 57) + "…";
        return "Gerätefilter (" + names.size() + "): " + joined;
    }"""

CHOOSE = """    private void chooseDevice() {
        final List<Engine.DevView> devices = new ArrayList<>();
        for (Engine.DevView d : last.devs) if (!hidden(d.mac)) devices.add(d);
        devices.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        if (devices.isEmpty()) { toast("Noch keine Geräte erfasst"); return; }
        final String[] labels = new String[devices.size()];
        final boolean[] checked = new boolean[devices.size()];
        for (int i = 0; i < devices.size(); i++) {
            Engine.DevView d = devices.get(i);
            labels[i] = d.name + " · " + d.ip;
            checked[i] = focusSet.contains(d.mac.toLowerCase(Locale.ROOT));
        }
        new AlertDialog.Builder(this).setTitle("Geräte für diese Ansicht")
                .setMultiChoiceItems(labels, checked, (dlg, i, on) -> checked[i] = on)
                .setPositiveButton("Übernehmen", (dlg, w) -> {
                    for (int i = 0; i < devices.size(); i++) {
                        String key = devices.get(i).mac.toLowerCase(Locale.ROOT);
                        if (checked[i]) focusSet.add(key); else focusSet.remove(key);
                    }
                    syncFocus();
                    render();
                })
                .setNeutralButton("Alle anzeigen", (dlg, w) -> { focusSet.clear(); syncFocus(); render(); })
                .setNegativeButton("Abbrechen", null).show();
    }

"""

def sub(src, pattern, repl, label):
    out, n = re.subn(pattern, lambda _m: repl, src, count=1, flags=re.S)
    if n != 1:
        sys.exit("Nicht gefunden: " + label)
    return out

with io.open(MAIN, encoding="utf-8") as fh:
    m = fh.read()

if "focusSet" not in m:
    a = 'private String focusedMac = "", focusedName = "";'
    if a not in m:
        sys.exit("Nicht gefunden: focusedMac")
    m = m.replace(a, a + "\n    private final java.util.Set<String> focusSet = new java.util.LinkedHashSet<>();", 1)
    b = 'showLocal = prefs.getBoolean("show_local", false);'
    if b not in m:
        sys.exit("Nicht gefunden: show_local")
    m = m.replace(b, b + '\n        for (String k : prefs.getString("focus_macs", "").split(",")) if (!k.trim().isEmpty()) focusSet.add(k.trim());\n        focusedMac = focusSet.isEmpty() ? "" : focusSet.iterator().next();\n        focusedName = focusedMac;', 1)
    m = sub(m, r"    private boolean included\(String mac\) \{.*?\n    \}", INCLUDED, "included")
    m = sub(m, r"    private void focusDevice\(Engine\.DevView device\) \{.*?\n    \}", FOCUS, "focusDevice")
    m = sub(m, r"    private void chooseDevice\(\) \{.*?\n    \}\n\n", CHOOSE, "chooseDevice")
    m = sub(m, r"deviceScope\.setText\(focusedMac\.isEmpty\(\)[^;]*;", "deviceScope.setText(scopeLabel());", "deviceScope")
    old = "                    if (focusedMac.equalsIgnoreCase(d.mac)) focusDevice(null);\n                    else render();"
    if old in m:
        m = m.replace(old, "                    focusSet.remove(key);\n                    syncFocus();\n                    render();", 1)
    old2 = "filter.setOnClickListener(x -> filterDevices());\n        box.addView(filter);"
    if old2 in m:
        m = m.replace(old2, "filter.setOnClickListener(x -> chooseDevice());\n        box.addView(filter);\n        TextView hide = tv(\"Geräte aus-/einblenden\", 13, MINT);\n        hide.setPadding(0, dp(8), 0, dp(8));\n        hide.setOnClickListener(x -> filterDevices());\n        box.addView(hide);", 1)
    with io.open(MAIN, "w", encoding="utf-8") as fh:
        fh.write(m)

with io.open(MAP, encoding="utf-8") as fh:
    j = fh.read()
if "fitBounds" not in j:
    for old, new in (
        ("var missing=[];", "var missing=[],pts=[];"),
        ("var color=col(f);", "var color=col(f);pts.push(p);"),
        ("  info.innerText='Heat nach '", "  if(pts.length==1){map.setView(pts[0],4);}else if(pts.length>1){map.fitBounds(L.latLngBounds(pts),{padding:[60,60],maxZoom:6});}\n  info.innerText='Heat nach '"),
    ):
        if old not in j:
            sys.exit("Nicht gefunden in MapActivity: " + old)
        j = j.replace(old, new, 1)
    with io.open(MAP, "w", encoding="utf-8") as fh:
        fh.write(j)
print("Mehrfach-Geraetefilter und Karten-Zoom angewendet")
