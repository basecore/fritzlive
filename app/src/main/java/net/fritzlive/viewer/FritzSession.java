package net.fritzlive.viewer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

final class FritzSession {
    private FritzSession() {}

    static final class AuthException extends IOException {
        AuthException(String message) { super(message); }
    }

    static boolean validIp(String a) {
        if (a == null || !a.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) return false;
        String[] p = a.split("\\.");
        int[] n = new int[4];
        for (int i = 0; i < 4; i++) {
            if (p[i].length() > 1 && p[i].startsWith("0")) return false;
            n[i] = Integer.parseInt(p[i]);
            if (n[i] > 255) return false;
        }
        return n[0] == 10 || (n[0] == 192 && n[1] == 168) || (n[0] == 172 && n[1] >= 16 && n[1] <= 31);
    }

    static String login(String ip, String user, String password) throws IOException {
        String url = "http://" + ip + "/login_sid.lua?version=2";
        String xml = http(url, null);
        String challenge = tag(xml, "Challenge");
        if (challenge == null) throw new IOException("Unerwartete Antwort der FRITZ!Box (kein Challenge)");
        String current = tag(xml, "SID");
        if (current != null && !current.equals("0000000000000000")) return current;
        String name = user == null ? "" : user.trim();
        if (name.isEmpty()) {
            Matcher m = Pattern.compile("<User[^>]*last=\"1\"[^>]*>(.*?)</User>", Pattern.DOTALL).matcher(xml);
            if (m.find()) name = m.group(1).trim();
        }
        String response;
        try {
            response = challenge.startsWith("2$") ? pbkdfResponse(challenge, password) : md5Response(challenge, password);
        } catch (GeneralSecurityException | RuntimeException e) {
            throw new IOException("Anmeldung konnte nicht berechnet werden");
        }
        String body = "username=" + URLEncoder.encode(name, "UTF-8") + "&response=" + URLEncoder.encode(response, "UTF-8");
        String xml2 = http(url, body);
        String sid = tag(xml2, "SID");
        if (sid == null || sid.equals("0000000000000000")) {
            String block = tag(xml2, "BlockTime");
            if (block != null && !block.trim().equals("0")) {
                throw new AuthException("Anmeldung gesperrt: bitte " + block.trim() + " s warten");
            }
            throw new AuthException("Anmeldung fehlgeschlagen: Passwort oder Benutzername falsch?");
        }
        return sid;
    }

    private static String md5Response(String challenge, String password) throws GeneralSecurityException {
        MessageDigest md = MessageDigest.getInstance("MD5");
        byte[] h = md.digest((challenge + "-" + password).getBytes(StandardCharsets.UTF_16LE));
        return challenge + "-" + hex(h);
    }

    private static String pbkdfResponse(String challenge, String password) throws GeneralSecurityException {
        String[] p = challenge.split("\\$");
        if (p.length < 5) throw new GeneralSecurityException("Challenge unbekannt");
        int iter1 = Integer.parseInt(p[1]);
        byte[] salt1 = unhex(p[2]);
        int iter2 = Integer.parseInt(p[3]);
        byte[] salt2 = unhex(p[4]);
        byte[] h1 = pbkdf2(password.getBytes(StandardCharsets.UTF_8), salt1, iter1);
        byte[] h2 = pbkdf2(h1, salt2, iter2);
        return p[4] + "$" + hex(h2);
    }

    static byte[] pbkdf2(byte[] password, byte[] salt, int iterations) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(password, "HmacSHA256"));
        mac.update(salt);
        mac.update(new byte[]{0, 0, 0, 1});
        byte[] u = mac.doFinal();
        byte[] t = u.clone();
        for (int i = 1; i < iterations; i++) {
            u = mac.doFinal(u);
            for (int j = 0; j < t.length; j++) t[j] ^= u[j];
        }
        return t;
    }

    static HttpURLConnection openCapture(String ip, String iface, String sid) throws IOException {
        checkSid(sid);
        String url = "http://" + ip + "/cgi-bin/capture_notimeout?ifaceorminor=" + URLEncoder.encode(iface, "UTF-8")
                + "&snaplen=&capture=Start&sid=" + sid;
        HttpURLConnection c = open(url);
        c.setReadTimeout(45000);
        int code = c.getResponseCode();
        if (code != 200) {
            c.disconnect();
            throw new IOException("Mitschnitt abgelehnt: HTTP " + code);
        }
        return c;
    }

    static void stopCapture(String ip, String iface, String sid) throws IOException {
        checkSid(sid);
        http("http://" + ip + "/cgi-bin/capture_notimeout?ifaceorminor=" + URLEncoder.encode(iface, "UTF-8")
                + "&capture=Stop&sid=" + sid, null);
    }

    private static void checkSid(String sid) throws IOException {
        if (sid == null || !sid.matches("[0-9a-f]{16}")) throw new IOException("Ungültige Sitzungs-ID");
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection(Proxy.NO_PROXY);
        c.setConnectTimeout(8000);
        c.setReadTimeout(10000);
        c.setInstanceFollowRedirects(false);
        return c;
    }

    private static String http(String url, String post) throws IOException {
        HttpURLConnection c = open(url);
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
            if (code != 200) throw new IOException("FRITZ!Box antwortet mit HTTP " + code);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) != -1) {
                    if (out.size() + n > 262144) throw new IOException("Antwort zu groß");
                    out.write(buf, 0, n);
                }
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            c.disconnect();
        }
    }

    private static String tag(String xml, String name) {
        Matcher m = Pattern.compile("<" + name + ">(.*?)</" + name + ">", Pattern.DOTALL).matcher(xml);
        return m.find() ? m.group(1) : null;
    }

    private static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format("%02x", x & 0xFF));
        return s.toString();
    }

    private static byte[] unhex(String s) {
        byte[] b = new byte[s.length() / 2];
        for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
        return b;
    }
}
