package dk.sefblood.retrovision;

/** 2.0: quality mode for the menu. FULD = everything as before (default, identical pixels);
 *  BALANCERET = slower theme/screensaver animation; LET = no glide animations (rows snap), no theme animation,
 *  no boot animation, no menu scanlines. The player's CRT filter only follows the user's own CRT switch. */
public final class Q {
    public static final int FULL = 0, BALANCED = 1, LITE = 2;
    static final String[] NAMES = {"Fuld", "Balanceret", "Let"};
    static volatile int mode = -1;

    public static int mode() {
        if (mode < 0) { int m = Store.i("quality", FULL); mode = m < FULL || m > LITE ? FULL : m; }
        return mode;
    }
    public static void set(int m) { mode = m; Store.putI("quality", m); }
    public static boolean lite() { return mode() == LITE; }
    /** 2.4: "Rolige bevægelser" (own switch, or animations switched off in Android's accessibility settings): menus snap instead of gliding.
     *  The CRT/VHS picture is not touched by it. */
    static volatile boolean calm;
    public static void readCalm(android.content.Context c) {
        float s = 1; try { s = android.provider.Settings.Global.getFloat(c.getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f); } catch (Exception ignored) { }
        calm = s == 0 || Store.flag("calm", false);
    }
    public static boolean still() { return calm || lite(); }
    public static boolean balanced() { return mode() == BALANCED; }
    public static String name() { return NAMES[mode()]; }
    /** easing factor per frame: Let snaps straight to the target */
    public static float ease(float f) { return still() ? 1f : f; }
}
