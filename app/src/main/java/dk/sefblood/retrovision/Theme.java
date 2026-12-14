package dk.sefblood.retrovision;

/**
 * Looks for the main screen. "Klassisk" is the original RetroVision design and stays the default.
 * The other four are original themes made for RetroVision: palette, frame decorations, section
 * names and footer labels change; content, navigation and the screen filter do not.
 */
public final class Theme {
    public static final int CLASSIC = 0, POLAR = 1, SHIP = 2, XMAS = 3, WEST = 4;

    public final int id;
    public final String name, title, subtitle;
    public final String[] tabs, foot;
    public final int bgTop, bgBot, glowA, glowB, accent, cream, txt, dim, stroke, panel, heroFrame, rowTitle, footerBg, tabIdle, chipFill, chipLine;
    public final boolean light;

    Theme(int id, String name, String title, String subtitle, String[] tabs, String[] foot, boolean light, int... c) {
        this.id = id; this.name = name; this.title = title; this.subtitle = subtitle; this.tabs = tabs; this.foot = foot; this.light = light;
        bgTop = c[0]; bgBot = c[1]; glowA = c[2]; glowB = c[3]; accent = c[4]; cream = c[5]; txt = c[6]; dim = c[7];
        stroke = c[8]; panel = c[9]; heroFrame = c[10]; rowTitle = c[11]; footerBg = c[12]; tabIdle = c[13]; chipFill = c[14]; chipLine = c[15];
    }

    public static final Theme[] ALL = {
            new Theme(CLASSIC, "Klassisk RetroVision", "RETROVISION DANMARK", "SMART TV OS · RETRO MODERNE",
                    new String[]{"NU", "LIVE TV", "VHS-BUTIK", "FILM", "SERIER", "MUSIK", "DOKUMENTAR", "ARKIV", "FAVORITTER", "INDSTILLINGER", "BØRNE-TV", "DK YOUTUBE"},
                    new String[]{"FAVORITTER", "LIVE TV", "VHS-BUTIK", "INDSTILLINGER"}, false,
                    0xFF0E1626, 0xFF06090F, 0x2AE8B04A, 0x1836C6E0, 0xFFE8B04A, 0xFFF3E6C8, 0xFFE6E0D2, 0xFF8C94A3,
                    0xFF2B3547, 0xD9111A28, 0xFF0E1522, 0xFFB9BFC9, 0xF2070B12, 0xFFB9BFC9, 0xCC0B2A18, 0xFF4CAF6A),
            new Theme(POLAR, "Polarstation", "POLARSTATION 7 · RETROVISION", "FORSKNINGSBASE · TEMP: −40°C",
                    new String[]{"LIVE", "RADIOGUIDE", "FORRÅDSRUM", "FILMLAGER", "LOGBØGER", "RADIO", "FELTRAPPORTER", "STATIONSARKIV", "MARKERET", "SYSTEM", "UNGE", "DK-SIGNAL"},
                    new String[]{"ALARM", "STATION", "ANALYSE", "RADIO"}, false,
                    0xFF1B3A57, 0xFF07121E, 0x339FD8FF, 0x22FFFFFF, 0xFF9FDCFF, 0xFFEFF8FF, 0xFFD6E8F5, 0xFF8FAAC0,
                    0xFF9CCBE8, 0xCC17324B, 0xFF102A40, 0xFFB7D3E6, 0xF2081624, 0xFFB7D3E6, 0xCC0F2C44, 0xFF9FDCFF),
            new Theme(SHIP, "Rumskib", "KOMMANDOMODUL 7 · RETROVISION", "SKIBSNET · SYSTEM: OPTIMAL",
                    new String[]{"LIVE FEED", "KOMM-KANALER", "LASTRUM", "FILMDATABASE", "LOGFILER", "LYDBÅND", "SCANNINGER", "DÆKARKIV", "MARKERET", "SYSTEM", "KADETTER", "DK-FEED"},
                    new String[]{"NØDSIGNAL", "SCANNER", "LOGS", "SYSTEM"}, false,
                    0xFF0D1A12, 0xFF030805, 0x2244FF77, 0x18E8C33A, 0xFF7CFF8A, 0xFFD8FFD8, 0xFFC4E8C8, 0xFF6E9C78,
                    0xFF2E6B3A, 0xE00A1A10, 0xFF07130B, 0xFF9CCBA2, 0xF2030805, 0xFF9CCBA2, 0xCC0B2A14, 0xFF7CFF8A),
            new Theme(XMAS, "90'er-jul", "JULE-TV · RETROVISION", "90'ERNES JULEKANAL · DET SNER",
                    new String[]{"LIVE", "JULEKANALER", "VIDEOBUTIK", "JULEFILM", "SERIER", "JULEMUSIK", "DOKUMENTAR", "FAMILIEARKIV", "ØNSKESEDDEL", "INDSTILLINGER", "BØRNE-TV", "DK YOUTUBE"},
                    new String[]{"ØNSKER", "KANALER", "VIDEO", "INDSTILLINGER"}, false,
                    0xFF14462B, 0xFF051A0E, 0x33FFD36B, 0x22D8323A, 0xFFFFD36B, 0xFFFFF3DC, 0xFFF2E6CE, 0xFFB7C9A8,
                    0xFFB8892E, 0xE0123D27, 0xFF0C2C1B, 0xFFE9D9B0, 0xF2051A0E, 0xFFE9D9B0, 0xCC7A1A1E, 0xFFFFD36B),
            new Theme(WEST, "Vilde Vesten", "VILDE VESTEN-TV · RETROVISION", "GRÆNSEBYENS FJERNSYN · ANNO 1885",
                    new String[]{"LIVE", "TELEGRAF", "HANDELSPOST", "BIOGRAF", "FØLJETONER", "SALOON-MUSIK", "KRØNIKER", "SHERIFFENS ARKIV", "EFTERLYST", "INDSTILLINGER", "BØRNE-TV", "DK-POST"},
                    new String[]{"SHERIF", "EFTERLYSTE", "BYEN", "GUIDE"}, true,
                    0xFFEBD8AE, 0xFFC9A26C, 0x33FFFFFF, 0x22A0522D, 0xFFB0301F, 0xFF3B2414, 0xFF4A3220, 0xFF7A5A3A,
                    0xFF6B4423, 0xEEF2E2BE, 0xFF5A3A1E, 0xFF5A3A22, 0xF24A2E17, 0xFF6B4A2E, 0xDD5A3A1E, 0xFFE8C77A),
    };
}
