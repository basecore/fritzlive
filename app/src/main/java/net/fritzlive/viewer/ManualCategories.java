package net.fritzlive.viewer;

import android.app.AlertDialog;
import android.app.Fragment;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.IDN;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class ManualCategories extends Fragment {
    private static final String KEY = "rules";
    private static final int LIMIT = 128 * 1024;
    private static volatile Map<String, String> rules = Collections.emptyMap();
    private static boolean loaded;

    static synchronized void load(Context ctx) {
        if (loaded) return;
        rules = parse(ctx.getSharedPreferences("manual_categories", 0).getString(KEY, ""));
        loaded = true;
    }

    private static synchronized void save(Context ctx, String text, Map<String, String> parsed) throws IOException {
        if (!ctx.getSharedPreferences("manual_categories", 0).edit().putString(KEY, text).commit()) {
            throw new IOException("Speichern fehlgeschlagen");
        }
        rules = parsed;
        loaded = true;
    }

    static Map<String, String> snapshot() { return rules; }

    static String match(Map<String, String> list, String host) {
        if (list.isEmpty()) return null;
        String h = host.toLowerCase(Locale.ROOT);
        if (h.endsWith(".")) h = h.substring(0, h.length() - 1);
        if (h.endsWith(".local") || h.endsWith(".arpa")) return null;
        while (true) {
            String result = list.get(h);
            if (result != null) return result;
            int dot = h.indexOf('.');
            if (dot < 0) return null;
            h = h.substring(dot + 1);
        }
    }

    static Map<String, String> parse(String text) {
        Map<String, String> entries = new LinkedHashMap<>();
        int lineNo = 0;
        for (String line : text.replaceFirst("^\uFEFF", "").split("\r?\n")) {
            lineNo++;
            String row = line.trim();
            if (row.isEmpty() || row.startsWith("#")) continue;
            int sep = row.indexOf(';');
            if (sep < 1) throw bad(lineNo);
            String host = row.substring(0, sep).trim();
            String label = row.substring(sep + 1).trim();
            if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
            try { host = IDN.toASCII(host, IDN.USE_STD3_ASCII_RULES).toLowerCase(Locale.ROOT); }
            catch (IllegalArgumentException ex) { throw bad(lineNo); }
            if (host.length() > 253 || !host.matches("[a-z0-9-]+(?:\\.[a-z0-9-]+)+")
                    || !host.substring(host.lastIndexOf('.') + 1).matches("[a-z][a-z0-9-]+")
                    || !label.matches("[\\p{L}\\p{N}][\\p{L}\\p{N} /_+&-]{0,39}")) throw bad(lineNo);
            String before = entries.putIfAbsent(host, label);
            if (before != null && !before.equals(label)) throw bad(lineNo);
            if (entries.size() > 2000) throw new IllegalArgumentException("Maximal 2.000 Domains");
        }
        return Collections.unmodifiableMap(entries);
    }

    private static IllegalArgumentException bad(int n) {
        return new IllegalArgumentException("Zeile " + n + ": ungültige oder widersprüchliche Regel");
    }

    void showOptions() {
        Context ctx = getActivity();
        new AlertDialog.Builder(ctx).setTitle("Manuelle Domain-Kategorien")
                .setMessage(rules.size() + " Regeln aktiv. UTF-8-TXT: Domain;Kategorie.\n\n# Beispiel\nvideo.example.org;Schule\nradio.example.net;Lokalradio")
                .setPositiveButton("TXT importieren", (d, w) -> {
                    Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain");
                    try { startActivityForResult(picker, 731); }
                    catch (android.content.ActivityNotFoundException ex) { notify(ctx, "Keine Dateiauswahl verfügbar"); }
                })
                .setNeutralButton("Regeln löschen", (d, w) -> new AlertDialog.Builder(ctx).setTitle("Alle manuellen Regeln löschen?")
                        .setNegativeButton("Abbrechen", null).setPositiveButton("Löschen", (x, y) -> {
                            try { save(ctx, "", Collections.emptyMap()); notify(ctx, "Manuelle Regeln gelöscht"); }
                            catch (IOException ex) { notify(ctx, ex.getMessage()); }
                        }).show())
                .setNegativeButton("Schließen", null).show();
    }

    @Override public void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != 731 || result != android.app.Activity.RESULT_OK || data == null || data.getData() == null) return;
        Context ctx = getActivity().getApplicationContext();
        android.net.Uri uri = data.getData();
        new Thread(() -> {
            try (InputStream in = ctx.getContentResolver().openInputStream(uri)) {
                if (in == null) throw new IOException();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                for (int n; (n = in.read(buf)) != -1;) {
                    if (out.size() + n > LIMIT) throw new IllegalArgumentException("Maximal 128 KiB");
                    out.write(buf, 0, n);
                }
                String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(out.toByteArray())).toString();
                Map<String, String> entries = parse(text);
                if (entries.isEmpty()) throw new IllegalArgumentException("Datei enthält keine Regeln");
                save(ctx, text, entries);
                notify(ctx, entries.size() + " manuelle Regeln importiert");
            } catch (IllegalArgumentException ex) { notify(ctx, ex.getMessage()); }
              catch (IOException | SecurityException ex) { notify(ctx, "Datei konnte nicht als UTF-8 gelesen oder gespeichert werden"); }
        }, "fritzlive-rule-import").start();
    }

    private static void notify(Context ctx, String text) {
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> Toast.makeText(ctx, text, Toast.LENGTH_LONG).show());
    }
}
