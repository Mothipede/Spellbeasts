package dev.spellbeasts.binder;

/** The runes that the people of the Bookwild left behind. Nobody can read them, so they have no meaning in the code either. */
final class OldRunes {
    static final int WIDTH = 5;
    static final int HEIGHT = 7;

    /** Every rune from its top row to its bottom row. */
    private static final String[][] RUNES = {
        {"  #  ", " # # ", "#   #", "  #  ", "#####", "  #  ", "  #  "},
        {"#   #", "#   #", " # # ", "  #  ", " ### ", "#   #", "#   #"},
        {"####", "#", "# ###", "# # #", "# # #", "#   #", "#####"},
        {"  #  ", "  #  ", "# # #", "# # #", " ### ", "  #  ", "  #  "},
        {"  #", " # #", "#   #", " # #", "  #", " # #", "#   #"},
        {"#####", "  #", "  #", "# # #", "#   #", " # # ", "  #  "},
        {"  #", " ###", "# # #", "  #", "  #", "#   #", " ###"},
        {"#   #", "##  #", "# # #", "#  ##", "#   #", "", "#####"},
    };

    /**
     * Whether a line of the rune runs through this place.
     *
     * @param rune   any number, each stands for one of them
     * @param across from the middle to the right
     * @param up     from its lowest row
     */
    static boolean isCarved(int rune, int across, int up) {
        String[] rows = RUNES[Math.floorMod(rune, RUNES.length)];
        int column = across + WIDTH / 2;
        return up >= 0 && up < HEIGHT && column >= 0 && column < rows[HEIGHT - 1 - up].length() && rows[HEIGHT - 1 - up].charAt(column) == '#';
    }

    private OldRunes() {
    }
}
