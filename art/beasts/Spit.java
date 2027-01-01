package beasts;

import java.util.List;
import kit.Creature;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** What curse beasts spit: the venom of the Pale Adder, and the blood that the Coffin Leech has drunk. */
public final class Spit implements Creature {
    private static final Ramp VENOM = Ramp.of("#3E5208", "#6F8A10", "#A9C41C", "#DDEB5A", "#FBFFC8");
    private static final Ramp BLOOD = Ramp.of("#2A0306", "#5A0A10", "#981219", "#D0332F", "#FF9A86");

    @Override public String id() { return "spit"; }

    @Override public List<Look> looks() {
        return List.of(new Look("venom", "spit_venom", "spit_venom_glow", 1), new Look("blood", "spit_blood", "spit_blood_glow", 1));
    }

    private static boolean isWetSpot(Tex.Px p) {
        return p.box.name.startsWith("glob") && p.y > 3.6 && p.x > 0 && p.x < 1.6 && p.z < -1.5 && p.z > -3.2;
    }

    @Override public void paint(Tex t, Look look, int frame) {
        Ramp wet = look.name().equals("venom") ? VENOM : BLOOD;
        // Dark below, and wet on top, where the light lies on it in one small spot.
        Tex.Paint liquid = p -> isWetSpot(p) ? wet.at(1) : wet.at(0.12 + 0.13 * p.y + 0.15 * Pattern.patches(p.x, p.y, p.z, 2, 5));
        t.fill("*", liquid);
        // So that one sees it coming at night, but not as a lamp.
        t.light("glob_*,drop_1", p -> liquid.at(p) & 0xFFFFFF | 0x60000000);
    }
}
