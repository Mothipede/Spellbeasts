package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Beetle under a crust of deepslate with red ore in it. What it has eaten glows through the seams of its belly. */
public final class RockBeetle implements Creature {
    private static final Ramp SLATE = Ramp.of("#1A1A1F", "#27272D", "#35353C", "#44444C", "#54545D", "#676771", "#7D7D88");
    private static final Ramp HORN = Ramp.of("#15110F", "#221C19", "#332A25", "#463A32", "#5E4E43");
    private static final Ramp JAW = Ramp.of("#241D1A", "#4A3D36", "#786656", "#A8937A", "#D3C2A4");
    private static final Ramp GUT = Ramp.of("#2B1112", "#451819", "#642020", "#862A26");
    private static final Ramp GEM = Ramp.of("#1F8E8C", "#33BDB7", "#6BE3DC", "#B4F7F1", "#EFFFFD");
    private static final Ramp WOOD = Ramp.of("#3A2817", "#553B21", "#73522F");
    private static final Ramp IRON = Ramp.of("#4B4744", "#77726E", "#A39E99", "#CFCBC6");
    private static final Ramp WING = Ramp.of("#5A3A2A", "#8A5C3C", "#B98553");

    @Override public String id() { return "rock_beetle"; }

    @Override public List<Look> looks() {
        return List.of(new Look("rock_beetle", "rock_beetle", "rock_beetle_glow", 1), new Look("full", "rock_beetle", "rock_beetle_full_glow", 1),
            new Look("rare", "rock_beetle_rare", "rock_beetle_crystal_glow", 1), new Look("rare, full", "rock_beetle_rare", "rock_beetle_crystal_full_glow", 1));
    }

    @Override public List<String> hidden(Look look) { return look.name().startsWith("rare") ? List.of() : List.of("rare_*"); }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().startsWith("rare"), full = look.name().endsWith("full");
        t.fill("*", p -> HORN.at(p.tone() + 0.1 * Pattern.patches(p.x, p.y, p.z, 2.4, 5)));
        slate(t, rare);
        belly(t, full);
        head(t, full);
        t.fill("wing_l", p -> wing(p));
        t.fill("front_foot_l,mid_foot_l,back_foot_l", p -> p.side() && p.fy == p.fh - 1 || p.face == Face.FRONT ? JAW.at(0.45) : HORN.at(p.tone()));
        t.fill("front_spur_l,mid_spur_l,back_spur_l", p -> JAW.at(0.3 + p.fx * 0.1));
        // Painted in every look, so that no box is ever left empty; only the rare one is drawn with them.
        crystals(t);
    }

    /** Layers of split stone, slanting as in deepslate, with a worn light edge on every upper rim, and clusters of ore. */
    private static void slate(Tex t, boolean rare) {
        t.fill("case_*,crag_*,collar*,brow", p -> {
            int layer = Math.floorMod((int) Math.floor(p.side() ? p.y + (p.x + p.z) * 0.25 : p.z + p.x * 0.4), 4);
            double crack = Pattern.hash((int) Math.floor(p.x / 3), (int) Math.floor((p.y + p.z) / 3), 9);
            boolean rim = p.side() && p.fy == 0 || p.up > 0.5 && (p.fx == 0 || p.fx == p.fw - 1 || p.fy == p.fh - 1);
            double tone = p.tone() - (rare ? 0.14 : 0.04) + (layer == 0 ? -0.2 : layer == 2 ? 0.08 : 0) + (crack > 0.8 ? 0.12 : 0) + (rim ? 0.16 : 0);
            return SLATE.at(tone);
        });
        // The seam between the cases stays dark, or the back would look like one lid.
        t.fill("case_l:top", p -> p.x < 1 ? SLATE.step(0) : Tex.KEEP);
        t.fill("case_l:top+left,case_side_l:left+top,case_end_l:back+left+top,crag_a_l,crag_b_l,collar_top:top,collar:left+right", p -> ore(p) == 0 ? Tex.KEEP : Ramp.hex(ore(p) == 2 ? "#FF5A3C" : "#A81E1A"));
        t.light("case_l:top+left,case_side_l:left+top,case_end_l:back+left+top,crag_a_l,crag_b_l,collar_top:top,collar:left+right", p -> ore(p) == 0 ? Tex.KEEP : Ramp.hex(ore(p) == 2 ? "#D8381F" : "#5A0E0B"));
    }

    /** Grains of ore in cells of five pixels, few enough to be counted: 0 none, 1 dark, 2 bright. */
    private static int ore(Tex.Px p) {
        int a = Math.floorDiv(p.fx, 5), b = Math.floorDiv(p.fy, 5), x = Math.floorMod(p.fx, 5), y = Math.floorMod(p.fy, 5), seed = p.box.name.hashCode() % 97 + p.face.ordinal();
        if (Pattern.hash(a, b, seed) > 0.36) return 0;
        String[] grains = Pattern.hash(b, a, seed) > 0.5 ? new String[] {".....", ".12..", ".21..", "...2.", "....."} : new String[] {".....", "..1..", ".221.", ".1...", "....."};
        char c = grains[y].charAt(x);
        return c == '.' ? 0 : c - '0';
    }

    /** Rings of soft hide with hot light in the folds: a dull glimmer, or all of it when the belly is full. */
    private static void belly(Tex t, boolean full) {
        String parts = "belly:sides+bottom,belly_tip:sides+bottom,chest:bottom";
        t.fill(parts, p -> fold(p) ? Ramp.hex("#C8301C") : GUT.at(p.tone() + 0.25));
        t.light(parts, p -> {
            if (fold(p)) return Ramp.hex(full ? "#FF9A4A" : "#8E1F10");
            return full ? Ramp.hex((p.fx + p.fy) % 2 == 0 ? "#A8300F" : "#BE3C14") : Tex.KEEP;
        });
        t.fill("belly:top,belly_tip:top", p -> GUT.at(p.tone()));
    }

    private static boolean fold(Tex.Px p) { return Math.floorMod((int) Math.floor(p.face == Face.BACK ? p.y : p.z), 4) == 1 && Pattern.hash((int) p.x, (int) p.y, (int) p.z) > 0.12; }

    /** Small hot eyes under the stone brow, a mouth full of grinders, and jaws polished pale by what they break. */
    private static void head(Tex t, boolean full) {
        t.pens("k", "#0E0B0A", "e", "#FF5A3C/#FF4A2C", "h", "#FFC9A0/#FFB080", "m", full ? "#FF9A4A/#FF8A3A" : "#7A1C14/#6A1A0C");
        t.flanks("cheek_l", 0, 0, "kkkk", "kehk", "keek", "kkkk");
        t.stamp("cheek_l", Face.FRONT, 0, 0, "kk", "ek", "ek", "kk");
        t.stamp("head", Face.FRONT, 0, 1, "kkk....kkk", "khek..kehk", ".kk....kk.");
        t.stamp("snout", Face.FRONT, 0, 2, "kmmmmk", ".kmmk.");
        t.stamp("mouth", Face.TOP, 0, 0, "mmmmm", "mmmmm", "mmmmm", "mmmmm");
        t.fill("grinders", p -> p.fx % 2 == 0 ? JAW.at(0.9) : Ramp.hex("#1A1311"));
        t.fill("horn,horn_tip", p -> JAW.at(p.tone() * 0.6 + (p.z < -16 ? 0.35 : 0)));
        t.fill("jaw_l,jaw_mid_l,jaw_tip_l,jaw_point_l,tooth_l", p -> {
            double out = p.box.name.equals("jaw_l") ? 0.05 : p.box.name.equals("jaw_mid_l") ? 0.25 : 0.5;
            // The inner edge is the cutting one.
            return JAW.at(out + 0.45 * p.tone() + (p.face == Face.RIGHT ? 0.18 : 0) + 0.08 * Pattern.patches(p.x, p.y, p.z, 2, 3));
        });
        t.fill("feeler_end_l:left", p -> p.fy == 0 && p.back < 2 ? 0 : HORN.at(0.75));
    }

    /** Brown glass with dark veins, ragged behind. */
    private static int wing(Tex.Px p) {
        boolean edge = p.fx == 0 || p.fx == p.fw - 1;
        if (p.back > p.fh - 3 && (p.fx < 2 || p.fx > p.fw - 3) || p.back == p.fh - 1 && p.fx % 3 == 0) return 0;
        return edge || p.fx % 3 == 1 && p.back > 3 || (p.back + p.fx) % 7 == 0 ? WING.step(0) : WING.at(0.5 + 0.03 * p.back - 0.2 * Pattern.hash(p.fx / 2, p.back / 3, 4));
    }

    /** Diamonds with one bright side, and old iron pickaxes. */
    private static void crystals(Tex t) {
        t.fill("rare_gem_*", p -> GEM.at(0.35 + 0.35 * p.tone() + (p.face == Face.LEFT ? 0.22 : p.face == Face.BACK ? -0.15 : 0) + (p.side() ? 0.3 * (1 - p.fy / (double) p.fh) : 0.2)));
        t.light("rare_gem_*", p -> Ramp.hex(p.side() && p.fy > p.fh / 2 ? "#0A3E3C" : p.face == Face.LEFT || p.up > 0.5 ? "#46BDB5" : "#1F7A75"));
        t.fill("rare_haft_*", p -> WOOD.at(p.tone() + 0.15 * Pattern.bristle(p.fx, p.fy, 6)));
        t.fill("rare_pick_*", p -> IRON.at(p.tone() + 0.12 + 0.2 * Pattern.patches(p.x, p.y, p.z, 2, 12)));
    }
}
