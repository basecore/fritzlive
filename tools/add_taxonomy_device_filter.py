#!/usr/bin/env python3
from pathlib import Path
import re
root = Path(__file__).resolve().parents[1]
rules_path = root / "app/src/main/java/net/fritzlive/viewer/Rules.java"
main_path = root / "app/src/main/java/net/fritzlive/viewer/MainActivity.java"
ai_path = root / "app/src/main/java/net/fritzlive/viewer/AiReport.java"
extra = r'''        new Rule("Glücksspiel/Adult", "casino|bet365|1xbet|porn|xxx|onlyfans|stripchat|chaturbate|livejasmin|dating|viagra|pharmacy", "Glücksspiel"),
        new Rule("Werbung/Tracking-Erweitert", "app-analytics|app-measurement|adjust\\.com|appsflyer|criteo|taboola|outbrain|scorecardresearch|adsrvr|rubiconproject|pubmatic|adnxs|adsystem|amazon-adsystem|graph\\.facebook\\.com|graph-fallback\\.facebook\\.com|analytics\\.tiktok|business-api\\.tiktok|ads\\.tiktok|toblog|tobsnssdk|unityads|applovin|ironsrc|vungle|chartboost|inmobi|admob|adcolony|kochava|singular\\.net|pangle|clarity\\.ms|contentsquare|speedcurve|braze|statsig|usercentrics|onesignal", "Werbung"),
        new Rule("BytePlus VOD/TikTok-Video", "byteplusvod", "Streaming"),
        new Rule("WhatsApp", "whatsapp|wa\\.me", "Messenger"),
        new Rule("Signal", "signal\\.org|whispersystems", "Messenger"),
        new Rule("Telegram", "telegram\\.org|(^|\\.)t\\.me$|telegram\\.me|tdesktop|cdn-telegram", "Messenger"),
        new Rule("Threema", "threema", "Messenger"),
        new Rule("Discord", "discord", "Messenger"),
        new Rule("Skype/Teams", "skype|teams\\.microsoft|teams\\.live", "Messenger"),
        new Rule("Smart-Home/IoT", "tuya|espressif|shelly|meross|ring\\.com|philips-hue|ikea|roborock|rockrobo|nest|miwifi|bosch-smart-home|alexa|device-metrics-us", "Smart-Home"),
        new Rule("Shopping", "(^|\\.)amazon\\.(de|com|co\\.uk|fr|it|es)$|api\\.amazon|data\\.amazon|unagi\\.amazon|kleinanzeigen|ebay|etsy|aliexpress|temu|otto\\.de|idealo|geizhals", "Shopping"),
        new Rule("Betriebssystem/Updates", "apple\\.com|icloud|mzstatic|aaplimg|apple-dns|gspe|gsp-ssl|push-apple|itunes-apple|microsoft\\.com|office\\.net|office\\.com|officeclient|outlook|windowsupdate|msftconnecttest|msftncsi|live\\.com|play\\.googleapis|update\\.googleapis|connectivitycheck|android-context|firebaseremoteconfig|content-autofill|safebrowsing|android\\.googleapis|gstatic|miui|xiaomi|mediatek|dbankcloud|pool\\.ntp|time\\.|supl\\.google|spot-pa\\.googleapis", "System"),
        new Rule("VPN/DoH/Proxy", "cloudflare-dns|dns\\.google|nextdns|quad9|doh\\.|nordvpn|protonvpn|expressvpn|windscribe|hide\\.me|mullvad|tailscale|wireguard|openvpn", "Umgehung"),
        new Rule("Cloud/CDN/Infrastruktur", "akamai|cloudfront|amazonaws|cloudflare|fastly|azure|windows\\.net|gvt1|gvt2|edgekey|edgesuite|llnwd|cdn77|stackpath", "Cloud"),
        new Rule("News/Web", "google\\.(com|de)|wikipedia|heise|spiegel|zeit|sueddeutsche|faz|welt|focus|chip|golem|github|gitlab|stackoverflow|openstreetmap|nominatim|polizei|regensburg|mittelbayerische|tvaktuell|wochenblatt|lebensmittelwarnung", "Seite"),
'''
s = rules_path.read_text(encoding="utf-8")
if "Werbung/Tracking-Erweitert" not in s:
    s = s.replace("static final Rule[] CATS = {", "static final Rule[] CATS = {\n" + extra, 1)
    rules_path.write_text(s, encoding="utf-8")
m = main_path.read_text(encoding="utf-8")
kinds = '''    private static final String[] KINDS = {"Alle", "Streaming", "Spiel", "Social", "Messenger", "Werbung", "System", "Cloud", "Shopping", "Seite", "Smart-Home", "Glücksspiel", "Umgehung", "Lokal", "DHCP", "Neu"};'''
m, n = re.subn(r"    private static final String\[\] KINDS = \{[^}]*\};", kinds, m, count=1)
if n != 1: raise SystemExit("KINDS nicht gefunden")
methods = '''    private int kindColor(String k) {
        switch (k) {
            case "Streaming": return 0xff7cc4ff;
            case "Spiel": return 0xffffb86b;
            case "Social": return 0xffff8fd1;
            case "Messenger": return 0xff7ce8c8;
            case "Werbung": return RED;
            case "System": return 0xff9cc9ff;
            case "Cloud": return 0xffc4a7ff;
            case "Shopping": return 0xffffd666;
            case "Smart-Home": return 0xff9be59b;
            case "Glücksspiel": return 0xffff8a8a;
            case "Umgehung": return AMBER;
            case "DHCP": return 0xffa5b4fc;
            case "Neu": return MINT;
            default: return SUB;
        }
    }

    private static String kindLabel(String k) {
        switch (k) {
            case "Spiel": return "Gaming";
            case "Werbung": return "Werbung/Tracking";
            case "System": return "Betriebssystem";
            case "Cloud": return "Cloud/CDN";
            case "Seite": return "News/Web";
            case "Smart-Home": return "Smart-Home/IoT";
            case "Glücksspiel": return "Glücksspiel/Adult";
            case "Umgehung": return "VPN/DoH";
            default: return k;
        }
    }'''
m, n = re.subn(r"    private int kindColor\(String k\) \{.*?\n    \}\n\n    private static String kindLabel\(String k\) \{.*?\n    \}", methods, m, count=1, flags=re.S)
if n != 1: raise SystemExit("kindColor/kindLabel nicht gefunden")
m = m.replace('.setNeutralButton("Geräte einblenden", (dlg, w) -> restoreDevices())', '.setNeutralButton("Geräte filtern", (dlg, w) -> filterDevices())')
if "private void filterDevices()" not in m:
    method = '''    private void filterDevices() {
        final java.util.List<Engine.DevView> ds = new ArrayList<>(last.devs);
        if (ds.isEmpty()) { toast("Noch keine Geräte erfasst"); return; }
        String[] labels = new String[ds.size()];
        boolean[] checked = new boolean[ds.size()];
        for (int i = 0; i < ds.size(); i++) {
            labels[i] = ds.get(i).name + " · " + ds.get(i).ip;
            checked[i] = !hiddenDevices.containsKey(ds.get(i).mac.toLowerCase(Locale.ROOT));
        }
        new AlertDialog.Builder(this).setTitle("Geräte anzeigen")
                .setMultiChoiceItems(labels, checked, (dlg, i, on) -> {
                    String key = ds.get(i).mac.toLowerCase(Locale.ROOT);
                    if (on) { hiddenDevices.remove(key); prefs.edit().remove("hide_" + key).apply(); }
                    else { hiddenDevices.put(key, ds.get(i).name); prefs.edit().putString("hide_" + key, ds.get(i).name).apply(); }
                })
                .setNeutralButton("Alle einblenden", (dlg, w) -> {
                    hiddenDevices.clear();
                    SharedPreferences.Editor ed = prefs.edit();
                    for (String key : new ArrayList<>(prefs.getAll().keySet())) if (key.startsWith("hide_")) ed.remove(key);
                    ed.apply(); render(); toast("Alle Geräte eingeblendet");
                })
                .setPositiveButton("Fertig", (dlg, w) -> render()).show();
    }

'''
    pos = m.find("    private void restoreDevices() {")
    if pos < 0: raise SystemExit("restoreDevices nicht gefunden")
    m = m[:pos] + method + m[pos:]
main_path.write_text(m, encoding="utf-8")
a = ai_path.read_text(encoding="utf-8")
old = '"3. Erstelle eine Tabelle: Gerät | Streaming | Gaming | Social Media | Werbung/Tracking | Sonstiges | Auffälligkeiten (jeweils Anzahl der Anfragen).",'
new = '"3. Erstelle eine Tabelle: Gerät | Streaming | Gaming | Social Media | Messenger | Werbung/Tracking | Betriebssystem | Cloud/CDN | Shopping | News/Web | Smart-Home | VPN/DoH | Sonstiges | Auffälligkeiten (jeweils Anzahl der Anfragen).",'
if old in a: ai_path.write_text(a.replace(old, new), encoding="utf-8")
print("FritzLive: Kategorien, Filter und KI-Tabelle aktualisiert.")
