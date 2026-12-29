package net.fritzlive.viewer;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Länder-Heatmap als Liste: Intensität nach Anfragen oder Datenmenge. */
public final class HeatActivity extends Activity {
    private static final int BG = 0xff0c151d, CARD = 0xff172732, CARD2 = 0xff22394a, TEXT = 0xffedf5f8, SUB = 0xffacbfca,
            MINT = 0xff69ead2, DARK = 0xff06231f, AMBER = 0xffffd666, HOT = 0xffff5a5a;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final LandAdapter adapter = new LandAdapter();
    private int metric = 0;
    private TextView status, metricBtn;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            refresh();
            ui.postDelayed(this, 2000);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        SharedPreferences prefs = getSharedPreferences("viewer", MODE_PRIVATE);
        Engine.I.configure(prefs.getString("ip", "192.168.178.1"), prefs.getString("user", ""),
                Vault.load(this), prefs.getString("iface", "1-lan"));
        Geo.I.setEnabled(prefs.getBoolean("geo", true));

        int pad = dp(14);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(pad, pad, pad, pad);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = tv("Länder-Heat", 22, MINT);
        title.setTypeface(null, Typeface.BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        metricBtn = new Button(this);
        metricBtn.setAllCaps(false);
        metricBtn.setTextSize(12);
        metricBtn.setTextColor(TEXT);
        metricBtn.setBackground(round(CARD, 10));
        metricBtn.setOnClickListener(v -> {
            metric = (metric + 1) % 2;
            refresh();
        });
        head.addView(metricBtn);
        root.addView(head);

        status = tv("", 12, SUB);
        status.setPadding(0, dp(4), 0, dp(6));
        root.addView(status);

        ListView list = new ListView(this);
        list.setDivider(null);
        list.setAdapter(adapter);
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    @Override protected void onStart() { super.onStart(); ui.post(tick); }
    @Override protected void onStop() { ui.removeCallbacks(tick); super.onStop(); }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private TextView tv(String t, int sp, int c) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(c);
        return v;
    }

    private GradientDrawable round(int color, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(r));
        return g;
    }

    private static final class Land {
        String cc = "", name = "";
        long reqs, bytes;
        final LinkedHashSet<String> domains = new LinkedHashSet<>();
    }

    private void refresh() {
        Engine.Snap s = Engine.I.snapshot(1200, false);
        metricBtn.setText(metric == 0 ? "Anfragen" : "Datenmenge");
        Map<String, Land> by = new LinkedHashMap<>();
        int unknown = 0;
        StringBuilder missing = new StringBuilder();
        for (Engine.DomView d : s.doms) {
            if (d.cc == null || d.cc.isEmpty()) {
                unknown++;
                if (missing.length() < 80) {
                    if (missing.length() > 0) missing.append(", ");
                    missing.append(d.domain);
                }
                continue;
            }
            Land l = by.get(d.cc);
            if (l == null) {
                l = new Land();
                l.cc = d.cc;
                l.name = d.country == null || d.country.isEmpty()
                        ? new Locale("", d.cc).getDisplayCountry(Locale.GERMAN) : d.country;
                by.put(d.cc, l);
            }
            l.reqs += d.count;
            l.bytes += d.up + d.down;
            l.domains.add(d.domain);
        }
        List<Land> rows = new ArrayList<>(by.values());
        final int m = metric;
        Collections.sort(rows, (a, c) -> m == 0 ? Long.compare(c.reqs, a.reqs) : Long.compare(c.bytes, a.bytes));
        adapter.rows.clear();
        adapter.rows.addAll(rows);
        adapter.notifyDataSetChanged();

        long total = 0;
        for (Land l : rows) total += m == 0 ? l.reqs : l.bytes;
        status.setText(rows.size() + " Länder · " + (m == 0 ? s.doms.size() + " Domains" : human(total) + " gesamt")
                + (unknown > 0 ? " · " + unknown + " ohne Land" : "")
                + (missing.length() > 0 ? "\nohne Land: " + missing + (unknown > 5 ? " …" : "") : ""));
    }

    private int heatColor(double f) {
        f = Math.max(0, Math.min(1, f));
        int a, b;
        double t;
        if (f < 0.5) { a = MINT; b = AMBER; t = f / 0.5; }
        else { a = AMBER; b = HOT; t = (f - 0.5) / 0.5; }
        int r = (int) (((a >> 16) & 0xff) + t * (((b >> 16) & 0xff) - ((a >> 16) & 0xff)));
        int g = (int) (((a >> 8) & 0xff) + t * (((b >> 8) & 0xff) - ((a >> 8) & 0xff)));
        int bl = (int) ((a & 0xff) + t * ((b & 0xff) - (a & 0xff)));
        return 0xff000000 | (r << 16) | (g << 8) | bl;
    }

    private static String human(long b) {
        if (b < 1024) return b + " B";
        if (b < 1048576) return String.format(Locale.GERMAN, "%.1f KB", b / 1024.0);
        if (b < 1073741824L) return String.format(Locale.GERMAN, "%.1f MB", b / 1048576.0);
        return String.format(Locale.GERMAN, "%.2f GB", b / 1073741824.0);
    }

    private final class LandAdapter extends BaseAdapter {
        final List<Land> rows = new ArrayList<>();
        public int getCount() { return rows.size(); }
        public Object getItem(int i) { return rows.get(i); }
        public long getItemId(int i) { return i; }

        public View getView(int i, View v, ViewGroup parent) {
            LinearLayout card;
            TextView[] t;
            if (v == null) {
                card = new LinearLayout(HeatActivity.this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(12), dp(9), dp(12), dp(9));
                t = new TextView[]{tv("", 16, TEXT), tv("", 12, SUB), tv("", 13, MINT)};
                t[0].setTypeface(null, Typeface.BOLD);
                for (TextView x : t) card.addView(x);
                card.setTag(t);
            } else {
                card = (LinearLayout) v;
                t = (TextView[]) v.getTag();
            }
            Land l = rows.get(i);
            Land top = rows.get(0);
            long val = metric == 0 ? l.reqs : l.bytes;
            long max = metric == 0 ? Math.max(1, top.reqs) : Math.max(1, top.bytes);
            double f = (double) val / max;
            int col = heatColor(f);

            card.setBackground(round(f > 0.66 ? CARD2 : CARD, 12));
            t[0].setTextColor(col);
            String flag = Geo.flag(l.cc);
            t[0].setText((flag.isEmpty() ? "" : flag + "  ") + (l.name.isEmpty() ? l.cc : l.name) + "  ·  " + l.cc);
            int blocks = (int) Math.round(f * 10);
            StringBuilder bar = new StringBuilder();
            for (int k = 0; k < 10; k++) bar.append(k < blocks ? "█" : "·");
            t[1].setText(l.reqs + " Anfragen  ·  " + l.domains.size() + " Domains  ·  " + human(l.bytes));
            t[2].setTextColor(col);
            t[2].setText(bar + "  " + Math.round(f * 100) + " %");
            return card;
        }
    }
}
