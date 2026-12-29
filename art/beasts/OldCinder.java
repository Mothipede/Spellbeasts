package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** The first Emberwolf. Its fire burns hotter with each phase: only the glow files differ, so the game swaps one texture. */
public final class OldCinder implements Creature {
    private static final Ramp COAT = Ramp.of("#1C1715", "#2F2622", "#463831", "#5E4C42", "#7C675A", "#998475");
    private static final Ramp WET = Ramp.of("#0C0B0B", "#141212", "#1D1A19", "#292524", "#3A3634", "#4C4744");
    private static final Ramp SLAG = Ramp.of("#121010", "#1F1B1A", "#302A28", "#463E3B", "#5F5550");
    private static final Ramp BONE = Ramp.of("#4A4038", "#75675A", "#9E8E7B", "#C4B49C", "#E2D5BD");
    private static final Ramp ORANGE = Ramp.of("#A82410", "#DC3A14", "#FF5A14", "#FF8A2E", "#FFC060");
    private static final Ramp YELLOW = Ramp.of("#D2501A", "#F48A24", "#FFB636", "#FFD766", "#FFF0A8");
    private static final Ramp WHITE = Ramp.of("#F09A3C", "#FFC871", "#FFE6AE", "#FFF6DC", "#FFFFFF");

    @Override public String id() { return "old_cinder"; }

    @Override public List<Look> looks() {
        return List.of(new Look("phase 1", "old_cinder", "old_cinder_glow", 4), new Look("phase 2", "old_cinder", "old_cinder_glow_yellow", 4),
            new Look("phase 3", "old_cinder", "old_cinder_glow_white", 4), new Look("out", "old_cinder_out", null, 1));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean out = look.glow() == null;
        Ramp fire = look.name().equals("phase 2") ? YELLOW : look.name().equals("phase 3") ? WHITE : ORANGE;
        coat(t, out ? WET : COAT);
        bones(t, out);
        face(t, out, fire);
        if (out) return;
        embers(t, fire, frame);
        flames(t, fire, frame);
    }

    /** An old wolf's coat: grey about the muzzle and shoulders, black below, worn into broad patches, with ragged edges. */
    private static void coat(Tex t, Ramp coat) {
        t.fill("*", p -> p.box.plane() ? 0 : coat.at(p.tone() + 0.05 + 0.007 * (p.y - 16) + 0.15 * Pattern.coat(p, 0.62, 4) + 0.07 * Pattern.patches(p.x, p.y, p.z, 7, 11)));
        t.fill("snout,nose_ridge,jaw", p -> coat.at(p.tone() + 0.2 + 0.1 * Pattern.coat(p, 0.5, 6)));
        // Ash grey round the neck and black behind it, so that the front half does not read as one lump.
        t.fill("ruff,neck", p -> coat.at(p.tone() + 0.15 + 0.17 * Pattern.coat(p, 0.7, 9) - 0.02 * p.down * (p.side() ? 1 : 0)));
        t.fill("chest,chest_low", p -> coat.at(p.tone() - 0.06 + 0.13 * Pattern.coat(p, 0.6, 4)));
        t.fill("ruff_fringe:front,ruff_low:front,beard:left,belly:left", p -> hair(coat, p.fx, p.fy, p.fh, 1));
        t.fill("cheek_l:left,ruff_side_l:left,elbow_l:left,thigh_fur_l:left", p -> hair(coat, p.fy, p.back, p.fw, 2));
        t.fill("paw_l:front,paw_back_l:front", p -> coat.at(p.fx % 3 == 2 && p.fy > 0 ? 0.05 : 0.6 - 0.12 * p.fy));
        t.fill("ear_l:front,ear_r:front", p -> p.fx > 0 && p.fx < p.fw - 1 && p.fy > 0 ? Ramp.hex("#5A2A1E") : Tex.KEEP);
        // What is left of the torn ear: two uneven rags.
        t.fill("ear_rag_r:front", p -> p.fy >= new int[] {1, 0, 3, 2, 1}[p.fx] ? coat.at(0.5) : 0);
        // Old scars, furless and pale, across the shoulder and the thigh.
        t.pens("s", String.format("#%06X", coat.step(5) & 0xFFFFFF), "d", String.format("#%06X", coat.step(4) & 0xFFFFFF));
        t.flanks("blade_l", 1, 4, "sd....", ".ssd..", "..dssd", ".....s", "ds....", ".dssd.", "...dss");
        t.flanks("thigh_l", 0, 3, "....ds", "..dss.", "dss...");
    }

    /** Hair of uneven length on a flat sheet: solid at the root, dark towards the ends. */
    private static int hair(Ramp coat, int across, int along, int length, int seed) {
        double end = length - 4 * Pattern.hash(across / 2, 3, seed) - (across & 1);
        return along >= end ? 0 : coat.at(0.66 - 0.42 * along / length + ((across & 1) == 0 ? 0.08 : 0));
    }

    /** Bare ribs, claws and teeth, and lumps of cooled slag along the back. */
    private static void bones(Tex t, boolean out) {
        t.fill("rib_*", p -> BONE.at(p.tone() + (out ? -0.2 : -0.06) - 0.035 * p.down + (p.side() && p.fx == 0 ? 0.12 : 0)));
        t.fill("claw_l_1", p -> BONE.at(p.tone() + 0.05 - 0.12 * (p.side() ? p.fy : 0)));
        t.fill("slag_*", p -> SLAG.at(p.tone() + 0.16 * Pattern.patches(p.x, p.y, p.z, 2.6, 17)));
        t.fill("furnace", p -> SLAG.at(0.25 + 0.2 * Pattern.patches(p.x, p.y, p.z, 3, 8)));
        t.fill("teeth", p -> 0);
        t.pens("t", "#E2D5BD", "s", "#9E8E7B");
        t.stamp("teeth", Face.FRONT, 0, 0, "t_ss_t", "t____t");
        t.flanks("teeth", 0, 0, "_ts_ts_s_", "_t__t____");
        t.fill("fang_l", p -> BONE.at(0.95 - 0.12 * p.fy));
    }

    /** Small deep eyes under a heavy brow, one clouded by a scar that runs through it. */
    private static void face(Tex t, boolean out, Ramp fire) {
        String bright = String.format("#%06X", fire.step(4) & 0xFFFFFF), hot = String.format("#%06X", fire.step(2) & 0xFFFFFF);
        t.pens("k", "#0E0B0A", "e", out ? "#B08A48" : bright + "/" + bright, "o", out ? "#4A2A20" : hot + "/" + hot, "w", "#C9C2B4", "s", "#998475", "m", out ? "#3A1D18" : hot + "/" + hot, "n", "#2A2220");
        t.stamp("skull", Face.FRONT, 0, 0, "", "kkk.....kkk", "koek...kwwk", "ekk.....skk", "........s..", "........s..");
        t.fill("brow_l", p -> p.side() && p.fy == 1 ? Ramp.hex("#0E0B0A") : Tex.KEEP);
        t.stamp("skull", Face.LEFT, 0, 0, "", "kkk", "eeok", "kkk");
        t.stamp("skull", Face.RIGHT, 0, 0, "", "......kkk", ".....kkww", "......kkk");
        t.fill("nose", p -> Ramp.hex(p.face == Face.TOP ? "#3E3532" : p.face == Face.FRONT && p.fy == 1 && p.fx % 3 == 0 ? "#000000" : "#1A1614"));
        t.flanks("snout", 0, 3, "", "..k..k..k", "kkkkkkkkkk");
        t.stamp("snout", Face.FRONT, 0, 3, "..kk..", "..kk..", "kkkkkk");
        t.fill("snout:bottom,jaw:top", p -> p.fx == 0 || p.fx == p.fw - 1 ? Ramp.hex("#0E0B0A") : Tex.KEEP);
        for (String mouth : new String[] {"snout", "jaw"}) t.stamp(mouth, mouth.equals("jaw") ? Face.TOP : Face.BOTTOM, 1, 1, "mmmm", "mmmm", "mmmm", "nmmn", "nmmn", "nnnn", "nnnn");
    }

    /** The furnace behind the ribs, and the cracks through which it shows elsewhere. It breathes with the four frames. */
    private static void embers(Tex t, Ramp fire, int frame) {
        // The ribs catch the light on the edges that face the gaps.
        t.light("rib_*:front+back", p -> fire.at(0.02 + 0.03 * p.down));
        t.light("furnace", p -> {
            double lick = Pattern.field(p.z / 2.2, p.y / 3.0 - frame * 0.75, p.x / 3.0, 5);
            return fire.at(0.12 + 1.0 * lick + 0.03 * (22 - p.y));
        });
        for (String slag : new String[] {"slag_1", "slag_2", "slag_3"}) t.light(slag + ":sides", p -> {
            int crack = Math.floorMod(p.fx * 2 + p.fy * (p.fx & 1) + slag.length(), 5);
            return crack == 0 && p.fy > 0 ? fire.at(0.25 + 0.2 * p.fy) : 0;
        });
        String r = pen(fire, 0), o = pen(fire, 2), y = pen(fire, 4);
        t.pens("r", r, "o", o, "y", y);
        t.flanks("chest", 8, 2, "....r", "...o", "..oy", "..y.r", ".oo", ".r.o", "...y", "..oo", "..r");
        t.flanks("rump", 0, 3, ".r", "o..r", "yo.o", ".oy.", "..o", "..r");
        t.flanks("thigh_l", 2, 7, "..r", ".oo", ".y.r", "oo", "r");
        t.flanks("arm_l", 1, 7, "...r", "..o", ".oy", ".o", "r");
        // Throat and breastbone: they show when it rears its head back to breathe fire.
        t.stamp("ruff", Face.FRONT, 0, 9, "..r...........r..", "..o.r.......r.o..", "...oo..rrr..oo...", "....yo.oyo.oy....", ".....oyyyyyo.....", "......royor......");
        t.stamp("neck", Face.BOTTOM, 0, 0, "...r..r...", "...o..o...", "....oo....", "....yo....", "...oyy....", "....yo....", "....oo....", "...r.o....", ".....r....");
    }

    private static String pen(Ramp fire, int step) {
        String c = String.format("#%06X", fire.step(step) & 0xFFFFFF);
        return c + "/" + c;
    }

    /** Four moments of the same fire on every flame sheet. */
    private static void flames(Tex t, Ramp fire, int frame) {
        t.light("mane_mid:left,mane_l:left,tail_flame_l:left,spine_flame:left", p -> flame(fire, p.back, p.fh - 1 - p.fy, p.fw, p.fh, frame, p.box.name.length(), 0.5));
        t.light("mane_cross:front", p -> flame(fire, p.fx, p.fh - 1 - p.fy, p.fw, p.fh, frame, 3, 0));
    }

    /**
     * Broad tongues of fire: a pale root, a coloured middle and dark ragged tips.
     *
     * @param x    place along the root, y height above it
     * @param lean how far the tongues trail back for each pixel of height
     */
    private static int flame(Ramp fire, int x, int y, int w, int h, int frame, int seed, double lean) {
        double best = 0;
        for (int i = 0; i < w / 5 + 1; i++) {
            double flicker = Pattern.hash(i, frame, seed), root = i * 5.0 + 1.5;
            double tall = h * ((i & 1) == 0 ? 0.68 + 0.32 * flicker : 0.38 + 0.34 * flicker), part = y / tall;
            if (part >= 1) continue;
            double inside = 1 - Math.abs(x - root - y * lean) / (3.8 * Math.pow(1 - part, 0.75) + 0.2);
            if (inside > 0) best = Math.max(best, 0.06 + 0.95 * (1 - part) * (0.5 + 0.5 * inside));
        }
        return best == 0 ? 0 : fire.at(best);
    }
}
