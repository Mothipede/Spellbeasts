package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Ember-red back with black blots, legs of dark blue: the colours that say "don't". Only its eyes and the poison in its throat
 * shine. In a rare one the skin has gone dark and torn, and its own bones stick out of it.
 */
public final class Dartfrog implements Creature {
    private static final Ramp RED = Ramp.of("#5C1410", "#8E2415", "#C23A1A", "#E2592A", "#F58A4B");
    private static final Ramp DEAD_RED = Ramp.of("#2E0B0E", "#551216", "#7E1D1C", "#A33226", "#C4533A");
    private static final Ramp BLUE = Ramp.of("#0F1222", "#19203A", "#263258", "#39497C", "#5A6FA6");
    private static final Ramp BLACK = Ramp.of("#0B0A10", "#15131C", "#221F2C", "#35313F");
    private static final Ramp FLESH = Ramp.of("#4A0D12", "#7E1A1E", "#B0383A");
    private static final Ramp BONE = Ramp.of("#6E5C48", "#A08C6C", "#D2C198", "#F1E7C8");
    private static final Ramp VENOM = Ramp.of("#4B5E12", "#7C9A1C", "#B4DC30", "#E6FF7A");
    private static final Ramp TONGUE = Ramp.of("#6E2038", "#A03A55", "#CB6277");

    @Override public String id() { return "dart_frog"; }

    @Override public List<Look> looks() {
        return List.of(new Look("usual", "dart_frog", "dart_frog_glow", 1), new Look("swollen", "dart_frog", "dart_frog_swollen_glow", 1),
            new Look("rare", "dart_frog_rare", "dart_frog_bones_glow", 1), new Look("rare swollen", "dart_frog_rare", "dart_frog_bones_swollen_glow", 1));
    }

    @Override public List<String> hidden(Look look) { return look.name().startsWith("rare") ? List.of() : List.of("bone_*", "rib_*", "fang_*", "claw_*"); }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().startsWith("rare");
        Ramp back = rare ? DEAD_RED : RED;
        t.fill("torso,hips,hump,flank_l,skull,snout,nose,brow_l,jaw,chin", p -> skin(p, back, rare));
        t.fill("arm_l,fore_l,palm_l,thigh_l,shank_l,foot_l", p -> limb(p, back));
        t.fill("finger_*,toe_*", p -> p.up > 0.5 && p.back == 0 ? BLUE.at(0.95) : BLUE.at(p.tone() - 0.1));
        t.fill("bone_*,rib_1,rib_2,fang_1,claw_*", p -> BONE.at(p.tone() + 0.25 + (p.side() && p.fy >= p.fh - 2 && !p.box.name.startsWith("claw") ? -0.55 : 0)));
        t.fill("tongue,tongue_tip", p -> TONGUE.at(p.tone() + 0.15));
        face(t, rare);
        throat(t, look.name().endsWith("swollen"));
    }

    /** Red above with a wet shine, black below, and blots of black that carry on round the corners. */
    private static int skin(Tex.Px p, Ramp back, boolean rare) {
        if (p.up < -0.5) return BLUE.at(p.tone() + 0.05);
        double blot = Pattern.field(p.x / 3.4 + 40, p.y / 3.4, p.z / 3.4 + 9, 31);
        boolean low = p.side() && p.box.name.matches("torso|hips|flank_l|jaw|chin") && p.fy >= p.fh - 1 - (Pattern.hash(p.fx / 2, 4, 2) > 0.5 ? 1 : 0);
        if (low) return BLUE.at(p.tone());
        if (rare && torn(p)) return FLESH.at(p.tone() + 0.2);
        if (blot > 0.63) return BLACK.at(p.tone() + (blot < 0.66 ? 0.3 : 0));
        return back.at(p.tone() + 0.06 + (blot < 0.34 ? 0.2 : 0) + (p.up > 0.5 && Pattern.hash(p.fx, p.fy, 8) > 0.93 ? 0.3 : 0));
    }

    /** Raw flesh around the places where the bones come through. */
    private static boolean torn(Tex.Px p) {
        boolean ridge = p.box.name.matches("hump|torso|hips") && p.up > 0.5 && Math.abs(p.x) < 1.6 + Pattern.hash(p.fy, 3, 5);
        boolean side = p.box.name.equals("flank_l") && p.fy < 2 && Math.floorMod(p.back, 3) < 2;
        return ridge || side;
    }

    /** Dark blue with paler drops, and the red of the back running down onto the thighs. */
    private static int limb(Tex.Px p, Ramp back) {
        if (p.box.name.equals("thigh_l") && p.up > 0.5 && p.back > 6 + Pattern.hash(p.fx, 1, 6) * 3) return back.at(p.tone());
        double drop = Pattern.field(p.x / 1.9 + 11, p.y / 1.9, p.z / 1.9, 17);
        return BLUE.at(p.tone() + 0.04 + (drop > 0.64 ? 0.4 : drop < 0.34 ? -0.2 : 0));
    }

    /** A hard mouth line down at the corners, slit pupils under heavy brows. The eyes of a rare one have gone pale. */
    private static void face(Tex t, boolean rare) {
        t.fill("skull:sides,snout:sides", p -> p.fy == p.fh - 1 && p.face != Face.BACK ? BLACK.at(0) : Tex.KEEP);
        t.fill("brow_l", p -> BLACK.at(p.tone() + 0.1));
        t.pens("n", "#0B0A10", "k", "#07070A",
            "e", rare ? "#F6F0DC/#F6F0DC" : "#E8F45A/#E8F45A", "d", rare ? "#B9AE96/#B9AE96" : "#A8BC22/#A8BC22");
        // Small, on top and far apart: in front they would look like those of a pig.
        t.stamp("snout", Face.TOP, 0, 0, ".......", "n.....n");
        t.fill("nose:sides", p -> p.fy == p.fh - 1 ? BLACK.at(0) : Tex.KEEP);
        t.fill("eye_l", p -> BLACK.at(p.tone()));
        t.stamp("eye_l", Face.FRONT, 0, 0, "kkk", "eke", "dkd");
        t.flanks("eye_l", 0, 0, "kkk", "eke", "dkd");
    }

    /** Skin so thin that the poison shows through it, the more the fuller it is. */
    private static void throat(Tex t, boolean swollen) {
        t.fill("throat", p -> VENOM.at(p.tone() * 0.6 + (swollen ? 0.5 : 0.1) + (vein(p) ? -0.35 : 0)));
        t.light("throat", p -> vein(p) ? swollen ? Ramp.hex("#5C7A14") : 0 : swollen ? VENOM.at(0.75 + 0.3 * (p.fy % 2)) : p.fy > 0 ? Ramp.hex("#4B5E12") : 0);
    }

    private static boolean vein(Tex.Px p) {
        double v = Pattern.field(p.x / 1.7 + 3, p.y / 1.7, p.z / 1.7, 23);
        return v > 0.47 && v < 0.55;
    }
}
