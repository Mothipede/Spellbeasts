package beasts;

import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** The colours of the Riptail's stone, shared so that the one it carries and the one it throws look the same. */
final class Stone {
    private static final Ramp GREY = Ramp.of("#54585C", "#6C7175", "#868B8F", "#A2A7AA");

    private Stone() { }

    /** Smooth grey with a white ring one pixel wide. */
    static int colour(Tex.Px p) {
        boolean ring = p.up > 0.5 ? p.fx == 1 : p.up > -0.5 && (p.fw < 3 || p.fx == 1);
        return ring ? Ramp.hex("#E9E8E0") : GREY.at(p.tone() + 0.1 + 0.2 * Pattern.hash(p.fx, p.fy, 44));
    }
}
