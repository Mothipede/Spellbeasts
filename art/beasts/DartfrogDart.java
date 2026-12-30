package beasts;

import java.util.List;
import kit.Creature;
import kit.Ramp;
import kit.Tex;

/**
 * A dart of the {@link Dartfrog}: a pale thorn with a wet, shining tip, so that it can be seen coming at night. What a rare one
 * throws off its back is bone, without tip or feathers.
 */
public final class DartfrogDart implements Creature {
    private static final Ramp THORN = Ramp.of("#4A3B2A", "#7C6748", "#B49C72", "#E2D2A8");

    private static final Ramp BONE = Ramp.of("#6E5C48", "#A08C6C", "#D2C198", "#F1E7C8");

    @Override public String id() { return "dart_frog_dart"; }

    @Override public List<Look> looks() { return List.of(new Look("dart_frog_dart", "dart_frog_dart", "dart_frog_dart_glow", 1),
        new Look("bone", "dart_frog_dart_bone", null, 1)); }

    @Override public void paint(Tex t, Look look, int frame) {
        if (look.name().equals("bone")) {
            // Broken off at the back.
            t.fill("tip,shaft", p -> BONE.at(p.tone() + 0.25 - (p.box.name.equals("shaft") && p.back > 3 ? 0.5 : 0)));
            return;
        }
        t.fill("tip", p -> Ramp.hex(p.back < 2 ? "#F2FF9A" : "#C6F03C"));
        t.light("tip", p -> Ramp.hex(p.back < 2 ? "#F2FF9A" : "#B4E02C"));
        t.fill("shaft", p -> THORN.at(p.tone() + 0.25 - 0.07 * p.back));
        t.light("shaft", p -> p.side() && p.back == 0 ? Ramp.hex("#5E7A14") : 0);
        t.pens("r", "#D8431F", "k", "#1C1A26");
        t.stamp("vane_a", kit.Model.Face.LEFT, 0, 0, "_rrkk", "rrrrk", "rrrrk", "_rrkk");
    }
}
