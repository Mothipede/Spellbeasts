package beasts;

import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** The colours of the Riptail's stone, shared so that the one it carries and the one it throws look the same. */
final class Stone {
    private static final Ramp GREY = Ramp.of("#54585C", "#6C7175", "#868B8F", "#A2A7AA");

    private Stone() { }

    /** Smooth grey with a white ring one pixel wide, all the way round at this z. */
    static int colour(Tex.Px p, double ring) {
        return Math.abs(p.z - ring) < 0.5 ? Ramp.hex("#E9E8E0") : GREY.at(p.tone() + 0.05 + 0.3 * Pattern.hash((int) Math.floor(p.x + 9), (int) Math.floor(p.y + p.z + 9), 44));
    }
}