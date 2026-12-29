package beasts;

import java.util.ArrayList;
import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Red deer whose antlers are in leaf. The leaves are its health: the game hides them from the bottom up, and they glow like its eyes. */
public final class MendingStag implements Creature {
    private static final Ramp COAT = Ramp.of("#5C3C27", "#7A5235", "#956A42", "#AD7E4F", "#C29664", "#D6B17F");
    private static final Ramp HIND = Ramp.of("#6B4E38", "#866549", "#A07C5B", "#B8946F", "#CCAC87", "#DEC4A1");
    private static final Ramp MANE = Ramp.of("#3F2A1E", "#543828", "#6B4A33", "#835D40", "#9A7250");
    private static final Ramp CREAM = Ramp.of("#A28A6B", "#C4AF8E", "#DCCBAB", "#EFE0C2");
    private static final Ramp BARK = Ramp.of("#43352A", "#5C4939", "#776048", "#937A5C", "#AE9675");

    @Override public String id() { return "mending_stag"; }

    @Override public List<Look> looks() {
        return List.of(new Look("stag", "mending_stag", "mending_stag_glow", 1), new Look("stag, half its health", "mending_stag", "mending_stag_glow", 1),
            new Look("stag, last leaves gone", "mending_stag", "mending_stag_glow", 1), new Look("hind", "mending_hind", "mending_stag_glow", 1),
            new Look("asleep", "mending_stag_asleep", "mending_stag_asleep_glow", 1), new Look("hind, asleep", "mending_hind_asleep", null, 1));
    }

    /** The same parts the game hides: leaves as health falls, and everything on the head and neck that a hind doesn't have. */
    @Override public List<String> hidden(Look look) {
        List<String> parts = switch (look.name()) {
            case "stag", "asleep" -> List.of();
            case "stag, half its health" -> List.of("leaf_low", "leaf_mid");
            case "stag, last leaves gone" -> List.of("leaf_low", "leaf_mid", "leaf_top");
            default -> List.of("leaf_low", "leaf_mid", "leaf_top", "beam", "brow", "beam_high", "tine", "crown_front", "crown_back", "mane");
        };
        List<String> boxes = new ArrayList<>();
        for (String p : parts) for (String side : new String[] {"_l", "_r"}) {
            if (p.startsWith("leaf")) boxes.addAll(List.of(p + "_a" + side, p + "_b" + side));
            else boxes.add(p + side);
        }
        if (parts.contains("mane")) boxes.addAll(List.of("mane", "mane_front", "mane_throat"));
        return boxes;
    }

    @Override public void scar(Tex t) { t.scar("chest", 1, 2, "#F0DCC8"); }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean hind = look.name().startsWith("hind"), asleep = look.name().endsWith("asleep");
        coat(t, hind ? HIND : COAT, hind);
        face(t, asleep);
        // A hind has no leaves to dim, and nothing else of her glows once her eyes are shut.
        if (!hind || !asleep) antlers(t, asleep);
    }

    /** Warm on the back, pale below, with a cream rump that flashes when it turns away, and dark lower legs. */
    private static void coat(Tex t, Ramp coat, boolean hind) {
        t.fill("chest,withers,loin,rump,neck,skull,snout,jaw,ear_l,arm_l,thigh_l,shin_l,shank_l,cannon_l,pastern_l,tail", p -> {
            // The mane throws shade on the neck, but a hind has none, so the neck is painted as if it stood free.
            double tone = p.tone() + 0.05 + (p.box.name.equals("neck") ? 0.4 * p.shade : 0) + 0.012 * (p.y - 18) + 0.12 * Pattern.coat(p, 0.6, 4);
            boolean trunk = p.box.name.equals("chest") || p.box.name.equals("loin") || p.box.name.equals("rump");
            if (trunk && p.up < -0.5) return CREAM.at(tone + 0.2);
            if (trunk && p.down >= p.fh - 1 - p.fx % 3 / 2) tone += 0.24;
            if (p.box.name.equals("thigh_l") && (!p.side() || p.face == Face.FRONT)) tone -= 0.25;
            if (p.box.name.equals("rump") && p.face == Face.BACK && Math.abs(p.x) < 4 && p.down < 8 || p.box.name.equals("tail")) return CREAM.at(tone + (p.face == Face.BACK ? 0.15 : 0.3));
            if (hind && spotted(p)) return CREAM.at(tone + 0.25);
            if (p.y < 12 && p.box.part.name.matches("shin_l|shank_l|hock_l|hoof_l")) tone -= 0.16;
            return coat.at(tone);
        });
        t.fill("chest:top,withers:top,loin:top,rump:top,nape", p -> Math.abs(p.x) < 1 ? coat.at(p.tone() - 0.32) : Tex.KEEP);
        t.fill("hoof_l,hoof_back_l", p -> Ramp.hex(p.down == 0 && p.side() ? "#4A3C33" : p.up > 0.5 ? "#3B2F28" : "#2C2320"));
        t.fill("mane", p -> MANE.at(p.tone() + 0.05 + 0.2 * Pattern.coat(p, 0.8, 7)));
        // The pale throat shows between the ears and the dark chest.
        t.fill("mane:front", p -> p.fy < 5 - Math.abs(p.fx - 3.5) * 0.8 ? CREAM.at(0.75 - 0.06 * p.fy) : Tex.KEEP);
        t.fringe("mane_front:front", MANE, true, 0.7);
        t.fringe("brisket:left", MANE, true, 0.6);
        t.fill("mane_throat:left", p -> p.back < (p.fy % 3 == 0 ? 0 : p.fy % 3 == 1 ? 1 : 2) ? 0 : MANE.at(0.62 - 0.03 * p.fy));
        t.fill("nape:left", p -> p.back > (p.fy % 3 == 1 ? 1 : 0) ? 0 : MANE.at(0.55));
        t.fill("neck:front", p -> CREAM.at(0.75 - 0.03 * p.fy - (p.fx % 5 == 0 ? 0.25 : 0)));
    }

    /** Two staggered rows of fawn spots along the hind's flanks. */
    private static boolean spotted(Tex.Px p) {
        return (p.box.name.equals("chest") || p.box.name.equals("loin") || p.box.name.equals("rump") || p.box.name.equals("thigh_l")) && p.side()
            && p.face != Face.FRONT && (p.fy == 2 && p.fx % 4 == 1 || p.fy == 4 && p.fx % 4 == 3);
    }

    /** Dark muzzle, pale chin and eye ring, and green light in the eyes. Asleep, only a dark line is left of the eye. */
    private static void face(Tex t, boolean asleep) {
        t.pens("k", "#1E1714", "g", asleep ? "#1E1714" : "#A9E39A/#8FDE84", "c", "#DCCBAB", "d", "#5C4030", "n", "#2B211D", "l", "#4A3A33", "p", "#C9A48C");
        t.flanks("skull", 0, 0, "", ".cc", "ckg", ".kk", "..c");
        t.flanks("snout", 0, 0, "ddd", "dd", "ddd", "ccccc");
        t.stamp("snout", Face.TOP, 0, 0, ".dd.", ".dd.", "dddd", "dddd", "dddd");
        t.stamp("snout", Face.FRONT, 0, 0, "dddd", "dddd", "cccc", "cccc");
        t.fill("nose", p -> Ramp.hex(p.up > 0.5 ? "#4A3A33" : "#1E1714"));
        t.fill("jaw", p -> CREAM.at(p.tone() + 0.1));
        t.stamp("ear_l", Face.FRONT, 0, 1, ".p.", ".p.", ".p.");
        t.stamp("ear_l", Face.FRONT, 0, 0, "_._");
        t.stamp("ear_l", Face.BACK, 0, 0, "_._");
    }

    /** Bark with a little moss at the root, and sprays of small leaves with a blossom here and there. The leaves dim while it sleeps. */
    private static void antlers(Tex t, boolean asleep) {
        t.fill("beam_*,brow_l,tine_l,crown_*", p -> BARK.at(p.tone() + 0.12 + 0.12 * Pattern.bristle(p.fx, p.fy, 3)));
        t.pens("d", "#3F7A44", "g", "#58A457", "G", asleep ? "#5CAE5A/#24502A" : "#6FCB6A/#6FCB6A", "p", "#F2A7C3", "y", "#F7DDA0", "b", "#776048");
        t.stamp("leaf_low_a_l", Face.FRONT, 0, 0, "_______", "_GG____", "_ggd___", "__d__GG", "GG__ggd", "ggd__d_");
        t.stamp("leaf_low_b_l", Face.LEFT, 0, 0, "____GG_", "_p__ggd", "pyp__d_", "_p_____", "__GG___", "_dggd__");
        t.stamp("leaf_top_a_l", Face.FRONT, 0, 0, "__GG_p_", "_dggpyp", "GG_d_p_", "ggd__GG", "_d__dgg", "_____d_");
        t.stamp("leaf_top_b_l", Face.LEFT, 0, 0, "___GG__", "GG_ggd_", "ggd_d__", "_d__GG_", "____ggd", "__G__d_");
    }
}
