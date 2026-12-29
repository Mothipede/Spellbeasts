package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Tex;

/** A key from the Keymaster's ring, in the same brass. Only its teeth glow: that end hurts. */
public final class FlyingKey implements Creature {
    @Override public String id() { return "flying_key"; }

    @Override public List<Look> looks() { return List.of(new Look("key", "flying_key", "flying_key_glow", 1)); }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("shaft,collar", p -> Keymaster.BRASS.at(p.tone() + 0.25 + (p.back % 4 == 3 ? -0.2 : 0)));
        t.pens("l", "#ECD38C", "m", "#B08D3C", "d", "#8F6F30", "g", "#FFE9A8/#F2D27A");
        t.stamp("bow", Face.LEFT, 0, 0, "_lll_", "ll_lm", "l___m", "mm_md", "_mdd_");
        t.stamp("bit", Face.LEFT, 0, 0, "mmm", "g_g");
    }
}