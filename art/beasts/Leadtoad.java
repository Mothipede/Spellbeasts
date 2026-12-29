package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Warty toad the colour of old lead, with a sour mouth. The violet light lies under its plates, so it shows only while they are open.
 * A rare one is black slag with molten metal in every crack, so it shows all the time.
 */
public final class Leadtoad implements Creature {
    private static final Ramp LEAD = Ramp.of("#30313C", "#3D3F4C", "#4A4C5A", "#646778", "#7C7F92", "#989BAC");
    private static final Ramp PLATE = Ramp.of("#3A3B47", "#525463", "#6C6F81", "#888B9D", "#A9ACBA", "#C6C8D2");
    private static final Ramp BELLY = Ramp.of("#7C6A58", "#9C8872", "#B8A48C", "#CDBBA3");
    private static final Ramp TONGUE = Ramp.of("#7E3B46", "#A6525C", "#C46F74", "#DB9390");

    @Override public String id() { return "leadtoad"; }

    private static final Ramp SLAG = Ramp.of("#121114", "#1C1A1E", "#29262B", "#3A363C", "#524C52", "#6E666B");
    private static final Ramp CRUST = Ramp.of("#1A181C", "#2A272C", "#3E3A40", "#575157", "#746D72", "#948C8F");
    private static final Ramp SCALD = Ramp.of("#3A1F1A", "#56302A", "#74463A", "#93604E");
    private static final Ramp IRON = Ramp.of("#3A2A22", "#5A4234", "#7C6552", "#9C8B7A", "#BDB2A4");
    private static final Ramp MELT = Ramp.of("#8E1F0A", "#D4430F", "#FF7A1F", "#FFB347", "#FFE9A8");
    /** Everything that only a rare one carries. */
    private static final List<String> SLUDGE = List.of("mace_*", "collar", "chain_*", "spike_*", "horn_*", "snag", "tusk_*", "tooth_*");

    @Override public List<Look> looks() {
        return List.of(new Look("leadtoad", "leadtoad", "leadtoad_glow", 1), new Look("rare", "leadtoad_rare", "leadtoad_rare_glow", 1));
    }

    @Override public List<String> hidden(Look look) { return look.name().equals("rare") ? List.of() : SLUDGE; }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().equals("rare");
        Ramp lead = rare ? SLAG : LEAD, belly = rare ? SCALD : BELLY;
        t.fill("*", p -> lead.at(p.tone() + 0.12 + (p.up < -0.5 ? 0 : wart(p.u, p.v))));
        // Pale and mottled underneath, with a ragged border.
        t.fill("torso,rump,throat,jaw", p -> p.up < -0.5 || p.box.name.equals("throat") || p.side() && p.fy >= p.fh - 1 - (Pattern.hash(p.fx / 2, 1, 9) > 0.5 ? 1 : 0)
            ? belly.at(p.tone() + 0.25 + 0.12 * Pattern.patches(p.x, p.y, p.z, 2.4, 6)) : Tex.KEEP);
        plates(t, rare ? CRUST : PLATE);
        face(t, lead);
        t.fill("hand_l,foot_l", p -> p.face == Face.FRONT || p.box.name.equals("foot_l") && p.face == Face.BACK ? lead.at(p.fx % 2 == 0 ? 0.75 : 0.05)
            : p.up > 0.5 && p.fx % 2 == 1 && p.back < 2 ? lead.step(0) : lead.at(p.tone() + 0.05));
        t.fill("tongue,tongue_tip", p -> TONGUE.at(p.tone() + 0.2 + (p.fx == p.fw / 2 ? 0.12 : 0)));
        carried(t);
        if (rare) {
            melt(t);
        }
    }

    /** The mace and the chain are old iron, the spikes torn lead. */
    private static void carried(Tex t) {
        t.fill("mace_*,collar,chain_*", p -> IRON.at(p.tone() + 0.4 * (Pattern.hash(p.u, p.v, 13) - 0.5)));
        t.fill("mace_shaft", p -> IRON.at(0.15 + 0.25 * p.tone() + (p.fy % 3 == 0 ? 0.15 : 0)));
        t.fill("collar:sides", p -> p.fx % 3 == 2 ? IRON.step(0) : Tex.KEEP);
        t.fill("spike_*,horn_*,snag", p -> CRUST.at(p.side() ? 0.95 - 0.7 * p.fy / p.fh : p.up > 0.5 ? 1 : 0.1));
        t.fill("tusk_l,tooth_l", p -> CRUST.at(0.95 - 0.3 * (p.side() ? (double) p.fy / p.fh : 0)));
    }

    /** How far a pixel is from the middle of the nearest crack: thin lines that carry on round the corners. */
    private static double crackAt(Tex.Px p) {
        return Math.abs(Pattern.field(p.x / 2.6, p.y / 2.6, p.z / 2.6, 21) - 0.5);
    }

    /** Cracks full of molten metal, hottest under the plates. The eyes are two holes into the same fire. */
    private static void melt(Tex t) {
        t.light("plate_*:sides+top,torso:sides+back,rump:sides+top,head:sides+top,thigh_l", p -> {
            double crack = crackAt(p);
            return crack < 0.02 ? MELT.at(0.7) : crack < 0.045 ? MELT.at(0.25) : 0;
        });
        t.fill("plate_*:sides+top,torso:sides+back,rump:sides+top,head:sides+top,thigh_l", p -> {
            double crack = crackAt(p);
            return crack < 0.02 ? MELT.at(0.7) : crack < 0.045 ? MELT.at(0.25) : Tex.KEEP;
        });
        t.fill("core:top", p -> MELT.at(0.5 + 0.5 * Pattern.hash(p.fx, p.fy, 2)));
        t.light("core:top", p -> MELT.at(0.5 + 0.5 * Pattern.hash(p.fx, p.fy, 2)));
        t.fill("plate_*:bottom", p -> MELT.at(0.4));
        t.light("plate_*:bottom", p -> MELT.at(p.fx == 0 || p.fx == p.fw - 1 ? 0.3 : 0.6));
        t.fill("throat", p -> MELT.at(0.1 + 0.25 * p.tone()));
        t.light("throat", p -> MELT.at(0.15 * p.tone()));
        t.pens("e", "#FFE9A8/#FFE9A8", "f", "#FF7A1F/#FF7A1F", "k", "#16161C");
        t.light("eye_l", p -> 0);
        t.stamp("eye_l", Face.FRONT, 0, 0, "eee", "ekk", "fff");
        t.flanks("eye_l", 0, 0, "ee.", "kk.", "ff.");
        t.light("spike_low,spike_a,spike_b", p -> p.side() && p.fy == p.fh - 1 ? MELT.at(0.4) : 0);
    }

    /** Round bumps two pixels wide, light on the upper left and dark below, scattered so that none touch. */
    private static double wart(int u, int v) {
        int col = Math.floorDiv(u, 4), row = Math.floorDiv(v + (col & 1) * 2, 4), x = Math.floorMod(u, 4), y = Math.floorMod(v + (col & 1) * 2, 4);
        if (Pattern.hash(col, row, 3) > 0.45 || x > 2 || y > 2 || x == 2 && y == 0) return 0;
        return x == 0 && y == 0 ? 0.26 : x < 2 && y < 2 ? 0.12 : -0.12;
    }

    /** Cast plates with a worn rim and a dent or two. Below them and on their inside is the light. */
    private static void plates(Tex t, Ramp plate) {
        t.fill("plate_*", p -> {
            boolean rim = p.fy == 0;
            boolean dent = Pattern.hash(p.u, p.v, 5) > 0.85;
            return plate.at(p.tone() + (rim ? 0.12 : dent ? -0.2 : -0.08));
        });
        t.pens("a", "#8F78C9/#8E74D6", "b", "#CDB8FF/#CDB8FF", "c", "#EFE6FF/#F2EAFF");
        t.stamp("core", Face.TOP, 0, 0, "abccba", "bccccb", "abccba", "bccccb", "bccccb", "abccba", "bccccb", "abccba");
        t.light("plate_*:bottom", p -> Ramp.hex(p.fx == 0 || p.fx == p.fw - 1 ? "#8E74D6" : "#CDB8FF"));
        t.fill("plate_*:bottom", p -> Ramp.hex("#8F78C9"));
    }

    /** A mouth that turns down at the corners, small nostrils, and amber eyes under heavy lids, each with one lying pupil around its corner. */
    private static void face(Tex t, Ramp lead) {
        t.pens("k", "#16161C", "e", "#F2A93B/#F2A93B", "f", "#C97F24/#C97F24", "n", "#23242C");
        t.fill("head:sides,lip:sides", p -> p.fy == p.fh - 1 && p.face != Face.BACK ? Ramp.hex("#1E1E26") : Tex.KEEP);
        t.fill("jaw:front+left+right", p -> p.fy == 0 ? lead.at(0.62 + (p.fx % 3 == 1 ? 0.12 : 0)) : Tex.KEEP);
        t.stamp("jaw", Face.FRONT, 0, 0, "k........k");
        t.stamp("lip", Face.FRONT, 0, 0, "..n..n..");
        t.stamp("eye_l", Face.FRONT, 0, 0, "eee", "ekk", "fff");
        t.flanks("eye_l", 0, 0, "ee.", "kk.", "ff.");
        t.fill("lid_l", p -> lead.at(p.tone() + 0.05));
    }
}
