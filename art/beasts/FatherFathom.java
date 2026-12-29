package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** A very old squid, the red of deep water. Ink has stained its hood and the ends of its arms, and rows of small lights run along it. */
public final class FatherFathom implements Creature {
    private static final Ramp SKIN = Ramp.of("#2E1524", "#431D30", "#592637", "#6B2F42", "#854552", "#A35E62", "#BF7F78");
    private static final Ramp PALE = Ramp.of("#7E5450", "#A67B70", "#C49A8B", "#D8B7A6", "#EAD3C2");
    private static final Ramp INK = Ramp.of("#120B14", "#1D111F", "#2A182B", "#3A2138");
    private static final Ramp GOLD = Ramp.of("#8A5A22", "#B98432", "#E8C46A", "#F8E6A4");
    private static final int LIGHT = Ramp.hex("#7FE3E0"), LIGHT_EDGE = Ramp.hex("#2C6F78");

    @Override public String id() { return "father_fathom"; }

    /** The whole of it: a head alone would be a box with eyes. */
    @Override public String head() { return "body"; }

    @Override public double[] headTurn() { return new double[] {-58, 6}; }

    @Override public List<Look> looks() { return List.of(new Look("father_fathom", "father_fathom", "father_fathom_glow", 1)); }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("*", p -> SKIN.at(p.tone() + 0.06 + 0.12 * Pattern.patches(p.x, p.y, p.z, 4, 21) + spots(p)));
        // Pale underneath, with a soft ragged border.
        t.fill("mantle_*,collar,head,siphon", p -> p.up < -0.5 || p.side() && p.face != Face.BACK && p.fy > p.fh - 3 - 2 * Pattern.hash(p.fx / 2, 3, 8)
            ? PALE.at((p.up < -0.5 ? 0.6 : 0.38 + p.tone()) + 0.14 * Pattern.patches(p.x, p.y, p.z, 3, 22) + spots(p)) : Tex.KEEP);
        hood(t);
        arms(t);
        eyes(t);
        t.fill("siphon:front", p -> p.fx > 0 && p.fx < 4 && p.fy > 0 && p.fy < 4 ? INK.at(0.1) : PALE.at(0.45));
    }

    /** Colour cells: small dark clusters two pixels wide, thicker towards the top. */
    private static double spots(Tex.Px p) {
        double chance = p.up > 0.5 ? 0.34 : 0.2;
        return Pattern.hash(p.u / 2, p.v / 2, 31) < chance ? -0.16 : Pattern.hash(p.u / 3, p.v / 2, 32) < 0.1 ? 0.14 : 0;
    }

    /** Ink runs down from the tip of the mantle, scars cross it, and a row of lights lies along each side. */
    private static void hood(Tex t) {
        t.fill("mantle_3,mantle_4,fin_*", p -> {
            double stained = (p.z - 24) / 24 + 0.5 * (Pattern.field(p.x / 4, p.y / 4, p.z / 5, 41) - 0.5);
            return p.up > -0.5 && stained > 0.62 ? INK.at(p.tone() + 0.2 + spots(p)) : Tex.KEEP;
        });
        t.fill("collar", p -> p.face == Face.FRONT || p.fy == 0 ? SKIN.at(0.08 + 0.2 * p.tone()) : Tex.KEEP);
        // Old marks of something with a beak, healed pale.
        t.fill("mantle_2:top", p -> Math.abs(p.fx - p.fy - 3) < 1 && p.fy > 1 && p.fy < 11 || Math.abs(p.fx - p.fy - 7) < 1 && p.fy > 3 && p.fy < 10 ? PALE.at(0.35) : Tex.KEEP);
        // Fins are thin: ribs of muscle, and a ragged pale edge.
        t.fill("fin_l:top+bottom,fin_edge_l:top+bottom", p -> p.fy % 5 == 0 ? SKIN.at(0.3) : Tex.KEEP);
        lights(t, "mantle_1:left+right,mantle_2:left+right,mantle_3:left+right", 6);
        lights(t, "mantle_1:left+right,mantle_2:left+right", 11);
    }

    /** Lights two pixels long in a dark socket, four pixels apart. */
    private static void lights(Tex t, String faces, int row) {
        t.fill(faces, p -> p.fy == row && p.fx % 5 != 4 && p.fx % 5 != 3 ? p.fx % 5 == 1 ? LIGHT : LIGHT_EDGE
            : p.fy == row + 1 && p.fx % 5 == 1 ? LIGHT_EDGE : Tex.KEEP);
        t.light(faces, p -> p.fy == row && p.fx % 5 < 3 ? p.fx % 5 == 1 ? LIGHT : LIGHT_EDGE : 0);
    }

    /** Two rows of pale suckers below, ink to the elbows, one light at every other hand's breadth. */
    private static void arms(Tex t) {
        t.fill("hand_1_l,tip_1_l,club_l,club_tip_l", p -> p.up > -0.5 && Pattern.field(p.x / 2, p.y / 2, p.z / 3, 51) + (p.box.name.startsWith("tip") ? 0.3 : 0) > 0.52
            ? INK.at(p.tone() + 0.25) : Tex.KEEP);
        t.fill("arm_1_l:bottom,fore_1_l:bottom,hand_1_l:bottom,tip_1_l:bottom,club_l:bottom,club_tip_l:bottom", p -> {
            boolean cup = p.fx != p.fw / 2 && p.fy % 3 != 2;
            return cup ? PALE.at(p.fy % 3 == 0 ? 0.95 : 0.6) : PALE.at(0.08);
        });
        t.fill("tent_1_l,tent_2_l", p -> PALE.at(p.tone() - 0.02 + spots(p)));
        t.fill("arm_1_l:left+right,fore_1_l:left+right", p -> p.fy == 2 && p.fx % 6 == 2 ? LIGHT : p.fy == 2 && (p.fx % 6 == 1 || p.fx % 6 == 3) ? LIGHT_EDGE : Tex.KEEP);
        t.light("arm_1_l:left+right,fore_1_l:left+right", p -> p.fy == 2 && p.fx % 6 == 2 ? LIGHT : p.fy == 2 && (p.fx % 6 == 1 || p.fx % 6 == 3) ? LIGHT_EDGE : 0);
    }

    /** Great gold eyes with a wide flat pupil, under heavy lids. */
    private static void eyes(Tex t) {
        t.pens("k", "#0E090F", "r", "#3A1A28", "g", "#B98432/#6E4A1C", "G", "#E8C46A/#C79A45", "h", "#F8E6A4/#F8E6A4");
        t.fill("eye_l", p -> GOLD.at(0.15 + 0.2 * p.tone()));
        t.stamp("eye_l", Face.LEFT, 0, 0, "rrgggrr", "rgGGhGr", "gGGGGhg", "gkkkkkg", "gGkkkGg", "rgGGGgr", "rrgggrr");
        t.stamp("eye_l", Face.FRONT, 0, 0, "rrr", "rGg", "rGG", "rkk", "rGG", "rgG", "rrr");
        t.fill("lid_l", p -> SKIN.at(p.tone() + 0.02 + (p.fy == p.fh - 1 && p.side() ? -0.25 : 0)));
        t.fill("brow", p -> SKIN.at(p.tone() + 0.02 + 0.12 * Pattern.patches(p.x, p.y, p.z, 3, 61)));
    }
}