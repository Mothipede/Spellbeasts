package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Ramp;
import kit.Tex;

/** The raised parts of runesilver armor: plates as dark as ink, worn to bright silver at the edges, with runes that glow. */
public final class RunesilverArmor implements Creature {
    /** The same metal as on the flat shell in {@code bookwild.BookwildArt}. */
    private static final Ramp STEEL = Ramp.of("#0D0E18", "#181A29", "#252940", "#363C58", "#50597C");
    private static final Ramp EDGE = Ramp.of("#5C668C", "#8C98BA", "#BFCADF", "#F1F6FC");

    @Override public String id() { return "runesilver_armor"; }

    @Override public List<Look> looks() { return List.of(new Look("worn", "runesilver_armor", "runesilver_armor_glow", 1)); }

    /** Nothing in the journal. */
    @Override public String head() { return "none"; }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("*", p -> {
            boolean rim = p.side() ? p.fy == 0 : p.fx == 0 || p.fx == p.fw - 1 || p.fy == 0 || p.fy == p.fh - 1;
            return rim && p.fw > 1 && !p.box.name.startsWith("toe") ? EDGE.at(p.tone() - 0.05) : STEEL.at(p.tone() + 0.1);
        });
        // Whatever is sharp is bare silver, brighter towards the point.
        t.fill("horn_root_l,horn_shaft_l", p -> p.side() && p.fy % 3 == 2 ? STEEL.step(0) : STEEL.at(p.tone() + 0.15));
        t.fill("horn_end_l,spike_end_l,knee_spike_l", p -> EDGE.at(p.side() ? 1 - 0.7 * p.fy / p.fh : 1));
        t.fill("crest,crest_end,fin_*,arm_blade_l,ankle_l", p -> p.side() ? p.fy == 0 ? EDGE.step(3) : p.fy == 1 ? EDGE.step(1) : STEEL.at(p.tone()) : EDGE.step(3));

        t.pens("r", "#74E6D8/#74E6D8", "d", "#3E9C9C/#2A7070", "k", "#0D0E18", "s", "#8C98BA", "w", "#E8FFFB/#C8FFF6");
        t.fill("eyes", p -> 0);
        t.stamp("eyes", Face.FRONT, 0, 0, "rrw__wrr");
        // Slits to breathe through.
        t.stamp("mask_l", Face.FRONT, 0, 1, ".k.k.k", ".k.k..");
        t.fill("core", p -> Ramp.hex("#74E6D8"));
        t.light("core", p -> Ramp.hex(p.face == Face.FRONT ? "#C8FFF6" : "#74E6D8"));
        t.stamp("breast", Face.FRONT, 0, 1, "r......r", "dr....rd", ".d....d.", "..d..d..", "..r..r..");
        t.stamp("belly", Face.FRONT, 0, 1, "ssss", "kkkk", "ssss", "kkkk");
        t.stamp("gorget", Face.FRONT, 1, 1, ".d.r.d.");
        t.stamp("pad_top_l", Face.LEFT, 1, 1, "r.dd.r", "......");
        t.stamp("pad_low_l", Face.LEFT, 1, 1, ".r.r.", "..d..");
        t.stamp("bracer_l", Face.LEFT, 1, 1, "r.", ".r", "r.", "d.");
        t.stamp("hip_l", Face.LEFT, 1, 1, ".rr.", "r..r", ".rd.", "..d.");
        t.stamp("front_l", Face.FRONT, 1, 1, "rr", ".d");
        t.stamp("knee_cap_l", Face.FRONT, 1, 1, "r");
        t.stamp("shin_l", Face.FRONT, 0, 1, "..", "kk", "ss", "kk");
    }
}
