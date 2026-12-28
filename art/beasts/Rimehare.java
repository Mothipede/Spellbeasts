package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Snow hare with a grey-blue saddle and dark eyes. Its ear tips and the frost on its back glow. */
public final class Rimehare implements Creature {
    private static final Ramp FUR = Ramp.of("#7C97AF", "#A2BACD", "#CBDCE8", "#E8F1F6", "#FCFEFF");
    private static final Ramp ICE = Ramp.of("#5F9DBB", "#83C2DA", "#A9DDF0", "#D3F1FA", "#F4FDFF");

    @Override public String id() { return "rimehare"; }

    @Override public List<Look> looks() { return List.of(new Look("rimehare", "rimehare", "rimehare_glow", 1)); }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("*", p -> p.box.plane() ? 0 : FUR.at(p.tone() + 0.22 - saddle(p) + 0.2 * Pattern.coat(p, 0.6, 21)));
        t.fringe("bib:left", FUR, true, 0.85);
        t.fringe("cheek_l:left", FUR, false, 0.8);
        t.fill("hand_l,foot_l", p -> FUR.at(p.tone() + 0.3 - (p.face == Face.FRONT && p.fx == 0 ? 0.5 : 0)));
        ears(t);
        face(t);
        t.fill("ice_*", Rimehare::ice);
        t.light("ice_*", Rimehare::ice);
    }

    /** How much darker the coat is here: a saddle over the back that runs down the haunches and the brow. */
    private static double saddle(Tex.Px p) {
        String box = p.box.name;
        if (box.equals("head")) return p.up > 0.5 ? 0.24 : 0;
        if (box.startsWith("ear") || box.equals("scut") || box.equals("muzzle")) return 0;
        double edge = 9 + 1.8 * Pattern.patches(p.x, p.y, p.z, 2.6, 22);
        return p.y > edge ? 0.4 : 0;
    }

    /** Pink-grey inside, and tips that look dipped in ice. */
    private static void ears(Tex t) {
        t.fill("ear_l:front,ear_tip_l:front", p -> p.fx == 0 ? Tex.KEEP : Ramp.hex(p.fy % 3 == 0 ? "#B79FA8" : "#C7B2B8"));
        t.fill("ear_tip_l", p -> !tip(p) ? Tex.KEEP : ICE.at(p.tone() + 0.1));
        t.light("ear_tip_l", p -> !tip(p) ? 0 : ICE.at(p.up > 0.5 || p.fy == 0 ? 0.75 : 0.45));
    }

    /** The upper end of an ear, with a ragged border. */
    private static boolean tip(Tex.Px p) { return p.up > 0.5 || p.side() && p.fy < 2 + (p.fx + (p.face == Face.LEFT ? 1 : 0)) % 2; }

    /** Big dark eyes that wrap round to the front, and a grey nose with a shadow under it. */
    private static void face(Tex t) {
        t.pens("k", "#16283A", "e", "#2A4F6E", "n", "#5B6B78", "l", "#93A6B5");
        t.flanks("head", 0, 1, "ek", "kk");
        t.stamp("head", Face.FRONT, 0, 1, "k....k", "k....k");
        t.stamp("nose", Face.FRONT, 0, 0, "n");
        t.stamp("muzzle", Face.FRONT, 0, 1, ".ll.");
        t.fill("nose:left+right+top", p -> Ramp.hex("#74848F"));
    }

    /** Clear at the tip, deeper blue at the foot, with one bright edge. */
    private static int ice(Tex.Px p) {
        return ICE.at(p.up > 0.5 ? 1 : 0.85 - 0.75 * p.fy / Math.max(1, p.fh) + (p.fx == 0 ? 0.12 : 0));
    }
}
