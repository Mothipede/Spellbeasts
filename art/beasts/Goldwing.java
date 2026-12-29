package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Magpie in black, white and blue shine, whose longest feathers are dipped in gold. The gold lights up when it is about to throw them. */
public final class Goldwing implements Creature {
    private static final Ramp BLACK = Ramp.of("#101115", "#1B1C22", "#282A33", "#363A47");
    private static final Ramp WHITE = Ramp.of("#8F9196", "#BDBDB9", "#DAD8CF", "#EDEBE2", "#FBFAF4");
    private static final Ramp SHINE = Ramp.of("#151B2C", "#20304F", "#2F4A78", "#44689C", "#6B93BE");
    private static final Ramp GOLD = Ramp.of("#A66E14", "#D99A1E", "#F5C63C", "#FFE58A");

    /** A rare one: soot black all over, with dried blood on its breast. */
    private static final Ramp SOOT = Ramp.of("#0A0A0D", "#121217", "#1B1B22", "#262730", "#343642");
    private static final Ramp BLOOD = Ramp.of("#1E1416", "#33191B", "#4B1F20", "#672726");
    private static final Ramp OLD_GOLD = Ramp.of("#4A300F", "#7A5015", "#A9751D", "#D6A233");
    private static final Ramp STEEL = Ramp.of("#4B5057", "#767D85", "#A3ABB2", "#CDD4D8", "#EEF2F3");
    private static final String BLADES = "sword_*,crest,dagger_l,shiv_l,knife";

    @Override public String id() { return "goldwing"; }

    @Override public List<Look> looks() {
        return List.of(new Look("goldwing", "goldwing", "goldwing_glow", 1), new Look("lit", "goldwing", "goldwing_lit_glow", 1),
            new Look("asleep", "goldwing_asleep", null, 1), new Look("rare", "goldwing_rare", "goldwing_rare_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        return look.name().equals("rare") ? List.of()
            : List.of("sword_*", "dagger_*", "shiv_*", "crest*", "collar", "jewel", "knife", "guard", "hilt");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        // Black hood and back, white from the breast down.
        t.fill("*", p -> p.box.plane() ? 0 : BLACK.at(p.tone() + 0.05 + 0.13 * Pattern.scales(p.u, p.v, 3, 3)));
        t.fill("torso,rump,breast", p -> {
            double hem = (p.box.name.equals("breast") ? 10.5 : 9.5) + (p.fx % 3 == 1 ? -1 : 0) + (p.box.name.equals("rump") ? 1.5 : 0);
            boolean belly = p.face == Face.BOTTOM || p.side() && p.v - p.box.v - p.box.d > 12 - hem + 0.5;
            return belly ? WHITE.at(p.tone() + 0.3 + 0.24 * Pattern.scales(p.u, p.v, 3, 3)) : Tex.KEEP;
        });
        t.fringe("vent:left", WHITE, true, 0.8);
        t.fringe("throat:left", BLACK, true, 0.8);
        wings(t, look.name().equals("lit"));
        face(t, look.name().equals("asleep"));
        t.fill("shin_l,toe_*,spur_l", p -> Ramp.hex(p.up > 0.5 || p.fy == 0 ? "#4A4A50" : p.fy % 2 == 0 ? "#38383E" : "#2A2A2F"));
        t.fill("toe_*:front", p -> Ramp.hex("#C9C2B0"));
        hoard(t);
        if (look.name().equals("rare")) darken(t);
    }

    /** What it wears of its hoard: blades with a bright edge, and a collar of old gold with a red stone. */
    private static void hoard(Tex t) {
        t.fill(BLADES, p -> STEEL.at(p.tone() + (p.fx % 2 == 0 && p.fw < 5 ? 0.25 : -0.1) - 0.3 * Pattern.patches(p.x, p.y, p.z, 2.5, 9)));
        t.fill("collar,guard,hilt", p -> OLD_GOLD.at(p.tone() + (p.fx % 3 == 1 ? 0.15 : -0.1) - 0.3 * Pattern.patches(p.x, p.y, p.z, 2, 4)));
        t.fill("jewel", p -> Ramp.hex(p.fy == 0 ? "#D9425A" : p.fx == 0 ? "#A81F38" : "#7C1228"));
    }

    /** No white is left on a rare one, its eyes burn red, and the gold in its feathers never stops shining. */
    private static void darken(Tex t) {
        t.fill("torso,rump,wing_cover_l,vent,throat", p -> t.base[p.v * t.w + p.u] == 0 ? 0 : SOOT.at(p.tone() + 0.05 + 0.2 * Pattern.scales(p.u, p.v, 3, 3)));
        t.fill("wing_arm_l:top+bottom", p -> p.back == 0 ? Tex.KEEP : SOOT.at(0.5 + 0.3 * Pattern.scales(p.fx, p.back, 3, 2)));
        t.fill("breast,torso:bottom", p -> (Pattern.patches(p.x, p.y, p.z, 2.6, 14) > 0.45 ? BLOOD : SOOT).at(p.tone() + 0.15 + 0.25 * Pattern.scales(p.u, p.v, 3, 3)));
        t.pens("r", "#FF4A2E/#FF4A2E", "k", "#08080A", "b", "#23252D");
        t.flanks("skull", 0, 1, "bbb", "rr", "kk");
        t.stamp("skull", Face.FRONT, 0, 1, "b....b", "r....r", "k....k");
        t.light("hand_l,primaries_l,wing_feathers_l,tail_*", p -> isGold(t.base[p.v * t.w + p.u]) ? Ramp.hex("#B8791C") : 0);
        t.light("jewel", p -> t.base[p.v * t.w + p.u]);
    }

    /** White shoulders, blue flight feathers with dark gaps, golden tips and leading edges. */
    private static void wings(Tex t, boolean lit) {
        t.fill("wing_arm_l:top+bottom", p -> p.back == 0 ? GOLD.at(0.6 + 0.2 * (p.fx % 3 == 0 ? 1 : 0))
            : p.fx < 7 - p.back / 2 ? WHITE.at(0.72 + 0.3 * Pattern.scales(p.fx, p.back, 3, 2)) : BLACK.at(0.6 + 0.2 * Pattern.scales(p.fx, p.back, 3, 2)));
        t.fill("wing_cover_l", p -> WHITE.at(p.tone() + 0.2 + 0.3 * Pattern.scales(p.fx, p.fy, 3, 2)));
        t.fill("hand_l:top+bottom", p -> p.back == 0 ? GOLD.at(0.6 + 0.2 * (p.fx % 3 == 0 ? 1 : 0)) : SHINE.at(0.3 + 0.25 * Pattern.scales(p.fx, p.back, 3, 2)));
        t.fill("wing_arm_l:front,hand_l:front", p -> GOLD.at(0.5));
        t.fill("wing_feathers_l:top", p -> feather(p.fx, p.back, 2.5 + 3.6 * (0.7 + 0.3 * p.fx / p.fw), 2, false));
        // Primaries fan out: the outer ones are longer and stand apart at the ends.
        t.fill("primaries_l:top", p -> {
            double along = p.back + 0.55 * p.fx, length = 5.2 + 0.62 * p.fx;
            if (p.fx > p.fw - 2 && p.back > 3) return 0;
            return p.back > Math.min(6, 4 + p.fx * 0.4) || along > length + 2.4 ? 0 : feather(p.fx + p.back / 2, p.back, 7, 2, p.back > 3 || p.fx > 8);
        });
        t.fill("tail_mid,tail_l", p -> {
            if (!(p.face == Face.TOP || p.face == Face.BOTTOM)) return p.face == Face.BACK ? GOLD.at(0.6) : p.back > p.fw - 4 ? GOLD.at(0.45) : SHINE.at(0.25);
            boolean shaft = p.fx == p.fw / 2, edge = p.fx == 0 || p.fx == p.fw - 1;
            if (p.back > p.fh - 5 + (shaft ? 1 : 0)) return GOLD.at(edge ? 0.3 : 0.62 + (shaft ? 0.25 : 0));
            return SHINE.at((edge ? 0.15 : shaft ? 0.75 : 0.5) + (p.back % 4 == 0 && !shaft ? -0.15 : 0) - 0.1 * (p.face == Face.BOTTOM ? 1 : 0));
        });
        if (!lit) return;
        for (String s : new String[] {"wing_*", "hand_l", "primaries_l", "tail_*"}) {
            t.light(s, p -> isGold(t.base[p.v * t.w + p.u]) ? t.base[p.v * t.w + p.u] : 0);
        }
    }

    /** One pixel of a row of long feathers: a light shaft, a dark gap, a golden end. */
    private static int feather(int across, int along, double length, int wide, boolean gold) {
        boolean gap = Math.floorMod(across, wide + 1) == wide;
        if (along > length - (gap ? 1.2 : 0)) return 0;
        if (gold || along > length - 1.6) return gap ? GOLD.at(0.2) : GOLD.at(0.65);
        return gap ? SHINE.step(0) : SHINE.at(0.62 - 0.05 * along + (Math.floorMod(across, wide + 1) == 0 ? 0.18 : 0));
    }

    private static boolean isGold(int c) {
        for (int g : GOLD.colors()) if (g == c) return true;
        return false;
    }

    /** A hood with a blue gloss on the crown and behind the cheek, a sharp golden eye in it, and a grey beak with a pale ridge. Asleep, the eye is a grey lid. */
    private static void face(Tex t, boolean asleep) {
        t.fill("crown,forehead,nape,skull:top", p -> SHINE.at(p.tone() - 0.12 + 0.2 * Pattern.scales(p.fx, p.fy, 3, 3)));
        t.fill("skull:left+right", p -> p.back > 2 && p.back + p.down > 4 && p.down < 4 ? SHINE.at(0.36 + 0.24 * Pattern.scales(p.back, p.down, 3, 2)) : BLACK.at(p.tone() + 0.1));
        t.pens("e", asleep ? "#5E626C" : "#FFD94A/#FFD94A", "k", "#08080A", "b", "#23252D");
        t.flanks("skull", 0, 1, "bbb", "ek", "kk");
        t.stamp("skull", Face.FRONT, 0, 1, "b....b", "e....e", "k....k");
        t.fill("beak*,jaw", p -> Ramp.hex(p.up > 0.5 ? (p.fx == 0 ? "#A5A8AE" : "#83868E") : p.fy == 0 ? "#6C6F78" : "#484A52"));
    }
}
