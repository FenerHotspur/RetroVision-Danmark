package dk.sefblood.retrovision;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/** 2.4: Plex library lists on disk (cache folder, 12 MB, 7 days), so Film and Serier open at once after a restart. Titles only, never tokens. */
final class Pages {
    private Pages() { }
    static volatile File dir;
    static final long MAX = 12L << 20, AGE = 7 * 86_400_000L;

    static File file(String path) throws Exception {
        byte[] h = java.security.MessageDigest.getInstance("SHA-1").digest((Store.plexName() + "|" + path).getBytes(StandardCharsets.UTF_8));
        return new File(dir, String.format("%040x", new java.math.BigInteger(1, h)));
    }
    static String read(String path) {
        if (dir == null) return null;
        try {
            File f = file(path);
            if (!f.exists() || System.currentTimeMillis() - f.lastModified() > AGE) return null;
            String s = new String(Net.read(new FileInputStream(f), 8_000_000), StandardCharsets.UTF_8);
            new org.json.JSONObject(s).getJSONObject("MediaContainer");      // a damaged file is thrown away, never shown
            return s;
        } catch (Exception e) { try { file(path).delete(); } catch (Exception ignored) { } return null; }
    }
    static synchronized void write(String path, String body) {
        if (dir == null || body.length() > 3_000_000) return;
        try {
            dir.mkdirs();
            File f = file(path), t = new File(dir, f.getName() + ".tmp");
            try (FileOutputStream o = new FileOutputStream(t)) { o.write(body.getBytes(StandardCharsets.UTF_8)); }
            if (!t.renameTo(f)) t.delete();
            File[] all = dir.listFiles(); long sum = 0;
            if (all == null) return;
            for (File x : all) sum += x.length();
            if (sum <= MAX) return;
            final java.util.Map<File, Long> at = new java.util.HashMap<>();
            for (File x : all) at.put(x, x.lastModified());
            java.util.Arrays.sort(all, (a, b) -> Long.compare(at.get(a), at.get(b)));
            for (File x : all) { if (sum <= MAX * 3 / 4) break; sum -= x.length(); x.delete(); }
        } catch (Exception ignored) { }
    }
    static void clear() { File[] all = dir == null ? null : dir.listFiles(); if (all != null) for (File f : all) f.delete(); }
}
