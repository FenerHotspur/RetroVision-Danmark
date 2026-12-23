package dk.sefblood.retrovision;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.util.Xml;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

import java.io.StringReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 2.3: the information bar at the top of the home screen: weather with its own measuring time, then good or cultural
 * news with source and date. A small view of its own, so scrolling redraws this strip and never the big RetroView.
 * Only shown while the home hero is on screen; never takes focus. Refreshed hourly, kept on disk, off in settings.
 */
final class Ticker extends View {
    static final long TTL = 3_600_000L;
    /** {name, url, "1" = general feed: only items that are clearly about culture}. The first Danish one that answers is used. */
    static final String[][] DK = {
            {"DR Kultur", "https://www.dr.dk/nyheder/service/feeds/kultur", ""},
            {"Videnskab.dk", "https://videnskab.dk/feed/", ""},
            {"DR", "https://www.dr.dk/nyheder/service/feeds/allenyheder", "1"}};
    static final String[][] WORLD = {{"Good News Network", "https://www.goodnewsnetwork.org/feed/", ""}};
    static final String BAD = ".*(død|dræb|drab|krig|angreb|anhold|sigte[ts]|voldt|vold |bombe|ulykke|brand |terror|skyd|skudt|kræft|sygdom|konkurs|fængsel|dømt|krænk|misbrug|kill|dead|death|dies|war |attack|murder|cancer|crash|shooting).*";
    static final String CULT = ".*(kultur|film|musik|koncert|museum|kunst|festival|teater|bog|forfatter|serie|biograf|udstilling|jul|natur|dyr).*";
    static volatile List<String> lines = new ArrayList<>();
    static volatile long at;
    static volatile boolean busy;

    final RetroView v;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), bg = new Paint();
    String text = ""; float w; long t0;

    Ticker(Context c, RetroView v) {
        super(c);
        this.v = v;
        setFocusable(false);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        bg.setColor(0x8A0A0706);
        setVisibility(INVISIBLE);
        poll();
    }

    void poll() {
        boolean want = Store.flag("ticker", true) && !Store.kid() && v.cinema && v.tab == RetroView.T_NOW && v.cine.heroFocus && !v.inTabs && v.ov == null && !v.yv.open && !v.saver && v.isShown();
        if (want) {
            if (System.currentTimeMillis() - at > TTL) load();
            if (lines.isEmpty()) want = false;
        }
        if (want != (getVisibility() == VISIBLE)) { t0 = SystemClock.uptimeMillis(); setVisibility(want ? VISIBLE : INVISIBLE); }
        postDelayed(this::poll, 500);
    }

    @Override protected void onDraw(Canvas c) {
        float k = getHeight() / 40f;
        String s = String.join("     •     ", lines);
        p.setTextSize(23 * k);
        if (!s.equals(text)) { text = s; w = p.measureText(s) + 160 * k; }
        c.drawRect(0, 0, getWidth(), getHeight(), bg);
        p.setColor(0xFFF3E6C8);
        long t = SystemClock.uptimeMillis() - t0;
        if (Q.still()) {                                                    // weak TVs: one line at a time, no scrolling
            c.drawText(lines.get((int) (t / 9000 % lines.size())), 62 * k, 28 * k, p);
            postInvalidateDelayed(9000 - t % 9000);
            return;
        }
        float x = 62 * k - (t * 0.085f * k) % w;
        for (; x < getWidth(); x += w) c.drawText(text, x, 28 * k, p);
        postInvalidateOnAnimation();
    }

    static void load() {
        if (busy) return;
        busy = true;
        Net.IO.execute(() -> {
            try {
                if (lines.isEmpty()) {                                      // the saved bar first: shows at once, also offline
                    JSONObject o = new JSONObject(Store.s("ticker_c", "{}"));
                    JSONArray a = o.optJSONArray("l");
                    if (a != null && System.currentTimeMillis() - o.optLong("t") < 24 * 3_600_000L) {
                        List<String> l = new ArrayList<>();
                        for (int i = 0; i < a.length(); i++) l.add(a.getString(i));
                        lines = l;
                        if (System.currentTimeMillis() - o.optLong("t") < TTL) { at = o.optLong("t"); return; }
                    }
                }
                List<String> l = new ArrayList<>();
                try { l.add(weather()); } catch (Exception e) { Remote.log("infobånd · vejr: " + e.getMessage()); }
                Set<String> seen = new HashSet<>();
                List<String> dk = news(DK, 7, seen), wo = news(WORLD, 5, seen);
                for (int i = 0; i < Math.max(dk.size(), wo.size()); i++) { if (i < dk.size()) l.add(dk.get(i)); if (i < wo.size()) l.add(wo.get(i)); }
                Remote.log("infobånd: " + l.size() + " linjer · dansk " + dk.size() + " · verden " + wo.size());
                if (l.isEmpty()) { at = System.currentTimeMillis() - TTL + 10 * 60_000L; return; }     // nothing answered: again in 10 min
                lines = l; at = System.currentTimeMillis();
                Store.put("ticker_c", new JSONObject().put("t", at).put("l", new JSONArray(l)).toString());
            } catch (Exception e) {
                at = System.currentTimeMillis() - TTL + 10 * 60_000L;
                Remote.log("infobånd: " + e.getMessage());
            } finally { busy = false; }
        });
    }

    static String weather() throws Exception {
        JSONObject o = new JSONObject(Net.text("https://api.open-meteo.com/v1/forecast?latitude=55.676&longitude=12.568&current=temperature_2m,weather_code,wind_speed_10m&daily=temperature_2m_max,temperature_2m_min&wind_speed_unit=ms&timezone=Europe%2FCopenhagen&forecast_days=1", null));
        JSONObject cu = o.getJSONObject("current"), d = o.getJSONObject("daily");
        String tm = cu.optString("time");
        return "København " + Math.round(cu.getDouble("temperature_2m")) + "° " + sky(cu.optInt("weather_code")) + " · i dag " + Math.round(d.getJSONArray("temperature_2m_min").getDouble(0)) + "° til "
                + Math.round(d.getJSONArray("temperature_2m_max").getDouble(0)) + "° · vind " + Math.round(cu.optDouble("wind_speed_10m")) + " m/s · målt kl. " + tm.substring(tm.indexOf('T') + 1) + " (Open-Meteo)";
    }

    static String sky(int c) {
        return c == 0 ? "klart" : c <= 2 ? "let skyet" : c == 3 ? "overskyet" : c <= 48 ? "tåge" : c <= 57 ? "støvregn" : c <= 67 ? "regn" : c <= 77 ? "sne" : c <= 82 ? "byger" : c <= 86 ? "snebyger" : "torden";
    }

    static List<String> news(String[][] src, int n, Set<String> seen) {
        for (String[] s : src) {
            List<String> out = new ArrayList<>();
            try {
                XmlPullParser x = Xml.newPullParser();
                x.setInput(new StringReader(Net.text(s[1], null)));
                String title = null, date = null; boolean item = false;
                for (int ev = x.getEventType(); ev != XmlPullParser.END_DOCUMENT && out.size() < n; ev = x.next()) {
                    if (ev == XmlPullParser.START_TAG) {
                        String nm = x.getName();
                        if ("item".equals(nm)) { item = true; title = date = null; }
                        else if (item && "title".equals(nm) && title == null) title = TeletextActivity.clean(x.nextText());
                        else if (item && "pubDate".equals(nm)) date = x.nextText();
                    } else if (ev == XmlPullParser.END_TAG && "item".equals(x.getName())) {
                        item = false;
                        if (title == null || date == null) continue;                       // undated stories are not shown
                        Date d = new SimpleDateFormat("EEE, d MMM yyyy HH:mm:ss Z", Locale.US).parse(date.trim());
                        String low = " " + title.toLowerCase(Locale.ROOT) + " ";
                        if (System.currentTimeMillis() - d.getTime() > 7L * 86_400_000L || low.matches(BAD) || (!s[2].isEmpty() && !low.matches(CULT)) || !seen.add(low)) continue;
                        out.add(title + " (" + s[0] + " " + new SimpleDateFormat("d/M", Locale.US).format(d) + ")");
                    }
                }
            } catch (Exception e) { Remote.log("infobånd · " + s[0] + ": " + e.getMessage()); }
            if (!out.isEmpty()) return out;
        }
        return new ArrayList<>();
    }
}
