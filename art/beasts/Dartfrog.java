package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Rare;
import kit.Tex;

/**
 * The colours that say "don't". Skin A is ember red with black blots and dark blue legs, skin B is black with bands of
 * sulphur yellow; there are real dart frogs of both kinds. Only the eyes and the poison shine: in the throat, and in the glands
 * on its shoulders. A rare one is darker, and its own bones stand on its back, each in a collar of horn.
 */
public final class Dartfrog implements Creature {
    private static final Ramp BLACK = Ramp.of("#0B0A10", "#15131C", "#221F2C", "#35313F");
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

    private static final Skin EMBER = new Skin(Ramp.blend(6, "#A86A08", "#E0A014", "#FFD23C"), Ramp.blend(6, "#8A5606", "#C98A10", "#F2BC2C"), 2);
    private static final Skin EMBER_RARE = new Skin(Ramp.blend(6, "#08080A", "#141418", "#2C2D34"), Ramp.blend(6, "#08080A", "#141418", "#2C2D34"), 2);
    private static final Skin SULPHUR = new Skin(Ramp.blend(6, "#A86A08", "#E0A014", "#FFD23C"), Ramp.blend(6, "#101014", "#202127", "#3E4048"), 2);
    private static final Skin SULPHUR_RARE = new Skin(Ramp.blend(6, "#2A1504", "#4A2807", "#7A480E"), Ramp.blend(6, "#0C0806", "#1C120A", "#342314"), 2);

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
        boolean swollen = look.name().endsWith("swollen");
        poison(t, swollen);
        // At rest the throat is only skin.
        if (!swollen) {
            t.fill("throat", p -> skin.back.at(p.tone() - 0.05));
            t.light("throat", p -> 0);
        }
        t.fill("gland_l", p -> skin.back.at(p.tone() + 0.1));
        if (rare) stripes(t, swollen);
    }

    /** Two clean lines from the nose over the eyes to the hips, as striped dart frogs have them: they shine. */
    private static void stripes(Tex t, boolean swollen) {
        int light = Ramp.hex(swollen ? "#FFE066" : "#FFC21E");
        Tex.Paint stripe = p -> p.up > 0.5 && Math.abs(Math.abs(p.x) - 3.5) < 1 || p.side() && p.face != Face.FRONT && p.face != Face.BACK && p.fy == 1 ? light : Tex.KEEP;
        t.fill("torso,hips,skull,snout,flank_l,thigh_l,shank_l", stripe);
        t.light("torso,hips,skull,snout,flank_l,thigh_l,shank_l", stripe);
    }

    /** Bright above with a wet shine, dark below, and blots of black that carry on round the corners. */
    private static int back(Tex.Px p, Skin skin, boolean rare) {
        if (p.up < -0.5) return skin.legs.at(p.tone() + 0.05);
        double blot = Pattern.field(p.x / 3.4 + 40, p.y / 3.4, p.z / 3.4 + 9, 31);
        boolean low = p.side() && p.box.name.matches("torso|hips|flank_l|jaw|chin") && p.fy >= p.fh - 1 - (Pattern.hash(p.fx / 2, 4, 2) > 0.5 ? 1 : 0);
        if (low) return skin.legs.at(p.tone());
        if (blot > skin.black) return BLACK.at(p.tone() + (blot < skin.black + 0.03 ? 0.3 : 0));
        return skin.back.at(p.tone() + 0.06 + (blot < 0.34 ? 0.2 : 0) + (p.up > 0.5 && Pattern.hash(p.fx, p.fy, 8) > 0.93 ? 0.3 : 0));
    }


    /** Dark with paler drops, lighter where the muscle bulges, and the colour of the back running down onto the thighs. */
    private static int limb(Tex.Px p, Skin skin) {
        if (p.box.name.equals("thigh_l") && p.up > 0.5 && p.back > 6 + Pattern.hash(p.fx, 1, 6) * 3) return skin.back.at(p.tone());
        double drop = Pattern.field(p.x / 1.9 + 11, p.y / 1.9, p.z / 1.9, 17);
        boolean muscle = p.box.name.matches("thigh_l|shank_l|fore_l") && p.side() && p.fy > 0 && p.fy < p.fh / 2 && p.fx > 0 && p.fx < p.fw - 1;
        return skin.legs.at(p.tone() + 0.04 + (muscle ? 0.12 : 0) + (drop < 0.34 ? -0.08 : 0));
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
