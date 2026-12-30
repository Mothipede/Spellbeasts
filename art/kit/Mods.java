package kit;

import java.nio.file.Files;
import java.nio.file.Path;

/** Where the two mods, Spellbeasts and Spellbeasts Extended, keep what the kit reads and writes. */
public final class Mods {
    private static final String ASSETS = "src/main/resources/assets/spellbeasts";
    private static final Path BASE = Path.of("base", ASSETS), EXTENDED = Path.of("extended", ASSETS);

    private Mods() { }

    /** The model of a creature. */
    static Path model(String id) {
        Path extended = Path.of("art/models/extended/" + id + ".model");
        return Files.exists(extended) ? extended : Path.of("art/models/" + id + ".model");
    }

    /**
     * Where a picture or a sound goes: to Extended if that has such a file already, or else to the base mod. So move a new one
     * for Extended there once, by hand.
     *
     * @param path below {@code assets/spellbeasts}
     */
    public static Path asset(String path) {
        return Files.exists(EXTENDED.resolve(path)) ? EXTENDED.resolve(path) : BASE.resolve(path);
    }
}
