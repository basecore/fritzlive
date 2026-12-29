package net.fritzlive.viewer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

/** Ordnet öffentlichen Ziel-IPs ein Land zu (optional, Online-Abfrage). */
final class Geo {
    static final Geo I = new Geo();
    private Geo() {}

    private final Map<String, String> cache = new HashMap<>();
    private final LinkedHashSet<String> pending = new LinkedHashSet<>();
    private volatile boolean enabled;
    private Thread worker;
    private int inFlight, found, noCountry;
    private String lastError = "";

    synchronized String get(String ip) { return enabled ? cache.get(norm(ip)) : null; }

    synchronized String diagnostic() {
        if (!enabled) return "Land: Abfrage deaktiviert";
        if (!lastError.isEmpty()) return "Land: Abfrage fehlgeschlagen (" + lastError + ") · erneuter Versuch";
        String results = found + " mit Land · " + noCountry + " ohne Land";
        if (inFlight > 0) return "Land: Abfrage läuft (" + inFlight + " IPs) · " + results;
        if (!pending.isEmpty()) return "Land: " + pending.size() + " IPs warten auf Abfrage · " + results;
        if (found == 0 && noCountry == 0) return "Land: Wartet auf zugeordnete öffentliche Gegenstellen-IP";
        return "Land: ip-api.com · " + results;
    }

    boolean isEnabled() { return enabled; }

    synchronized void setEnabled(boolean on) {
        if (enabled == on) return;
        enabled = on;
        lastError = "";
        if (!on) pending.clear();
        if (on && (worker == null || !worker.isAlive())) {
            worker = new Thread(this::loop, "geo");
            worker.setDaemon(true);
            worker.start();
        }
        notifyAll();
    }

    void request(String ip) {
        if (!enabled || ip == null || ip.isEmpty() || !isPublic(ip)) return;
        String key = norm(ip);
        synchronized (this) {
            if (!enabled || cache.containsKey(key) || pending.size() >= 500) return;
            if (pending.add(key)) notifyAll();
        }
    }

    private void loop() {
        while (true) {
            List<String> batch = new ArrayList<>();
            synchronized (this) {
                try {
                    while (!enabled || pending.isEmpty()) wait();
                } catch (InterruptedException e) {
                    worker = null;
                    return;
                }
                Iterator<String> it = pending.iterator();
                while (it.hasNext() && batch.size() < 100) {
                    String ip = it.next();
                    it.remove();
                    if (!cache.containsKey(ip)) batch.add(ip);
                }
                inFlight = batch.size();
            }
            if (batch.isEmpty()) continue;
            boolean got = false;
            try {
                Map<String, String> res = queryBatch(batch);
                if (!res.isEmpty()) {
                    synchronized (this) { if (enabled) store(batch, res); }
                    got = true;
                }
            } catch (IOException e) {
                synchronized (this) { lastError = brief(e); }
            }
            if (!got) {
                Map<String, String> one = new HashMap<>();
                for (int i = 0; i < batch.size() && i < 3; i++) {
                    try { one.putAll(queryWho(batch.get(i))); }
                    catch (IOException e) {
                        synchronized (this) { lastError = brief(e); }
                        break;
                    }
                }
                if (!one.isEmpty()) {
                    synchronized (this) { if (enabled) store(batch, one); }
                    got = true;
                }
            }
            synchronized (this) {
                if (got) {
                    lastError = "";
                    for (String ip : batch) {
                        if (!cache.containsKey(ip) && pending.size() < 500) pending.add(ip);
                    }
                } else if (pending.size() < 500) {
                    pending.addAll(batch);
                }
                inFlight = 0;
            }
            try { Thread.sleep(got ? 3000L : 30000L); }
            catch (InterruptedException e) { synchronized (this) { worker = null; } return; }
        }
    }

    private void store(List<String> batch, Map<String, String> res) {
        if (cache.size() + batch.size() > 20000) {
            cache.clear();
            found = 0;
            noCountry = 0;
        }
        for (String ip : batch) {
            String c = res.get(ip);
            if (c == null) continue;
            if (cache.put(ip, c) == null) {
                if (c.isEmpty()) noCountry++; else found++;
            }
            pending.remove(ip);
        }
    }

    private static String brief(IOException e) {
        if (e instanceof java.net.SocketTimeoutException) return "Zeitüberschreitung";
        if (e instanceof java.net.UnknownHostException) return "DNS fehlgeschlagen";
        if (e instanceof javax.net.ssl.SSLException) return "TLS-Fehler";
        String m = e.getMessage();
        if (m == null || m.isEmpty()) return e.getClass().getSimpleName();
        return m.length() > 80 ? m.substring(0, 80) : m;
    }

    /** Sammelabfrage bei ip-api.com (HTTP, bis 100 Adressen, 45 Anfragen pro Minute). */
    private static Map<String, String> queryBatch(List<String> ips) throws IOException {
        JSONArray arr = new JSONArray();
        for (String ip : ips) arr.put(ip);
        byte[] body = arr.toString().getBytes(StandardCharsets.UTF_8);
        HttpURLConnection c = (HttpURLConnection) new URL(
                "http://ip-api.com/batch?fields=status,countryCode,query").openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(15000);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        try {
            try (OutputStream o = c.getOutputStream()) { o.write(body); }
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) != -1) {
                    if (out.size() + n > 1024 * 1024) throw new IOException("Antwort zu groß");
                    out.write(buf, 0, n);
                }
            }
            Map<String, String> res = new HashMap<>();
            try {
                JSONArray rows = new JSONArray(new JSONTokener(
                        new String(out.toByteArray(), StandardCharsets.UTF_8)).nextValue().toString());
                for (int i = 0; i < rows.length() && i < ips.size(); i++) {
                    JSONObject row = rows.optJSONObject(i);
                    if (row == null) continue;
                    if (!"success".equals(row.optString("status"))) continue;
                    String cc = row.optString("countryCode", "").trim().toUpperCase(Locale.ROOT);
                    String ip = row.optString("query", ips.get(i));
                    if (cc.matches("[A-Z]{2}")) res.put(norm(ip), cc);
                }
            } catch (JSONException e) {
                throw new IOException("Antwort nicht lesbar");
            }
            return res;
        } finally {
            c.disconnect();
        }
    }

    /** Einzelabfrage über HTTPS bei ipwho.is als Ausfallhilfe. */
    private static Map<String, String> queryWho(String ip) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL("https://ipwho.is/" + ip).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(12000);
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);
            Map<String, String> res = new HashMap<>();
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[2048];
                int n;
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                JSONObject j = new JSONObject(new JSONTokener(
                        new String(out.toByteArray(), StandardCharsets.UTF_8)).nextValue().toString());
                String cc = j.optString("country_code", "").trim().toUpperCase(Locale.ROOT);
                if (j.optBoolean("success", true) && cc.matches("[A-Z]{2}")) res.put(norm(ip), cc);
            } catch (JSONException e) {
                throw new IOException("Antwort nicht lesbar");
            }
            return res;
        } finally {
            c.disconnect();
        }
    }

    static String flag(String cc) {
        if (cc == null || !cc.matches("[A-Z]{2}")) return "";
        StringBuilder b = new StringBuilder();
        b.appendCodePoint(0x1F1E6 + cc.charAt(0) - 'A');
        b.appendCodePoint(0x1F1E6 + cc.charAt(1) - 'A');
        return b.toString();
    }

    static boolean isPublic(String ip) {
        try {
            if (ip.indexOf(':') >= 0) {
                String s = ip.toLowerCase(Locale.ROOT);
                return (s.startsWith("2") || s.startsWith("3"));
            }
            String[] p = ip.split("\\.");
            if (p.length != 4) return false;
            for (String octet : p) {
                if (!octet.matches("[0-9]{1,3}") || Integer.parseInt(octet) > 255) return false;
            }
            int a = Integer.parseInt(p[0]), b = Integer.parseInt(p[1]);
            if (a == 0 || a == 10 || a == 127 || a >= 224) return false;
            if (a == 169 && b == 254) return false;
            if (a == 172 && b >= 16 && b <= 31) return false;
            if (a == 192 && b == 168) return false;
            if (a == 100 && b >= 64 && b <= 127) return false;
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static String norm(String ip) {
        if (ip.indexOf(':') < 0) return ip;
        try {
            return java.net.InetAddress.getByName(ip).getHostAddress();
        } catch (java.io.IOException e) {
            return ip;
        }
    }
}
