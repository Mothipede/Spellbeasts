package kit;

import java.util.List;

/** One creature's painter. The shape and the movements are in art/models; this holds what only code can say: the colours. */
public interface Creature {
    /**
     * One way the creature can look.
     *
     * @param name   shown in the preview and given to {@link #paint}
     * @param base   file name of the base texture, without ending; looks may share one
     * @param glow   file name of the glow texture, or null when nothing glows
     * @param frames number of glow pictures that follow each other; more than one gives files ending in _0, _1 and so on
     */
    record Look(String name, String base, String glow, int frames) { }

    /** Name of the model file. */
    String id();

    /** Name of the texture folder. Another one than its id if it is only another shape of that creature. */
    default String folder() { return id(); }

    /** All looks, the usual one first. */
    List<Look> looks();

    /** Paints one look onto an empty canvas. */
    void paint(Tex t, Look look, int frame);

    /** Boxes hidden by the game in this look, for the preview. "guard_*" stands for every box that starts that way. */
    default List<String> hidden(Look look) { return look.name().startsWith("rare") ? List.of() : List.of(Halo.BOXES + "*"); }

    /** The part that stands for the creature in the journal. No picture is made when the model has no part of this name. */
    default String head() { return "head"; }

    /** How far that part is turned to the side and tipped towards the reader, in degrees. */
    default double[] headTurn() { return new double[] {-32, 14}; }

    /** Whether a box is on such a list. */
    static boolean hides(List<String> hidden, Model.Box b) {
        return hidden.stream().anyMatch(h -> h.endsWith("*") ? b.name.startsWith(h.substring(0, h.length() - 1)) : b.name.equals(h));
    }
}
