package beasts;

import java.util.ArrayList;
import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * A stag in the rut: black with the peat it has rolled in, scarred by others of its kind, with raw antlers. The velvet on them hangs in
 * bloody rags, and the game hides it from the bottom up as it loses health. A rare one is grey with age.
 */
public final class MendingStag implements Creature {
    private static final Ramp COAT = Ramp.of("#1C1412", "#2B1E19", "#3D2A21", "#533A2B", "#6E4F39");
    private static final Ramp OLD = Ramp.of("#1D1A1A", "#2C2827", "#413B38", "#5B534D", "#7B7268");
    private static final Ramp MANE = Ramp.of("#120D0C", "#1E1613", "#2D201A", "#3F2D23");
    private static final Ramp PALE = Ramp.of("#54483C", "#776755", "#9A8871", "#B8A78D");
    private static final Ramp ANTLER = Ramp.of("#4A382A", "#6E5640", "#9A8064", "#C8B391", "#EBDFC4");
    private static final Ramp VELVET = Ramp.of("#3A0F10", "#5C1816", "#84261F", "#A83A2C");
    private static final Ramp BONE = Ramp.of("#5E5648", "#8F8570", "#BDB398", "#DCD4BC");
    private static final Ramp WOOD = Ramp.of("#4A3422", "#6B4D31", "#8C6944");

    private static final List<String> RARE = List.of("rival*", "shaft_*", "feather_*", "vane_*");

    @Override public String id() { return "mending_stag"; }

    @Override public List<Look> looks() {
        return List.of(new Look("stag", "mending_stag", "mending_stag_glow", 1), new Look("half its health", "mending_stag", "mending_stag_glow", 1),
            new Look("rare", "mending_stag_rare", "mending_stag_rare_glow", 1), new Look("asleep", "mending_stag_asleep", null, 1));
    }

    /** The same parts that the game hides. */
    @Override public List<String> hidden(Look look) {
        List<String> boxes = new ArrayList<>(look.name().equals("rare") ? List.of() : RARE);
        if (look.name().equals("half its health")) boxes.addAll(List.of("velvet_low*", "velvet_mid*"));
        return boxes;
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean isRare = look.name().equals("rare");
        coat(t, isRare ? OLD : COAT, isRare);
        face(t, look.name().equals("asleep"), isRare);
        antlers(t);
        trophies(t, isRare);
    }

    /** Dark all over and darkest below, where it has lain in the mud, which has dried pale on its legs. */
    private static void coat(Tex t, Ramp coat, boolean isRare) {
        t.fill("chest,hump,loin,rump,neck,skull,brow,snout,bridge,jaw,ear_l,arm_l,thigh_l,shin_l,shank_l,cannon_l,pastern_l,tail", p -> {
            double tone = p.tone() + 0.1 + 0.018 * (p.y - 18) + 0.2 * Pattern.coat(p, 0.7, 4);
            if (p.box.name.equals("rump") && p.face == Face.BACK && Math.abs(p.x) < 3.5 && p.down < 7) return PALE.at(tone - 0.2);
            if (p.box.name.equals("tail")) return MANE.at(tone + 0.2);
            if (p.box.part.name.matches("shin_l|hock_l|hoof_l") && p.y < 7) return Pattern.hash(p.u, p.v / 2, 5) > 0.55 ? PALE.at(tone - 0.25) : MANE.at(tone + 0.1);
            if (p.box.name.equals("thigh_l") && !p.side()) tone -= 0.2;
            return coat.at(tone);
        });
        t.fill("hoof_l,hoof_back_l", p -> Ramp.hex(p.down == 0 && p.side() ? "#3A302A" : p.up > 0.5 ? "#2A221E" : "#171210"));
        t.fill("mane", p -> (isRare ? OLD : MANE).at(p.tone() - (isRare ? 0.15 : -0.1) + 0.3 * Pattern.coat(p, 0.8, 7)));
        t.fringe("mane_front:front", MANE, true, 0.6);
        t.fringe("brisket:left", MANE, true, 0.5);
        t.fringe("shag_l:left", MANE, true, 0.7);
        t.fill("mane_throat:left", p -> p.back < (p.fy % 3 == 0 ? 0 : p.fy % 3 == 1 ? 1 : 2) ? 0 : MANE.at(0.75 - 0.03 * p.fy));
        t.fill("nape:left", p -> p.back > (p.fy % 3 == 1 ? 2 : p.fy % 3) ? 0 : MANE.at(0.7));
        t.fill("ridge:left", p -> p.fy < 1 + Math.floorMod(p.back * 7, 3) - (p.back > 6 ? 0 : 1) ? 0 : MANE.at(0.75));
        // Long scars from other antlers, healed pale, three and two next to each other.
        t.fill("loin:left+right,rump:left+right,chest:left+right", p -> {
            int slant = p.back - p.down / 2;
            boolean isRump = p.box.name.equals("rump"), isChest = p.box.name.equals("chest");
            boolean isCut = isRump ? slant == 1 && p.down > 1 && p.down < 6 : isChest ? slant == 3 && p.down > 2 && p.down < 7 : (slant == 0 || slant == 3) && p.down > 0 && p.down < 6;
            return isCut ? Ramp.hex(isChest ? "#7C4438" : "#8A6A5B") : Tex.KEEP;
        });
    }

    /** A scowl over deep eyes that throw the light back, a wet black nose, and foam at the mouth. */
    private static void face(Tex t, boolean asleep, boolean isRare) {
        t.fill("snout", p -> p.z < -17 ? MANE.at(p.tone() + 0.05) : Tex.KEEP);
        t.fill("nose", p -> Ramp.hex(p.up > 0.5 ? "#3A3130" : p.face == Face.FRONT && (p.fx == 0 || p.fx == 3) ? "#050404" : "#1B1514"));
        t.fill("brow", p -> MANE.at(p.tone() + 0.15));
        t.pens("k", "#080606", "g", asleep ? "#080606" : "#E4F7B8/#D6F29A", "w", "#B9AD9A", "d", "#2B211D");
        t.flanks("skull", 0, 2, "kkkk", "kggk", ".kk.");
        t.flanks("snout", 0, 3, "wdwdwww");
        t.fill("jaw", p -> p.up > 0.5 ? Ramp.hex("#4A1A18") : p.face == Face.FRONT ? PALE.at(0.7) : PALE.at(p.tone() - 0.1));
        t.stamp("ear_l", Face.FRONT, 0, 1, ".k.", ".k.", ".k.", ".k.");
        // One ear has been torn in a fight.
        t.stamp("ear_l", Face.FRONT, 0, 0, "_._");
        t.stamp("ear_l", Face.BACK, 0, 0, "_._");
        if (isRare) t.flanks("skull", 0, 1, "..w", "", "", "...w");
    }

    /** Dark and grooved at the root, polished to bone at the points, with blood where the velvet has just come off. */
    private static void antlers(Tex t) {
        t.fill("beam_l,beam_mid_l,beam_high_l", p -> {
            double height = p.box.name.equals("beam_l") ? 0.15 : p.box.name.equals("beam_mid_l") ? 0.4 : 0.62;
            boolean isRaw = Pattern.hash(p.fx / 2, p.fy / 3, p.box.name.length()) > 0.68;
            return isRaw ? VELVET.at(p.tone() + 0.3) : ANTLER.at(height + 0.3 * p.tone() + (p.fx % 2 == 0 ? 0.08 : -0.08));
        });
        t.fill("brow_l,bez_l,trez_l,tine_front_l,crown_l,crown_out_l", p -> {
            double toTip = p.side() ? 1 - (double) p.down / p.fh : 1;
            return ANTLER.at(0.35 + 0.7 * toTip);
        });
        t.fill("velvet_*", p -> {
            // Rags: some threads reach further down than others.
            int length = p.fh - (int) (Pattern.hash(p.fx, p.box.name.length(), 9) * 5);
            boolean isHole = p.fy > 2 && Pattern.hash(p.fx, p.fy, 13) > 0.84;
            return p.fy >= length || isHole ? 0 : VELVET.at(0.95 - 0.09 * p.fy + 0.25 * (Pattern.hash(p.fx, p.fy / 2, 3) - 0.5));
        });
    }

    /** The arrows, and a weathered skull with the same light in its sockets. */
    private static void trophies(Tex t, boolean isRare) {
        t.fill("shaft_a", p -> WOOD.at(p.tone() + 0.1));
        t.fill("feather_a,vane_a", p -> Math.floorMod(p.fx - p.fy, 4) == 3 || p.fx == 1 ? Ramp.hex("#8B847A") : Ramp.hex(p.fy < 1 ? "#D8D2C4" : "#B9B1A2"));
        t.fill("rival,rival_snout", p -> BONE.at(p.tone() + 0.1 + 0.2 * Pattern.patches(p.x, p.y, p.z, 2, 5)));
        t.fill("rival_beam_*,rival_tine_*,rival_top_*", p -> BONE.at(p.tone() - 0.1 + 0.2 * Pattern.bristle(p.fx, p.fy, 3)));
        t.pens("k", "#0B0908", "g", isRare ? "#0B0908/#7FA05A" : "#0B0908", "t", "#DCD4BC", "d", "#5E5648");
        t.flanks("rival", 0, 1, ".kkk", ".kgk", ".kkk");
        t.flanks("rival_snout", 0, 0, "kk", ".k", "tdtdt");
        t.stamp("rival_snout", Face.FRONT, 0, 0, "kddk", "k..k", "tddt");
    }
}
