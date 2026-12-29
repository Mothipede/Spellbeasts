package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * The colours that say "don't". Skin A is ember red with black blots and dark blue legs, skin B is black with bands of
 * sulphur yellow; there are real dart frogs of both kinds. Only the eyes and the poison shine: in the throat, and in the glands
 * on its shoulders. A rare one is darker, and its own bones stand on its back, each in a collar of horn.
 */
public final class Dartfrog implements Creature {
    private static final Ramp BLACK = Ramp.of("#0B0A10", "#15131C", "#221F2C", "#35313F");
    private static final Ramp HORN = Ramp.of("#1E1917", "#3A302A", "#5C4C3E", "#7E6B56");
    private static final Ramp BONE = Ramp.of("#6E5C48", "#A08C6C", "#D2C198", "#F1E7C8");
    private static final Ramp VENOM = Ramp.of("#4B5E12", "#7C9A1C", "#B4DC30", "#E6FF7A");
    private static final Ramp TONGUE = Ramp.of("#8E2C48", "#C9506C", "#EE8494");

    /**
     * The colours of one skin.
     *
     * @param back  the bright one, on top
     * @param legs  legs and belly
     * @param black from this strength of the pattern on, 0 to 1, the back is black: less means more black
     */
    private record Skin(Ramp back, Ramp legs, double black) { }

    private static final Ramp BLUE = Ramp.of("#0F1222", "#19203A", "#263258", "#39497C", "#5A6FA6");
    private static final Ramp SLATE = Ramp.of("#0C0D10", "#16181D", "#24272E", "#383D45", "#59616A");
    private static final Skin EMBER = new Skin(Ramp.of("#5C1410", "#8E2415", "#C23A1A", "#E2592A", "#F58A4B"), BLUE, 0.63);
    private static final Skin EMBER_RARE = new Skin(Ramp.of("#2E0B0E", "#551216", "#7E1D1C", "#A33226", "#C4533A"), BLUE, 0.58);
    private static final Skin SULPHUR = new Skin(Ramp.of("#6B4A08", "#A3760F", "#D9A81A", "#F2CB38", "#FBE679"), SLATE, 0.5);
    private static final Skin SULPHUR_RARE = new Skin(Ramp.of("#3A3210", "#5F5318", "#867622", "#AD9A34", "#CDBD5C"), SLATE, 0.46);

    @Override public String id() { return "dart_frog"; }

    @Override public List<Look> looks() {
        return List.of(new Look("usual", "dart_frog", "dart_frog_glow", 1), new Look("swollen", "dart_frog", "dart_frog_swollen_glow", 1),
            new Look("rare", "dart_frog_rare", "dart_frog_bones_glow", 1), new Look("rare swollen", "dart_frog_rare", "dart_frog_bones_swollen_glow", 1),
            new Look("B", "dart_frog_b", "dart_frog_b_glow", 1), new Look("B swollen", "dart_frog_b", "dart_frog_b_swollen_glow", 1),
            new Look("B rare", "dart_frog_rare_b", "dart_frog_bones_b_glow", 1),
            new Look("B rare swollen", "dart_frog_rare_b", "dart_frog_bones_b_swollen_glow", 1));
    }

    @Override public List<String> hidden(Look look) { return look.name().contains("rare") ? List.of() : List.of("bone_*", "rib_*", "claw_*"); }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().contains("rare");
        Skin skin = look.name().startsWith("B") ? rare ? SULPHUR_RARE : SULPHUR : rare ? EMBER_RARE : EMBER;
        t.fill("torso,hips,hump,flank_l,skull,snout,nose,jaw,chin", p -> back(p, skin, rare));
        t.fill("arm_l,fore_l,palm_l,thigh_l,shank_l,foot_l", p -> limb(p, skin));
        t.fill("finger_*,toe_*", p -> skin.legs.at(p.up > 0.5 && p.back == 0 ? 0.95 : p.tone() - 0.1));
        t.fill("bone_*,rib_1,rib_2,claw_*", p -> BONE.at(p.tone() + 0.25 + (p.side() && p.fy >= p.fh - 2 && !p.box.name.startsWith("claw") ? -0.55 : 0)));
        t.fill("tongue,tongue_tip", p -> TONGUE.at(p.tone() + (p.box.name.equals("tongue_tip") ? 0.3 : 0.1)));
        // The same thorn that then flies, see DartfrogDart.
        t.fill("loaded", p -> Ramp.hex(p.back < 2 ? "#F2FF9A" : p.back < 4 ? "#C6F03C" : "#B49C72"));
        t.light("loaded", p -> p.back < 4 ? Ramp.hex(p.back < 2 ? "#F2FF9A" : "#B4E02C") : 0);
        face(t);
        poison(t, look.name().endsWith("swollen"));
    }

    /** Bright above with a wet shine, dark below, and blots of black that carry on round the corners. */
    private static int back(Tex.Px p, Skin skin, boolean rare) {
        if (p.up < -0.5) return skin.legs.at(p.tone() + 0.05);
        double blot = Pattern.field(p.x / 3.4 + 40, p.y / 3.4, p.z / 3.4 + 9, 31);
        boolean low = p.side() && p.box.name.matches("torso|hips|flank_l|jaw|chin") && p.fy >= p.fh - 1 - (Pattern.hash(p.fx / 2, 4, 2) > 0.5 ? 1 : 0);
        if (low) return skin.legs.at(p.tone());
        if (rare && horny(p)) return HORN.at(p.tone() + 0.3 * Pattern.hash(p.fx, p.fy, 5));
        if (blot > skin.black) return BLACK.at(p.tone() + (blot < skin.black + 0.03 ? 0.3 : 0));
        return skin.back.at(p.tone() + 0.06 + (blot < 0.34 ? 0.2 : 0) + (p.up > 0.5 && Pattern.hash(p.fx, p.fy, 8) > 0.93 ? 0.3 : 0));
    }

    /** Hard skin has grown where the bones stand. */
    private static boolean horny(Tex.Px p) {
        boolean ridge = p.box.name.equals("hump") && p.up > 0.5 && Math.abs(p.x) < 1.6 + Pattern.hash(p.fy, 3, 5);
        boolean side = p.box.name.equals("flank_l") && p.fy < 2 && Math.floorMod(p.back, 3) < 2;
        return ridge || side;
    }

    /** Dark with paler drops, lighter where the muscle bulges, and the colour of the back running down onto the thighs. */
    private static int limb(Tex.Px p, Skin skin) {
        if (p.box.name.equals("thigh_l") && p.up > 0.5 && p.back > 6 + Pattern.hash(p.fx, 1, 6) * 3) return skin.back.at(p.tone());
        double drop = Pattern.field(p.x / 1.9 + 11, p.y / 1.9, p.z / 1.9, 17);
        boolean muscle = p.box.name.matches("thigh_l|shank_l|fore_l") && p.side() && p.fy > 0 && p.fy < p.fh / 2 && p.fx > 0 && p.fx < p.fw - 1;
        return skin.legs.at(p.tone() + 0.04 + (muscle ? 0.12 : 0) + (drop > 0.64 ? 0.4 : drop < 0.34 ? -0.2 : 0));
    }

    /** A hard mouth line down at the corners, and slit pupils under heavy brows. */
    private static void face(Tex t) {
        t.fill("skull:sides,snout:sides", p -> p.fy == p.fh - 1 && p.face != Face.BACK ? BLACK.at(0) : Tex.KEEP);
        t.fill("brow_l", p -> BLACK.at(p.tone() + 0.1));
        t.pens("n", "#0B0A10", "k", "#07070A", "e", "#E8F45A/#E8F45A", "d", "#A8BC22/#A8BC22");
        // Small, on top and far apart: in front they would look like those of a pig.
        t.stamp("snout", Face.TOP, 0, 0, ".........", "n.......n");
        t.fill("nose:sides", p -> p.fy == p.fh - 1 ? BLACK.at(0) : Tex.KEEP);
        t.fill("eye_l", p -> BLACK.at(p.tone()));
        t.stamp("eye_l", Face.FRONT, 0, 0, "kkk", "eke", "dkd");
        t.flanks("eye_l", 0, 0, "kkk", "eke", "dkd");
    }

    /** Skin so thin that the poison shows through it, the more the fuller it is: the throat, and warts on the glands. */
    private static void poison(Tex t, boolean swollen) {
        t.fill("throat", p -> VENOM.at(p.tone() * 0.6 + (swollen ? 0.5 : 0.1) + (vein(p) ? -0.35 : 0)));
        t.light("throat", p -> vein(p) ? swollen ? Ramp.hex("#5C7A14") : 0 : swollen ? VENOM.at(0.75 + 0.3 * (p.fy % 2)) : p.fy > 0 ? Ramp.hex("#4B5E12") : 0);
        t.fill("gland_l", p -> wart(p) ? VENOM.at(p.tone()) : BLACK.at(p.tone() + 0.3));
        t.light("gland_l", p -> wart(p) ? Ramp.hex("#4B5E12") : 0);
    }

    private static boolean vein(Tex.Px p) {
        double v = Pattern.field(p.x / 1.7 + 3, p.y / 1.7, p.z / 1.7, 23);
        return v > 0.47 && v < 0.55;
    }

    private static boolean wart(Tex.Px p) {
        return p.up > -0.5 && Pattern.hash(p.fx, p.fy, 41) > 0.5;
    }
}
