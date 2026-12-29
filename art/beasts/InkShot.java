package beasts;

import java.util.List;
import kit.Creature;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** The Scribe's ink in flight. A pale glint on it can be seen at night, when it has to be hit back. */
public final class InkShot implements Creature {
    private static final Ramp INK = Ramp.of("#0B0A12", "#14121E", "#201D30", "#302C48", "#474168");

    @Override public String id() { return "ink_shot"; }

    @Override public List<Look> looks() { return List.of(new Look("ink", "ink_shot", "ink_shot_glow", 1)); }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("*", p -> INK.at(p.tone() - 0.1 + 0.2 * Pattern.patches(p.x, p.y, p.z, 2, 5)));
        // Wet: a small glint near the upper front corner of a drop, on both sides.
        t.pens("a", "#B9C4F0/#8C9AD6", "b", "#6C74A8/#4A5288");
        t.flanks("drop", 0, 1, ".ab", ".b");
        t.flanks("trail_1", 0, 0, ".b");
        t.stamp("drop_nose", kit.Model.Face.FRONT, 0, 0, "b");
    }
}