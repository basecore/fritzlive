#!/usr/bin/env python3
# Laender-Tab: doppelte Flaggen beheben und Heatmap-Karte (OpenStreetMap) ergaenzen.
import io, re, sys

BASE = "app/src/main/java/net/fritzlive/viewer/"
MAIN = BASE + "MainActivity.java"
MAP = BASE + "MapActivity.java"
MANIFEST = "app/src/main/AndroidManifest.xml"
TB = '"' * 3

MAP_JAVA = r"""package net.fritzlive.viewer;

import android.app.Activity;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowInsets;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

/** Heatmap der Ziel-Laender auf einer OpenStreetMap-Karte (Leaflet im WebView). */
public final class MapActivity extends Activity {
    private static final String PAGE = @@TB@@
<!DOCTYPE html><html><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css">
<script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
<style>
html,body{margin:0;height:100%;background:#0c151d;color:#edf5f8;font-family:sans-serif}
#map{position:absolute;top:0;bottom:0;left:0;right:0}
#info{position:absolute;left:8px;right:8px;bottom:8px;z-index:1000;background:rgba(12,21,29,.9);padding:8px 10px;border-radius:10px;font-size:12px}
</style></head><body><div id="map"></div><div id="info"></div>
<script>
var DATA = %%DATA%%;
var METRIC = %%METRIC%%;
var C = {DE:[51,10],US:[39,-98],CA:[56,-106],IE:[53,-8],NL:[52.3,5.3],FR:[46.6,2.4],GB:[54,-2],CH:[46.8,8.2],AT:[47.5,14.5],BE:[50.6,4.7],SE:[62,15],NO:[61,9],DK:[56,10],FI:[64,26],PL:[52,19],CZ:[49.8,15.5],IT:[42.8,12.5],ES:[40,-4],PT:[39.5,-8],RU:[61,100],UA:[49,32],TR:[39,35],IL:[31,35],IN:[21,78],CN:[35,103],JP:[36,138],KR:[36.5,128],SG:[1.35,103.8],HK:[22.3,114.2],AU:[-25,134],NZ:[-41,174],BR:[-10,-52],AR:[-34,-64],MX:[23,-102],ZA:[-29,24],EG:[26,30],AE:[24,54],SA:[24,45],LU:[49.8,6.1],HU:[47,19.5],RO:[46,25],BG:[42.7,25.5],GR:[39,22],LT:[55.3,23.9],LV:[56.9,24.6],EE:[58.6,25],IS:[65,-18],SK:[48.7,19.7],SI:[46.1,14.8],HR:[45.1,15.2],RS:[44,21],TW:[23.7,121],TH:[15,101],VN:[16,106],ID:[-2,118],MY:[4,102],PH:[12,122],PK:[30,70],NG:[9,8],KE:[0.2,38],MA:[32,-6],CL:[-30,-71],CO:[4,-72],PE:[-10,-76],IR:[32,53],KZ:[48,68],CY:[35,33],MT:[35.9,14.4],MD:[47,29],BY:[53.7,28],GE:[42,43.5],LI:[47.1,9.55],MC:[43.7,7.4]};
function hum(b){if(b<1024)return b+' B';if(b<1048576)return (b/1024).toFixed(1)+' KB';if(b<1073741824)return (b/1048576).toFixed(1)+' MB';return (b/1073741824).toFixed(2)+' GB';}
function mix(a,b,t){return [Math.round(a[0]+(b[0]-a[0])*t),Math.round(a[1]+(b[1]-a[1])*t),Math.round(a[2]+(b[2]-a[2])*t)];}
function col(f){var m=[105,234,210],a=[255,214,102],r=[255,122,122];var c=f<0.5?mix(m,a,f/0.5):mix(a,r,(f-0.5)/0.5);return 'rgb('+c.join(',')+')';}
var info=document.getElementById('info');
if(typeof L==='undefined'){
  document.getElementById('map').innerText='Karte konnte nicht geladen werden. Internetverbindung pruefen.';
}else{
  var map=L.map('map',{worldCopyJump:true}).setView([30,10],2);
  L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{maxZoom:8,attribution:'&copy; OpenStreetMap-Mitwirkende'}).addTo(map);
  var max=1;
  DATA.forEach(function(d){var v=METRIC==0?d.reqs:d.bytes;if(v>max)max=v;});
  var missing=[];
  DATA.slice().sort(function(x,y){return (METRIC==0?x.reqs-y.reqs:x.bytes-y.bytes);}).forEach(function(d){
    var v=METRIC==0?d.reqs:d.bytes,f=v/max,p=C[d.cc];
    if(!p){missing.push(d.name+' ('+d.cc+')');return;}
    var color=col(f);
    L.circle(p,{radius:250000+f*900000,color:color,weight:2,fillColor:color,fillOpacity:0.4}).addTo(map)
      .bindPopup('<b>'+d.name+' ('+d.cc+')</b><br>'+d.reqs+' Anfragen<br>'+hum(d.bytes));
  });
  info.innerText='Heat nach '+(METRIC==0?'Anfragen':'Datenmenge')+' - '+DATA.length+' Laender'+(missing.length?' - ohne Position: '+missing.join(', '):'');
}
</script></body></html>
@@TB@@;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String data = getIntent().getStringExtra("data");
        if (data == null) data = "[]";
        data = data.replace("</", "<\\/");
        int metric = getIntent().getIntExtra("metric", 0);
        WebView web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        web.setWebViewClient(new WebViewClient());
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xff0c151d);
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener((v, w) -> {
                Insets bars = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return w;
            });
        }
        setContentView(root);
        String html = PAGE.replace("%%DATA%%", data).replace("%%METRIC%%", String.valueOf(metric));
        web.loadDataWithBaseURL("https://fritzlive.example/", html, "text/html", "UTF-8", null);
    }
}
""".replace("@@TB@@", TB)

OPEN_METHOD = r"""    private void openHeatMap() {
        org.json.JSONArray arr = new org.json.JSONArray();
        try {
            for (Land l : landAdapter.rows) {
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("cc", l.cc);
                o.put("name", l.name.isEmpty() ? l.cc : l.name);
                o.put("reqs", l.reqs);
                o.put("bytes", l.bytes);
                arr.put(o);
            }
        } catch (org.json.JSONException ignored) { }
        if (arr.length() == 0) { toast("Noch keine Länder bekannt"); return; }
        startActivity(new Intent(this, MapActivity.class).putExtra("data", arr.toString()).putExtra("metric", landMetric));
    }

"""

BTN = r"""        btnMap = new Button(this);
        btnMap.setText("Heatmap auf OpenStreetMap anzeigen");
        btnMap.setAllCaps(false);
        btnMap.setTextColor(DARK);
        btnMap.setTextSize(14);
        btnMap.setBackground(round(MINT, 12));
        btnMap.setVisibility(View.GONE);
        LinearLayout.LayoutParams mapLp = new LinearLayout.LayoutParams(-1, -2);
        mapLp.setMargins(dp(3), dp(6), dp(3), 0);
        root.addView(btnMap, mapLp);
        btnMap.setOnClickListener(v -> openHeatMap());
"""

def need(src, anchor):
    if anchor not in src:
        sys.exit("Anker nicht gefunden: " + anchor.strip()[:70])

with io.open(MAIN, encoding="utf-8") as fh:
    m = fh.read()

if "openHeatMap" not in m:
    m, n = re.subn(r"l\.name = d\.country == null[^;]*;", 'l.name = new Locale("", d.cc).getDisplayCountry(Locale.GERMAN);', m, count=1)
    if n != 1:
        sys.exit("Land-Name-Zuweisung nicht gefunden")
    a1 = "    private final LandAdapter landAdapter = new LandAdapter();"
    a2 = "        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));\n"
    a3 = "        styleTab(tabLands, m == 4);"
    a4 = "    private void eventDialog(Engine.Ev e) {"
    for a in (a1, a2, a3, a4):
        need(m, a)
    m = m.replace(a1, a1 + "\n    private Button btnMap;", 1)
    m = m.replace(a2, a2 + BTN, 1)
    m = m.replace(a3, a3 + "\n        if (btnMap != null) btnMap.setVisibility(m == 4 ? View.VISIBLE : View.GONE);", 1)
    m = m.replace(a4, OPEN_METHOD + a4, 1)
    with io.open(MAIN, "w", encoding="utf-8") as fh:
        fh.write(m)

with io.open(MAP, "w", encoding="utf-8") as fh:
    fh.write(MAP_JAVA)

with io.open(MANIFEST, encoding="utf-8") as fh:
    mf = fh.read()
if ".MapActivity" not in mf:
    need(mf, "        <service")
    mf = mf.replace("        <service", '        <activity\n            android:name=".MapActivity"\n            android:exported="false"\n            android:configChanges="orientation|screenSize|keyboardHidden" />\n        <service', 1)
    with io.open(MANIFEST, "w", encoding="utf-8") as fh:
        fh.write(mf)
print("Laender-Tab: Flaggen korrigiert, Heatmap-Karte ergaenzt")
