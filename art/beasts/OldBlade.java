package beasts;

import java.util.List;
import kit.Creature;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** A blade out of Nine Swords, with the same rust as the hilts in its hide, and an edge that is still bright in places. */
public final class OldBlade implements Creature {
    private static final Ramp STEEL = Ramp.of("#4A4744", "#6E6A66", "#97938D", "#C4C0B8");

    @Override public String id() { return "old_blade"; }

    @Override public List<Look> looks() { return List.of(new Look("old_blade", "old_blade", null, 1)); }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("blade", p -> {
            boolean edge = p.fx == 0 || p.fx == p.fw - 1;
            // Eaten away by rust near the guard, brighter towards the point.
            double rust = Pattern.hash(p.fx / 2, p.fy / 2, 12) + 0.045 * (p.y - 6);
            return rust > 0.62 ? NineSwords.RUST.at(0.35 + 0.4 * Pattern.hash(p.u, p.v, 13)) : STEEL.at(edge ? 0.95 : 0.5);
        });
        t.fill("guard,pommel", p -> NineSwords.RUST.at(p.tone() + 0.15 + 0.4 * (Pattern.hash(p.u, p.v, 31) - 0.5)));
        t.fill("grip", p -> Ramp.hex(p.fy % 2 == 0 ? "#4A2F1F" : "#6B4730"));
    }
}