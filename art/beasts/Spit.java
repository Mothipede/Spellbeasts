package beasts;

import java.util.List;
import kit.Creature;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** What curse beasts spit: the venom of the Pale Adder, and the blood that the Bloat Leech has drunk. */
public final class Spit implements Creature {
    private static final Ramp VENOM = Ramp.of("#6E5A12", "#A88C1E", "#DCC23A", "#F6EC8C");
    private static final Ramp BLOOD = Ramp.of("#3A060A", "#6E0E14", "#A81A20", "#DC4A44");

    @Override public String id() { return "spit"; }

    @Override public List<Look> looks() {
        return List.of(new Look("venom", "spit_venom", "spit_venom_glow", 1), new Look("blood", "spit_blood", "spit_blood_glow", 1));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        Ramp wet = look.name().equals("venom") ? VENOM : BLOOD;
        t.fill("*", p -> wet.at(p.tone() + 0.05 + 0.2 * Pattern.patches(p.x, p.y, p.z, 2, 5)));
        // So that one sees it coming at night.
        t.light("drop,trail_1", p -> wet.at(p.tone() - 0.15));
    }
}
