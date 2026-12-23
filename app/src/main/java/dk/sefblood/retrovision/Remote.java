package dk.sefblood.retrovision;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** Phone remote: open http://<tv-ip>:8765 on a phone on the same Wi-Fi. Runs only while the app is open. */
public final class Remote {
    public interface Text { void text(String mode, String value); }

    static ServerSocket ss;
    public static volatile int port;
    static volatile WeakReference<Activity> top = new WeakReference<>(null);
    static Text handler;
    static volatile android.content.Context appCtx;
    static final Handler main = new Handler(Looper.getMainLooper());

    public static void setTop(Activity a) { top = new WeakReference<>(a); }

    public static synchronized void start(Text t) {
        handler = t;
        if (ss != null) return;
        new Thread(() -> {
            ServerSocket s = null;
            for (int p = 8765; p < 8775 && s == null; p++) {
                try { s = new ServerSocket(p); port = p; } catch (IOException ignored) { }
            }
            if (s == null) return;
            ss = s;
            while (!s.isClosed()) {
                try { Socket c = s.accept(); c.setSoTimeout(4000); handle(c); } catch (IOException e) { if (s.isClosed()) break; }
            }
        }, "rv-remote").start();
    }

    public static synchronized void stop() {
        try { if (ss != null) ss.close(); } catch (IOException ignored) { }
        ss = null;
        port = 0;
    }

    static boolean home(InetAddress a) {
        byte[] b = a.getAddress();
        return a.isLoopbackAddress() || a.isSiteLocalAddress() || a.isLinkLocalAddress() || b.length == 16 && (b[0] & 0xfe) == 0xfc;
    }

    static void handle(Socket s) {
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
            String line = r.readLine();
            if (line == null || line.split(" ").length < 2) { s.close(); return; }
            String path = line.split(" ")[1], host = null, origin = null, site = null;
            for (String x; (x = r.readLine()) != null && !x.isEmpty(); ) {
                int i = x.indexOf(':'); if (i < 0) continue;
                String k = x.substring(0, i).toLowerCase(java.util.Locale.ROOT), val = x.substring(i + 1).trim();
                if (k.equals("host")) host = val; else if (k.equals("origin") || k.equals("referer") && origin == null) origin = val; else if (k.equals("sec-fetch-site")) site = val;
            }
            if (!home(s.getInetAddress()) || !Redact.allowed(host, origin, site)) {        // 2.4: only the home network, never a web page from elsewhere
                s.getOutputStream().write("HTTP/1.1 403 Forbidden\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes("UTF-8")); s.close(); return;
            }
            String body = "ok", type = "text/plain; charset=utf-8";
            if (path.startsWith("/k?c=")) {
                key(Integer.parseInt(path.substring(5).replaceAll("[^0-9]", "")));
            } else if (path.startsWith("/top100")) {
                body = Top100.text();
            } else if (path.startsWith("/yt")) {
                body = "YouTube-nøgle: " + (YtApi.on() ? "aktiv" : "MANGLER") + "\nTop 100: " + Top100.status + "\nKategorier i hukommelsen: " + YtApi.mem.keySet()
                        + "\nOpdagede kanaler: " + Store.found().size() + "\n";
            } else if (path.startsWith("/brain")) {
                body = (appCtx == null ? "" : Hunter.health(appCtx)) + "\n\n" + Store.s("brain_brief", "") + "\n\nLOG:\n" + Brain.logText(60);
            } else if (path.startsWith("/backup")) {
                body = appCtx == null ? "{}" : Backup.forNetwork(appCtx);
                type = "application/json; charset=utf-8";
            } else if (path.startsWith("/perf")) {
                if (path.contains("reset")) Perf.reset();
                if (path.contains("deep")) Perf.deep = true; else if (path.contains("flat")) Perf.deep = false;   // 2.1: caller names for redraws
                body = Perf.text();
            } else if (path.startsWith("/health")) {
                body = appCtx == null ? "" : Health.text(appCtx);
            } else if (path.startsWith("/log")) {
                body = logText();
            } else if (path.startsWith("/t?")) {
                Map<String, String> q = query(path.substring(3));
                String m = q.get("m"), v = q.get("s");
                if (m != null && v != null && handler != null) main.post(() -> handler.text(m, v));
            } else {
                body = PAGE;
                type = "text/html; charset=utf-8";
            }
            if (type.startsWith("text/plain")) body = Redact.text(body);
            byte[] b = body.getBytes("UTF-8");
            OutputStream o = s.getOutputStream();
            o.write(("HTTP/1.1 200 OK\r\nContent-Type: " + type + "\r\nContent-Length: " + b.length + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
            o.write(b);
            o.flush();
            s.close();
        } catch (Exception e) {
            try { s.close(); } catch (IOException ignored) { }
        }
    }

    // ---- diagnostics: the player's recent log, readable at http://<tv>:8765/log
    static final java.util.ArrayDeque<String> LOG = new java.util.ArrayDeque<>();

    public static void log(String s0) {
        String s = Redact.text(s0);
        android.util.Log.i("RVTV", s);
        synchronized (LOG) {
            LOG.addLast(new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(new java.util.Date()) + "  " + s);
            while (LOG.size() > 300) LOG.removeFirst();
        }
    }

    static String logText() {
        StringBuilder b = new StringBuilder("RetroVision log · " + android.os.Build.MODEL + " · Android " + android.os.Build.VERSION.RELEASE + "\n");
        b.append("Plex-formater der omkodes: ").append(Store.badCodecs()).append("\n\n");
        synchronized (LOG) { for (String l : LOG) b.append(l).append('\n'); }
        return b.toString();
    }

    static void key(int code) {
        main.post(() -> {
            Activity a = top.get();
            if (a == null || a.isFinishing()) return;
            long t = SystemClock.uptimeMillis();
            a.dispatchKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0));
            a.dispatchKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0));
        });
    }

    static Map<String, String> query(String q) {
        Map<String, String> m = new HashMap<>();
        for (String kv : q.split("&")) {
            int i = kv.indexOf('=');
            if (i <= 0) continue;
            try { m.put(kv.substring(0, i), URLDecoder.decode(kv.substring(i + 1), "UTF-8")); } catch (Exception ignored) { }
        }
        return m;
    }

    public static String ip() {
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InetAddress a : Collections.list(ni.getInetAddresses()))
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
            }
        } catch (Exception ignored) { }
        return "";
    }

    public static String url() { String ip = ip(); return port == 0 || ip.isEmpty() ? "" : "http://" + ip + ":" + port; }

    static final String PAGE = """
<!doctype html><html lang="da"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1,user-scalable=no">
<title>RetroVision fjernbetjening</title><style>
body{margin:0;background:#0a0f18;color:#f3e6c8;font-family:system-ui,sans-serif;text-align:center;-webkit-user-select:none;user-select:none}
h1{font-family:Georgia,serif;font-size:20px;letter-spacing:3px;margin:20px 0 2px}p{color:#8c94a3;font-size:13px;margin:0 0 12px}
.pad{display:grid;grid-template-columns:repeat(3,86px);gap:10px;justify-content:center;margin:10px auto}
button{background:#151d2c;color:#f3e6c8;border:1px solid #2b3547;border-radius:16px;height:66px;font-size:22px;touch-action:manipulation}
button:active{background:#e8b04a;color:#15100a}.ok{background:#e8b04a;color:#15100a;font-weight:700}
.row{display:flex;gap:10px;justify-content:center;margin:12px}.row button{width:86px;height:52px;font-size:15px}
.row button.c{width:44px;height:44px;border-radius:50%}
input{width:82%;padding:13px;border-radius:12px;border:1px solid #2b3547;background:#111827;color:#fff;font-size:16px;margin-top:16px}
.t button{width:auto;height:44px;padding:0 14px;font-size:14px}
</style></head><body><h1>RETROVISION DANMARK</h1><p>Fjernbetjening</p>
<div class="pad"><span></span><button data-k="19">&#9650;</button><span></span><button data-k="21">&#9664;</button><button class="ok" data-k="23">OK</button><button data-k="22">&#9654;</button><span></span><button data-k="20">&#9660;</button><span></span></div>
<div class="row"><button data-k="4">Tilbage</button><button data-k="82">Menu</button><button data-k="85">&#9654;&#10074;&#10074;</button></div>
<div class="row"><button data-k="166">Kanal +</button><button data-k="167">Kanal &minus;</button></div>
<div class="row"><button class="c" style="background:#e5483b" data-k="183"></button><button class="c" style="background:#4caf6a" data-k="184"></button><button class="c" style="background:#e8c33a" data-k="185"></button><button class="c" style="background:#3d7be0" data-k="186"></button></div>
<input id="q" placeholder="Tekst eller adresse&hellip;"><div class="row t"><button data-m="search">S&oslash;g i VHS</button><button data-m="m3u">S&aelig;t M3U</button><button data-m="epg">S&aelig;t TV-guide</button><button data-m="ytkey">YouTube-n&oslash;gle</button></div><div class="row t"><button data-m="find">S&oslash;g film &amp; serier</button><button data-m="addon">Tilf&oslash;j addon</button><button data-m="tmdbkey">TMDB-n&oslash;gle</button></div>
<script>
document.querySelectorAll('[data-k]').forEach(b=>b.onclick=()=>fetch('/k?c='+b.dataset.k));
document.querySelectorAll('[data-m]').forEach(b=>b.onclick=()=>{const v=document.getElementById('q').value.trim();if(!v)return;
fetch('/t?m='+b.dataset.m+'&s='+encodeURIComponent(v)).then(()=>{const o=b.textContent;b.textContent='Sendt';setTimeout(()=>b.textContent=o,1200)})});
</script></body></html>
""";
}
