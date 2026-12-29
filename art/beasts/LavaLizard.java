package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Black basalt over molten rock. The cracks, the throat and the mouth glow; a rare one has burst open further and burns white.
 * The second skin is grey basalt over the dark red of netherrack, and the second rare one gilded blackstone.
 */
public final class LavaLizard implements Creature {
    private static final Ramp ROCK = Ramp.of("#17131A", "#231D23", "#322A2F", "#43383B", "#584A4A", "#736260");
    private static final Ramp HIDE = Ramp.of("#1F1413", "#33201C", "#4A2C24", "#63392C", "#7E4B38");
    private static final Ramp RARE_ROCK = Ramp.of("#0C0A10", "#15121A", "#201C27", "#2E2937", "#423C4E", "#5F586C");
    private static final Ramp RARE_HIDE = Ramp.of("#190D0E", "#2A1314", "#401A18", "#59241D", "#743124");
    private static final Ramp HEAT = Ramp.of("#5E140C", "#9C2710", "#D94A14", "#F87D1E", "#FFB23E", "#FFE08A");
    private static final Ramp RARE_HEAT = Ramp.of("#8E1F0C", "#DB4A12", "#FF8A22", "#FFC04A", "#FFE79A", "#FFFBE6");
    private static final Ramp GREY_ROCK = Ramp.of("#2B2B31", "#3B3B42", "#4C4D55", "#5F6069", "#74757D", "#8E8F95");
    private static final Ramp RED_HIDE = Ramp.of("#1E0A0C", "#351214", "#501C1D", "#6E2A29", "#8E3D38");
    private static final Ramp RED_HEAT = Ramp.of("#4E0A0C", "#8C1712", "#C93216", "#F05A1C", "#FF9234", "#FFCB70");
    private static final Ramp GILDED_ROCK = Ramp.of("#131014", "#1E1A20", "#2B262D", "#3A343C", "#4C454D", "#665D63");
    private static final Ramp GILDED_HIDE = Ramp.of("#120E10", "#1F181A", "#2E2426", "#403234", "#564345");
    private static final Ramp GOLD_HEAT = Ramp.of("#7A3A08", "#B8660E", "#E9981C", "#FFC637", "#FFE77E", "#FFFDE6");
    private static final Ramp GOLD = Ramp.of("#8A5A14", "#C98F22", "#EDBE3E", "#FFE27A");
    private static final Ramp CLAW = Ramp.of("#1A1618", "#3A3233", "#6B5C55", "#A08C7A");
    /** The slabs of rock, and all else that is not skin. */
    private static final String STONE = "crust_*,flank_*,ridge_*,neck_crust,nose,brow_l,tail_crust,tail_crust_2,club,shard_*,cheek_l";

    @Override public String id() { return "lava_lizard"; }

    @Override public List<Look> looks() {
        return List.of(new Look("usual", "lava_lizard", "lava_lizard_glow", 4), new Look("rare", "lava_lizard_rare", "lava_lizard_rare_glow", 4),
            new Look("usual, second skin", "lava_lizard_b", "lava_lizard_b_glow", 4), new Look("rare, second skin", "lava_lizard_rare_b", "lava_lizard_rare_b_glow", 4));
    }

    @Override public List<String> hidden(Look look) { return look.name().startsWith("rare") ? List.of() : List.of("rare_*"); }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().startsWith("rare"), second = look.name().endsWith("second skin");
        Ramp rock = second ? rare ? GILDED_ROCK : GREY_ROCK : rare ? RARE_ROCK : ROCK, hide = second ? rare ? GILDED_HIDE : RED_HIDE : rare ? RARE_HIDE : HIDE,
            heat = second ? rare ? GOLD_HEAT : RED_HEAT : rare ? RARE_HEAT : HEAT;
        // Pebbly skin, lighter where it is stretched over the joints.
        t.fill("*", p -> hide.at(p.tone() + 0.05 + 0.13 * Pattern.scales(p.side() ? p.back : p.fx, p.side() ? p.fy : p.back, 3, 2)));
        t.fill(STONE, p -> rock.at(p.tone() + (p.fy == 0 && p.side() ? 0.16 : 0) + 0.12 * Pattern.patches(p.x, p.y, p.z, 2.6, 3)));
        t.fill("claws_l,nails_l", p -> CLAW.at(0.95 - 0.8 * p.back / Math.max(1, p.face == Face.FRONT || p.face == Face.BACK ? 9 : p.box.d) - (p.up < 0 ? 0.2 : 0)));
        columns(t, rock, heat, frame);
        if (second && rare) {
            // Gold lies in the rock in small lumps, as in gilded blackstone.
            t.fill(STONE + ",rare_*", p -> Pattern.hash(p.fx / 2 + p.box.name.hashCode() % 7, p.fy / 2, 21) > 0.9 ? GOLD.at(0.35 + 0.6 * Pattern.hash(p.fx, p.fy, 22)) : Tex.KEEP);
        }
        cracks(t, heat, rare ? 0.075 : 0.045, frame);
        molten(t, heat, frame);
        face(t, heat, rare);
    }

    /** How hot it is here at this moment: a slow wave that runs from the tail to the head. */
    private static double pulse(Tex.Px p, int frame) { return 0.08 * Math.sin(p.z / 5 + frame * Math.PI / 2); }

    /** Lights one pixel on both layers. */
    private static void glow(Tex t, String boxes, Heat how) {
        t.fill(boxes, how::at);
        t.light(boxes, how::at);
    }

    private interface Heat { int at(Tex.Px p); }

    /** Thin seams that wander over the skin and carry on round every corner. @param width how much of it has burst open */
    private static void cracks(Tex t, Ramp heat, double width, int frame) {
        glow(t, "chest,belly,hips,neck,tail,tail_2,tail_3,skull,arm_l,thigh_l,fore_l,shank_l,club", p -> {
            double off = Math.abs(Pattern.field(p.x / 4.5, p.y / 4.5, p.z / 4.5, 11) - 0.5);
            return off > width ? Tex.KEEP : heat.at(0.66 - 0.4 * off / width + pulse(p, frame));
        });
    }

    /** What lies open: the back between the slabs, the throat, and the inside of the mouth. */
    private static void molten(Tex t, Ramp heat, int frame) {
        glow(t, "chest:top,belly:top,hips:top,neck:top,tail:top,tail_2:top", p -> heat.at(0.55 + 0.2 * Pattern.patches(p.x, p.y, p.z, 2, 5) + pulse(p, frame)));
        glow(t, "throat", p -> {
            // Skin stretched so thin that the fire shines through, with darker folds along it.
            boolean fold = p.side() ? p.fy % 2 == 1 && Pattern.hash(p.back / 2, p.fy, 8) > 0.35 : p.fx % 2 == 1;
            return heat.at((fold ? 0.42 : 0.74) - (p.side() ? 0.06 * p.fy : 0) + pulse(p, frame));
        });
        glow(t, "snout:bottom,jaw:top,tongue", p -> heat.at((p.box.name.equals("tongue") ? 0.9 : 0.35 + 0.05 * p.back) + pulse(p, frame)));
    }

    /** Basalt breaks into columns: straight flutes, pale broken tops, and fire at the roots. */
    private static void columns(Tex t, Ramp rock, Ramp heat, int frame) {
        t.fill("rare_*", p -> rock.at(p.tone() + (p.side() ? (p.fx % 2 == 0 ? 0.12 : -0.08) + (p.fy == 0 ? 0.2 : 0) : p.up > 0 ? 0.25 : 0)));
        glow(t, "rare_1,rare_2,rare_3,rare_4,rare_5,rare_6", p -> {
            int up = p.fh - 1 - p.fy;
            // One flute in three has split higher up.
            int height = Pattern.hash(p.fx, p.box.name.hashCode(), 4) > 0.66 ? 4 : 2;
            return !p.side() || up >= height ? Tex.KEEP : heat.at(0.8 - 0.14 * up + pulse(p, frame));
        });
    }

    /** Small burning eyes deep under the brow, slit nostrils, and teeth like splinters of glass. */
    private static void face(Tex t, Ramp heat, boolean rare) {
        t.pens("k", "#0B090B", "e", rare ? "#FFFBE6/#FFFBE6" : "#FFE08A/#FFE08A", "o", rare ? "#FFC04A/#FFC04A" : "#F87D1E/#F87D1E",
            "s", "#8D7A70", "w", "#E9DCC6", "g", "#A8977F", "n", "#FF8A22/#D94A14");
        t.flanks("skull", 0, 0, "kkkkk", "koekk", "kkkk");
        t.stamp("skull", Face.FRONT, 0, 0, "kk.....kk", "ke.....ek");
        t.stamp("snout", Face.FRONT, 0, 0, ".n...n.");
        t.fill("gums,teeth_low", p -> 0);
        t.stamp("gums", Face.FRONT, 0, 0, "w_w_w_w");
        t.flanks("gums", 0, 0, "w_g_w_g_g");
        t.stamp("teeth_low", Face.FRONT, 0, 0, "_w___w_");
        t.flanks("teeth_low", 0, 0, "_w_g_g_g");
        if (rare) {
            // An old wound over the left eye.
            t.stamp("brow_l", Face.TOP, 0, 0, "s..", ".s.", ".s.", "..s");
        }
    }
}
