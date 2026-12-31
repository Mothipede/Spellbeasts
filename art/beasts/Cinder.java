package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * The first Emberwolf, a burnt-out skull and bare ribs with a furnace behind them. The second skin burns blue, like souls. A super rare
 * one is white, with black bones, golden chains and golden fire.
 */
public final class Cinder implements Creature {
    /** The colours of one skin. {@code mark} is the inside of its ears. */
    private record Colours(Ramp coat, Ramp slag, Ramp bone, Ramp iron, Ramp fire, String mark) { }

    private static final Ramp IRON = Ramp.of("#0E0D11", "#1E1C23", "#322F38", "#4B4651", "#6E6874"), SLAG = Ramp.of("#121010", "#1F1B1A", "#302A28", "#463E3B", "#5F5550");
    private static final Colours ORANGE = new Colours(Ramp.of("#08080A", "#121216", "#1D1C22", "#2B2930", "#3D3941", "#565058"), SLAG,
        Ramp.of("#3E342E", "#6E6052", "#A2927E", "#D0C2AA", "#F2E8D4"), IRON, Ramp.of("#8E1408", "#E03A10", "#FF7A1C", "#FFC23C", "#FFF3B8"), "#5A2A1E");
    /** Brown as soul soil. */
    private static final Colours BLUE = new Colours(Ramp.of("#120D0A", "#211812", "#33261D", "#46362A", "#5C4A3B", "#776352"), Ramp.of("#14110F", "#231E1A", "#383029", "#50463C", "#6C6053"),
        Ramp.of("#33383B", "#5F686C", "#929DA0", "#C4CFD0", "#EDF6F5"), IRON, Ramp.of("#06485C", "#0A8AA0", "#26C6CF", "#7CF0EA", "#E8FFFC"), "#234A52");
    private static final Colours GOLD = new Colours(Ramp.of("#A29D9C", "#BFBAB7", "#D5D1CD", "#E6E3DF", "#F3F1ED", "#FFFFFF"), Ramp.of("#0C0B10", "#1A181F", "#2A2731", "#3D3946", "#565060"),
        Ramp.of("#0C0B10", "#1E1B23", "#322E39", "#4A4553", "#6E6878"), Ramp.of("#7A4300", "#B87008", "#E8A320", "#FFD25E", "#FFF0B8"),
        Ramp.of("#8A4A00", "#D88A0C", "#FFC02E", "#FFE48A", "#FFFDF0"), "#C9AE72");

    /** Set at the start of each painting. */
    private Colours c;

    @Override public String id() { return "cinder"; }

    @Override public List<Look> looks() {
        return List.of(new Look("cinder", "cinder", "cinder_glow", 4), new Look("b", "cinder_b", "cinder_b_glow", 4), new Look("rare", "cinder_rare", "cinder_rare_glow", 4));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        c = look.name().equals("b") ? BLUE : look.name().equals("rare") ? GOLD : ORANGE;
        coat(t, c.coat);
        bones(t);
        face(t, c.fire);
        embers(t, c.fire, frame);
        flames(t, c.fire, frame);
    }

    /** An old wolf's coat: grey about the muzzle and shoulders, black below, worn into broad patches, with ragged edges. */
    private void coat(Tex t, Ramp coat) {
        t.fill("*", p -> p.box.plane() ? 0 : coat.at(p.tone() + 0.05 + 0.007 * (p.y - 16) + 0.15 * Pattern.coat(p, 0.62, 4) + 0.07 * Pattern.patches(p.x, p.y, p.z, 7, 11)));
        t.fill("snout,nose_ridge,skull,brow_l", p -> c.bone.at(p.tone() + 0.22 + 0.1 * Pattern.patches(p.x, p.y, p.z, 3, 6) - (Pattern.hash(p.u / 2, p.v / 3, 77) > 0.86 ? 0.45 : 0)));
        t.fill("jaw", p -> c.bone.at(p.tone() + 0.12 + 0.1 * Pattern.patches(p.x, p.y, p.z, 3, 6)));
        // Ash grey round the neck and black behind it, so that the front half does not read as one lump.
        t.fill("ruff,neck", p -> coat.at(p.tone() + 0.15 + 0.17 * Pattern.coat(p, 0.7, 9) - 0.02 * p.down * (p.side() ? 1 : 0)));
        t.fill("chest,chest_low", p -> coat.at(p.tone() - 0.06 + 0.13 * Pattern.coat(p, 0.6, 4)));
        t.fill("ruff_fringe:front,ruff_low:front,beard:left,belly:left", p -> hair(coat, p.fx, p.fy, p.fh, 1));
        t.fill("cheek_l:left,ruff_side_l:left,elbow_l:left,thigh_fur_l:left", p -> hair(coat, p.fy, p.back, p.fw, 2));
        t.fill("paw_l:front,paw_back_l:front", p -> coat.at(p.fx % 3 == 2 && p.fy > 0 ? 0.05 : 0.6 - 0.12 * p.fy));
        t.fill("ear_l:front,ear_r:front", p -> p.fx > 0 && p.fx < p.fw - 1 && p.fy > 0 ? Ramp.hex(c.mark) : Tex.KEEP);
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
    private void bones(Tex t) {
        t.fill("rib_*", p -> c.bone.at(p.tone() - 0.06 - 0.035 * p.down + (p.side() && p.fx == 0 ? 0.12 : 0)));
        t.fill("claw_l_1", p -> c.bone.at(p.tone() + 0.05 - 0.12 * (p.side() ? p.fy : 0)));
        t.fill("shard_*", p -> c.slag.at(0.15 + 0.6 * p.tone() + (p.fx == 0 ? 0.25 : 0) + 0.12 * Pattern.patches(p.x, p.y, p.z, 2.6, 17)));
        t.fill("collar,stud_*,shackle_l,leash_*,fetter_*", p -> c.iron.at(p.tone() + 0.1 + (p.fy == 0 ? 0.2 : 0) + 0.12 * Pattern.patches(p.x, p.y, p.z, 2, 3)));
        t.fill("leash_*,fetter_*", p -> p.fw > 2 && p.fh > 3 && p.fx > 0 && p.fx < p.fw - 1 && p.fy > 0 && p.fy < p.fh - 1 ? 0 : c.iron.at(0.75 - 0.08 * p.fy));
        t.fill("horn_*", p -> c.slag.at(0.75 - 0.05 * p.up + (p.fy % 3 == 0 ? -0.25 : 0)));
        t.fill("furnace", p -> c.slag.at(0.25 + 0.2 * Pattern.patches(p.x, p.y, p.z, 3, 8)));
        t.fill("teeth", p -> 0);
        t.pens("t", "#E2D5BD", "s", "#9E8E7B");
        t.stamp("teeth", Face.FRONT, 0, 0, "t_ss_t", "t____t");
        t.flanks("teeth", 0, 0, "_ts_ts_s_", "_t__t____");
        t.fill("fang_top_l", p -> c.bone.at(0.95 - 0.12 * p.fy));
    }

    /** Small deep eyes under a heavy brow, one clouded by a scar that runs through it. */
    private void face(Tex t, Ramp fire) {
        String bright = String.format("#%06X", fire.step(4) & 0xFFFFFF), hot = String.format("#%06X", fire.step(2) & 0xFFFFFF);
        t.pens("k", "#0E0B0A", "e", bright + "/" + bright, "o", hot + "/" + hot, "w", "#C9C2B4", "s", "#998475", "m", hot + "/" + hot, "n", "#2A2220");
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
    private void embers(Tex t, Ramp fire, int frame) {
        // The ribs catch the light on the edges that face the gaps.
        t.light("rib_*:front+back", p -> fire.at(0.02 + 0.03 * p.down));
        t.light("furnace", p -> {
            double lick = Pattern.field(p.z / 2.2, p.y / 3.0 - frame * 0.75, p.x / 3.0, 5);
            return fire.at(0.12 + 1.0 * lick + 0.03 * (22 - p.y));
        });
        // The shards glow where they come out of the back, and along a crack or two.
        t.light("shard_*:sides", p -> {
            boolean foot = p.box.name.endsWith("_a");
            int line = Math.floorMod(p.fx + new int[] {0, 0, 1, 1, 2, 1, 1}[p.fy % 7] + p.box.name.length(), 7);
            return foot && p.fy > p.fh - 5 ? fire.at(0.1 + 0.2 * (p.fy - p.fh + 5)) : line == 3 && !p.box.name.endsWith("_c") ? fire.at(foot ? 0.5 : 0.15) : 0;
        });
        // The end of the chain has lain in the fire.
        t.light("leash_3,leash_2,fetter_l_1", p -> t.base[p.v * t.w + p.u] == 0 ? 0 : fire.at(p.box.name.endsWith("3") ? 0.45 : 0.15));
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
