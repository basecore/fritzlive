package net.fritzlive.viewer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

/** Liest die Geräteliste (Name, IP, MAC) der FRITZ!Box über data.lua, ersatzweise über query.lua. */
final class HostNames {
    private HostNames() {}

    static Map<String, String[]> fetch(String ip, String sid) throws IOException {
        if (sid == null || !sid.matches("[0-9a-f]{16}")) throw new IOException("Ungültige Sitzungs-ID");
        Map<String, String[]> out = new HashMap<>();
        IOException first = null;
        try {
            collect(request("http://" + ip + "/data.lua",
                    "xhr=1&lang=de&page=netDev&xhrId=all&useajax=1&no_sidrenew=&sid=" + sid), out);
        } catch (IOException e) {
            first = e;
        }
        if (out.isEmpty()) {
            try {
                collect(request("http://" + ip + "/query.lua?sid=" + sid
                        + "&network=landevice:settings/landevice/list(name,ip,mac)", null), out);
            } catch (IOException e) {
                if (first == null) first = e;
            }
        }
        if (out.isEmpty()) throw first != null ? first : new IOException("keine Geräteliste erhalten");
        return out;
    }

    private static void collect(String text, Map<String, String[]> out) throws IOException {
        try {
            walk(new JSONTokener(text).nextValue(), out, 0);
        } catch (JSONException e) {
            throw new IOException("Antwort der FRITZ!Box nicht lesbar");
        }
    }

    private static void walk(Object o, Map<String, String[]> out, int depth) {
        if (depth > 8) return;
        if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            for (int i = 0; i < a.length(); i++) walk(a.opt(i), out, depth + 1);
        } else if (o instanceof JSONObject) {
            JSONObject j = (JSONObject) o;
            String mac = j.optString("mac", "").trim().toLowerCase(Locale.ROOT).replace('-', ':');
            if (mac.matches("([0-9a-f]{2}:){5}[0-9a-f]{2}")) {
                String ip = j.optString("ip", "").trim();
                JSONObject v4 = j.optJSONObject("ipv4");
                if (ip.isEmpty() && v4 != null) ip = v4.optString("ip", "").trim();
                String name = j.optString("name", "").trim();
                if (!name.isEmpty() && !out.containsKey(mac)) out.put(mac, new String[]{name, ip});
            }
            Iterator<String> it = j.keys();
            while (it.hasNext()) {
                Object child = j.opt(it.next());
                if (child instanceof JSONObject || child instanceof JSONArray) walk(child, out, depth + 1);
            }
        }
    }

    private static String request(String url, String post) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection(Proxy.NO_PROXY);
        c.setConnectTimeout(8000);
        c.setReadTimeout(20000);
        c.setInstanceFollowRedirects(false);
        try {
            if (post != null) {
                c.setRequestMethod("POST");
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                try (OutputStream o = c.getOutputStream()) {
                    o.write(post.getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) != -1) {
                    if (out.size() + n > 6 * 1024 * 1024) throw new IOException("Antwort zu groß");
                    out.write(buf, 0, n);
                }
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            c.disconnect();
        }
    }
}
