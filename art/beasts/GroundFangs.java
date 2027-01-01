package beasts;

import java.util.List;
import kit.Creature;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Old ivory, dark at the root and bright at the point, with the red of the gum round it and venom in the grooves. */
public final class GroundFangs implements Creature {
    private static final Ramp IVORY = Ramp.of("#6E5638", "#A88E62", "#D2BE92", "#EEE4C6", "#FFFCEE");
    private static final Ramp GUM = Ramp.of("#3A0A10", "#6E1820", "#A32C34", "#CC5450");

    @Override public String id() { return "ground_fangs"; }

    @Override public List<Look> looks() {
        return List.of(new Look("usual", "ground_fangs", null, 1));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("root_l,middle_l,upper_l,tip_l,point_l", p -> IVORY.at(0.25 + p.y / 38.0 + 0.4 * (p.tone() - 0.5) - (isGroove(p) ? 0.18 : 0) + 0.1 * Pattern.patches(p.x, p.y, p.z, 2, 7)));
        // A ragged edge, as if the ground had gums.
        t.fill("gum_l", p -> p.side() && p.down < (int) (3 * Pattern.hash(p.fx, 3, 5)) ? 0 : GUM.at(p.tone() + 0.15 * Pattern.patches(p.x, p.y, p.z, 2, 3)));
    }

    /** One line runs down the middle of every side. */
    private static boolean isGroove(Tex.Px p) {
        return p.side() && p.fw > 2 && p.fx == p.fw / 2 && p.y < 20;
    }
}
