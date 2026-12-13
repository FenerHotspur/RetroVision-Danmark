package dk.sefblood.retrovision;

import java.util.ArrayList;
import java.util.List;

/** SRT / WebVTT subtitles, drawn by the player itself. */
public final class Subs {
    public static class Cue { long s, e; String t; }

    public static List<Cue> parse(String src) {
        List<Cue> out = new ArrayList<>();
        String[] blocks = src.replace("\r\n", "\n").replace('\r', '\n').split("\n\\s*\n");
        for (String b : blocks) {
            String[] lines = b.trim().split("\n");
            int i = 0;
            while (i < lines.length && !lines[i].contains("-->")) i++;
            if (i >= lines.length) continue;
            try {
                String[] lr = lines[i].split("-->");
                Cue c = new Cue();
                c.s = t(lr[0]);
                c.e = t(lr[1].trim().split("\\s+")[0]);
                StringBuilder sb = new StringBuilder();
                for (int j = i + 1; j < lines.length; j++) {
                    String l = lines[j].replaceAll("<[^>]*>", "").replaceAll("\\{\\\\[^}]*\\}", "").trim();
                    if (l.isEmpty()) continue;
                    if (sb.length() > 0) sb.append('\n');
                    sb.append(l);
                }
                c.t = sb.toString();
                if (!c.t.isEmpty()) out.add(c);
            } catch (Exception ignored) { }
        }
        return out;
    }

    static long t(String s) {
        String[] p = s.trim().replace(',', '.').split(":");
        double sec = Double.parseDouble(p[p.length - 1]);
        long m = p.length > 1 ? Long.parseLong(p[p.length - 2].trim()) : 0;
        long h = p.length > 2 ? Long.parseLong(p[0].trim()) : 0;
        return (long) ((h * 3600 + m * 60 + sec) * 1000);
    }

    public static String at(List<Cue> l, long pos) {
        if (l == null) return null;
        for (Cue c : l) if (pos >= c.s && pos < c.e) return c.t;
        return null;
    }
}
