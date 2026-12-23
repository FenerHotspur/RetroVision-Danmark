package dk.sefblood.retrovision;

import java.util.Locale;
import java.util.regex.Pattern;

/** 2.4: which films of the owner's own Plex library belong on the 18+ shelf. Pure Java, tested in tests/CoreTest.java. */
public final class Adult {
    private Adult() { }
    static final Pattern GENRE = Pattern.compile("(?i)^(adult|erotic|erotica|erotik|erotisk|softcore|sexploitation|voksen|adults? only|18\\+)$"),
            COLLECTION = Pattern.compile("(?i)^\\s*(18\\s*\\+|\\+\\s*18|voksen.*|erotik.*|erotisk.*|erotic.*|adults?( only)?( 18\\+)?)\\s*$"),
            YOUNG_GENRE = Pattern.compile("(?i)^(anime|animation|children|kids|family|familie|børn|coming.of.age)$"),
            YOUNG_TEXT = Pattern.compile("(?i)(\\bteens?\\b|teenage|under-?age|\\bminors?\\b|school-?\\s?(girl|boy)|high school|middle school|junior high|lolita|adolescen|pubescent|child bride|\\bmindreårig|skolepige|skoledreng|folkeskole|gymnasie"
                    + "|\\b(1[0-7]|[1-9])[- ]?(years?[- ]old|year-old|yo\\b|årig|år gammel)|(twelve|thirteen|fourteen|fifteen|sixteen|seventeen)[- ]years?[- ]old)");
    /** 2.4: archive films that exploit a child are not shown anywhere in the app. */
    static final Pattern REMOVED = Pattern.compile("(?i)child.?brides?");
    public static boolean removed(String t) { return REMOVED.matcher(t).find(); }
    public static boolean collection(String title) { return title != null && COLLECTION.matcher(title).matches(); }
    /** Genre or an X rating marks an erotic film. "18" or NC-17 alone doesn't: that is mostly violence. */
    public static boolean marked(Iterable<String> genres, String rating) {
        for (String g : genres) if (GENRE.matcher(g.trim()).matches()) return true;
        String r = rating == null ? "" : rating.trim().toUpperCase(Locale.ROOT); return r.equals("X") || r.equals("XXX") || r.equals("R18") || r.endsWith("/X") || r.endsWith("/XXX");
    }
    /** Never on this shelf, however it is tagged: anything animated or for families, and anything about minors. */
    public static boolean never(Iterable<String> genres, String title, String text) {
        for (String g : genres) if (YOUNG_GENRE.matcher(g.trim()).matches()) return true;
        return YOUNG_TEXT.matcher(title + " \n " + text).find();
    }
}
