package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Ramp;
import kit.Tex;

/** A quill by itself, in the colours of the {@link Rattlequill}. It has a whiter shaft, because it has to be found in the grass. */
public final class RattlequillSpine implements Creature {
    @Override public String id() { return "rattlequill_spine"; }

    /** The glow is only drawn while the quill moves or is about to. */
    @Override public List<Look> looks() { return List.of(new Look("rattlequill_spine", "rattlequill_spine", "rattlequill_spine_glow", 1)); }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("shaft", p -> {
            boolean dark = p.back >= 5 && p.back < 7 || p.back >= 10;
            return Ramp.hex(p.face == Face.FRONT || p.back < 3 ? "#E86A8C" : dark ? "#2A201E" : p.up < -0.5 ? "#CBBCA2" : "#F8F1E1");
        });
        t.light("shaft", p -> p.face == Face.BACK ? 0 : Ramp.hex(p.face == Face.FRONT || p.back < 3 ? "#FF9DB8" : p.back < 5 ? "#B8446A" : "#4A1B2B"));
        t.pens("i", "#E5D9C1", "d", "#A3937B");
        t.stamp("vane_a", Face.LEFT, 0, 0, "_iid_", "ddddd", "_iid_");
    }
}
