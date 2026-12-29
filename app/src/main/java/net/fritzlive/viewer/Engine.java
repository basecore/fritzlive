package net.fritzlive.viewer;

import android.content.Context;
import java.io.BufferedInputStream;
import java.io.BufferedWriter;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Mitschnitt von der FRITZ!Box lesen, Pakete auswerten, Zustand und CSV-Log halten. */
final class Engine {
    static final Engine I = new Engine();
    private Engine() {}

    static final class Ev {
        String time, name, type, ip;
        final String kind, service, domain, mac;
        int count = 1;
        Ev(String time, String name, String type, String kind, String service, String domain, String ip, String mac) {
            this.time = time; this.name = name; this.type = type; this.kind = kind;
            this.service = service; this.domain = domain; this.ip = ip; this.mac = mac;
        }
        Ev copy() {
            Ev e = new Ev(time, name, type, kind, service, domain, ip, mac);
            e.count = count;
            return e;
        }
    }

    static final class DevView {
        String name = "", type = "", ip = "", mac = "", vendor = "", flags = "", last = "", badges = "";
        long pk, dns, bytes, up, down;
        boolean top;
    }

    static final class Snap {
        long packets, dns, seconds;
        int devices, ads;
        boolean running;
        String status = "Gestoppt";
        String namesInfo = "";
        List<Ev> events = new ArrayList<>();
        List<DevView> devs = new ArrayList<>();
        List<DomView> doms = new ArrayList<>();
    }

    static final class DomView {
        String domain = "", kind = "", service = "", devices = "", last = "", cc = "", country = "";
        long count, up, down;
        int devCount;
    }

    static final class DevData {
        String name = "", mac = "", ip = "", type = "", vendor = "", flags = "";
        long dns, up, down;
        int gameDoms, streamDoms, socialDoms;
        Map<String, Integer> domains = new HashMap<>();
        Map<String, long[]> bytes = new HashMap<>();
        Map<String, String> cc = new HashMap<>();
    }

    static final class ExportData {
        long packets, dns, seconds;
        int devices;
        String status = "";
        List<DevData> devs = new ArrayList<>();
    }

    private static final class DomStat {
        long count, lastMs, up, down;
        String ip = "";
        String kind = "Seite", service = "";
        final Set<String> macs = new HashSet<>();
    }

    private static final class Dev {
        final String mac;
        String ip = "?", ip6 = "", host = "", vendor = "";
        long pk, by, dns, first = System.currentTimeMillis(), last = System.currentTimeMillis();
        int stream, ads, otherDns, games, social, streamDoms, gameDoms, socialDoms;
        long up, down;
        boolean vpn;
        final Map<String, long[]> domBytes = new HashMap<>();
        final Map<String, Integer> hints = new HashMap<>(), cats = new HashMap<>(), domains = new HashMap<>();
        Dev(String mac) { this.mac = mac; }
    }

    private static final class Dns {
        boolean resp;
        final List<String> names = new ArrayList<>();
    }

    private static final String[][] H_PAIRS = {
        {"iphone", "Apple iPhone"}, {"ipad", "Apple iPad"}, {"macbook", "Apple Mac"}, {"galaxy", "Samsung Android"},
        {"sm-g", "Samsung Android"}, {"pixel", "Android/Google"}, {"android", "Android/Google"}, {"desktop-", "Windows"},
        {"laptop-", "Windows"}, {"xbox", "Xbox"}, {"playstation", "PlayStation"}, {"ps5", "PlayStation"},
        {"ps4", "PlayStation"}, {"switch", "Nintendo Switch"}, {"firetv", "Fire TV"}, {"chromecast", "Chromecast"},
        {"echo", "Amazon Echo"}, {"drucker", "Drucker"}, {"printer", "Drucker"}, {"tv", "Smart-TV"}};

    private static final String[][] N_PAIRS = {
        {"iphone", "Apple iPhone"}, {"ipad", "Apple iPad"}, {"macbook", "Apple Mac"}, {"imac", "Apple Mac"},
        {"redmi", "Xiaomi Android"}, {"xiaomi", "Xiaomi Android"}, {"poco", "Xiaomi Android"}, {"mi-", "Xiaomi Android"},
        {"fairphone", "Fairphone Android"}, {"samsung", "Samsung Android"}, {"galaxy", "Samsung Android"},
        {"pixel", "Android/Google"}, {"oneplus", "Android"}, {"huawei", "Android"}, {"android", "Android/Google"},
        {"desktop-", "Windows-PC"}, {"laptop-", "Windows-PC"}, {"windows", "Windows-PC"},
        {"repeater", "WLAN-Repeater"}, {"fritz", "AVM-Gerät"}, {"rockrobo", "Saugroboter"}, {"roborock", "Saugroboter"},
        {"linux", "Linux-PC"}, {"ubuntu", "Linux-PC"}, {"mint", "Linux-PC"}, {"xbox", "Xbox"},
        {"playstation", "PlayStation"}, {"switch", "Nintendo Switch"}, {"firetv", "Fire TV"},
        {"chromecast", "Chromecast"}, {"echo", "Amazon Echo"}, {"drucker", "Drucker"}, {"printer", "Drucker"},
        {"tv", "Smart-TV"}, {"kamera", "Kamera"}, {"camera", "Kamera"}};

    private static final int MAX_EVENTS = 500;

    final Object lock = new Object();
    private final Map<String, Dev> devs = new LinkedHashMap<>();
    private final ArrayDeque<Ev> events = new ArrayDeque<>();
    private final Map<String, DomStat> domStats = new HashMap<>();
    private final Map<String, Ev> evIndex = new HashMap<>();
    private final Map<String, String> ipDomain = new HashMap<>();
    private final Map<String, String> boxByMac = new HashMap<>(), boxByIp = new HashMap<>();
    private boolean namesWanted = true;
    private long lastNames;
    private String namesInfo = "Namen: noch nicht abgeglichen";
    private Thread namesWorker;
    private final Map<String, String> userNames = new HashMap<>();
    private long total, dnsTotal, startMs, endMs;
    private int adTotal;
    private volatile boolean running;
    private volatile String status = "Gestoppt";
    private volatile int fails;
    private String ip = "192.168.178.1", user = "", password = "", iface = "1-lan";
    private String gw = "192.168.178.1", lanPrefix = "192.168.178.";
    private File logFile;
    private BufferedWriter csv;
    private Thread worker;
    private volatile HttpURLConnection conn;
    private volatile String sid;
    private final SimpleDateFormat fmtTime = new SimpleDateFormat("HH:mm:ss", Locale.ROOT);
    private final SimpleDateFormat fmtFull = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT);

    boolean isRunning() { return running; }
    boolean hasPassword() { synchronized (lock) { return !password.isEmpty(); } }

    String statusLine() {
        synchronized (lock) { return status + " · " + total + " Pakete"; }
    }

    void configure(String ip, String user, String password, String iface) {
        synchronized (lock) {
            this.ip = ip;
            this.gw = ip;
            this.lanPrefix = ip.substring(0, ip.lastIndexOf('.') + 1);
            this.user = user == null ? "" : user;
            if (password != null && !password.isEmpty()) this.password = password;
            this.iface = iface == null || iface.trim().isEmpty() ? "1-lan" : iface.trim();
        }
    }

    void replaceNames(Map<String, String> names) {
        synchronized (lock) {
            userNames.clear();
            for (Map.Entry<String, String> e : names.entrySet()) userNames.put(e.getKey().toLowerCase(Locale.ROOT), e.getValue());
        }
    }

    void setName(String mac, String name) {
        synchronized (lock) {
            if (name == null || name.trim().isEmpty()) userNames.remove(mac.toLowerCase(Locale.ROOT));
            else userNames.put(mac.toLowerCase(Locale.ROOT), name.trim());
        }
    }

    static File logFile(Context ctx) { return new File(ctx.getFilesDir(), "dns.csv"); }

    void start(Context ctx) {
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
    }

    private void openLog(Context ctx) throws IOException {
        logFile = logFile(ctx);
        if (logFile.length() > 30L * 1024 * 1024) {
            File old = new File(ctx.getFilesDir(), "dns.alt.csv");
            if (old.exists()) old.delete();
            logFile.renameTo(old);
        }
        boolean fresh = !logFile.exists() || logFile.length() == 0;
        csv = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(logFile, true), StandardCharsets.UTF_8));
        if (fresh) {
            csv.write("zeit,ip,mac,name,domain,kategorie,dienst\n");
            csv.flush();
        }
    }

    void flushLog() {
        synchronized (lock) {
            try { if (csv != null) csv.flush(); } catch (IOException ignored) { }
        }
    }

    void clearLog(Context ctx) {
        synchronized (lock) {
            try { if (csv != null) csv.close(); } catch (IOException ignored) { }
            csv = null;
            File f = logFile(ctx);
            if (f.exists()) f.delete();
            if (running) {
                try { openLog(ctx); } catch (IOException ignored) { }
            }
        }
    }

    void stop() {
        final HttpURLConnection c;
        final String s;
        final String host, itf;
        synchronized (lock) {
            if (!running) return;
            running = false;
            status = "Gestoppt";
            c = conn; s = sid; host = ip; itf = iface;
        }
        Thread w = worker;
        if (w != null) w.interrupt();
        Thread nw = namesWorker;
        if (nw != null) nw.interrupt();
        new Thread(() -> {
            try { if (c != null) c.disconnect(); } catch (RuntimeException ignored) { }
            if (s != null) {
                try { FritzSession.stopCapture(host, itf, s); } catch (IOException ignored) { }
            }
        }, "fritz-stop").start();
    }

    private void setStatus(String s) { if (running) status = s; }

    private void run() {
        try {
            while (running) {
                HttpURLConnection c = null;
                try {
                    String host, itf, usr, pw;
                    synchronized (lock) { host = ip; itf = iface; usr = user; pw = password; }
                    setStatus("Anmeldung bei " + host + " …");
                    String s = FritzSession.login(host, usr, pw);
                    sid = s;
                    setStatus("Starte Mitschnitt auf " + itf + " …");
                    c = FritzSession.openCapture(host, itf, s);
                    conn = c;
                    try (InputStream in = new BufferedInputStream(c.getInputStream(), 1 << 16)) {
                        readStream(in);
                    }
                    setStatus("Mitschnitt beendet, verbinde neu …");
                } catch (FritzSession.AuthException e) {
                    status = e.getMessage();
                    running = false;
                    break;
                } catch (IOException e) {
                    if (!running) break;
                    fails++;
                    String m = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                    if (fails >= 8) {
                        status = "Abbruch nach mehreren Fehlern: " + m;
                        running = false;
                        break;
                    }
                    setStatus("Unterbrochen (" + m + "), neuer Versuch …");
                } finally {
                    if (c != null) c.disconnect();
                    conn = null;
                }
                if (running) {
                    try { Thread.sleep(4000); } catch (InterruptedException ie) { break; }
                }
            }
        } finally {
            synchronized (lock) {
                running = false;
                endMs = System.currentTimeMillis();
                try { if (csv != null) csv.close(); } catch (IOException ignored) { }
                csv = null;
            }
        }
    }

    private void readStream(InputStream in) throws IOException {
        DataInputStream d = new DataInputStream(in);
        byte[] gh = new byte[24];
        d.readFully(gh);
        int magic = ByteBuffer.wrap(gh).order(ByteOrder.BIG_ENDIAN).getInt();
        ByteOrder bo;
        int hlen = 16;
        switch (magic) {
            case 0xd4c3b2a1: case 0x4d3cb2a1: bo = ByteOrder.LITTLE_ENDIAN; break;
            case 0xa1b2c3d4: case 0xa1b23c4d: bo = ByteOrder.BIG_ENDIAN; break;
            case 0x34cdb2a1: bo = ByteOrder.LITTLE_ENDIAN; hlen = 24; break;
            case 0xa1b2cd34: bo = ByteOrder.BIG_ENDIAN; hlen = 24; break;
            default: {
                StringBuilder sb = new StringBuilder(new String(gh, StandardCharsets.ISO_8859_1));
                int av = Math.min(in.available(), 150);
                if (av > 0) {
                    byte[] more = new byte[av];
                    d.readFully(more);
                    sb.append(new String(more, StandardCharsets.ISO_8859_1));
                }
                String txt = sb.toString().replaceAll("[^\\x20-\\x7E]+", " ");
                throw new IOException("Keine Mitschnittdaten (Rechte oder Anmeldung prüfen): " + txt.trim());
            }
        }
        if (ByteBuffer.wrap(gh, 20, 4).order(bo).getInt() != 1) throw new IOException("Link-Typ nicht Ethernet");
        setStatus("Live – Mitschnitt läuft");
        byte[] h = new byte[hlen];
        try {
            while (running) {
                d.readFully(h);
                int cl = ByteBuffer.wrap(h, 8, 4).order(bo).getInt();
                if (cl < 0 || cl > 262144) throw new IOException("Ungültige Paketlänge");
                byte[] pkt = new byte[cl];
                d.readFully(pkt);
                fails = 0;
                synchronized (lock) {
                    try { handle(pkt); } catch (RuntimeException ignored) { }
                }
            }
        } catch (EOFException end) {
            // Stream wurde von der Box beendet
        }
    }

    // ---------- Paketauswertung (Port von fritzlive.py) ----------

    private static int u16(byte[] b, int o) { return ((b[o] & 0xFF) << 8) | (b[o + 1] & 0xFF); }

    private static String mac(byte[] b, int o) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            if (i > 0) s.append(':');
            s.append(String.format("%02x", b[o + i] & 0xFF));
        }
        return s.toString();
    }

    private static String ip4(byte[] b, int o) {
        return (b[o] & 0xFF) + "." + (b[o + 1] & 0xFF) + "." + (b[o + 2] & 0xFF) + "." + (b[o + 3] & 0xFF);
    }

    private static String ip6(byte[] b, int o) {
        try { return InetAddress.getByAddress(Arrays.copyOfRange(b, o, o + 16)).getHostAddress(); }
        catch (java.net.UnknownHostException e) { return "?"; }
    }

    private void handle(byte[] data) {
        if (data.length < 14) return;
        total++;
        int et = u16(data, 12), off = 14;
        while ((et == 0x8100 || et == 0x88a8) && data.length >= off + 4) { et = u16(data, off + 2); off += 4; }
        String smac = mac(data, 6);
        if (et == 0x86DD) { handle6(data, off, smac); return; }
        if (et != 0x0800 || data.length < off + 20) return;
        int ihl = (data[off] & 0xF) * 4, proto = data[off + 9] & 0xFF;
        if (ihl < 20) return;
        String sip = ip4(data, off + 12), dip = ip4(data, off + 16);
        int ps = off + ihl;
        if (ps > data.length) return;
        Dev d = null;
        if (!smac.startsWith("ff:") && !sip.equals("0.0.0.0") && sip.startsWith(lanPrefix) && !sip.equals(gw)) {
            d = dev(smac, sip);
            d.pk++;
            d.by += data.length;
        }
        account(data, smac, sip, dip);
        if (proto == 17 && data.length - ps >= 8) {
            int sp = u16(data, ps), dp = u16(data, ps + 2);
            byte[] body = Arrays.copyOfRange(data, ps + 8, data.length);
            if ((sp == 67 || sp == 68) && (dp == 67 || dp == 68)) {
                dhcp(body);
            } else if (dp == 53 || dp == 5353 || sp == 53 || sp == 5353) {
                Dns x = parseDns(body);
                if (x != null && x.resp && sp == 53 && !x.names.isEmpty()) {
                    for (String a : parseAnswerIps(body)) mapIp(a, x.names.get(0));
                }
                if (x != null && d != null) {
                    if (dp == 53 && !x.resp) {
                        d.dns++;
                        if (!dip.equals(gw)) d.otherDns++;
                        for (String n : x.names) note(d, n);
                    } else if (dp == 5353) {
                        mdns(d, x);
                    }
                }
            }
        } else if (proto == 6 && d != null && data.length - ps >= 20) {
            if (u16(data, ps + 2) == 443) {
                int toff = ((data[ps + 12] & 0xFF) >>> 4) * 4;
                String sni = parseSni(data, ps + toff);
                if (sni != null) {
                    note(d, sni);
                    mapIp(dip, sni);
                }
            }
        }
    }

    private void handle6(byte[] data, int off, String smac) {
        if (data.length < off + 40) return;
        String sip6 = ip6(data, off + 8), dip6 = ip6(data, off + 24);
        account(data, smac, sip6, dip6);
        if (smac.startsWith("33:") || smac.startsWith("ff:")) return;
        int nh = data[off + 6] & 0xFF, plen = u16(data, off + 4);
        int p = off + 40, end = Math.min(data.length, p + plen);
        if (nh != 17 || end - p < 8) return;
        int sp = u16(data, p), dp = u16(data, p + 2);
        if (sp == 53) {
            byte[] rb = Arrays.copyOfRange(data, p + 8, end);
            Dns rx = parseDns(rb);
            if (rx != null && rx.resp && !rx.names.isEmpty()) {
                for (String a : parseAnswerIps(rb)) mapIp(a, rx.names.get(0));
            }
            return;
        }
        if (dp == 53 || dp == 5353) {
            if (dip6.startsWith("ff02")) return;
            Dev d = dev(smac, null);
            d.ip6 = sip6;
            d.pk++;
            d.by += data.length;
            Dns x = parseDns(Arrays.copyOfRange(data, p + 8, end));
            if (x != null) {
                if (dp == 53 && !x.resp) {
                    d.dns++;
                    for (String n : x.names) note(d, n);
                } else if (dp == 5353) {
                    mdns(d, x);
                }
            }
        }
    }

    private void mdns(Dev d, Dns x) {
        for (String n : x.names) {
            if (n.endsWith(".local") && !n.startsWith("_") && d.host.isEmpty()) d.host = n.substring(0, n.length() - 6);
            note(d, n);
        }
    }

    private void dhcp(byte[] p) {
        if (p.length < 240 || p[236] != 0x63 || p[237] != (byte) 0x82 || p[238] != 0x53 || p[239] != 0x63) return;
        String cmac = mac(p, 28), ciaddr = ip4(p, 12), host = "", vendor = "", req = "";
        StringBuilder opt55 = new StringBuilder();
        int type = 0, i = 240;
        while (i < p.length) {
            int t = p[i] & 0xFF;
            if (t == 255) break;
            if (t == 0) { i++; continue; }
            if (i + 1 >= p.length) break;
            int l = p[i + 1] & 0xFF, s = i + 2, e = Math.min(p.length, s + l);
            i = s + l;
            if (t == 53 && e > s) type = p[s] & 0xFF;
            else if (t == 12) host = new String(p, s, e - s, StandardCharsets.UTF_8);
            else if (t == 60) vendor = new String(p, s, e - s, StandardCharsets.UTF_8);
            else if (t == 55) { for (int k = s; k < e; k++) opt55.append(k > s ? "," : "").append(p[k] & 0xFF); }
            else if (t == 50 && e - s >= 4) req = ip4(p, s);
        }
        if ((type == 1 || type == 3 || type == 5 || type == 8) && !cmac.equals("00:00:00:00:00:00")) {
            String ipUse = !req.isEmpty() ? req : (!ciaddr.equals("0.0.0.0") ? ciaddr : null);
            Dev dd = dev(cmac, ipUse);
            if (!host.isEmpty()) dd.host = host.trim();
            if (!vendor.isEmpty()) dd.vendor = vendor.trim();
            addEv(dd, "DHCP", "", "Host=" + (host.isEmpty() ? "-" : host) + " Vendor=" + (vendor.isEmpty() ? "-" : vendor));
        }
    }

    private static Dns parseDns(byte[] p) {
        if (p.length < 12) return null;
        Dns r = new Dns();
        int fl = u16(p, 2), qd = u16(p, 4), off = 12;
        r.resp = (fl & 0x8000) != 0;
        for (int q = 0; q < Math.min(qd, 5); q++) {
            StringBuilder name = new StringBuilder();
            int pos = off, end = -1, depth = 0;
            while (pos < p.length && depth < 20) {
                int l = p[pos] & 0xFF;
                if (l == 0) { pos++; break; }
                if ((l & 0xC0) == 0xC0) {
                    if (pos + 1 >= p.length) break;
                    int ptr = ((l & 0x3F) << 8) | (p[pos + 1] & 0xFF);
                    if (end < 0) end = pos + 2;
                    pos = ptr;
                    depth++;
                    continue;
                }
                if (pos + 1 + l > p.length) break;
                if (name.length() > 0) name.append('.');
                name.append(new String(p, pos + 1, l, StandardCharsets.ISO_8859_1));
                pos += 1 + l;
            }
            off = (end >= 0 ? end : pos) + 4;
            if (name.length() > 0) r.names.add(name.toString().toLowerCase(Locale.ROOT));
            if (off > p.length) break;
        }
        return r;
    }

    private static String parseSni(byte[] p, int o) {
        try {
            if (p.length - o < 6 || p[o] != 22 || p[o + 5] != 1) return null;
            int i = o + 9 + 2 + 32;
            i += 1 + (p[i] & 0xFF);
            i += 2 + u16(p, i);
            i += 1 + (p[i] & 0xFF);
            int end = i + 2 + u16(p, i);
            i += 2;
            while (i + 4 <= end) {
                int et = u16(p, i), el = u16(p, i + 2);
                i += 4;
                if (et == 0) {
                    int listLen = u16(p, i);
                    int from = i + 5, to = i + 2 + listLen;
                    if (to > from && to <= p.length) {
                        return new String(p, from, to - from, StandardCharsets.US_ASCII).toLowerCase(Locale.ROOT);
                    }
                    return null;
                }
                i += el;
            }
        } catch (RuntimeException e) {
            return null;
        }
        return null;
    }

    private Dev dev(String mac, String ipNew) {
        Dev d = devs.get(mac);
        boolean isNew = d == null;
        if (isNew) { d = new Dev(mac); devs.put(mac, d); }
        if (ipNew != null) d.ip = ipNew;
        d.last = System.currentTimeMillis();
        if (isNew) {
            namesWanted = true;
            addEv(d, "Neu", "", mac + " (" + oui(mac) + ")");
        }
        return d;
    }

    private void addEv(Dev d, String kind, String service, String domain) {
        String key = d.mac + "|" + kind + "|" + domain;
        String now = fmtTime.format(new Date());
        Ev old = evIndex.get(key);
        if (old != null) {
            events.remove(old);
            old.count++;
            old.time = now;
            events.addFirst(old);
            return;
        }
        Ev e = new Ev(now, name(d), typeName(d), kind, service, domain, shownIp(d), d.mac);
        events.addFirst(e);
        evIndex.put(key, e);
        while (events.size() > MAX_EVENTS) {
            Ev r = events.removeLast();
            evIndex.remove(r.mac + "|" + r.kind + "|" + r.domain);
        }
    }

    private static void inc(Map<String, Integer> m, String k) {
        Integer v = m.get(k);
        m.put(k, v == null ? 1 : v + 1);
    }

    private void note(Dev d, String dom) {
        if (dom == null || dom.isEmpty()) return;
        boolean firstOnDev = !d.domains.containsKey(dom);
        inc(d.domains, dom);
        dnsTotal++;
        if (domStats.size() > 20000) domStats.clear();
        DomStat ds = domStats.get(dom);
        boolean first = ds == null;
        if (first) { ds = new DomStat(); domStats.put(dom, ds); }
        Rules.Rule hit = null;
        for (Rules.Rule r : Rules.CATS) {
            if (r.rx.matcher(dom).find()) { hit = r; break; }
        }
        boolean local = dom.endsWith(".local");
        ds.count++;
        ds.lastMs = System.currentTimeMillis();
        ds.macs.add(d.mac);
        ds.kind = hit != null ? hit.kind : (local ? "Lokal" : "Seite");
        ds.service = hit != null ? hit.name : "";
        if (hit == null) {
            if (first && !local) addEv(d, "Seite", "", dom);
        } else {
            inc(d.cats, hit.name);
            if (hit.kind.equals("Streaming")) { d.stream++; if (firstOnDev) d.streamDoms++; }
            else if (hit.kind.equals("Spiel")) { d.games++; if (firstOnDev) d.gameDoms++; }
            else if (hit.kind.equals("Social")) { d.social++; if (firstOnDev) d.socialDoms++; }
            else if (hit.kind.equals("Werbung")) { d.ads++; adTotal++; }
            else if (hit.kind.equals("Umgehung")) d.vpn = true;
            addEv(d, hit.kind, hit.name, dom);
        }
        for (Rules.Rule h : Rules.HINTS) {
            if (h.rx.matcher(dom).find()) inc(d.hints, h.name);
        }
        if (csv != null) {
            try {
                csv.write(fmtFull.format(new Date()) + "," + cell(shownIp(d)) + "," + d.mac + "," + cell(name(d)) + ","
                        + cell(dom) + "," + cell(hit != null ? hit.kind : (local ? "Lokal" : "Unklassifiziert")) + ","
                        + cell(hit != null ? hit.name : "") + "\n");
                csv.flush();
            } catch (IOException e) {
                csv = null;
            }
        }
    }

    // ---------- Traffic je Domain und Land ----------

    private void mapIp(String ipAddr, String dom) {
        if (dom == null || dom.isEmpty() || dom.endsWith(".local") || dom.endsWith(".arpa")) return;
        if (ipDomain.size() > 30000) ipDomain.clear();
        ipDomain.put(ipAddr, dom);
    }

    private static int skipName(byte[] p, int off) {
        int guard = 0;
        while (off < p.length && guard++ < 64) {
            int l = p[off] & 0xFF;
            if (l == 0) return off + 1;
            if ((l & 0xC0) == 0xC0) return off + 2;
            off += 1 + l;
        }
        return p.length;
    }

    private static List<String> parseAnswerIps(byte[] p) {
        List<String> out = new ArrayList<>();
        try {
            if (p.length < 12) return out;
            int fl = u16(p, 2);
            if ((fl & 0x8000) == 0 || (fl & 0xF) != 0) return out;
            int qd = u16(p, 4), an = u16(p, 6), off = 12;
            for (int q = 0; q < qd && q < 5; q++) off = skipName(p, off) + 4;
            for (int a = 0; a < an && a < 40; a++) {
                off = skipName(p, off);
                if (off + 10 > p.length) break;
                int type = u16(p, off), rdlen = u16(p, off + 8);
                off += 10;
                if (off + rdlen > p.length) break;
                if (type == 1 && rdlen == 4) out.add(ip4(p, off));
                else if (type == 28 && rdlen == 16) out.add(ip6(p, off));
                off += rdlen;
            }
        } catch (RuntimeException e) {
            // unvollständige Antwort ignorieren
        }
        return out;
    }

    private boolean isLocalIp(String a) {
        try {
            if (a.indexOf(':') >= 0) {
                return a.startsWith("fe80") || a.startsWith("ff") || a.startsWith("fd") || a.startsWith("fc")
                        || a.startsWith("0:0:0:0:0:0:0:");
            }
            if (a.startsWith(lanPrefix) || a.startsWith("10.") || a.startsWith("192.168.") || a.startsWith("169.254.")) return true;
            if (a.startsWith("172.")) {
                int b = Integer.parseInt(a.substring(4, a.indexOf('.', 4)));
                if (b >= 16 && b <= 31) return true;
            }
            return Integer.parseInt(a.substring(0, a.indexOf('.'))) >= 224 || a.startsWith("0.");
        } catch (RuntimeException e) {
            return true;
        }
    }

    private void account(byte[] data, String smac, String sip, String dip) {
        int len = data.length;
        Dev up = devs.get(smac);
        if (up != null && !isLocalIp(dip)) {
            traffic(up, dip, len, true);
            return;
        }
        Dev down = devs.get(mac(data, 0));
        if (down != null && !isLocalIp(sip)) traffic(down, sip, len, false);
    }

    private void traffic(Dev d, String extIp, int len, boolean up) {
        if (up) d.up += len; else d.down += len;
        String dom = ipDomain.get(extIp);
        if (dom == null) return;
        DomStat ds = domStats.get(dom);
        if (ds != null) {
            if (up) ds.up += len; else ds.down += len;
            if (!extIp.equals(ds.ip)) {
                ds.ip = extIp;
                Geo.I.request(extIp);
            }
        }
        long[] b = d.domBytes.get(dom);
        if (b == null) {
            if (d.domBytes.size() >= 3000) return;
            b = new long[2];
            d.domBytes.put(dom, b);
        }
        b[up ? 0 : 1] += len;
    }

    static String bytes(long b) {
        if (b < 1024) return b + " B";
        if (b < 1048576) return String.format(Locale.GERMAN, "%.1f KB", b / 1024.0);
        if (b < 1073741824L) return String.format(Locale.GERMAN, "%.1f MB", b / 1048576.0);
        return String.format(Locale.GERMAN, "%.2f GB", b / 1073741824.0);
    }

    private static String emoji(int cp) { return new String(Character.toChars(cp)); }

    private String badges(Dev d, int maxG, int maxS, int maxSo) {
        StringBuilder b = new StringBuilder();
        String crown = " " + emoji(0x1F451);
        if (d.gameDoms > 0) b.append(emoji(0x1F3AE)).append(' ').append(d.gameDoms).append(d.gameDoms == maxG ? crown : "").append("   ");
        if (d.streamDoms > 0) b.append(emoji(0x1F4FA)).append(' ').append(d.streamDoms).append(d.streamDoms == maxS ? crown : "").append("   ");
        if (d.socialDoms > 0) b.append(emoji(0x1F4AC)).append(' ').append(d.socialDoms).append(d.socialDoms == maxSo ? crown : "");
        return b.toString().trim();
    }

    static String cell(String s) {
        if (s == null) s = "";
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    // ---------- Namen, Typ, Hersteller ----------

    private String shownIp(Dev d) {
        if (!d.ip.equals("?")) return d.ip;
        return d.ip6.isEmpty() ? "?" : d.ip6;
    }

    private String name(Dev d) {
        String mk = d.mac.toLowerCase(Locale.ROOT);
        String u = userNames.get(mk);
        if (u != null && !u.isEmpty()) return u;
        u = boxByMac.get(mk);
        if (u != null && !u.isEmpty()) return u;
        if (!d.ip.equals("?")) {
            u = boxByIp.get(d.ip);
            if (u != null && !u.isEmpty()) return u;
        }
        if (!d.host.isEmpty() && !d.host.matches("^(PC-)?19?2-168-178-\\d+$")) return d.host;
        u = userNames.get(d.ip);
        if (u != null && !u.isEmpty()) return u;
        return shownIp(d);
    }

    private static void add(Map<String, Integer> m, String k, int n) {
        Integer v = m.get(k);
        m.put(k, (v == null ? 0 : v) + n);
    }

    private String typeName(Dev d) {
        Map<String, Integer> sc = new HashMap<>(d.hints);
        String v = d.vendor.toLowerCase(Locale.ROOT), h = d.host.toLowerCase(Locale.ROOT);
        if (v.contains("android") || v.contains("dhcpcd")) add(sc, "Android/Google", 5);
        if (v.contains("msft")) add(sc, "Windows", 5);
        for (String[] kv : H_PAIRS) if (h.contains(kv[0])) add(sc, kv[1], 8);
        String nm = name(d).toLowerCase(Locale.ROOT);
        for (String[] kv : N_PAIRS) if (nm.contains(kv[0])) add(sc, kv[1], 9);
        if (d.stream > 0 && !sc.containsKey("Smart-TV")) add(sc, "Streaming-Gerät", 3);
        String best = null;
        int bv = -1;
        for (Map.Entry<String, Integer> e : sc.entrySet()) {
            if (e.getValue() > bv) { bv = e.getValue(); best = e.getKey(); }
        }
        return best == null ? "unklar" : best;
    }

    private static boolean privateMac(String m) {
        return m.length() > 1 && (Character.digit(m.charAt(1), 16) & 2) == 2;
    }

    private static String oui(String m) {
        if (privateMac(m)) return "randomisiert (Datenschutz)";
        String v = Rules.OUI.get(m.substring(0, 8));
        return v != null ? v : "unbekannt (" + m.substring(0, 8) + ")";
    }

    private String flags(Dev d) {
        List<String> f = new ArrayList<>();
        if (d.stream > 0) f.add("Stream");
        if (d.ads > 0) f.add("Werb");
        if (d.vpn) f.add("VPN!");
        if (d.otherDns > 0) f.add("DNS!");
        return String.join(",", f);
    }

    // ---------- Ansicht ----------

    Snap snapshot() { return snapshot(0, false); }

    Snap snapshot(int domLimit) { return snapshot(domLimit, false); }

    Snap snapshot(int domLimit, boolean byTraffic) {
        synchronized (lock) {
            Snap s = new Snap();
            s.packets = total; s.dns = dnsTotal; s.ads = adTotal; s.devices = devs.size();
            s.running = running; s.status = status; s.namesInfo = namesInfo;
            long end = running || endMs == 0 ? System.currentTimeMillis() : endMs;
            s.seconds = startMs == 0 ? 0 : Math.max(0, (end - startMs) / 1000);
            Map<String, String[]> cache = new HashMap<>();
            int maxG = 0, maxS = 0, maxSo = 0;
            for (Dev d : devs.values()) {
                cache.put(d.mac, new String[]{name(d), typeName(d), shownIp(d)});
                maxG = Math.max(maxG, d.gameDoms);
                maxS = Math.max(maxS, d.streamDoms);
                maxSo = Math.max(maxSo, d.socialDoms);
            }
            for (Ev e : events) {
                Ev c = e.copy();
                String[] k = cache.get(e.mac);
                if (k != null) { c.name = k[0]; c.type = k[1]; c.ip = k[2]; }
                s.events.add(c);
            }
            for (Dev d : devs.values()) {
                Engine.DevView v = new Engine.DevView();
                String[] k = cache.get(d.mac);
                v.name = k[0]; v.type = k[1]; v.ip = k[2]; v.mac = d.mac; v.vendor = oui(d.mac);
                v.flags = flags(d); v.last = fmtTime.format(new Date(d.last));
                v.pk = d.pk; v.dns = d.dns; v.up = d.up; v.down = d.down; v.bytes = d.up + d.down;
                v.badges = badges(d, maxG, maxS, maxSo);
                v.top = (d.gameDoms > 0 && d.gameDoms == maxG) || (d.streamDoms > 0 && d.streamDoms == maxS)
                        || (d.socialDoms > 0 && d.socialDoms == maxSo);
                s.devs.add(v);
            }
            Collections.sort(s.devs, (a, b) -> Long.compare(b.pk, a.pk));
            if (domLimit > 0) {
                List<Map.Entry<String, DomStat>> all = new ArrayList<>(domStats.entrySet());
                if (byTraffic) {
                    Collections.sort(all, (a, b) -> Long.compare(b.getValue().up + b.getValue().down, a.getValue().up + a.getValue().down));
                } else {
                    Collections.sort(all, (a, b) -> Long.compare(b.getValue().count, a.getValue().count));
                }
                int n = Math.min(domLimit, all.size());
                for (int i = 0; i < n; i++) {
                    DomStat ds = all.get(i).getValue();
                    DomView dv = new DomView();
                    dv.domain = all.get(i).getKey();
                    dv.count = ds.count;
                    dv.up = ds.up;
                    dv.down = ds.down;
                    dv.kind = ds.kind;
                    dv.service = ds.service;
                    dv.last = fmtTime.format(new Date(ds.lastMs));
                    if (!ds.ip.isEmpty()) {
                        String cc = Geo.I.get(ds.ip);
                        if (cc == null) Geo.I.request(ds.ip);
                        else if (!cc.isEmpty()) { dv.cc = cc; dv.country = Geo.flag(cc); }
                    }
                    StringBuilder sb = new StringBuilder();
                    int k = 0;
                    for (String m : ds.macs) {
                        String[] info = cache.get(m);
                        if (info == null) continue;
                        if (k < 3) {
                            if (k > 0) sb.append(", ");
                            sb.append(info[0]);
                        }
                        k++;
                    }
                    if (k > 3) sb.append(" +").append(k - 3);
                    dv.devices = sb.toString();
                    dv.devCount = k;
                    s.doms.add(dv);
                }
            }
            return s;
        }
    }

    ExportData exportData() {
        synchronized (lock) {
            ExportData x = new ExportData();
            x.packets = total; x.dns = dnsTotal; x.devices = devs.size(); x.status = status;
            long end = running || endMs == 0 ? System.currentTimeMillis() : endMs;
            x.seconds = startMs == 0 ? 0 : Math.max(0, (end - startMs) / 1000);
            for (Dev d : devs.values()) {
                DevData dd = new DevData();
                dd.name = name(d); dd.mac = d.mac; dd.ip = shownIp(d); dd.type = typeName(d);
                dd.vendor = oui(d.mac); dd.flags = flags(d); dd.dns = d.dns;
                dd.up = d.up; dd.down = d.down;
                dd.gameDoms = d.gameDoms; dd.streamDoms = d.streamDoms; dd.socialDoms = d.socialDoms;
                dd.domains = new HashMap<>(d.domains);
                dd.bytes = new HashMap<>(d.domBytes);
                for (String dom : d.domains.keySet()) {
                    DomStat ds = domStats.get(dom);
                    if (ds == null || ds.ip.isEmpty()) continue;
                    String c = Geo.I.get(ds.ip);
                    if (c == null) Geo.I.request(ds.ip);
                    else if (!c.isEmpty()) dd.cc.put(dom, c);
                }
                x.devs.add(dd);
            }
            Collections.sort(x.devs, (a, b) -> Long.compare(b.dns, a.dns));
            return x;
        }
    }

    private void startNamesWorker() {
        Thread t = new Thread(() -> {
            try { Thread.sleep(3000); } catch (InterruptedException ie) { return; }
            String mySid = null;
            while (running) {
                long now = System.currentTimeMillis();
                boolean want;
                String host, usr, pw;
                synchronized (lock) {
                    want = (namesWanted && now - lastNames > 10000) || now - lastNames > 120000;
                    host = ip; usr = user; pw = password;
                }
                if (want) {
                    try {
                        if (mySid == null) mySid = FritzSession.login(host, usr, pw);
                        Map<String, String[]> found = HostNames.fetch(host, mySid);
                        synchronized (lock) {
                            boxByMac.clear();
                            boxByIp.clear();
                            for (Map.Entry<String, String[]> en : found.entrySet()) {
                                String nm = en.getValue()[0], hip = en.getValue()[1];
                                if (nm.isEmpty()) continue;
                                boxByMac.put(en.getKey(), nm);
                                if (!hip.isEmpty()) boxByIp.put(hip, nm);
                            }
                            namesWanted = false;
                            lastNames = System.currentTimeMillis();
                            namesInfo = "Namen: " + boxByMac.size() + " von der FRITZ!Box";
                        }
                    } catch (FritzSession.AuthException ae) {
                        synchronized (lock) { namesInfo = "Namen: " + ae.getMessage(); }
                        return;
                    } catch (IOException ex) {
                        mySid = null;
                        synchronized (lock) {
                            namesWanted = false;
                            lastNames = System.currentTimeMillis() - 90000;
                            namesInfo = "Namen: Abgleich fehlgeschlagen (" + (ex.getMessage() == null ? "Fehler" : ex.getMessage()) + ")";
                        }
                    }
                }
                try { Thread.sleep(5000); } catch (InterruptedException ie) { break; }
            }
        }, "fritz-names");
        t.setDaemon(true);
        namesWorker = t;
        t.start();
    }

    private static List<Map.Entry<String, Integer>> top(Map<String, Integer> m, int n) {
        List<Map.Entry<String, Integer>> l = new ArrayList<>(m.entrySet());
        Collections.sort(l, (a, b) -> Integer.compare(b.getValue(), a.getValue()));
        return l.size() > n ? l.subList(0, n) : l;
    }

    String deviceDetail(String mac) {
        synchronized (lock) {
            Dev d = devs.get(mac);
            if (d == null) return "Keine Daten";
            StringBuilder b = new StringBuilder();
            b.append("IP: ").append(shownIp(d));
            if (!d.ip6.isEmpty() && !d.ip.equals("?")) b.append("\nIPv6: ").append(d.ip6);
            b.append("\nMAC: ").append(d.mac).append("\nHersteller: ").append(oui(d.mac));
            b.append("\nTyp: ").append(typeName(d));
            if (!d.host.isEmpty()) b.append("\nHostname: ").append(d.host);
            if (!d.vendor.isEmpty()) b.append("\nDHCP-Vendor: ").append(d.vendor);
            b.append("\n\nPakete: ").append(d.pk).append("  ·  DNS: ").append(d.dns);
            b.append("\nTraffic: ↑ ").append(bytes(d.up)).append("  ↓ ").append(bytes(d.down));
            b.append("\nVerschiedene URLs: Spiele ").append(d.gameDoms).append(", Streaming ").append(d.streamDoms)
                    .append(", Social ").append(d.socialDoms);
            b.append("\nErstmals: ").append(fmtTime.format(new Date(d.first))).append("  ·  Zuletzt: ").append(fmtTime.format(new Date(d.last)));
            String f = flags(d);
            if (!f.isEmpty()) b.append("\nHinweise: ").append(f);
            if (!d.cats.isEmpty()) {
                b.append("\n\nDienste");
                for (Map.Entry<String, Integer> e : top(d.cats, 10)) b.append("\n").append(e.getValue()).append(" × ").append(e.getKey());
            }
            b.append("\n\nHäufigste Domains");
            for (Map.Entry<String, Integer> e : top(d.domains, 10)) b.append("\n").append(e.getValue()).append(" × ").append(e.getKey());
            if (!d.domBytes.isEmpty()) {
                List<Map.Entry<String, long[]>> tb = new ArrayList<>(d.domBytes.entrySet());
                Collections.sort(tb, (x, y) -> Long.compare(y.getValue()[0] + y.getValue()[1], x.getValue()[0] + x.getValue()[1]));
                b.append("\n\nMeiste Daten");
                for (int i = 0; i < Math.min(5, tb.size()); i++) {
                    long[] v = tb.get(i).getValue();
                    b.append("\n").append(tb.get(i).getKey()).append("  ↑").append(bytes(v[0])).append(" ↓").append(bytes(v[1]));
                }
            }
            b.append("\n\nZuordnung nach MAC. Domain-Muster sind Hinweise, kein Beleg für konkrete App-Nutzung.");
            return b.toString();
        }
    }

    String devicesJson() {
        synchronized (lock) {
            try {
                JSONArray arr = new JSONArray();
                for (Dev d : devs.values()) {
                    JSONObject o = new JSONObject();
                    o.put("name", name(d)); o.put("ip", shownIp(d)); o.put("mac", d.mac);
                    o.put("geraetetyp", typeName(d)); o.put("hersteller", oui(d.mac));
                    o.put("dhcp_hostname", d.host); o.put("dhcp_vendor", d.vendor);
                    o.put("pakete", d.pk); o.put("bytes", d.by); o.put("dns_anfragen", d.dns);
                    o.put("streaming_anfragen", d.stream); o.put("werbung_anfragen", d.ads);
                    o.put("vpn_verdacht", d.vpn); o.put("eigenes_dns", d.otherDns);
                    JSONObject cats = new JSONObject();
                    for (Map.Entry<String, Integer> e : d.cats.entrySet()) cats.put(e.getKey(), e.getValue());
                    o.put("dienste", cats);
                    JSONArray td = new JSONArray();
                    for (Map.Entry<String, Integer> e : top(d.domains, 30)) {
                        JSONArray pair = new JSONArray();
                        pair.put(e.getKey()); pair.put(e.getValue());
                        td.put(pair);
                    }
                    o.put("top_domains", td);
                    arr.put(o);
                }
                return arr.toString(1);
            } catch (JSONException e) {
                return "[]";
            }
        }
    }
}
