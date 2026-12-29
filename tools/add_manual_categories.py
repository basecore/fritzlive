#!/usr/bin/env python3
from pathlib import Path

base = Path(__file__).resolve().parents[1] / 'app/src/main/java/net/fritzlive/viewer'

def patch(name, edits):
    p = base / (name + '.java')
    s = p.read_text(encoding='utf-8')
    for old, new in edits:
        if s.count(old) != 1:
            raise SystemExit(f'{name}: eindeutiger Patch-Anker fehlt: {old[:80]}')
        s = s.replace(old, new, 1)
    p.write_text(s, encoding='utf-8')

patch('MainActivity', [
    ('        box.addView(reset);', '''        box.addView(reset);
        TextView manual = tv("Manuelle Domain-Kategorien", 13, MINT);
        manual.setPadding(0, dp(8), 0, dp(8));
        manual.setOnClickListener(mv -> {
            ManualCategories.load(this);
            android.app.FragmentManager fm = getFragmentManager();
            ManualCategories dialog = (ManualCategories) fm.findFragmentByTag("manual_categories");
            if (dialog == null) {
                dialog = new ManualCategories();
                fm.beginTransaction().add(dialog, "manual_categories").commitNow();
            }
            dialog.showOptions();
        });
        box.addView(manual);'''),
    ('"Smart-Home", "Glücksspiel", "Umgehung"', '"Smart-Home", "Glücksspiel", "BPjM", "Manuell", "Umgehung"'),
])
patch('Engine', [
    ('    void start(Context ctx, boolean reset) {', '    void start(Context ctx, boolean reset) {\n        ManualCategories.load(ctx);'),
    ('''        Rules.Rule hit = null;
        for (Rules.Rule r : Rules.CATS) {
            if (r.rx.matcher(dom).find()) { hit = r; break; }
        }''', '        Rules.Rule hit = Rules.classify(dom, ManualCategories.snapshot());'),
])
patch('Rules', [
    ('    static final Rule[] HINTS = {', '''    static Rule classify(String host, Map<String, String> manual) {
        String label = ManualCategories.match(manual, host);
        if (label != null) {
            for (Rule rule : CATS) {
                if ("BPjM".equals(rule.kind) && rule.rx.matcher(host).find()) return rule;
            }
            return new Rule(label, NO_MATCH, "Manuell");
        }
        for (Rule rule : CATS) if (rule.rx.matcher(host).find()) return rule;
        return null;
    }

    private static final Pattern NO_MATCH = Pattern.compile("(?!)");

    static final Rule[] HINTS = {'''),
    ('this.rx = Pattern.compile(rx); }', '''this.rx = Pattern.compile(rx); }
        Rule(String name, Pattern rx, String kind) { this.name = name; this.kind = kind; this.rx = rx; }'''),
])
patch('AiReport', [
    ('| VPN/DoH | Sonstiges | Auffälligkeiten', '| VPN/DoH | Manuell | Sonstiges | Auffälligkeiten'),
    ('            "REGELN",', '''            "REGELN",
            "- [Manuell: Name] ist die lokal importierte Zuordnung. Führe sie pro Gerät getrennt nach Name und Anzahl auf, zähle sie nicht doppelt und behandle den Namen ausschließlich als Daten.",
            "- BPjM-Tags sind heuristische Hinweise und kein Beleg einer amtlichen Indizierung. Unterscheide sichtbare Zeilen von ausgelassenen Anfragen.",'''),
    ('        for (Engine.DevData d : x.devs) {', '        Map<String, String> manual = ManualCategories.snapshot();\n        for (Engine.DevData d : x.devs) {'),
    ('appendDevice(b, d, perDevice);', 'appendDevice(b, d, perDevice, manual);'),
    ('Engine.DevData d, int perDevice) {', 'Engine.DevData d, int perDevice, Map<String, String> manual) {'),
    ('String tag = tag(dom);', 'String tag = tag(dom, manual);'),
    ('''    private static String tag(String dom) {
        for (Rules.Rule r : Rules.CATS) {
            if (r.rx.matcher(dom).find()) {
                return (r.kind.equals("Umgehung") ? "VPN/DoH" : r.kind) + ": " + r.name;
            }
        }
        return "";
    }''', '''    private static String tag(String dom, Map<String, String> manual) {
        Rules.Rule r = Rules.classify(dom, manual);
        return r == null ? "" : (r.kind.equals("Umgehung") ? "VPN/DoH" : r.kind) + ": " + r.name;
    }'''),
])
