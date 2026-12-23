package dk.sefblood.retrovision;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Xml;
import android.view.KeyEvent;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

import java.io.StringReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;

/** Tekst-TV: classic 40×25 teletext with real pages (weather, DR news & sport, RetroVision schedule, VHS shop, week stats). */
public class TeletextActivity extends Activity {
    static final int BLK = 0xFF000000, RED = 0xFFFF3B30, GRN = 0xFF2BE33B, YEL = 0xFFFFEB3B, BLU = 0xFF2F6BFF, MAG = 0xFFFF3BFF, CYN = 0xFF3BF7FF, WHT = 0xFFFFFFFF;
    static final Locale DA = new Locale("da", "DK");

    /** One line of a page: text, colour and an optional background band. */
    static class L { final String t; final int fg, bg; final boolean dbl; L(String t, int fg, int bg, boolean dbl) { this.t = t; this.fg = fg; this.bg = bg; this.dbl = dbl; } }

    final TreeMap<Integer, List<L>> pages = new TreeMap<>();
    final Handler h = new Handler(Looper.getMainLooper());
    int page = 100;
    String typed = "";
    long typedAt;
    TV tv;
    List<String[]> news = new ArrayList<>(), sport = new ArrayList<>();
    String weatherErr = "henter…", newsErr = "henter…", sportErr = "henter…";
    JSONObject weather;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Store.init(this);
        modern = Store.flag("ttx_modern", false);
        tv = new TV(this);
        setContentView(tv);
        page = getIntent().getIntExtra("page", 100);
        build();
        load();
        tick();
    }

    @Override protected void onResume() { super.onResume(); Remote.setTop(this); }

    void tick() { h.postDelayed(() -> { if (!typed.isEmpty() && SystemClock.uptimeMillis() - typedAt > 4000) typed = ""; tv.invalidate(); tick(); }, 1000); }

    void load() {
        Net.IO.execute(() -> {
            try {
                weather = new JSONObject(Net.text("https://api.open-meteo.com/v1/forecast?latitude=55.676&longitude=12.568&current=temperature_2m,weather_code,wind_speed_10m,relative_humidity_2m"
                        + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum&timezone=Europe%2FCopenhagen&forecast_days=6", null));
                weatherErr = null;
            } catch (Exception e) { weatherErr = "Vejret kunne ikke hentes"; }
            h.post(this::build);
        });
        Net.IO.execute(() -> {
            try { news = rss("https://www.dr.dk/nyheder/service/feeds/senestenyt"); newsErr = news.isEmpty() ? "Ingen nyheder lige nu" : null; }
            catch (Exception e) {
                try { news = rss("https://www.dr.dk/nyheder/service/feeds/allenyheder"); newsErr = news.isEmpty() ? "Ingen nyheder lige nu" : null; }
                catch (Exception e2) { newsErr = "Nyhederne kunne ikke hentes"; }
            }
            h.post(this::build);
        });
        Net.IO.execute(() -> {
            try { sport = rss("https://www.dr.dk/nyheder/service/feeds/sporten"); sportErr = sport.isEmpty() ? "Ingen sport lige nu" : null; }
            catch (Exception e) { sportErr = "Sporten kunne ikke hentes"; }
            h.post(this::build);
        });
        Net.IO.execute(() -> {   // plan today's RetroVision schedule so page 101 can show it
            for (int i = 0; i < Schedule.IDS.length; i++) try { Schedule.at(i, System.currentTimeMillis()); } catch (Exception ignored) { }
            h.post(this::build);
        });
    }

    static List<String[]> rss(String url) throws Exception {
        List<String[]> out = new ArrayList<>();
        XmlPullParser x = Xml.newPullParser();
        x.setInput(new StringReader(Net.text(url, null)));
        String title = null, desc = null;
        boolean item = false;
        for (int ev = x.getEventType(); ev != XmlPullParser.END_DOCUMENT; ev = x.next()) {
            if (ev == XmlPullParser.START_TAG) {
                String n = x.getName();
                if ("item".equals(n)) { item = true; title = null; desc = null; }
                else if (item && "title".equals(n)) title = x.nextText();
                else if (item && "description".equals(n)) desc = x.nextText();
            } else if (ev == XmlPullParser.END_TAG && "item".equals(x.getName())) {
                item = false;
                if (title != null) out.add(new String[]{clean(title), clean(desc == null ? "" : desc)});
                if (out.size() >= 9) break;
            }
        }
        return out;
    }

    static String clean(String s) { return s.replaceAll("<[^>]*>", " ").replaceAll("&nbsp;", " ").replaceAll("&amp;", "&").replaceAll("&quot;", "\"").replaceAll("\\s+", " ").trim(); }

    // ---------------------------------------------------------------- pages
    List<L> pg(int n, String title, int band) {
        List<L> l = new ArrayList<>();
        l.add(new L(" " + title, YEL, band, true));
        l.add(new L("", WHT, 0, false));
        pages.put(n, l);
        return l;
    }

    static void add(List<L> l, String s, int fg) { l.add(new L(s, fg, 0, false)); }

    static void wrap(List<L> l, String s, int fg, int max) {
        String line = "";
        int n = 0;
        for (String w : s.split(" ")) {
            if ((line + " " + w).trim().length() > 38) { add(l, " " + line.trim(), fg); line = ""; if (++n >= max) return; }
            line += " " + w;
        }
        if (!line.trim().isEmpty() && n < max) add(l, " " + line.trim(), fg);
    }

    static String pad(String s, int n) { if (s.length() > n) return s.substring(0, n - 1) + "…"; StringBuilder b = new StringBuilder(s); while (b.length() < n) b.append(' '); return b.toString(); }

    void build() {
        pages.clear();
        List<L> p = pg(100, "RETROVISION TEKST-TV", BLU);
        add(p, " Indhold", CYN);
        add(p, "", WHT);
        String[][] idx = {{"101", "RetroVision nu & næste"}, {"200", "Vejret i København"}, {"300", "Nyheder fra DR"}, {"400", "Sport fra DR"},
                {"500", "VHS-butikken"}, {"600", "Ugens TV"}, {"700", "Påmindelser & sov-timer"}, {"800", modern ? "Visning: moderne" : "Visning: klassisk"}};
        for (String[] r : idx) l2(p, r[0], r[1]);
        add(p, "", WHT);
        add(p, " ▲ ▼ vælg · OK åbn · ◀ ▶ blad", WHT);
        add(p, " RetroVisions egen tekst-tv, ikke DR's.", CYN);
        add(p, " Kilder: DR's nyhedsfeed og Open-Meteo", CYN);

        p = pg(101, "RETROVISION · NU & NÆSTE", RED);
        long now = System.currentTimeMillis();
        for (int i = 0; i < Schedule.IDS.length; i++) {
            List<Schedule.Slot> s = Schedule.peek(i, now, 3);
            add(p, " RV" + (i + 1) + " " + Schedule.NAMES[i].toUpperCase(DA), YEL);
            if (s.isEmpty()) add(p, Schedule.dayStart(now) < 0 ? "  Godnat – vi sender igen kl. 06:00" : (i == 3 ? "  Gem favoritter for at fylde kanalen" : "  Planlægges…"), WHT);
            for (Schedule.Slot sl : s) add(p, "  " + hm(sl.start) + " " + pad(sl.it.title, 31), sl.start <= now ? GRN : WHT);
        }

        p = pg(200, "VEJRET I KØBENHAVN", BLU);
        if (weather == null) add(p, " " + weatherErr, WHT);
        else {
            JSONObject cur = weather.optJSONObject("current");
            if (cur != null) {
                add(p, " NU  " + Math.round(cur.optDouble("temperature_2m")) + " °C  " + wmo(cur.optInt("weather_code")), YEL);
                add(p, " Vind " + Math.round(cur.optDouble("wind_speed_10m") / 3.6) + " m/s · fugt " + cur.optInt("relative_humidity_2m") + " %", WHT);
                add(p, "", WHT);
            }
            JSONObject d = weather.optJSONObject("daily");
            if (d != null) {
                JSONArray t = d.optJSONArray("time"), c = d.optJSONArray("weather_code"), mx = d.optJSONArray("temperature_2m_max"), mn = d.optJSONArray("temperature_2m_min"), pr = d.optJSONArray("precipitation_sum");
                add(p, " DAG        VEJR           MIN  MAX  MM", CYN);
                for (int i = 0; t != null && i < t.length(); i++) {
                    String day;
                    try { day = new SimpleDateFormat("EEE dd/MM", DA).format(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(t.optString(i))); } catch (Exception e) { day = t.optString(i); }
                    add(p, " " + pad(day.replace(".", ""), 10) + " " + pad(wmo(c.optInt(i)), 14) + " " + pad(Math.round(mn.optDouble(i)) + "°", 5) + pad(Math.round(mx.optDouble(i)) + "°", 5) + Math.round(pr.optDouble(i)), i == 0 ? YEL : WHT);
                }
            }
            add(p, "", WHT);
            add(p, " Kilde: Open-Meteo", CYN);
        }

        newsPages(300, "NYHEDER FRA DR", RED, news, newsErr);
        newsPages(400, "SPORT FRA DR", GRN, sport, sportErr);

        p = pg(500, "VHS-BUTIKKEN", MAG);
        List<Item> rent = Store.rentals();
        add(p, " Udlejet nu: " + rent.size() + " bånd", YEL);
        for (Item r : rent) add(p, "  " + pad(r.title, 26) + " " + Math.max(1, Store.rentLeft(r) / 3_600_000L) + " t", WHT);
        add(p, "", WHT);
        add(p, " Leje er gratis og varer 48 timer.", WHT);
        add(p, " Husk at spole tilbage!", CYN);

        p = pg(600, "UGENS TV", CYN);
        for (String s : MainActivity.weekLines()) add(p, " " + s, WHT);

        p = pg(700, "PÅMINDELSER & SOV-TIMER", YEL);
        add(p, " Sov-timer: " + Alerts.sleepLabel(), YEL);
        add(p, "", WHT);
        JSONArray rem = Store.reminders();
        add(p, " Påmindelser: " + rem.length(), CYN);
        for (int i = 0; i < rem.length(); i++) {
            JSONObject j = rem.optJSONObject(i);
            add(p, "  " + hm(j.optLong("st")) + " " + pad(j.optString("t"), 31), WHT);
        }
        if (rem.length() == 0) add(p, "  Sæt dem i TV-guiden med OK", WHT);
        if (!pages.containsKey(page)) page = 100;
        if (sel < 0) sel = first(); else sel = Math.min(sel, links().size() + 3);
        tv.invalidate();
    }

    void l2(List<L> p, String n, String t) { add(p, " " + n + "  " + t, WHT); }

    void newsPages(int base, String title, int band, List<String[]> items, String err) {
        List<L> p = pg(base, title, band);
        if (err != null) { add(p, " " + err, WHT); return; }
        for (int i = 0; i < items.size(); i++) {
            add(p, " " + (base + 1 + i) + " " + pad(items.get(i)[0], 34), i % 2 == 0 ? WHT : CYN);
            List<L> d = pg(base + 1 + i, title, band);
            wrap(d, items.get(i)[0], YEL, 4);
            add(d, "", WHT);
            wrap(d, items.get(i)[1], WHT, 14);
        }
    }

    static String hm(long t) { return new SimpleDateFormat("HH:mm", Locale.US).format(new Date(t)); }

    static String wmo(int c) {
        if (c == 0) return "Klart";
        if (c <= 2) return "Let skyet";
        if (c == 3) return "Overskyet";
        if (c == 45 || c == 48) return "Tåge";
        if (c >= 51 && c <= 57) return "Støvregn";
        if (c >= 61 && c <= 67) return "Regn";
        if (c >= 71 && c <= 77) return "Sne";
        if (c >= 80 && c <= 82) return "Byger";
        if (c >= 85 && c <= 86) return "Snebyger";
        if (c >= 95) return "Torden";
        return "Skiftende";
    }

    // ---------------------------------------------------------------- keys
    // 2.4: the Chromecast remote has no digits and no colour keys, so ▲ ▼ move over the page numbers on the screen and the four colour fields.
    static final int[] FX = {101, 200, 300, 100};
    final java.util.ArrayDeque<Integer> back = new java.util.ArrayDeque<>();
    int sel = -1;
    boolean modern;

    static int link(L l) { return l.dbl || l.t.length() < 5 || l.t.charAt(0) != ' ' || l.t.charAt(4) != ' ' || !l.t.substring(1, 4).matches("[1-8]\\d\\d") ? -1 : Integer.parseInt(l.t.substring(1, 4)); }
    List<Integer> links() { List<Integer> o = new ArrayList<>(); List<L> l = pages.get(page); if (l != null) for (L x : l) { int n = link(x); if (n == 800 || pages.containsKey(n)) o.add(n); } return o; }
    int first() { return links().isEmpty() ? -1 : 0; }
    void open(int n) {
        if (n == 800) { modern = !modern; Store.setFlag("ttx_modern", modern); int s = sel; build(); sel = s; return; }
        if (!pages.containsKey(n) || n == page) return;
        if (n == 100) back.clear(); else back.push(page);
        page = n; sel = first(); tv.invalidate();
    }
    void go(int n) { if (pages.containsKey(n)) page = n; else if (pages.ceilingKey(n) != null) page = pages.ceilingKey(n); tv.invalidate(); }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (e.getAction() != KeyEvent.ACTION_DOWN) return k == KeyEvent.KEYCODE_BACK || super.dispatchKeyEvent(e);
        if (MainActivity.held(e)) return true;
        if (k >= KeyEvent.KEYCODE_0 && k <= KeyEvent.KEYCODE_9) {
            typed += (char) ('0' + k - KeyEvent.KEYCODE_0);
            typedAt = SystemClock.uptimeMillis();
            if (typed.length() == 3) { int n = Integer.parseInt(typed); typed = ""; open(n); }
            tv.invalidate();
            return true;
        }
        Integer t;
        switch (k) {
            case KeyEvent.KEYCODE_BACK: if (back.isEmpty()) finish(); else { page = back.pop(); sel = first(); tv.invalidate(); } return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_CHANNEL_UP: t = pages.higherKey(page); page = t == null ? pages.firstKey() : t; sel = first(); break;
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_CHANNEL_DOWN: t = pages.lowerKey(page); page = t == null ? pages.lastKey() : t; sel = first(); break;
            case KeyEvent.KEYCODE_PROG_RED: open(101); break;
            case KeyEvent.KEYCODE_PROG_GREEN: open(200); break;
            case KeyEvent.KEYCODE_PROG_YELLOW: open(300); break;
            case KeyEvent.KEYCODE_PROG_BLUE: open(100); break;
            case KeyEvent.KEYCODE_DPAD_DOWN: sel = Math.min(links().size() + 3, sel + 1); break;
            case KeyEvent.KEYCODE_DPAD_UP: sel = Math.max(first(), sel - 1); break;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: { List<Integer> k3 = links(); if (sel < 0) load(); else open(sel < k3.size() ? k3.get(sel) : FX[sel - k3.size()]); break; }
            default: return super.dispatchKeyEvent(e);
        }
        if (!pages.containsKey(page)) page = 100;
        tv.invalidate();
        return true;
    }

    // ---------------------------------------------------------------- drawing: 40 × 25 character grid
    class TV extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), bg = new Paint(), scan = new Paint();
        TV(Context c) {
            super(c);
            p.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            Bitmap sl = Bitmap.createBitmap(1, 4, Bitmap.Config.ARGB_8888);
            sl.setPixel(0, 2, 0x38000000); sl.setPixel(0, 3, 0x20000000);
            scan.setShader(new BitmapShader(sl, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        }

        @Override protected void onDraw(Canvas c) {
            if (modern) { drawModern(c); return; }
            c.drawColor(BLK);
            c.save();
            float sx = getWidth() / 1920f, sy = getHeight() / 1080f;
            c.scale(sx, sy);
            float cw = 1920 / 40f, ch = 1080 / 25f;
            p.setTextSize(ch * 0.86f);
            p.setTextScaleX(1f);
            float natural = p.measureText("M");
            p.setTextScaleX(cw / natural * 0.98f);
            String head = (typed.isEmpty() ? "P" + page : "P" + (typed + "---").substring(0, 3)) + "  RETROVISION";
            String clock = new SimpleDateFormat("EEE dd/MM HH:mm:ss", DA).format(new Date()).replace(".", "");
            row(c, 0, " " + pad(head, 39 - clock.length() - 1) + clock, WHT, 0, false, cw, ch);
            List<L> l = pages.get(page);
            int r = 1, n = 0; List<Integer> ls = links();
            if (l != null) for (L line : l) {
                if (r > 22) break;
                boolean on = ls.contains(link(line)) && n++ == sel;             // teletext way to mark a line: colours swapped
                row(c, r, on ? pad(line.t, 40) : line.t, on ? BLK : line.fg, on ? line.fg : line.bg, line.dbl, cw, ch);
                r += line.dbl ? 2 : 1;
            }
            String[] fx = {"RV NU", "VEJR", "NYHEDER", "INDHOLD"};
            int[] fc = {RED, GRN, YEL, CYN};
            for (int i = 0; i < 4; i++) { boolean on = sel == ls.size() + i; if (on) { bg.setColor(fc[i]); c.drawRect((0.5f + i * 10) * cw, 24 * ch, (9.5f + i * 10) * cw, 25 * ch, bg); } p.setColor(on ? BLK : fc[i]); c.drawText(fx[i], (1 + i * 10) * cw, 24 * ch + ch * 0.8f, p); }
            c.restore();
            if (Store.crt()) c.drawRect(0, 0, getWidth(), getHeight(), scan);
        }

        final Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Typeface cond = Typeface.create("sans-serif-condensed", Typeface.NORMAL), condB = Typeface.create("sans-serif-condensed", Typeface.BOLD);
        final android.graphics.RectF rf = new android.graphics.RectF();
        void seg(Canvas c, String t, float x, float y, float cw) {                 // each column of the 40-column page keeps its place
            int i = 0;
            while (i < t.length()) {
                while (i < t.length() && t.charAt(i) == ' ') i++;
                int e = t.indexOf("  ", i); if (e < 0) e = t.length();
                if (e > i) c.drawText(t, i, e, x + i * cw, y, mp);
                i = e;
            }
        }
        /** The same pages in a calm, modern dress: larger letters, warm dark background, no scan lines. */
        void drawModern(Canvas c) {
            c.drawColor(0xFF0F0B09);
            c.save(); c.scale(getWidth() / 1920f, getHeight() / 1080f);
            float x0 = 130, cw = 41.5f, ch = 41;
            mp.setTypeface(condB); mp.setTextSize(30); mp.setColor(0xFFE8B04A); mp.setTextAlign(Paint.Align.LEFT);
            c.drawText("TEKST-TV   " + (typed.isEmpty() ? String.valueOf(page) : (typed + "---").substring(0, 3)), x0 + cw, 62, mp);
            mp.setTextAlign(Paint.Align.RIGHT); mp.setColor(0xFFF3E6C8);
            c.drawText(new SimpleDateFormat("EEE d. MMM  HH:mm", DA).format(new Date()), 1920 - x0 - cw, 62, mp); mp.setTextAlign(Paint.Align.LEFT);
            List<L> l = pages.get(page); List<Integer> ls = links(); float y = 80; int n = 0;
            if (l != null) for (L line : l) {
                if (y > 80 + 21 * ch) break;
                if (line.dbl) {
                    mp.setTypeface(condB); mp.setTextSize(52); mp.setColor(0xFFF3E6C8); c.drawText(line.t.trim(), x0 + cw, y + 58, mp);
                    mp.setColor(line.bg); c.drawRect(x0 + cw, y + 74, x0 + cw + 160, y + 79, mp); y += 2 * ch; continue;
                }
                boolean on = ls.contains(link(line)) && n++ == sel;
                if (on) { mp.setColor(0xFFE8B04A); rf.set(x0 + 10, y + 1, 1920 - x0 - 10, y + ch + 1); c.drawRoundRect(rf, 12, 12, mp); }
                mp.setTypeface(line.fg == WHT ? cond : condB); mp.setTextSize(35);
                mp.setColor(on ? 0xFF15100A : line.fg == YEL ? 0xFFF2C46D : line.fg == CYN ? 0xFFA9D3D6 : line.fg == GRN ? 0xFF9BE0A0 : 0xFFF1EBDD);
                seg(c, line.t, x0, y + 33, cw); y += ch;
            }
            String[] fx = {"RV nu", "Vejr", "Nyheder", "Indhold"}; int[] fc = {RED, GRN, YEL, BLU};
            for (int i = 0; i < 4; i++) {
                boolean on = sel == ls.size() + i; float x = x0 + cw + i * 400;
                if (on) { mp.setColor(0xFFE8B04A); rf.set(x - 14, 1004, x + 250, 1056); c.drawRoundRect(rf, 26, 26, mp); }
                mp.setColor(fc[i]); c.drawCircle(x + 12, 1030, 11, mp);
                mp.setTypeface(condB); mp.setTextSize(30); mp.setColor(on ? 0xFF15100A : 0xFFF1EBDD); c.drawText(fx[i], x + 38, 1041, mp);
            }
            c.restore();
        }

        void row(Canvas c, int r, String t, int fg, int band, boolean dbl, float cw, float ch) {
            float y = r * ch, hgt = dbl ? ch * 2 : ch;
            if (band != 0) { bg.setColor(band); c.drawRect(0, y, 1920, y + hgt, bg); }
            p.setColor(fg);
            if (dbl) { c.save(); c.scale(1, 2, 0, y); c.drawText(t, 0, y + ch * 0.8f, p); c.restore(); }
            else c.drawText(t, 0, y + ch * 0.8f, p);
        }
    }
}
