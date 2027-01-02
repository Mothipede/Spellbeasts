package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Rare;
import kit.Tex;

/**
 * A magpie whose longest feathers are dipped in gold, in black and white or black and grey. The gold lights up when it
 * is about to throw them. The rare one is dark all over, and its long feathers are blades.
 */
public final class Goldwing implements Creature {
    /** The colours of one skin: hood and back, belly, shoulders, the shine of the long feathers, and the eyes. */
    private record Skin(Ramp black, Ramp belly, Ramp shoulder, Ramp shine, String eye) { }

    private static final Ramp WHITE = Ramp.of("#8F9196", "#BDBDB9", "#DAD8CF", "#EDEBE2", "#FBFAF4");
    private static final Ramp GOLD = Ramp.of("#A66E14", "#D99A1E", "#F5C63C", "#FFE58A");
    private static final Ramp STEEL = Ramp.of("#4B5057", "#767D85", "#A3ABB2", "#CDD4D8", "#EEF2F3");
    private static final Ramp LEATHER = Ramp.of("#3A2618", "#573A24", "#7A5434");
    private static final Ramp HORN = Ramp.of("#1A1A1E", "#2C2C32", "#47474F", "#6C6C75");
    /** What only the rare one wears. */
    private static final String BLADES = "sword_1,sword_3,dagger_l,shiv_l,dirk_l,gaff_l";

    private static final Skin BLUE = new Skin(Ramp.blend(5, "#0E0F14", "#1D1F28", "#343846"), WHITE, WHITE, Ramp.blend(5, "#10131E", "#1F2638", "#374560"), "#FFD94A");
    private static final Skin GREEN = new Skin(Ramp.blend(5, "#131315", "#26272B", "#42444B"), Ramp.blend(5, "#4C4F56", "#777B83", "#A3A7AE"), Ramp.blend(5, "#4C4F56", "#777B83", "#A3A7AE"), Ramp.blend(5, "#15161A", "#292B31", "#464A54"), "#FFD94A");
    private static final Ramp SOOT = Ramp.of("#0E0E12", "#17171C", "#22222A", "#2F303A", "#40424E");
    private static final Skin RAVEN = new Skin(SOOT, SOOT, SOOT, SOOT, "#FFC93C");
    private static final Skin ASHEN = new Skin(Ramp.blend(5, "#0F0B06", "#1E170E", "#382B1A"), Ramp.blend(5, "#0F0B06", "#1E170E", "#382B1A"), Ramp.blend(5, "#1E170E", "#382B1A", "#55432A"), Ramp.blend(5, "#0F0B06", "#241B10", "#40311D"), "#FFC93C");

    @Override public String id() { return "goldwing"; }

    @Override public List<Look> looks() {
        return List.of(new Look("goldwing", "goldwing", "goldwing_glow", 1), new Look("lit", "goldwing", "goldwing_lit_glow", 1),
            new Look("asleep", "goldwing_asleep", null, 1), new Look("b_asleep", "goldwing_b_asleep", null, 1),
            new Look("rare_asleep", "goldwing_rare_asleep", null, 1), new Look("rare_b_asleep", "goldwing_rare_b_asleep", null, 1),
            new Look("b", "goldwing_b", "goldwing_b_glow", 1), new Look("b_lit", "goldwing_b", "goldwing_b_lit_glow", 1),
            new Look("rare", "goldwing_rare", "goldwing_rare_glow", 1), new Look("rare_lit", "goldwing_rare", "goldwing_rare_lit_glow", 1),
            new Look("rare_b", "goldwing_rare_b", "goldwing_rare_b_glow", 1), new Look("rare_b_lit", "goldwing_rare_b", "goldwing_rare_b_lit_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        return look.name().startsWith("rare") ? List.of() : List.of("sword_*", "dagger_*", "shiv_*", "dirk_*", "strap_*", "gaff_*");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        Skin skin = switch (look.base().replace("_asleep", "")) { case "goldwing_b" -> GREEN; case "goldwing_rare" -> RAVEN; case "goldwing_rare_b" -> ASHEN; default -> BLUE; };
        // Dark hood and back, light from the breast down.
        t.fill("*", p -> p.box.plane() ? 0 : skin.black.at(p.tone() + 0.05 + 0.13 * Pattern.scales(p.u, p.v, 3, 3)));
        t.fill("torso,rump,breast", p -> {
            double hem = (p.box.name.equals("breast") ? 10.5 : 9.5) + (p.fx % 3 == 1 ? -1 : 0) + (p.box.name.equals("rump") ? 1.5 : 0);
            boolean belly = p.face == Face.BOTTOM || p.side() && p.v - p.box.v - p.box.d > 12 - hem + 0.5;
            return belly ? skin.belly.at(p.tone() + 0.3 + 0.24 * Pattern.scales(p.u, p.v, 3, 3)) : Tex.KEEP;
        });
        t.fringe("vent:left", skin.belly, true, 0.8);
        t.fringe("throat:left", skin.black, true, 0.8);
        wings(t, skin, look.name().endsWith("lit"));
        face(t, skin, look.name().endsWith("asleep"));
        t.fill("shin_l,toe_*,spur_l", p -> HORN.at(p.tone() + (p.side() && p.fy % 2 == 0 ? 0.1 : -0.05)));
        // Hooked, dark at the root and polished at the point.
        t.fill("talon_*", p -> HORN.at(0.45 + 0.3 * (p.side() ? p.fy : 0) + (p.up > 0.5 ? 0.15 : 0)));
        blades(t);
        if (look.name().startsWith("rare")) gild(t, skin == ASHEN, look.name().endsWith("lit"), look.name().endsWith("asleep"));
    }

    /** The gold of a rare one only goes out while it sleeps. Its blades have a golden edge, or are gold altogether, and so are its claws and its hood. */
    private static void gild(Tex t, boolean second, boolean lit, boolean asleep) {
        if (second) t.fill(BLADES, p -> GOLD.at(p.tone() + 0.1));
        else t.fill(BLADES, p -> p.fx == 0 || p.fx == p.fw - 1 && p.fw > 2 ? GOLD.at(0.8) : Tex.KEEP);
        t.fill("talon_*", p -> GOLD.at(p.tone()));
        if (asleep) return;
        t.light(BLADES, p -> isGold(t.base[p.v * t.w + p.u]) && (lit || !second) ? Rare.dim(t.base[p.v * t.w + p.u], lit ? 1 : 0.8) : 0);
        t.light("wing_*,hand_l,primaries_l,tail_*", p -> isGold(t.base[p.v * t.w + p.u]) ? Rare.dim(t.base[p.v * t.w + p.u], lit ? 1 : 0.8) : 0);
        t.pens("e", "#FFC93C/#FFC93C", "k", "#08080A");
        t.flanks("skull", 0, 1, "kkk", "eee", "kek");
        t.stamp("skull", Face.FRONT, 0, 1, "k....k", "e....e", "e....e");
    }

    /** Stolen steel with a bright edge, and the straps that hold a spur on. */
    private static void blades(Tex t) {
        t.fill(BLADES, p -> STEEL.at(Math.max(0.5, p.tone()) + (p.fx % 2 == 0 && p.fw < 5 ? 0.25 : -0.1) - 0.3 * Pattern.patches(p.x, p.y, p.z, 2.5, 9)));
        t.fill("strap_l", p -> LEATHER.at(p.tone() + 0.15));
    }

    /** Light shoulders, shining flight feathers with dark gaps, golden tips and leading edges. */
    private static void wings(Tex t, Skin skin, boolean lit) {
        t.fill("wing_arm_l:top+bottom", p -> p.back == 0 ? GOLD.at(0.6 + 0.2 * (p.fx % 3 == 0 ? 1 : 0))
            : p.fx < 7 - p.back / 2 ? skin.shoulder.at(0.72 + 0.3 * Pattern.scales(p.fx, p.back, 3, 2)) : skin.black.at(0.6 + 0.2 * Pattern.scales(p.fx, p.back, 3, 2)));
        t.fill("wing_cover_l", p -> skin.shoulder.at(p.tone() + 0.2 + 0.3 * Pattern.scales(p.fx, p.fy, 3, 2)));
        t.fill("hand_l:top+bottom", p -> p.back == 0 ? GOLD.at(0.6 + 0.2 * (p.fx % 3 == 0 ? 1 : 0)) : skin.shine.at(0.3 + 0.25 * Pattern.scales(p.fx, p.back, 3, 2)));
        t.fill("wing_arm_l:front,hand_l:front", p -> GOLD.at(0.5));
        t.fill("wing_feathers_l:top", p -> feather(skin, p.fx, p.back, 2.5 + 3.6 * (0.7 + 0.3 * p.fx / p.fw), 2, false));
        // Primaries fan out: the outer ones are longer and stand apart at the ends.
        t.fill("primaries_l:top", p -> {
            double along = p.back + 0.55 * p.fx, length = 5.2 + 0.62 * p.fx;
            if (p.fx > p.fw - 2 && p.back > 3) return 0;
            return p.back > Math.min(6, 4 + p.fx * 0.4) || along > length + 2.4 ? 0 : feather(skin, p.fx + p.back / 2, p.back, 7, 2, p.back > 3 || p.fx > 8);
        });
        t.fill("tail_mid,tail_l", p -> {
            if (!(p.face == Face.TOP || p.face == Face.BOTTOM)) return p.face == Face.BACK ? GOLD.at(0.6) : p.back > p.fw - 4 ? GOLD.at(0.45) : skin.shine.at(0.25);
            boolean shaft = p.fx == p.fw / 2, edge = p.fx == 0 || p.fx == p.fw - 1;
            if (p.back > p.fh - 5 + (shaft ? 1 : 0)) return GOLD.at(edge ? 0.3 : 0.62 + (shaft ? 0.25 : 0));
            return skin.shine.at((edge ? 0.15 : shaft ? 0.75 : 0.5) + (p.back % 4 == 0 && !shaft ? -0.15 : 0) - 0.1 * (p.face == Face.BOTTOM ? 1 : 0));
        });
        if (!lit) return;
        t.light("wing_*,hand_l,primaries_l,tail_*", p -> isGold(t.base[p.v * t.w + p.u]) ? t.base[p.v * t.w + p.u] : 0);
    }

    /** One pixel of a row of long feathers: a light shaft, a dark gap, a golden end. */
    private static int feather(Skin skin, int across, int along, double length, int wide, boolean gold) {
        boolean gap = Math.floorMod(across, wide + 1) == wide;
        if (along > length - (gap ? 1.2 : 0)) return 0;
        if (gold || along > length - 1.6) return gap ? GOLD.at(0.2) : GOLD.at(0.65);
        return gap ? skin.shine.step(0) : skin.shine.at(0.62 - 0.05 * along + (Math.floorMod(across, wide + 1) == 0 ? 0.18 : 0));
    }

    private static boolean isGold(int c) {
        for (int g : GOLD.colors()) if (g == c) return true;
        return false;
    }

    /** A hood with a gloss on the crown and behind the cheek, a sharp golden eye in it, and a grey beak with a pale ridge. Asleep, the eye is a grey lid. */
    private static void face(Tex t, Skin skin, boolean asleep) {
        t.fill("crown,forehead,nape,skull:top", p -> skin.shine.at(p.tone() - 0.12 + 0.2 * Pattern.scales(p.fx, p.fy, 3, 3)));
        t.fill("skull:left+right", p -> p.back > 2 && p.back + p.down > 4 && p.down < 4 ? skin.shine.at(0.36 + 0.24 * Pattern.scales(p.back, p.down, 3, 2)) : skin.black.at(p.tone() + 0.1));
        t.pens("e", asleep ? "#5E626C" : skin.eye + "/" + skin.eye, "k", "#08080A", "b", "#23252D");
        t.flanks("skull", 0, 1, "bbb", "ek", "kk");
        t.stamp("skull", Face.FRONT, 0, 1, "b....b", "e....e", "k....k");
        t.fill("beak*,jaw", p -> Ramp.hex(p.up > 0.5 ? (p.fx == 0 ? "#A5A8AE" : "#83868E") : p.fy == 0 ? "#6C6F78" : "#484A52"));
    }
}
