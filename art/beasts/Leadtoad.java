package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Warty toad the colour of old lead, with a sour mouth. The violet light lies under its plates, so it shows only while they are open. */
public final class Leadtoad implements Creature {
    private static final Ramp LEAD = Ramp.of("#30313C", "#3D3F4C", "#4A4C5A", "#646778", "#7C7F92", "#989BAC");
    private static final Ramp PLATE = Ramp.of("#3A3B47", "#525463", "#6C6F81", "#888B9D", "#A9ACBA", "#C6C8D2");
    private static final Ramp BELLY = Ramp.of("#7C6A58", "#9C8872", "#B8A48C", "#CDBBA3");
    private static final Ramp TONGUE = Ramp.of("#7E3B46", "#A6525C", "#C46F74", "#DB9390");

    @Override public String id() { return "leadtoad"; }

    @Override public List<Look> looks() { return List.of(new Look("leadtoad", "leadtoad", "leadtoad_glow", 1)); }

    @Override public void scar(Tex t) { t.scar("torso", 1, 0, "#D9C9C4"); }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("*", p -> LEAD.at(p.tone() + 0.12 + (p.up < -0.5 ? 0 : wart(p.u, p.v))));
        // Pale and mottled underneath, with a ragged border.
        t.fill("torso,rump,throat,jaw", p -> p.up < -0.5 || p.box.name.equals("throat") || p.side() && p.fy >= p.fh - 1 - (Pattern.hash(p.fx / 2, 1, 9) > 0.5 ? 1 : 0)
            ? BELLY.at(p.tone() + 0.25 + 0.12 * Pattern.patches(p.x, p.y, p.z, 2.4, 6)) : Tex.KEEP);
        plates(t);
        face(t);
        t.fill("hand_l,foot_l", p -> p.face == Face.FRONT || p.box.name.equals("foot_l") && p.face == Face.BACK ? LEAD.at(p.fx % 2 == 0 ? 0.75 : 0.05)
            : p.up > 0.5 && p.fx % 2 == 1 && p.back < 2 ? LEAD.step(0) : LEAD.at(p.tone() + 0.05));
        t.fill("tongue,tongue_tip", p -> TONGUE.at(p.tone() + 0.2 + (p.fx == p.fw / 2 ? 0.12 : 0)));
    }

    /** Round bumps two pixels wide, light on the upper left and dark below, scattered so that none touch. */
    private static double wart(int u, int v) {
        int col = Math.floorDiv(u, 4), row = Math.floorDiv(v + (col & 1) * 2, 4), x = Math.floorMod(u, 4), y = Math.floorMod(v + (col & 1) * 2, 4);
        if (Pattern.hash(col, row, 3) > 0.45 || x > 2 || y > 2 || x == 2 && y == 0) return 0;
        return x == 0 && y == 0 ? 0.26 : x < 2 && y < 2 ? 0.12 : -0.12;
    }

    /** Cast plates with a worn rim and a dent or two. Below them and on their inside is the light. */
    private static void plates(Tex t) {
        t.fill("plate_*", p -> {
            boolean rim = p.fy == 0;
            boolean dent = Pattern.hash(p.u, p.v, 5) > 0.85;
            return PLATE.at(p.tone() + (rim ? 0.12 : dent ? -0.2 : -0.08));
        });
        t.pens("a", "#8F78C9/#8E74D6", "b", "#CDB8FF/#CDB8FF", "c", "#EFE6FF/#F2EAFF");
        t.stamp("core", Face.TOP, 0, 0, "abccba", "bccccb", "abccba", "bccccb", "bccccb", "abccba", "bccccb", "abccba");
        t.light("plate_*:bottom", p -> Ramp.hex(p.fx == 0 || p.fx == p.fw - 1 ? "#8E74D6" : "#CDB8FF"));
        t.fill("plate_*:bottom", p -> Ramp.hex("#8F78C9"));
    }

    /** A mouth that turns down at the corners, small nostrils, and amber eyes under heavy lids, each with one lying pupil around its corner. */
    private static void face(Tex t) {
        t.pens("k", "#16161C", "e", "#F2A93B/#F2A93B", "f", "#C97F24/#C97F24", "n", "#23242C");
        t.fill("head:sides,lip:sides", p -> p.fy == p.fh - 1 && p.face != Face.BACK ? Ramp.hex("#1E1E26") : Tex.KEEP);
        t.fill("jaw:front+left+right", p -> p.fy == 0 ? LEAD.at(0.62 + (p.fx % 3 == 1 ? 0.12 : 0)) : Tex.KEEP);
        t.stamp("jaw", Face.FRONT, 0, 0, "k........k");
        t.stamp("lip", Face.FRONT, 0, 0, "..n..n..");
        t.stamp("eye_l", Face.FRONT, 0, 0, "eee", "ekk", "fff");
        t.flanks("eye_l", 0, 0, "ee.", "kk.", "ff.");
        t.fill("lid_l", p -> LEAD.at(p.tone() + 0.05));
    }
}
