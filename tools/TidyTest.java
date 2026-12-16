public class TidyTest {
    static String tidy(String s) {
        if (s == null || s.isEmpty()) return "";
        s = s.replaceAll("[\\s\\u00A0]+", " ").trim();
        if (s.indexOf('·') < 0) return s;
        StringBuilder b = new StringBuilder();
        for (String part : s.split("·")) { String q = part.trim(); if (q.isEmpty()) continue; if (b.length() > 0) b.append(" · "); b.append(q); }
        return b.toString();
    }
 public static void main(String[] a){ String[][] t={{"Film ·  · 125 min","Film · 125 min"},{" · 79 min","79 min"},{"TV Avisen\t\t Pri","TV Avisen Pri"},{"2000 · 90 min","2000 · 90 min"},{"",""},{"Kanal · ","Kanal"},{"a\u00A0\u00A0b","a b"}};
 int bad=0; for(String[] x:t){String r=tidy(x[0]); if(!r.equals(x[1])){bad++;System.out.println("FAIL '"+x[0]+"' -> '"+r+"'");}} System.out.println("tidy cases="+t.length+" fail="+bad); System.exit(bad);}}