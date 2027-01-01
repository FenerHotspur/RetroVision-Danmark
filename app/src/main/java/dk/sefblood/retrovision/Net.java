package dk.sefblood.retrovision;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class Net {
    public static final ExecutorService IO = Executors.newFixedThreadPool(4);
    /** 2.5: the player's own threads. Before, pressing play waited in line behind up to four slow shelves (24 s each when a source was away). */
    public static final ExecutorService PLAY = Executors.newFixedThreadPool(3);
    public static final String UA = "Mozilla/5.0 (Linux; Android TV) RetroVisionDanmark/1.0";

    public static String enc(String s) {
        try { return URLEncoder.encode(s, "UTF-8").replace("+", "%20"); } catch (Exception e) { return s; }
    }

    static HttpURLConnection open(String url, Map<String, String> h, String method, int timeout) throws IOException {
        for (int hop = 0; hop < 5; hop++) {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(timeout);
            c.setReadTimeout(timeout * 2);
            c.setRequestMethod(method);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent", UA);
            if (h != null) for (Map.Entry<String, String> e : h.entrySet()) c.setRequestProperty(e.getKey(), e.getValue());
            if ("POST".equals(method)) { c.setDoOutput(true); OutputStream os = c.getOutputStream(); os.write(new byte[0]); os.close(); }
            int code = c.getResponseCode();
            if (code >= 300 && code < 400 && c.getHeaderField("Location") != null) {
                url = new URL(new URL(url), c.getHeaderField("Location")).toString();
                c.disconnect();
                continue;
            }
            if (code >= 400) { c.disconnect(); throw new IOException("HTTP " + code); }
            return c;
        }
        throw new IOException("For mange omdirigeringer");
    }

    static byte[] read(InputStream in, int max) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] b = new byte[16384];
        int n;
        while ((n = in.read(b)) > 0) { bo.write(b, 0, n); if (bo.size() > max) throw new IOException("For stor"); }
        in.close();
        return bo.toByteArray();
    }

    public static String text(String url, Map<String, String> h) throws IOException { return text(url, h, "GET", 8000); }

    public static String text(String url, Map<String, String> h, String method, int timeout) throws IOException {
        HttpURLConnection c = open(url, h, method, timeout);
        try { return new String(read(c.getInputStream(), 8_000_000), "UTF-8"); } finally { c.disconnect(); }
    }

    /** 2.5: subtitle files are often saved as Windows-1252; read as UTF-8 their æ, ø and å became question marks. */
    public static String subtitle(String url) throws IOException { return Subs.decode(bytes(url, 8_000_000)); }

    public static InputStream stream(String url) throws IOException { return open(url, null, "GET", 15000).getInputStream(); }

    public static byte[] bytes(String url, int max) throws IOException {
        HttpURLConnection c = open(url, null, "GET", 8000);
        try { return read(c.getInputStream(), max); } finally { c.disconnect(); }
    }
}
