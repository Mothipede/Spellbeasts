package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** A red deer hind with fawn spots, whose eyes shine green like everything that heals. */
public final class MendingHind implements Creature {
    private static final Ramp COAT = Ramp.of("#6B4E38", "#866549", "#A07C5B", "#B8946F", "#CCAC87", "#DEC4A1");
    private static final Ramp CREAM = Ramp.of("#A28A6B", "#C4AF8E", "#DCCBAB", "#EFE0C2");
    private static final Ramp NAPE = Ramp.of("#3F2A1E", "#543828", "#6B4A33", "#835D40", "#9A7250");

    @Override public String id() { return "mending_hind"; }

    @Override public List<Look> looks() { return List.of(new Look("hind", "mending_hind", "mending_hind_glow", 1)); }

    /** She has no page of her own in the journal. */
    @Override public String head() { return "none"; }

    @Override public void paint(Tex t, Look look, int frame) {
        coat(t);
        face(t);
    }

    /** Warm on the back, pale below, with a cream rump that flashes when she turns away, and dark lower legs. */
    private static void coat(Tex t) {
        t.fill("chest,withers,loin,rump,neck,skull,snout,jaw,ear_l,arm_l,thigh_l,shin_l,shank_l,cannon_l,pastern_l,tail", p -> {
            double tone = p.tone() + 0.05 + (p.box.name.equals("neck") ? 0.4 * p.shade : 0) + 0.012 * (p.y - 18) + 0.12 * Pattern.coat(p, 0.6, 4);
            boolean trunk = p.box.name.equals("chest") || p.box.name.equals("loin") || p.box.name.equals("rump");
            if (trunk && p.up < -0.5) return CREAM.at(tone + 0.2);
            if (trunk && p.down >= p.fh - 1 - p.fx % 3 / 2) tone += 0.24;
            if (p.box.name.equals("thigh_l") && (!p.side() || p.face == Face.FRONT)) tone -= 0.25;
            if (p.box.name.equals("rump") && p.face == Face.BACK && Math.abs(p.x) < 4 && p.down < 8 || p.box.name.equals("tail")) return CREAM.at(tone + (p.face == Face.BACK ? 0.15 : 0.3));
            if (spotted(p)) return CREAM.at(tone + 0.25);
            if (p.y < 12 && p.box.part.name.matches("shin_l|shank_l|hock_l|hoof_l")) tone -= 0.16;
            return COAT.at(tone);
        });
        t.fill("chest:top,withers:top,loin:top,rump:top,nape", p -> Math.abs(p.x) < 1 ? COAT.at(p.tone() - 0.32) : Tex.KEEP);
        t.fill("hoof_l,hoof_back_l", p -> Ramp.hex(p.down == 0 && p.side() ? "#4A3C33" : p.up > 0.5 ? "#3B2F28" : "#2C2320"));
        t.fringe("brisket:left", NAPE, true, 0.6);
        t.fill("nape:left", p -> p.back > (p.fy % 3 == 1 ? 1 : 0) ? 0 : NAPE.at(0.55));
        t.fill("neck:front", p -> CREAM.at(0.75 - 0.03 * p.fy - (p.fx % 5 == 0 ? 0.25 : 0)));
    }

    /** Two staggered rows of spots along her flanks. */
    private static boolean spotted(Tex.Px p) {
        return (p.box.name.equals("chest") || p.box.name.equals("loin") || p.box.name.equals("rump") || p.box.name.equals("thigh_l")) && p.side()
            && p.face != Face.FRONT && (p.fy == 2 && p.fx % 4 == 1 || p.fy == 4 && p.fx % 4 == 3);
    }

    /** Dark muzzle, pale chin and eye ring, and green light in the eyes. */
    private static void face(Tex t) {
        t.pens("k", "#1E1714", "g", "#A9E39A/#8FDE84", "c", "#DCCBAB", "d", "#5C4030", "p", "#C9A48C");
        t.flanks("skull", 0, 0, "", ".cc", "ckg", ".kk", "..c");
        t.flanks("snout", 0, 0, "ddd", "dd", "ddd", "ccccc");
        t.stamp("snout", Face.TOP, 0, 0, ".dd.", ".dd.", "dddd", "dddd", "dddd");
        t.stamp("snout", Face.FRONT, 0, 0, "dddd", "dddd", "cccc", "cccc");
        t.fill("nose", p -> Ramp.hex(p.up > 0.5 ? "#4A3A33" : "#1E1714"));
        t.fill("jaw", p -> CREAM.at(p.tone() + 0.1));
        t.stamp("ear_l", Face.FRONT, 0, 1, ".p.", ".p.", ".p.");
        t.stamp("ear_l", Face.FRONT, 0, 0, "_._");
        t.stamp("ear_l", Face.BACK, 0, 0, "_._");
    }
}
