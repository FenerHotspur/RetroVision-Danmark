package dk.sefblood.retrovision;

import java.util.HashMap;

/**
 * 2.3: English for the parts one navigates by (menu, shelves, buttons, store). Danish stays the language of the code:
 * labels are looked up when drawn, so row titles, saved settings and button handling are untouched.
 * A text without an entry is shown in Danish.
 */
final class L {
    private L() { }
    static boolean en;
    static final HashMap<String, String> M = new HashMap<>();
    static final String[] D = {
            "Opdag", "Discover", "Se", "Watch", "Mit bibliotek", "My library", "Mit RetroVision", "My RetroVision", "Hjem", "Home", "Anbefalet", "Recommended",
            "Dansk opdagelse", "Danish discovery", "Filmkatalog", "Film catalogue", "Endeløs TV", "Endless TV", "Film", "Films", "Serier", "Series", "Børn", "Kids", "Musik", "Music",
            "Dokumentar", "Documentary", "Plex-bibliotek", "Plex library", "VHS-butik", "VHS store", "Ønskeliste", "Watchlist", "Fortsæt med at se", "Continue watching", "Historik", "History", "Arkiv", "Archive",
            "AI-hjernen", "AI brain", "Personalisering", "Personalise", "Dagens briefing", "Daily briefing", "Systemstatus", "System status", "Tilføjelser", "Add-ons", "Indstillinger", "Settings",
            "Søg", "Search", "Fortsæt hvor du slap", "Pick up where you left off", "Anbefalet til dig", "Recommended for you", "Nyligt tilføjet", "Recently added", "Trending i Danmark", "Trending in Denmark",
            "Dansk YouTube · nyt i dag", "Danish YouTube · new today", "Endeløs TV · kanaler", "Endless TV · channels", "RetroVision-kanaler · døgnet rundt", "RetroVision channels · around the clock",
            "Aftenens bio · dagens udvalg", "Tonight's cinema · picks of the day", "Senest sete kanaler", "Recent channels", "Tekst-TV & tjenester", "Teletext & services",
            "Dagens 5 opdagelser", "Today's 5 discoveries", "I aften · udvalgt til dig", "Tonight · picked for you", "Dansk kultur · film og historier", "Danish culture · films and stories",
            "Se senere · ikke startet", "Watch later · not started", "Se senere · i gang", "Watch later · in progress", "Se senere · åbnet før", "Watch later · opened before",
            "Fra Plex", "From Plex", "Kanaler", "Channels", "Film & arkiv", "Films & archive", "Historik · senest sete", "History · last watched",
            "Kilder", "Sources", "Billede & system", "Picture & system", "Tema · udseende", "Theme · look", "Afspil", "Play", "Fortsæt", "Resume", "Se kanal", "Watch channel", "Se afsnit", "Episodes",
            "Lej båndet", "Rent the tape", "Åbn", "Open", "Mere info", "More info", "AFSPIL", "PLAY", "FORTSÆT", "RESUME", "FORFRA", "FROM START", "LUK", "CLOSE", "♥ FAVORIT", "♥ FAVOURITE", "♥ ØNSKELISTE", "♥ WATCHLIST",
            "FJERN FAVORIT", "REMOVE FAVOURITE", "VEND KASSETTEN", "TURN THE TAPE", "Indlæser…", "Loading…", "Ingen forbindelse til kilden", "No connection to the source",
            "GEM PÅ KASSETTE", "SAVE TO TAPE", "GEMT PÅ KASSETTE", "SAVED TO TAPE",
            "Min kassettesamling", "My tape collection", "Senest tilføjet", "Recently added", "Læg på kassette", "Add to tape", "På kassetten", "On tape", "Optaget", "Recorded", "Omdøb", "Rename", "Samling…", "Collection…",
            "Populære film", "Popular films", "Nye YouTube-opdagelser", "New YouTube finds", "Optaget på kassette (REC)", "Recorded on tape (REC)", "Film på kassette", "Films on tape", "Serier på kassette", "Series on tape",
            "YouTube på kassette", "YouTube on tape", "Mine lejede bånd", "My rented tapes", "Action & spænding", "Action & thrillers", "Komedie", "Comedy", "Gyser & noir", "Horror & noir", "Familie", "Family", "Klassikere", "Classics",
            "Gemte YouTube-videoer", "Saved YouTube videos", "Set for nylig", "Recently watched", "Ingen kassetter her", "No tapes here", "Hylderne fyldes op…", "Stocking the shelves…",
            "Ekstra", "Extras", "Voksen 18+", "Adults 18+", "LUK RETROVISION", "CLOSE RETROVISION", "BLIV HER", "STAY", "Vil du lukke RetroVision?", "Close RetroVision?", "Plex-login er udløbet", "Plex login has expired", "Afsnit", "Episodes", "Sortér: dato", "Sort: date", "Sortér: titel", "Sort: title", "Sortér: kategori", "Sort: category", "Vis: alle", "Show: all", "Vis: film", "Show: films", "Vis: serier", "Show: series", "Vis: YouTube", "Show: YouTube",
            "Vis: ikke startet", "Show: not started", "Vis: i gang", "Show: in progress", "Vis: åbnet før", "Show: opened before", "Tryk på en knap for at fortsætte", "Press any button to continue"};
    static { for (int i = 0; i + 1 < D.length; i += 2) M.put(D[i], D[i + 1]); }

    static String t(String s) {
        if (!en || s == null) return s;
        String e = M.get(s);
        if (e != null) return e;
        if (s.startsWith("Sæson ")) return "Season " + s.substring(6);
        return s.endsWith(": TIL") ? s.substring(0, s.length() - 3) + "ON" : s.endsWith(": FRA") ? s.substring(0, s.length() - 3) + "OFF" : s;
    }
}
