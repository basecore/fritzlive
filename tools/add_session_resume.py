#!/usr/bin/env python3
from pathlib import Path

root = Path(__file__).resolve().parents[1]
engine = root / "app/src/main/java/net/fritzlive/viewer/Engine.java"
main = root / "app/src/main/java/net/fritzlive/viewer/MainActivity.java"

s = engine.read_text(encoding="utf-8")
old = '''    void start(Context ctx) {
        synchronized (lock) {
            if (running) return;
            running = true;
            total = 0; dnsTotal = 0; adTotal = 0; fails = 0;
            devs.clear(); events.clear(); evIndex.clear(); domStats.clear(); ipDomain.clear();
            namesWanted = true; lastNames = 0; namesInfo = "Namen: wird abgeglichen …";
            startMs = System.currentTimeMillis(); endMs = 0;
            status = "Starte …";
            try { openLog(ctx); } catch (IOException e) { csv = null; }
        }
        worker = new Thread(this::run, "fritz-capture");
        worker.setDaemon(true);
        worker.start();
        startNamesWorker();
    }'''
new = '''    void start(Context ctx) { start(ctx, false); }

    void start(Context ctx, boolean reset) {
        synchronized (lock) {
            if (running) return;
            running = true;
            if (reset) {
                total = 0; dnsTotal = 0; adTotal = 0; fails = 0;
                devs.clear(); events.clear(); evIndex.clear(); domStats.clear(); ipDomain.clear();
                namesWanted = true; lastNames = 0; namesInfo = "Namen: wird abgeglichen …";
                startMs = System.currentTimeMillis();
            } else if (startMs == 0) {
                startMs = System.currentTimeMillis();
            }
            endMs = 0;
            status = "Starte …";
            try { openLog(ctx); } catch (IOException e) { csv = null; }
        }
        worker = new Thread(this::run, "fritz-capture");
        worker.setDaemon(true);
        worker.start();
        startNamesWorker();
    }

    void reset(Context ctx) {
        synchronized (lock) {
            total = 0; dnsTotal = 0; adTotal = 0;
            devs.clear(); events.clear(); evIndex.clear(); domStats.clear(); ipDomain.clear();
            namesWanted = true; lastNames = 0; namesInfo = "Namen: wird abgeglichen …";
            startMs = System.currentTimeMillis(); endMs = 0;
        }
        clearLog(ctx);
    }'''
if "void start(Context ctx, boolean reset)" not in s:
    if old not in s:
        raise SystemExit("Engine.start nicht gefunden")
    engine.write_text(s.replace(old, new, 1), encoding="utf-8")

m = main.read_text(encoding="utf-8")
old_btn = '''.setNeutralButton("Geräte filtern", (dlg, w) -> filterDevices())
                .setPositiveButton("Fertig", null).show();'''
new_btn = '''.setNeutralButton("Geräte filtern", (dlg, w) -> filterDevices())
                .setNegativeButton("Daten zurücksetzen", (dlg, w) -> resetData())
                .setPositiveButton("Fertig", null).show();'''
if old_btn in m:
    m = m.replace(old_btn, new_btn, 1)
if "private void resetData()" not in m:
    method = '''    private void resetData() {
        new AlertDialog.Builder(this).setTitle("Daten zurücksetzen")
                .setMessage("Alle aktuellen Zähler, Domains und Geräte dieser Sitzung löschen? Der Mitschnitt läuft danach weiter.")
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Zurücksetzen", (dlg, w) -> {
                    Engine.I.reset(this);
                    render();
                    toast("Sitzung zurückgesetzt");
                }).show();
    }

'''
    pos = m.find("    private void filterDevices() {")
    if pos < 0:
        raise SystemExit("filterDevices nicht gefunden")
    m = m[:pos] + method + m[pos:]
main.write_text(m, encoding="utf-8")
print("FritzLive: Fortsetzen und Reset aktiviert.")
