package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * A killer hare: dirty white with a slate saddle, sunken red eyes, and old blood round the mouth and on its claws. Its eyes, its
 * ear tips and the frost on its back glow. The rare one is black with a bald white face, and its ice is as red as its eyes.
 */
public final class Rimehare implements Creature {
    private static final Ramp FUR = Ramp.of("#56636F", "#7E8D99", "#A9B5BD", "#CDD6DA", "#E9EEEF");
    private static final Ramp BLACK = Ramp.of("#0E0F14", "#191B22", "#262932", "#373B46", "#4D525E");
    private static final Ramp BALD = Ramp.of("#6E6462", "#9C918C", "#C3B9B1", "#DDD5CC", "#F0EAE2");
    private static final Ramp ICE = Ramp.of("#5F9DBB", "#83C2DA", "#A9DDF0", "#D3F1FA", "#F4FDFF");
    private static final Ramp RED_ICE = Ramp.of("#4A070E", "#7A0E17", "#AD1A22", "#D8302E", "#FF6B55");
    private static final Ramp BLOOD = Ramp.of("#3D0A0D", "#641214", "#8C1D1C", "#AB3029");
    private static final Ramp TOOTH = Ramp.of("#7A6A48", "#B39F73", "#DCCB9F", "#F3E8C8");
    private static final Ramp WOOD = Ramp.of("#3B2A1C", "#5A412B", "#7A5B3C", "#94744E");

    /** What is left of the light in the ice while it sleeps. */
    private static final Ramp DIM = Ramp.of("#1C3A48", "#284E5F", "#356274", "#457789");

    @Override public String id() { return "rimehare"; }

    @Override public List<Look> looks() {
        return List.of(new Look("rimehare", "rimehare", "rimehare_glow", 1), new Look("asleep", "rimehare_asleep", "rimehare_asleep_glow", 1),
            new Look("rare", "rimehare_rare", "rimehare_rare_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        return look.name().equals("rare") ? List.of() : List.of("spear*", "shaft_*", "vane_*", "horn_*", "sabre_*");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean asleep = look.name().equals("asleep"), rare = look.name().equals("rare");
        Ramp fur = rare ? BLACK : FUR, ice = rare ? RED_ICE : ICE, light = asleep ? DIM : ice;
        t.fill("*", p -> p.box.plane() ? 0 : fur.at(p.tone() + 0.2 - saddle(p) - ribs(p) + 0.24 * Pattern.coat(p, 0.65, 21)));
        t.fringe("bib:left", fur, true, 0.8);
        t.fringe("beard:left", BLOOD, true, 0.85);
        t.fringe("cheek_l:left", fur, true, 0.75);
        hackles(t, fur);
        ears(t, ice, light);
        face(t, asleep, rare);
        claws(t);
        t.fill("ice_*,horn_*,sabre_l", p -> ice(p, ice));
        t.light("ice_*,horn_*,sabre_l", p -> ice(p, light));
        weapons(t);
    }

    /** How much darker the coat is here: a saddle over the back that runs down the haunches and the brow. */
    private static double saddle(Tex.Px p) {
        String box = p.box.name;
        if (box.startsWith("ear") || box.equals("scut") || box.equals("muzzle") || box.equals("head")) return 0;
        double edge = 10 + 2.4 * Pattern.patches(p.x, p.y, p.z, 2.6, 22);
        return p.y > edge ? 0.42 : 0;
    }

    /** It is starved: the ribs and the bones of the back show through. */
    private static double ribs(Tex.Px p) {
        if (p.face != Face.LEFT && p.face != Face.RIGHT) return 0;
        if (p.box.name.equals("chest")) return p.fy > 2 && p.fy < 8 && p.back > 2 && p.back % 2 == 1 ? 0.3 : 0;
        return p.box.name.equals("waist") ? 0.2 : 0;
    }

    /** A stiff crest between the shoulders, standing up. */
    private static void hackles(Tex t, Ramp fur) {
        t.fill("hackles:left", p -> {
            int spike = Math.floorMod(p.back, 3), top = spike == 1 ? 0 : spike == 2 ? 1 : 2;
            return p.fy < top + (p.back > 6 ? 1 : 0) ? 0 : fur.at(0.05 + 0.12 * (p.fh - p.fy) - (spike == 0 ? 0.1 : 0));
        });
    }

    /** Raw inside, frozen at the tip. One is in rags, and of the other half is missing. */
    private static void ears(Tex t, Ramp ice, Ramp light) {
        t.fill("ear_l:front,ear_r:front,ear_tip_l:front", p -> p.fx == 1 ? Ramp.hex(p.fy % 3 == 0 ? "#5B2A2E" : "#7A3B3D") : Tex.KEEP);
        t.fill("ear_tip_l", p -> p.up > 0.5 || p.side() && p.fy < 2 ? ice.at(p.tone() + 0.1) : Tex.KEEP);
        t.light("ear_tip_l", p -> p.up > 0.5 || p.side() && p.fy < 2 ? light.at(p.fy == 0 ? 0.75 : 0.45) : 0);
        // Bites out of the edges, through both sides.
        hole(t, "ear_l", 2, 3);
        hole(t, "ear_l", 2, 4);
        hole(t, "ear_tip_l", 0, 3);
        hole(t, "ear_r", 0, 1);
        hole(t, "ear_tip_r", 0, 0);
        hole(t, "ear_tip_r", 1, 0);
        hole(t, "ear_tip_r", 0, 1);
        t.fill("ear_tip_r:top", p -> 0);
        t.fill("ear_tip_r:front+back", p -> p.fy == 1 ? p.fx == (p.face == Face.FRONT ? 0 : 2) ? 0 : BLOOD.at(0.4) : Tex.KEEP);
    }

    /** Takes a pixel out of the front of an ear and the one behind it. */
    private static void hole(Tex t, String ear, int x, int y) {
        t.fill(ear + ":front", p -> p.fx == x && p.fy == y ? 0 : Tex.KEEP);
        t.fill(ear + ":back", p -> p.fx == p.fw - 1 - x && p.fy == y ? 0 : Tex.KEEP);
    }

    /** Red eyes deep under the brow, a wrinkled nose, bare gums and yellow gnawing teeth. */
    private static void face(Tex t, boolean asleep, boolean rare) {
        if (rare) t.fill("head,muzzle,jaw", p -> p.box.name.equals("head") && p.back > 4 && p.face != Face.FRONT ? Tex.KEEP : BALD.at(p.tone() + 0.12));
        Ramp skin = rare ? BALD : FUR;
        t.pens("k", rare ? "#141014" : "#2A2B33", "e", asleep ? "#2A2B33" : rare ? "#FF5A3C/#FF6A48" : "#E0201B/#FF3A2C", "d", rare ? "#5A4A4A" : "#5E6A74",
            "g", "#7E2A2B", "b", "#641214", "r", "#8C1D1C", "n", "#3A2A2E");
        t.flanks("head", 0, 1, "kkkk", "keek", ".kkd", "d.d");
        t.stamp("head", Face.FRONT, 0, 1, "kk...kk", "ek...ke", "kd...dk");
        t.fill("brow_l", p -> (rare ? BALD : FUR).at(p.tone() - 0.28));
        // Wrinkles, and blood that has dried from the lips upwards.
        t.flanks("muzzle", 0, 0, ".d.d", "d.d.", "bggg", "brbr");
        t.fill("muzzle:left+right+front+top", p -> p.side() && p.fy >= 1 && Pattern.hash(p.fx + p.face.ordinal() * 7, p.fy, 31) < 0.22 * p.fy ? BLOOD.at(0.3 + 0.2 * p.fy) : Tex.KEEP);
        t.stamp("muzzle", Face.FRONT, 0, 0, "d...d", ".d.d.", "ggkgg", "bkkkb");
        t.fill("muzzle:bottom", p -> Ramp.hex("#2A0C10"));
        t.fill("nose", p -> Ramp.hex(p.up > 0.5 ? "#5B4046" : "#3A2A2E"));
        t.fill("tooth_l", p -> p.fy == 0 ? Ramp.hex("#7E2A2B") : TOOTH.at(1 - 0.16 * p.fy - (p.face == Face.LEFT ? 0.15 : 0)));
        t.fill("fang_l", p -> TOOTH.at(0.95 - 0.25 * p.fy));
        t.fill("jaw", p -> p.up > 0.5 ? Ramp.hex("#5A1518") : p.side() && Pattern.hash(p.fx, p.fy, 5) > 0.4 ? BLOOD.at(0.6) : skin.at(p.tone() - 0.1));
        // A row of splinters along the edge of the jaw.
        t.fill("teeth_low", p -> p.side() && p.face != Face.BACK && (p.face == Face.FRONT ? p.fx % 3 == 0 : p.back % 2 == 0) ? TOOTH.at(0.8) : 0);
    }

    /** Three long ones on each foot with gaps between them, and blood up to the wrists. */
    private static void claws(Tex t) {
        t.fill("claw_l,toe_l", p -> p.face == Face.BACK || !p.side() && p.fx % 2 == 1 || p.face == Face.FRONT && p.fx % 2 == 1 ? 0
            : p.side() && p.face != Face.FRONT && p.back == 0 ? TOOTH.at(0.2) : TOOTH.at(0.15 + 0.2 * p.back));
        t.fill("hand_l,fore_l", p -> Pattern.hash(p.fx, p.fy + p.face.ordinal() * 5, 17) < (p.box.name.equals("hand_l") ? 0.55 : 0.16 * (p.fy - 1))
            ? BLOOD.at(p.tone()) : Tex.KEEP);
    }

    /** A spear with a rag on it, and two arrows, all broken off and iced over. */
    private static void weapons(Tex t) {
        t.fill("spear,shaft_*", p -> p.fy < 2 && p.side() || p.up > 0.5 ? RED_ICE.at(0.5) : WOOD.at(p.tone() + 0.1));
        t.fill("spear_rag:front", p -> p.fy >= p.fh - (p.fx * 7 + 3) % 4 ? 0 : BLOOD.at(0.75 - 0.12 * p.fy + (p.fx % 2) * 0.2));
        t.fill("vane_*:front", p -> p.fx == 0 && p.fy == 0 || p.fx == 3 && p.fy > 2 || p.fx == 0 && p.fy == 3 ? 0 : BALD.at(0.6 - (p.fy % 2) * 0.3));
    }

    /** Clear at the tip, deeper at the foot, with one bright edge. */
    private static int ice(Tex.Px p, Ramp ice) {
        return ice.at(p.up > 0.5 ? 1 : 0.85 - 0.75 * p.fy / Math.max(1, p.fh) + (p.fx == 0 ? 0.12 : 0));
    }
}
