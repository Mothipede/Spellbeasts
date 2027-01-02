package dev.spellbeasts.bestiary;

import dev.spellbeasts.binder.BinderModule;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A part of the drawing beside a lore page of the Archivists. It is only an outline until the player has met who it shows. Whether the page
 * itself has been found doesn't matter for that.
 *
 * @param finds one of these is enough for the colours
 */
public record ArchivistDrawing(int x, int y, int width, int height, Set<String> finds) {
    public static final int WIDTH = 128;
    public static final int HEIGHT = 150;

    private static final Map<String, List<ArchivistDrawing>> OF = new HashMap<>();

    static void register() {
        String catcher = Bestiary.metArchivist(BinderModule.CATCHER);
        String guard = Bestiary.metArchivist(BinderModule.GUARD);
        String scribe = Bestiary.metArchivist(BinderModule.SCRIBE);
        whole("1", Set.of(catcher, guard, scribe));
        // The same places as in art/bestiary/paint.py.
        OF.put("2", List.of(new ArchivistDrawing(0, 0, 59, 77, Set.of(catcher)), new ArchivistDrawing(59, 0, 69, HEIGHT, Set.of(guard)),
                new ArchivistDrawing(0, 77, 59, 73, Set.of(scribe))));
        whole("4", Set.of(Bestiary.metArchivist(BinderModule.KEYMASTER)));
    }

    /** The whole drawing gets its colours with one of these. */
    private static void whole(String page, Set<String> finds) {
        OF.put(page, List.of(new ArchivistDrawing(0, 0, WIDTH, HEIGHT, finds)));
    }

    /** What nobody can meet gets its colours with the page. */
    public static List<ArchivistDrawing> of(String page) {
        return OF.getOrDefault(page, List.of(new ArchivistDrawing(0, 0, WIDTH, HEIGHT, Set.of(Bestiary.lorePage(page)))));
    }
}
