package beasts;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * The Keymaster. One figure for all fortresses: only the trim and the light in his keyhole take the colour of the Elder he serves. In his own hold they are crimson.
 * The second skin of that one wears the red as his cloth, with black edges. */
public final class Keymaster implements Creature {
    private static final Ramp COAT = Ramp.of("#17151C", "#1F1C24", "#2A2631", "#37323F", "#484153", "#5C5468");
    private static final Ramp OXBLOOD = Ramp.of("#1E0A0C", "#2F1012", "#451719", "#5C2122", "#762F2E", "#92433E");
    static final Ramp BRASS = Ramp.of("#4A3518", "#6E5224", "#8F6F30", "#B08D3C", "#D0AE5A", "#ECD38C");
    private static final Ramp IRON = Ramp.of("#2F3336", "#4A4F53", "#6C7074", "#8D9397", "#ADB3B7");
    private static final Ramp SKIN = Ramp.of("#3B3833", "#5B564E", "#7C766A", "#9C9585");
    /** The shapeshifters wear white, and the boss of the bosses black without a trace of violet. */
    private static final Ramp BONE = Ramp.of("#6A6058", "#8C8278", "#ADA398", "#CBC2B6", "#E3DCD0", "#F6F1E8");
    private static final Ramp NIGHT = Ramp.of("#08080B", "#0F0F14", "#17171E", "#21212A", "#2E2E39", "#3E3E4C");
    /** Trim from dark to light, then the edge and the heart of the glow. */
    private static final Map<String, String[]> ELDERS = new LinkedHashMap<>(Map.of(
        "old_cinder", new String[] {"#5E1F12", "#8E3218", "#C24E22", "#E07A3A", "#E2601E", "#FFC070"},
        "grandmother_shell", new String[] {"#343D20", "#505D32", "#6E7F45", "#93A264", "#A9502F", "#F0A070"},
        "the_quiet_one", new String[] {"#352D4C", "#534871", "#7A6D9E", "#A79BC9", "#8374B8", "#E2D8FF"},
        "long_thunder", new String[] {"#1E3A57", "#2F5F86", "#4A8DB8", "#6FC7F2", "#3F94CC", "#CFF0FF"},
        "father_fathom", new String[] {"#431D30", "#6B2F42", "#A35E62", "#D8B7A6", "#2C6F78", "#7FE3E0"},
        "nine_swords", new String[] {"#3A1E14", "#5E3220", "#8A4B2A", "#B8693A", "#B5652E", "#FFD9A0"},
        "slow_winter", new String[] {"#33474F", "#5B7884", "#8FB6C8", "#C4DFE9", "#6FA9C4", "#F2FCFF"},
        "hold", new String[] {"#3E0B12", "#6B121C", "#9C1C28", "#CB3A3E", "#C4161F", "#FF8A76"},
        "hold_b", new String[] {"#0F0D12", "#1B181F", "#2A2530", "#40394A", "#C4161F", "#FF8A76"}));

    static {
        // One for each of the lands in Lands.java.
        ELDERS.put("shifter_red_forest", new String[] {"#4E0E0E", "#861818", "#D62828", "#F0645A", "#D62828", "#FFB4A8"});
        ELDERS.put("shifter_golden_plains", new String[] {"#6A4E10", "#9C7A1E", "#E8C547", "#FFE48A", "#E8C547", "#FFF6C8"});
        ELDERS.put("shifter_black_lakes", new String[] {"#17415A", "#236A8E", "#3FA7D6", "#7FD0F0", "#3FA7D6", "#CFF3FF"});
        ELDERS.put("shifter_caves", new String[] {"#2C2463", "#463C96", "#6A5ACD", "#998CEB", "#6A5ACD", "#E6DAFF"});
        ELDERS.put("shifter_white_grove", new String[] {"#4E4E5C", "#74748A", "#A9A9B8", "#D4D4E2", "#A9A9C8", "#FFFFFF"});
        ELDERS.put("shifter_black_spires", new String[] {"#1A1518", "#3A2A28", "#C24E16", "#FF9A4A", "#FF7A1C", "#FFE08A"});
        ELDERS.put("founder", new String[] {"#5A3E10", "#8E651C", "#D09A30", "#FFDF8A", "#F0AE2C", "#FFFDF2"});
    }

    /** The cloth of the look that is being painted. */
    private Ramp coat;

    @Override public String id() { return "keymaster"; }

    @Override public List<Look> looks() {
        return ELDERS.keySet().stream().map(e -> new Look(e, "keymaster_" + e, "keymaster_" + e + "_glow", 1)).toList();
    }

    @Override public void paint(Tex t, Look look, int frame) {
        String[] c = ELDERS.get(look.name());
        coat = look.name().equals("hold_b") ? OXBLOOD : look.name().startsWith("shifter") ? BONE : look.name().equals("founder") ? NIGHT : COAT;
        robe(t, Ramp.of(c[0], c[1], c[2], c[3]));
        mask(t, c[4], c[5]);
        keys(t);
    }

    /** Straight heavy folds that run the whole length of the robe. */
    private static double folds(Tex.Px p) {
        double h = Pattern.hash(p.fx, p.face.ordinal(), p.box.name.length());
        return h > 0.62 ? 1 : h < 0.3 ? -1 : 0;
    }

    /** Black cloth, trim down the front and along the hem, a brass belt and shoulders, bare grey fingers. */
    private void robe(Tex t, Ramp trim) {
        t.fill("pelvis,waist,ribs,mantle,collar,robe_*,arm_l,fore_l,cuff_l,thigh_l,shin_l,head", p -> coat.at(p.tone() + 0.06 + 0.006 * (p.y - 14) + (p.side() ? 0.12 * folds(p) : 0)));
        t.fill("robe_front_l,robe_side_l,robe_back_l", p -> {
            if (!p.side()) return p.face == Face.BOTTOM ? 0 : coat.step(1);
            // Long cuts in the hem, alike on both faces of the cloth.
            int cut = Math.floorMod((int) Math.floor(Math.abs(p.x) * 1.4 + Math.abs(p.z)), 4), end = p.fh - (cut == 1 ? 3 : cut == 2 ? 1 : 0);
            if (p.down >= end) return 0;
            if (p.box.name.equals("robe_front_l") && p.face == Face.FRONT && p.fx == 0) return trim.at(p.tone() + (p.fy % 4 == 1 ? 0.3 : 0.05));
            return p.down == p.fh - 5 ? trim.at(p.tone() - 0.05) : p.down > p.fh - 5 ? coat.at(p.tone() - 0.25) : Tex.KEEP;
        });
        t.fill("mantle", p -> p.side() && p.fy == 2 ? BRASS.at(p.tone() + (p.fx % 3 == 1 ? 0.3 : -0.05)) : Tex.KEEP);
        t.fill("cuff_l", p -> p.side() ? p.fy == 3 ? BRASS.at(p.tone() + 0.05) : p.fy == 0 ? trim.at(0.6) : Tex.KEEP : coat.step(0));
        t.fill("collar", p -> p.side() && p.fy == 0 || p.face == Face.TOP ? trim.at(p.tone() + 0.05) : Tex.KEEP);
        t.fill("shoulder_l", p -> BRASS.at(p.tone() - 0.05 + (p.side() && p.fy == 2 ? -0.3 : 0) + 0.14 * Pattern.patches(p.x, p.y, p.z, 2.5, 4)));
        t.fill("belt", p -> BRASS.at(p.side() ? p.tone() + (p.fx % 3 == 0 ? -0.35 : p.fy == 0 ? 0.12 : -0.08) : 0.1));
        t.fill("boot_l", p -> coat.at(p.tone() - 0.14 + (p.side() && p.fy == 0 ? 0.2 : 0)));
        t.fill("hand_l,fingers_l", p -> SKIN.at(p.tone() + (p.box.name.equals("fingers_l") && p.side() ? (p.fx == 1 ? -0.35 : 0) - 0.08 * p.fy : 0)));
        t.pens("a", hex(trim, 0), "b", hex(trim, 2), "c", hex(trim, 3), "g", "#B08D3C", "h", "#ECD38C", "k", "#17151C");
        // A strip of trim from throat to belt, with a small brass lock over the heart.
        t.stamp("mantle", Face.FRONT, 0, 0, "...bcb...", "...aba...");
        t.stamp("ribs", Face.FRONT, 0, 0, "", "", "", "..ghg..", "..gkg..", "..gkg..", "...b...", "...a...");
        t.stamp("waist", Face.FRONT, 0, 0, "..b..", "..a..", "..b..", "..a..", "..b..");
        // The spine shows through the back of the cloth: that is how thin he is.
        t.stamp("ribs", Face.BACK, 0, 0, "", "", "", "...g...", ".......", "...g...", ".......", "...g...");
    }

    private static String hex(Ramp r, int step) { return String.format("#%06X", r.step(step) & 0xFFFFFF); }

    /** The plate of a lock for a face. The light behind it is his only expression. */
    private static void mask(Tex t, String edge, String heart) {
        t.fill("mask,mask_low", p -> BRASS.at(p.tone() + 0.1 + 0.14 * Pattern.patches(p.x, p.y, p.z, 2.6, 6)));
        t.pens("k", "#17120C", "e", edge + "/" + edge, "h", heart + "/" + heart, "l", "#ECD38C", "d", "#6E5224");
        t.stamp("mask", Face.FRONT, 0, 0, "_ld.dl_", "l.....l", "..kkk..", ".khhhk.", "dkhhhkd", "..khk..");
        t.stamp("mask", Face.BACK, 0, 0, "_....._");
        t.fill("mask:left+right", p -> p.fy == 0 ? 0 : Tex.KEEP);
        t.stamp("mask_low", Face.FRONT, 0, 0, ".kek.", ".kek.", "keeek", "lkkkl", "_dld_");
        t.stamp("mask_low", Face.BACK, 0, 0, "", "", "", "", "_..._");
        t.fill("mask_low:left+right", p -> p.fy == 4 ? 0 : Tex.KEEP);
    }

    /** The ring with its five keys, the great key and the chain. */
    private static void keys(Tex t) {
        t.fill("key_ring", p -> {
            double r = Math.hypot(p.fx - 5, p.fy - 5);
            return r < 4.4 || r > 5.6 ? 0 : BRASS.at(0.62 - 0.045 * p.fy + (Math.floorMod(p.fx + p.fy, 5) == 0 ? 0.25 : 0));
        });
        t.fill("key_c_shaft,key_l_2_shaft", p -> BRASS.at(p.tone() + 0.08 + (p.fy % 3 == 2 ? -0.18 : 0)));
        t.pens("l", "#ECD38C", "m", "#B08D3C", "d", "#8F6F30");
        t.stamp("key_c_bit", Face.FRONT, 0, 0, "lml", "m__", "dm_");
        t.stamp("key_l_2_bit", Face.FRONT, 0, 0, "lm", "m_", "dm");
        t.stamp("key_c_bow", Face.FRONT, 0, 0, "lml", "m_m", "dmd");
        t.fill("great_shaft", p -> BRASS.at(p.tone() + (p.fy % 9 == 4 ? 0.25 : p.fy % 9 == 5 ? -0.2 : 0)));
        t.fill("great_collar", p -> BRASS.at(p.tone() + 0.15));
        openwork(t, "great_bit", "llll", "mmm_", "m___", "mmm_", "mm__", "dddd");
        openwork(t, "great_bow", "__llll__", "_lmmmml_", "lmd__dml", "lm____ml", "lm____ml", "lmd__dmm", "_mmmmmd_", "__dmmd__");
        for (String link : new String[] {"chain_a", "chain_b", "chain_a_side", "chain_b_side"}) {
            int shift = link.endsWith("side") ? 2 : 0; // the crossed sheet shows the links between
            t.fill(link, p -> link(p.fx - 1, p.fy + shift));
        }
        t.fill("chain_lock", p -> IRON.at(p.tone() + (p.side() && p.fy == 0 ? 0.2 : 0)));
        t.pens("k", "#17151C");
        t.stamp("chain_lock", Face.FRONT, 0, 0, "", ".kk.", ".kk.");
        t.stamp("chain_lock", Face.BACK, 0, 0, "", ".kk.", ".kk.");
    }

    /** A cut-out drawn on the front of a thin box and mirrored on its back. The narrow sides stay open where the picture is. */
    private static void openwork(Tex t, String box, String... rows) {
        t.stamp(box, Face.FRONT, 0, 0, rows);
        t.stamp(box, Face.BACK, 0, 0, List.of(rows).stream().map(r -> new StringBuilder(r).reverse().toString()).toArray(String[]::new));
        t.fill(box + ":left+right", p -> rows[p.fy].charAt(p.face == Face.LEFT ? p.box.w - 1 : 0) == '_' ? 0 : BRASS.at(0.4));
        t.fill(box + ":top", p -> rows[0].charAt(p.fx) == '_' ? 0 : BRASS.at(0.75));
        t.fill(box + ":bottom", p -> rows[rows.length - 1].charAt(p.fx) == '_' ? 0 : BRASS.at(0.25));
    }

    private static int link(int x, int y) {
        boolean face = y % 4 < 2;
        if (face ? x < 0 || x > 1 : x != 0) return 0;
        return IRON.at(face ? x == 0 ? 0.9 : 0.5 : 0.25);
    }
}
