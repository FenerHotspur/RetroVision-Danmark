package dk.sefblood.retrovision;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** 2.4: Systemstatus. Every part with its state, the latest events, and the buttons Reparer nu · Kontrollér kilder · Detaljer. */
public class HealthActivity extends Activity {
    static final int[] COL = {0xFF5FBF7A, 0xFFE8B04A, 0xFF5FB4E0, 0xFFE07A3C, 0xFFE5483B};
    static final String[] BTN = {"Reparer nu", "Kontrollér alle kilder", "Tekniske detaljer", "Luk"};
    int btn; String report = ""; boolean busy; HV hv;

    @Override protected void onCreate(Bundle b) { super.onCreate(b); Store.init(this); hv = new HV(this); setContentView(hv); }
    @Override protected void onResume() { super.onResume(); Remote.setTop(this); }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (e.getAction() != KeyEvent.ACTION_DOWN) return k == KeyEvent.KEYCODE_BACK || super.dispatchKeyEvent(e);
        if (MainActivity.held(e)) return true;
        switch (k) {
            case KeyEvent.KEYCODE_BACK: if (!report.isEmpty() && !busy) report = ""; else finish(); break;
            case KeyEvent.KEYCODE_DPAD_LEFT: btn = Math.max(0, btn - 1); break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: btn = Math.min(BTN.length - 1, btn + 1); break;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER:
                if (btn == 3) { finish(); break; }
                if (busy) break;
                final int w = btn; busy = true; report = w == 0 ? "Reparerer…" : w == 1 ? "Prøver Plex, YouTube, vejr og 25 live-kanaler. Det tager et par minutter…" : "Henter…";
                Net.IO.execute(() -> { String r; try { r = w == 0 ? Health.repair(this) : w == 1 ? NightJob.run(getApplicationContext()) : Hunter.health(this); } catch (Throwable t) { r = "Fejl: " + t; } final String f = r; hv.post(() -> { busy = false; report = f; hv.invalidate(); }); });
                break;
            case KeyEvent.KEYCODE_DPAD_UP: case KeyEvent.KEYCODE_DPAD_DOWN: break;
            default: return super.dispatchKeyEvent(e);
        }
        hv.invalidate();
        return true;
    }

    class HV extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); final RectF r = new RectF();
        final Typeface serif = Typeface.create(Typeface.SERIF, Typeface.BOLD), med = Typeface.create("sans-serif-medium", Typeface.NORMAL), reg = Typeface.create("sans-serif", Typeface.NORMAL);
        HV(Context c) { super(c); }
        void t(Canvas c, String s, float x, float y, Typeface f, float z, int col, float max) { p.setTypeface(f); p.setTextSize(z); p.setColor(col); if (max > 0 && p.measureText(s) > max) { int n = p.breakText(s, true, max - p.measureText("…"), null); s = s.substring(0, Math.max(1, n)) + "…"; } c.drawText(s, x, y, p); }
        @Override protected void onDraw(Canvas c) {
            c.drawColor(0xFF0F0B09); c.save(); c.scale(getWidth() / 1920f, getHeight() / 1080f);
            int all = Health.overall();
            t(c, "Systemstatus", 96, 118, serif, 58, 0xFFF3E6C8, 0);
            p.setColor(COL[all]); c.drawCircle(108, 170, 11, p); t(c, HealthCore.DA[all] + (Health.safe ? " · sikker tilstand" : all == 0 ? " · alt virker" : ""), 134, 180, med, 28, COL[all], 0);
            float y = 226; int i = 0;
            for (String s : Health.parts.keySet()) {
                float x = 96 + (i % 3) * 586; int st = Health.state(s);
                r.set(x, y, x + 562, y + 112); p.setColor(0xFF1C1613); c.drawRoundRect(r, 16, 16, p);
                p.setColor(COL[st]); r.set(x, y + 22, x + 6, y + 90); c.drawRoundRect(r, 3, 3, p);
                t(c, s, x + 30, y + 46, med, 28, 0xFFF1EBDD, 0); p.setTextAlign(Paint.Align.RIGHT); t(c, HealthCore.DA[st], x + 536, y + 45, med, 21, COL[st], 0); p.setTextAlign(Paint.Align.LEFT);
                t(c, Health.line(getContext(), s), x + 30, y + 84, reg, 22, 0xFFB9AE9E, 506);
                if (++i % 3 == 0) y += 130;
            }
            y += 34;
            if (report.isEmpty()) {
                t(c, "Seneste hændelser", 96, y, med, 27, 0xFFE8B04A, 0); List<String[]> l = Health.events(6);
                if (l.isEmpty()) t(c, "Ingen fejl er registreret.", 96, y + 44, reg, 24, 0xFFB9AE9E, 0);
                for (String[] e : l) { y += 42; p.setColor(COL[Integer.parseInt(e[0])]); c.drawCircle(106, y - 8, 7, p); t(c, e[1], 130, y, med, 23, 0xFFD8CDBB, 0); t(c, e[2] + " · " + e[3], 290, y, reg, 23, 0xFFB9AE9E, 1530); }
            } else {
                t(c, busy ? "Arbejder" : "Resultat", 96, y, med, 27, 0xFFE8B04A, 0); p.setTypeface(reg); p.setTextSize(23); int n = 0;
                for (String s : report.split("\n")) { if (s.trim().isEmpty()) continue; if (++n > 7) { t(c, "Hele rapporten: " + Remote.url() + "/health", 96, y + 40, reg, 21, 0xFF8F8577, 0); break; } y += 40; t(c, s, 96, y, reg, 23, 0xFFD8CDBB, 1728); }
            }
            float bx = 96;
            for (int k = 0; k < BTN.length; k++) { p.setTypeface(med); p.setTextSize(26); float w = p.measureText(BTN[k]) + 64; r.set(bx, 966, bx + w, 1026); p.setColor(k == btn ? 0xFFF7F1E6 : 0xFF2A211C); c.drawRoundRect(r, 12, 12, p); t(c, BTN[k], bx + 32, 1005, med, 26, k == btn ? 0xFF15100A : 0xFFF1EBDD, 0); bx += w + 20; }
            c.restore();
        }
    }
}
