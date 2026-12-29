package net.fritzlive.viewer;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int BG = 0xff0c151d, CARD = 0xff172732, CARD2 = 0xff22394a, TEXT = 0xffedf5f8, SUB = 0xffacbfca,
            MINT = 0xff69ead2, DARK = 0xff06231f, RED = 0xffff7a7a, AMBER = 0xffffd666;
    private static final String[] KINDS = {"Alle", "Streaming", "Spiel", "Social", "Werbung", "Umgehung", "Seite", "Lokal", "DHCP", "Neu"};
    private static final int REQ_EXPORT = 12;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private Engine.Snap last = new Engine.Snap();
    private boolean visible = false;
    private int mode = 0;
    private int sortDom = 0, sortDev = 0, sortHist = 0;
    private String kindFilter = "Alle";
    private int pendingExport = 0;

    private TextView pill, statusTv, statPk, statDev, statDns, statAds, tabEvents, tabDoms, tabDevs, tabHistory, empty;
    private EditText search;
    private Spinner filter;
    private ListView list;
    private Button btnStart;
    private final EvAdapter evAdapter = new EvAdapter();
    private final DomAdapter domAdapter = new DomAdapter();
    private final DevAdapter devAdapter = new DevAdapter();
    private final HistAdapter histAdapter = new HistAdapter();

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!visible) return;
            last = Engine.I.snapshot(mode == 1 ? 400 : 0, mode == 1 && sortDom == 1);
            render();
            ui.postDelayed(this, 1000);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("viewer", MODE_PRIVATE);
        if (b != null) pendingExport = b.getInt("export");
        loadNames();
        Engine.I.configure(prefs.getString("ip", "192.168.178.1"), prefs.getString("user", ""),
                Vault.load(this), prefs.getString("iface", "1-lan"));
        Geo.I.setEnabled(prefs.getBoolean("geo", true));
        int pad = dp(14);
        LinearLayout root = col();
        root.setBackgroundColor(BG);
        root.setPadding(pad, pad, pad, pad);
        if (Build.VERSION.SDK_INT >= 30) root.setOnApplyWindowInsetsListener((v, w) -> {
            Insets bars = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(pad + bars.left, pad + bars.top, pad + bars.right, pad + bars.bottom);
            return w;
        });

        LinearLayout head = row();
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = tv("FritzLive", 26, MINT);
        title.setTypeface(null, Typeface.BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        pill = tv("○ Gestoppt", 12, SUB);
        pill.setPadding(dp(10), dp(4), dp(10), dp(4));
        head.addView(pill);
        root.addView(head);

        statusTv = tv("Nicht verbunden", 12, SUB);
        statusTv.setMaxLines(3);
        statusTv.setPadding(0, dp(2), 0, dp(8));
        root.addView(statusTv);

        LinearLayout stats = row();
        statPk = stat(stats, "Pakete");
        statDev = stat(stats, "Geräte");
        statDns = stat(stats, "DNS");
        statAds = stat(stats, "Werbung");
        root.addView(stats);

        LinearLayout tabs = row();
        tabs.setPadding(0, dp(8), 0, dp(4));
        tabEvents = tab(tabs, "Ereignisse");
        tabDoms = tab(tabs, "Domains");
        tabDevs = tab(tabs, "Geräte");
        tabHistory = tab(tabs, "Verlauf");
        root.addView(tabs);

        LinearLayout sr = row();
        sr.setGravity(Gravity.CENTER_VERTICAL);
        search = new EditText(this);
        search.setSingleLine(true);
        search.setTextColor(TEXT);
        search.setHintTextColor(SUB);
        search.setTextSize(14);
        search.setHint("Suchen: Gerät, Domain, IP …");
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        sr.addView(search, new LinearLayout.LayoutParams(0, -2, 1));
        filter = new Spinner(this);
        ArrayAdapter<String> fa = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, KINDS);
        fa.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        filter.setAdapter(fa);
        filter.setContentDescription("Kategorie filtern");
        sr.addView(filter);
        root.addView(sr);

        list = new ListView(this);
        list.setDivider(null);
        list.setClipToPadding(false);
        empty = tv("", 14, SUB);
        empty.setPadding(dp(6), dp(14), dp(6), 0);
        root.addView(empty);
        list.setEmptyView(empty);
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bar = row();
        bar.setPadding(0, dp(8), 0, 0);
        btnStart = btn("▶ Start", MINT, DARK);
        Button btnSave = btn("Speichern", CARD, TEXT);
        Button btnAi = btn("KI", CARD, MINT);
        Button btnSet = btn("Box", CARD, TEXT);
        bar.addView(btnStart, weighted(1.4f));
        bar.addView(btnSave, weighted(1.1f));
        bar.addView(btnAi, weighted(0.7f));
        bar.addView(btnSet, weighted(0.7f));
        root.addView(bar);

        btnStart.setOnClickListener(v -> toggle());
        btnSave.setOnClickListener(v -> exportMenu());
        btnAi.setOnClickListener(v -> aiMenu());
        btnSet.setOnClickListener(v -> settings(false));
        tabEvents.setOnClickListener(v -> switchTab(0));
        tabDoms.setOnClickListener(v -> switchTab(1));
        tabDoms.setOnLongClickListener(v -> {
            sortDom = (sortDom + 1) % 3;
            toast("Domains: " + new String[]{"nach Anzahl", "nach Datenmenge", "alphabetisch"}[sortDom]);
            switchTab(1);
            return true;
        });
        tabDevs.setOnClickListener(v -> switchTab(2));
        tabDevs.setOnLongClickListener(v -> {
            sortDev = (sortDev + 1) % 3;
            toast("Geräte: " + new String[]{"nach Paketen", "nach Traffic", "alphabetisch"}[sortDev]);
            switchTab(2);
            return true;
        });
        tabHistory.setOnClickListener(v -> switchTab(3));
        tabHistory.setOnLongClickListener(v -> {
            sortHist = (sortHist + 1) % 2;
            toast(sortHist == 0 ? "Verlauf: neueste zuerst" : "Verlauf: älteste zuerst");
            switchTab(3);
            return true;
        });
        list.setOnItemClickListener((a, v, i, id) -> {
            if (mode == 2) deviceDialog(devAdapter.rows.get(i));
            else if (mode == 1) domainDialog(domAdapter.rows.get(i));
            else if (mode == 3) historyDialog(histAdapter.rows.get(i));
            else eventDialog(evAdapter.rows.get(i));
        });
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            public void onTextChanged(CharSequence s, int st, int bf, int c) { render(); }
            public void afterTextChanged(Editable s) { }
        });
        filter.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> a, View v, int i, long id) { kindFilter = KINDS[i]; render(); }
            public void onNothingSelected(AdapterView<?> a) { }
        });
        setContentView(root);
        switchTab(0);
    }

    @Override protected void onStart() { super.onStart(); visible = true; ui.post(tick); }
    @Override protected void onStop() { visible = false; ui.removeCallbacks(tick); super.onStop(); }
    @Override protected void onDestroy() { io.shutdown(); super.onDestroy(); }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("export", pendingExport); }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private LinearLayout col() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    private TextView tv(String t, int sp, int color) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        return v;
    }

    private GradientDrawable round(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private Button btn(String text, int bg, int fg) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(fg);
        b.setTextSize(14);
        b.setBackground(round(bg, 12));
        b.setMinHeight(0);
        b.setMinimumHeight(dp(46));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(dp(3), 0, dp(3), 0);
        b.setLayoutParams(lp);
        return b;
    }

    private LinearLayout.LayoutParams weighted(float w) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, w);
        lp.setMargins(dp(3), 0, dp(3), 0);
        return lp;
    }

    private TextView stat(LinearLayout parent, String label) {
        LinearLayout c = col();
        c.setBackground(round(CARD, 12));
        c.setPadding(dp(8), dp(6), dp(8), dp(6));
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView value = tv("0", 18, TEXT);
        value.setTypeface(null, Typeface.BOLD);
        c.addView(value);
        c.addView(tv(label, 11, SUB));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(dp(3), 0, dp(3), 0);
        parent.addView(c, lp);
        return value;
    }

    private TextView tab(LinearLayout parent, String text) {
        TextView t = tv(text, 14, TEXT);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(9), 0, dp(9));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(dp(3), 0, dp(3), 0);
        parent.addView(t, lp);
        return t;
    }

    private void switchTab(int m) {
        mode = m;
        styleTab(tabEvents, m == 0);
        styleTab(tabDoms, m == 1);
        styleTab(tabDevs, m == 2);
        styleTab(tabHistory, m == 3);
        filter.setVisibility(m == 2 ? View.GONE : View.VISIBLE);
        list.setAdapter(m == 0 ? evAdapter : m == 1 ? domAdapter : m == 2 ? devAdapter : histAdapter);
        last = Engine.I.snapshot(m == 1 ? 400 : 0, m == 1 && sortDom == 1);
        render();
    }

    private void styleTab(TextView t, boolean on) {
        t.setBackground(round(on ? CARD2 : CARD, 10));
        t.setTextColor(on ? MINT : SUB);
    }

    private int kindColor(String k) {
        switch (k) {
            case "Streaming": return 0xff7cc4ff;
            case "Spiel": return 0xffffb86b;
            case "Social": return 0xffff8fd1;
            case "Werbung": return RED;
            case "Umgehung": return AMBER;
            case "DHCP": return 0xffa5b4fc;
            case "Neu": return MINT;
            default: return SUB;
        }
    }

    private static String kindLabel(String k) {
        return k.equals("Umgehung") ? "VPN/DoH" : k;
    }

    private static String human(long b) {
        if (b < 1024) return b + " B";
        if (b < 1024 * 1024) return String.format(Locale.GERMAN, "%.1f KB", b / 1024.0);
        if (b < 1024L * 1024 * 1024) return String.format(Locale.GERMAN, "%.1f MB", b / 1048576.0);
        return String.format(Locale.GERMAN, "%.2f GB", b / 1073741824.0);
    }

    private void render() {
        Engine.Snap s = last;
        boolean live = s.running && s.status.startsWith("Live");
        pill.setText(live ? "● Live" : (s.running ? "◌ Verbinde" : "○ Gestoppt"));
        pill.setTextColor(live ? DARK : (s.running ? AMBER : SUB));
        pill.setBackground(round(live ? MINT : CARD, 14));
        long m = s.seconds / 60;
        statusTv.setText(s.status + (s.seconds > 0 ? "  ·  Laufzeit " + m + " min" : "")
                + (s.namesInfo.isEmpty() ? "" : "\n" + s.namesInfo));
        statPk.setText(String.valueOf(s.packets));
        statDev.setText(String.valueOf(s.devices));
        statDns.setText(String.valueOf(s.dns));
        statAds.setText(String.valueOf(s.ads));
        btnStart.setText(s.running ? "■ Stopp" : "▶ Start");
        btnStart.setBackground(round(s.running ? RED : MINT, 12));

        String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        if (mode == 2) {
            devAdapter.rows.clear();
            for (Engine.DevView d : s.devs) {
                String hay = (d.name + " " + d.ip + " " + d.mac + " " + d.type + " " + d.vendor).toLowerCase(Locale.ROOT);
                if (q.isEmpty() || hay.contains(q)) devAdapter.rows.add(d);
            }
            if (sortDev == 1) java.util.Collections.sort(devAdapter.rows, (a, b) -> Long.compare(b.bytes, a.bytes));
            else if (sortDev == 2) java.util.Collections.sort(devAdapter.rows, (a, b) -> a.name.compareToIgnoreCase(b.name));
            devAdapter.notifyDataSetChanged();
        } else if (mode == 1) {
            domAdapter.rows.clear();
            for (Engine.DomView d : s.doms) {
                if (!kindFilter.equals("Alle") && !kindFilter.equals(d.kind)) continue;
                String hay = (d.domain + " " + d.service + " " + d.kind + " " + d.devices).toLowerCase(Locale.ROOT);
                if (q.isEmpty() || hay.contains(q)) domAdapter.rows.add(d);
            }
            if (sortDom == 2) java.util.Collections.sort(domAdapter.rows, (a, b) -> a.domain.compareToIgnoreCase(b.domain));
            domAdapter.notifyDataSetChanged();
        } else if (mode == 3) {
            histAdapter.rows.clear();
            for (Hist r : loadHistory()) {
                if (!kindFilter.equals("Alle") && !kindFilter.equals(r.kind)) continue;
                String hay = (r.domain + " " + r.name + " " + r.kind + " " + r.service + " " + r.ip).toLowerCase(Locale.ROOT);
                if (q.isEmpty() || hay.contains(q)) histAdapter.rows.add(r);
            }
            if (sortHist == 1) java.util.Collections.reverse(histAdapter.rows);
            histAdapter.notifyDataSetChanged();
        } else {
            evAdapter.rows.clear();
            for (Engine.Ev e : s.events) {
                if (!kindFilter.equals("Alle") && !kindFilter.equals(e.kind)) continue;
                String hay = (e.name + " " + e.domain + " " + e.ip + " " + e.mac + " " + e.service + " " + e.type + " " + e.kind).toLowerCase(Locale.ROOT);
                if (q.isEmpty() || hay.contains(q)) evAdapter.rows.add(e);
            }
            evAdapter.notifyDataSetChanged();
        }
        empty.setText(s.running ? "Noch keine passenden Einträge." : "Mit Start den Mitschnitt der FRITZ!Box starten.");
    }

    private final class EvAdapter extends BaseAdapter {
        final List<Engine.Ev> rows = new ArrayList<>();
        public int getCount() { return rows.size(); }
        public Object getItem(int i) { return rows.get(i); }
        public long getItemId(int i) { return i; }
        public View getView(int i, View v, ViewGroup parent) {
            LinearLayout outer;
            TextView[] t;
            if (v == null) {
                outer = col();
                outer.setPadding(0, dp(3), 0, dp(3));
                LinearLayout card = col();
                card.setPadding(dp(12), dp(8), dp(12), dp(8));
                card.setBackground(round(CARD, 12));
                t = new TextView[]{tv("", 11, SUB), tv("", 15, TEXT), tv("", 12, SUB)};
                t[1].setTypeface(null, Typeface.BOLD);
                t[1].setMaxLines(2);
                t[2].setMaxLines(1);
                for (TextView x : t) card.addView(x);
                outer.addView(card);
                outer.setTag(t);
            } else {
                outer = (LinearLayout) v;
                t = (TextView[]) v.getTag();
            }
            Engine.Ev e = rows.get(i);
            t[0].setTextColor(kindColor(e.kind));
            t[0].setText(e.time + (e.count > 1 ? "  ·  ×" + e.count : "") + "  ·  " + kindLabel(e.kind)
                    + (e.service.isEmpty() ? "" : "  ·  " + e.service));
            t[1].setText(e.domain);
            t[2].setText(e.name + "  ·  " + e.type + "  ·  " + e.ip);
            return outer;
        }
    }

    private final class DomAdapter extends BaseAdapter {
        final List<Engine.DomView> rows = new ArrayList<>();
        public int getCount() { return rows.size(); }
        public Object getItem(int i) { return rows.get(i); }
        public long getItemId(int i) { return i; }
        public View getView(int i, View v, ViewGroup parent) {
            LinearLayout outer;
            TextView[] t;
            if (v == null) {
                outer = col();
                outer.setPadding(0, dp(3), 0, dp(3));
                LinearLayout card = col();
                card.setPadding(dp(12), dp(8), dp(12), dp(8));
                card.setBackground(round(CARD, 12));
                t = new TextView[]{tv("", 11, SUB), tv("", 15, TEXT), tv("", 12, SUB)};
                t[1].setTypeface(null, Typeface.BOLD);
                t[1].setMaxLines(2);
                t[2].setMaxLines(1);
                for (TextView x : t) card.addView(x);
                outer.addView(card);
                outer.setTag(t);
            } else {
                outer = (LinearLayout) v;
                t = (TextView[]) v.getTag();
            }
            Engine.DomView d = rows.get(i);
            t[0].setTextColor(kindColor(d.kind));
            String land = d.country.isEmpty() ? "" : "  ·  " + d.country + (d.cc.isEmpty() ? "" : " " + d.cc);
            t[0].setText("×" + d.count + "  ·  " + kindLabel(d.kind) + (d.service.isEmpty() ? "" : "  ·  " + d.service) + land);
            t[1].setText(d.domain);
            t[2].setText(d.devices + "  ·  ↑" + human(d.up) + " ↓" + human(d.down) + "  ·  " + d.last);
            return outer;
        }
    }

    private static final class Hist {
        String date = "", time = "", name = "", domain = "", kind = "", service = "", ip = "";
    }

    private List<Hist> loadHistory() {
        List<Hist> out = new ArrayList<>();
        File f = Engine.logFile(this);
        if (!f.exists()) return out;
        java.io.RandomAccessFile raf = null;
        try {
            raf = new java.io.RandomAccessFile(f, "r");
            long len = raf.length();
            long from = Math.max(0, len - 262144);
            raf.seek(from);
            byte[] buf = new byte[(int) (len - from)];
            raf.readFully(buf);
            String txt = new String(buf, StandardCharsets.UTF_8);
            String[] lines = txt.split("\n");
            for (int i = lines.length - 1; i >= 0 && out.size() < 2000; i--) {
                String ln = lines[i].trim();
                if (ln.isEmpty() || ln.startsWith("zeit,")) continue;
                String[] c = splitCsv(ln);
                if (c.length < 7) continue;
                Hist h = new Hist();
                String ts = c[0];
                if (ts.length() >= 16) { h.date = ts.substring(8, 10) + "." + ts.substring(5, 7) + "."; h.time = ts.substring(11); }
                else h.time = ts;
                h.ip = c[1]; h.name = c[3]; h.domain = c[4]; h.kind = c[5]; h.service = c[6];
                out.add(h);
            }
        } catch (IOException | RuntimeException e) {
            // unvollständige letzte Zeile ignorieren
        } finally {
            try { if (raf != null) raf.close(); } catch (IOException ignored) { }
        }
        return out;
    }

    private static String[] splitCsv(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder b = new StringBuilder();
        boolean q = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (q) {
                if (ch == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') { b.append('"'); i++; }
                else if (ch == '"') q = false;
                else b.append(ch);
            } else if (ch == '"') q = true;
            else if (ch == ',') { out.add(b.toString()); b.setLength(0); }
            else b.append(ch);
        }
        out.add(b.toString());
        return out.toArray(new String[0]);
    }

    private final class HistAdapter extends BaseAdapter {
        final List<Hist> rows = new ArrayList<>();
        public int getCount() { return rows.size(); }
        public Object getItem(int i) { return rows.get(i); }
        public long getItemId(int i) { return i; }
        public View getView(int i, View v, ViewGroup parent) {
            LinearLayout outer;
            TextView[] t;
            if (v == null) {
                outer = col();
                outer.setPadding(0, dp(3), 0, dp(3));
                LinearLayout card = col();
                card.setPadding(dp(12), dp(8), dp(12), dp(8));
                card.setBackground(round(CARD, 12));
                t = new TextView[]{tv("", 11, SUB), tv("", 15, TEXT), tv("", 12, SUB)};
                t[1].setTypeface(null, Typeface.BOLD);
                t[1].setMaxLines(2);
                t[2].setMaxLines(1);
                for (TextView x : t) card.addView(x);
                outer.addView(card);
                outer.setTag(t);
            } else {
                outer = (LinearLayout) v;
                t = (TextView[]) v.getTag();
            }
            Hist r = rows.get(i);
            t[0].setTextColor(kindColor(r.kind));
            t[0].setText(r.date + "  " + r.time + "  ·  " + kindLabel(r.kind) + (r.service.isEmpty() ? "" : "  ·  " + r.service));
            t[1].setText(r.domain);
            t[2].setText(r.name + (r.ip.isEmpty() ? "" : "  ·  " + r.ip));
            return outer;
        }
    }

    private final class DevAdapter extends BaseAdapter {
        final List<Engine.DevView> rows = new ArrayList<>();
        public int getCount() { return rows.size(); }
        public Object getItem(int i) { return rows.get(i); }
        public long getItemId(int i) { return i; }
        public View getView(int i, View v, ViewGroup parent) {
            LinearLayout outer;
            TextView[] t;
            if (v == null) {
                outer = col();
                outer.setPadding(0, dp(3), 0, dp(3));
                LinearLayout card = col();
                card.setPadding(dp(12), dp(8), dp(12), dp(8));
                card.setBackground(round(CARD, 12));
                t = new TextView[]{tv("", 16, TEXT), tv("", 12, SUB), tv("", 12, SUB), tv("", 11, MINT)};
                t[0].setTypeface(null, Typeface.BOLD);
                for (TextView x : t) card.addView(x);
                outer.addView(card);
                outer.setTag(t);
            } else {
                outer = (LinearLayout) v;
                t = (TextView[]) v.getTag();
            }
            Engine.DevView d = rows.get(i);
            ((LinearLayout) outer.getChildAt(0)).setBackground(round(d.top ? CARD2 : CARD, 12));
            t[0].setText(d.name + (d.top ? "  ·  ★" : ""));
            t[1].setText(d.ip + "  ·  " + d.mac);
            t[2].setText(d.type + "  ·  " + d.vendor + (d.badges.isEmpty() ? "" : "  ·  " + d.badges));
            t[3].setText("↑" + human(d.up) + " ↓" + human(d.down) + "  ·  " + d.dns + " DNS  ·  " + d.last
                    + (d.flags.isEmpty() ? "" : "  ·  " + d.flags));
            return outer;
        }
    }

    private void eventDialog(Engine.Ev e) {
        new AlertDialog.Builder(this).setTitle(e.domain).setMessage(
                "Gerät: " + e.name + "\nTyp: " + e.type + "\nIP: " + e.ip + "\nMAC: " + e.mac + "\nZeit: " + e.time
                        + "\nKategorie: " + kindLabel(e.kind) + "\nDienst: " + (e.service.isEmpty() ? "—" : e.service)
                        + "\n\nDomain-Muster sind Hinweise, kein Beleg für konkrete App-Nutzung.")
                .setPositiveButton("Schließen", null).show();
    }

    private void deviceDialog(Engine.DevView d) {
        new AlertDialog.Builder(this).setTitle(d.name).setMessage(Engine.I.deviceDetail(d.mac))
                .setPositiveButton("Schließen", null)
                .setNegativeButton("KI-Auszug", (dlg, w) -> copyText(AiReport.build(Engine.I.exportData(), d.mac, 80, true), "KI-Auszug"))
                .setNeutralButton("Umbenennen", (dlg, w) -> renameDialog(d)).show();
    }

    private void renameDialog(Engine.DevView d) {
        EditText in = new EditText(this);
        in.setSingleLine(true);
        in.setText(d.name);
        in.setSelectAllOnFocus(true);
        LinearLayout box = col();
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(in);
        new AlertDialog.Builder(this).setTitle("Gerät benennen").setMessage(d.mac).setView(box)
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Speichern", (dlg, w) -> {
                    String n = in.getText().toString().trim();
                    Engine.I.setName(d.mac, n);
                    SharedPreferences.Editor ed = prefs.edit();
                    if (n.isEmpty()) ed.remove("n_" + d.mac); else ed.putString("n_" + d.mac, n);
                    ed.apply();
                }).show();
    }

    private void loadNames() {
        Map<String, String> m = new HashMap<>();
        for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
            if (e.getKey().startsWith("n_") && e.getValue() instanceof String) m.put(e.getKey().substring(2), (String) e.getValue());
        }
        Engine.I.replaceNames(m);
    }

    private String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "1.0";
        }
    }

    private LinearLayout infoBlock() {
        LinearLayout box = col();
        box.setPadding(0, dp(10), 0, 0);
        TextView v = tv("FritzLive " + version() + " · Sebastian Rößer · basecore@gmx.de", 12, SUB);
        box.addView(v);
        TextView mail = tv("E-Mail schreiben", 12, MINT);
        mail.setPadding(0, dp(4), 0, dp(4));
        mail.setOnClickListener(x -> {
            Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:basecore@gmx.de"));
            startActivity(Intent.createChooser(i, "E-Mail"));
        });
        box.addView(mail);
        TextView gh = tv("github.com/basecore/fritzlive-android", 12, MINT);
        gh.setPadding(0, dp(4), 0, 0);
        gh.setOnClickListener(x -> startActivity(new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://github.com/basecore/fritzlive-android"))));
        box.addView(gh);
        return box;
    }

    private void settings(boolean startAfter) {
        LinearLayout area = col();
        area.setPadding(dp(20), 0, dp(20), 0);
        area.addView(tv("Anmeldung an der FRITZ!Box (nur im Heimnetz). Das Passwort wird optional verschlüsselt gespeichert. Gerätenamen holt die App regelmäßig aus der Geräteliste der Box.", 13, SUB));
        EditText ip = field("192.168.178.1", InputType.TYPE_CLASS_TEXT, prefs.getString("ip", "192.168.178.1"));
        EditText user = field("Benutzername (leer = Standard)", InputType.TYPE_CLASS_TEXT, prefs.getString("user", ""));
        EditText pw = field(Vault.has(this) ? "Passwort gespeichert – leer lassen zum Behalten" : "FRITZ!Box-Passwort",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD, "");
        EditText itf = field("Schnittstelle, z. B. 1-lan", InputType.TYPE_CLASS_TEXT, prefs.getString("iface", "1-lan"));
        CheckBox savePw = new CheckBox(this);
        savePw.setText("Passwort verschlüsselt auf diesem Gerät speichern");
        savePw.setTextColor(SUB);
        savePw.setTextSize(13);
        savePw.setChecked(prefs.getBoolean("savepw", true));
        CheckBox geo = new CheckBox(this);
        geo.setText("Land der Zielserver ermitteln (sendet Ziel-IPs an api.country.is)");
        geo.setTextColor(SUB);
        geo.setTextSize(13);
        geo.setChecked(Geo.I.isEnabled());
        area.addView(ip);
        area.addView(user);
        area.addView(pw);
        area.addView(itf);
        area.addView(savePw);
        area.addView(geo);
        area.addView(infoBlock());
        AlertDialog d = new AlertDialog.Builder(this).setTitle("FRITZ!Box verbinden").setView(area)
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton(startAfter ? "Anmelden & Start" : "Speichern", null).create();
        d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String a = ip.getText().toString().trim(), p = pw.getText().toString();
            if (!FritzSession.validIp(a)) { ip.setError("Private IPv4-Adresse, z. B. 192.168.178.1"); return; }
            if (p.isEmpty() && !Engine.I.hasPassword() && !Vault.has(this)) { pw.setError("Passwort eingeben"); return; }
            String u = user.getText().toString().trim(), f = itf.getText().toString().trim();
            prefs.edit().putString("ip", a).putString("user", u).putString("iface", f.isEmpty() ? "1-lan" : f).apply();
            Engine.I.configure(a, u, p, f);
            prefs.edit().putBoolean("geo", geo.isChecked()).putBoolean("savepw", savePw.isChecked()).apply();
            Geo.I.setEnabled(geo.isChecked());
            if (savePw.isChecked() && !p.isEmpty()) Vault.save(this, p);
            else if (!savePw.isChecked()) Vault.clear(this);
            d.dismiss();
            if (startAfter) startCapture();
        });
    }

    private EditText field(String hint, int type, String value) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setHint(hint);
        e.setInputType(type);
        e.setText(value);
        return e;
    }

    private void toggle() {
        if (Engine.I.isRunning()) {
            Engine.I.stop();
            stopService(new Intent(this, CaptureService.class));
        } else if (!Engine.I.hasPassword()) {
            settings(true);
        } else {
            Engine.I.configure(prefs.getString("ip", "192.168.178.1"), prefs.getString("user", ""), null, prefs.getString("iface", "1-lan"));
            startCapture();
        }
    }

    private void askBatteryExemption() {
        android.os.PowerManager pm = getSystemService(android.os.PowerManager.class);
        if (pm == null || pm.isIgnoringBatteryOptimizations(getPackageName()) || prefs.getBoolean("battery_asked", false)) return;
        prefs.edit().putBoolean("battery_asked", true).apply();
        new AlertDialog.Builder(this).setTitle("Im Hintergrund weiter aufzeichnen")
                .setMessage("Damit der Mitschnitt auch bei ausgeschaltetem Bildschirm zuverlässig läuft, sollte FritzLive von der Akku-Optimierung ausgenommen werden.")
                .setNegativeButton("Später", null)
                .setPositiveButton("Einstellen", (d, w) -> startActivity(new Intent(
                        android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName())))).show();
    }

    private void startCapture() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
        }
        startForegroundService(new Intent(this, CaptureService.class));
        ui.postDelayed(() -> { last = Engine.I.snapshot(); render(); }, 300);
        askBatteryExemption();
    }

    private void exportMenu() {
        String[] items = {"Ereignisse als CSV (gruppiert, mit Namen)", "Domains gruppiert als CSV", "Komplettes DNS-Log als CSV",
                "Geräteübersicht als JSON", "Log auf dem Handy löschen"};
        new AlertDialog.Builder(this).setTitle("Speichern").setItems(items, (d, i) -> {
            if (i == 4) { confirmClear(); return; }
            pendingExport = i + 1;
            Intent out = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE);
            out.setType(i == 3 ? "application/json" : "text/csv");
            String[] names = {"fritzlive-ereignisse.csv", "fritzlive-domains.csv", "fritzlive-dns-log.csv", "fritzlive-geraete.json"};
            out.putExtra(Intent.EXTRA_TITLE, names[i]);
            startActivityForResult(out, REQ_EXPORT);
        }).show();
    }

    private void confirmClear() {
        File f = Engine.logFile(this);
        new AlertDialog.Builder(this).setTitle("Log löschen?")
                .setMessage("Das DNS-Log auf dem Handy (" + human(f.length()) + ") wird gelöscht. Bereits gespeicherte Exporte bleiben erhalten.")
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Löschen", (d, w) -> { Engine.I.clearLog(getApplicationContext()); toast("Log gelöscht"); }).show();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != REQ_EXPORT) return;
        int what = pendingExport;
        pendingExport = 0;
        if (result != RESULT_OK || data == null || data.getData() == null || what == 0) return;
        Uri uri = data.getData();
        File logFile = Engine.logFile(this);
        io.execute(() -> {
            try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) throw new IOException("Ziel nicht schreibbar");
                if (what == 1) {
                    out.write(eventsCsv().getBytes(StandardCharsets.UTF_8));
                } else if (what == 2) {
                    out.write(domainsCsv().getBytes(StandardCharsets.UTF_8));
                } else if (what == 3) {
                    Engine.I.flushLog();
                    if (!logFile.exists()) throw new IOException("Noch kein Log vorhanden");
                    try (InputStream in = new FileInputStream(logFile)) {
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                    }
                } else {
                    out.write(Engine.I.devicesJson().getBytes(StandardCharsets.UTF_8));
                }
                ui.post(() -> toast("Gespeichert"));
            } catch (IOException | RuntimeException e) {
                String m = e.getMessage() == null ? "Fehler" : e.getMessage();
                ui.post(() -> toast("Speichern fehlgeschlagen: " + m));
            }
        });
    }

    private String eventsCsv() {
        List<Engine.Ev> evs = Engine.I.snapshot().events;
        StringBuilder b = new StringBuilder("zeit,name,typ,kategorie,dienst,domain,anzahl,ip,mac\n");
        for (int i = evs.size() - 1; i >= 0; i--) {
            Engine.Ev e = evs.get(i);
            b.append(Engine.cell(e.time)).append(',').append(Engine.cell(e.name)).append(',').append(Engine.cell(e.type)).append(',')
                    .append(Engine.cell(kindLabel(e.kind))).append(',').append(Engine.cell(e.service)).append(',')
                    .append(Engine.cell(e.domain)).append(',').append(e.count).append(',')
                    .append(Engine.cell(e.ip)).append(',').append(Engine.cell(e.mac)).append('\n');
        }
        return b.toString();
    }

    private String domainsCsv() {
        List<Engine.DomView> ds = Engine.I.snapshot(100000).doms;
        StringBuilder b = new StringBuilder("domain,anzahl,kategorie,dienst,geraete,zuletzt\n");
        for (Engine.DomView d : ds) {
            b.append(Engine.cell(d.domain)).append(',').append(d.count).append(',').append(Engine.cell(kindLabel(d.kind))).append(',')
                    .append(Engine.cell(d.service)).append(',').append(Engine.cell(d.devices)).append(',')
                    .append(Engine.cell(d.last)).append('\n');
        }
        return b.toString();
    }

    private void historyDialog(Hist r) {
        new AlertDialog.Builder(this).setTitle(r.domain).setMessage(
                "Zeit: " + r.date + " " + r.time + "\nGerät: " + r.name + "\nIP: " + r.ip + "\nKategorie: "
                        + kindLabel(r.kind) + "\nDienst: " + (r.service.isEmpty() ? "—" : r.service)
                        + "\n\nJeder Aufruf erscheint einzeln. Domain-Muster sind Hinweise, kein Beleg für konkrete App-Nutzung.")
                .setPositiveButton("Schließen", null)
                .setNeutralButton("Kopieren", (dlg, w) -> copyText(r.date + " " + r.time + "  " + r.name + "  " + r.domain, "Eintrag")).show();
    }

    private void domainDialog(Engine.DomView d) {
        new AlertDialog.Builder(this).setTitle(d.domain).setMessage(
                "Anfragen: " + d.count + "\nKategorie: " + kindLabel(d.kind) + "\nDienst: " + (d.service.isEmpty() ? "—" : d.service)
                        + "\nGeräte (" + d.devCount + "): " + d.devices + "\nZuletzt: " + d.last
                        + "\n\nGleiche Domains werden gruppiert. Domain-Muster sind Hinweise, kein Beleg für konkrete App-Nutzung.")
                .setPositiveButton("Schließen", null)
                .setNeutralButton("Domain kopieren", (dlg, w) -> copyText(d.domain, "Domain")).show();
    }

    private void aiMenu() {
        String[] items = {"Prompt + Traffic kopieren (alle Geräte)", "Prompt + Traffic kopieren (ein Gerät wählen)",
                "Nur den Prompt kopieren", "Prompt + Traffic teilen …"};
        new AlertDialog.Builder(this).setTitle("KI-Analyse").setItems(items, (d, i) -> {
            if (i == 0) copyText(AiReport.build(Engine.I.exportData(), null, 40, true), "Prompt + Traffic");
            else if (i == 1) pickDevice();
            else if (i == 2) copyText(AiReport.PROMPT, "Prompt");
            else shareText(AiReport.build(Engine.I.exportData(), null, 40, true));
        }).show();
    }

    private void pickDevice() {
        final List<Engine.DevView> devs = new ArrayList<>(last.devs);
        if (devs.isEmpty()) { toast("Noch keine Geräte erfasst"); return; }
        String[] labels = new String[devs.size()];
        for (int k = 0; k < labels.length; k++) {
            labels[k] = devs.get(k).name + "  ·  " + devs.get(k).ip + "  (" + devs.get(k).dns + " DNS)";
        }
        new AlertDialog.Builder(this).setTitle("Gerät für KI-Auszug").setItems(labels, (d, i) ->
                copyText(AiReport.build(Engine.I.exportData(), devs.get(i).mac, 80, true), "Prompt + Traffic")).show();
    }

    private void copyText(String text, String what) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("FritzLive", text));
        toast(what + " kopiert (" + text.length() + " Zeichen). Jetzt in die KI einfügen.");
    }

    private void shareText(String text) {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(send, "An KI-App senden"));
    }

    private void toast(String msg) { Toast.makeText(this, msg, Toast.LENGTH_LONG).show(); }
}
