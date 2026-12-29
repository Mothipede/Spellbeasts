package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * A gaunt fox the colour of dried blood, with black legs, a pale muzzle, green eyes and torn green skins. The veins are lit only in the "wind" look, so you
 * can tell at night when it rides the air. The rare one is as white as a bone that has lain in the sun, with black skins.
 */
public final class Kitefox implements Creature {
    private static final Ramp FUR = Ramp.of("#2B1512", "#48221A", "#6A3322", "#8A482B", "#A8623A");
    private static final Ramp PALE = Ramp.of("#5F5A50", "#8A8474", "#B0AA95", "#CFCAB3", "#E6E2CD");
    private static final Ramp WHITE = Ramp.of("#6F6E72", "#9C9B9B", "#C4C2BC", "#E0DED5", "#F5F3EA");
    private static final Ramp SOOT = Ramp.of("#0C0A0F", "#17141B", "#252029", "#37303C");
    private static final Ramp SKIN = Ramp.of("#38452A", "#4C5C36", "#637545", "#7D9058");
    private static final Ramp BLACK_SKIN = Ramp.of("#120F16", "#1E1923", "#2C2532", "#3D3444");
    private static final Ramp TOOTH = Ramp.of("#7A6A48", "#B39F73", "#DCCB9F", "#F3E8C8");
    private static final Ramp BONE = Ramp.of("#6E6350", "#A2957A", "#CFC3A5", "#EDE4CC");
    private static final Ramp CLOTH = Ramp.of("#3D0F12", "#641A1B", "#8C2824", "#AB3D31");
    private static final Ramp WOOD = Ramp.of("#3B2A1C", "#5A412B", "#7A5B3C", "#94744E");

    @Override public String id() { return "kitefox"; }

    @Override public List<Look> looks() {
        return List.of(new Look("usual", "kitefox", "kitefox_glow", 1), new Look("wind", "kitefox", "kitefox_wind_glow", 1),
            new Look("rare", "kitefox_rare", "kitefox_rare_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        return look.name().equals("rare") ? List.of() : List.of("spine_*", "stick_*", "cloth", "string", "tusk_*", "blade_*");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().equals("rare");
        coat(t, rare ? WHITE : FUR, rare);
        face(t, rare);
        claws(t);
        // The wreck and the bones are painted always, but only a rare one shows them.
        wreck(t);
        skins(t, rare, rare || look.name().equals("wind"));
    }

    /** Ribs and the bones of the back show through a thin coat, and the hair stands up in spikes along the whole spine. */
    private static void coat(Tex t, Ramp fur, boolean rare) {
        t.fill("*", p -> p.box.plane() ? 0 : fur.at(p.tone() + 0.08 - spine(p) - ribs(p) + 0.26 * Pattern.coat(p, 0.6, 4)));
        t.fill("chest:bottom,waist:bottom", p -> (rare ? WHITE : PALE).at(p.tone() + 0.05));
        t.fill("shin_l,paw_l,hock_l,foot_l,shank_l", p -> SOOT.at(p.tone() + 0.1));
        for (String crest : List.of("hackles", "mane")) t.fill(crest + ":left", p -> {
            int spike = Math.floorMod(p.back, 4), top = spike == 1 ? 0 : spike == 2 ? 1 : spike == 3 ? 3 : 2;
            return p.fy < top ? 0 : SOOT.at(0.15 + 0.16 * (p.fh - 1 - p.fy));
        });
        t.fringe("tail_hair:left", fur, true, 0.5);
        t.fringe("tail_mid_hair:left", fur, true, 0.5);
        t.fringe("cheek_l:left", rare ? WHITE : PALE, true, 0.75);
        // The end of the tail is a rag of skin on three quills.
        Ramp rag = rare ? BLACK_SKIN : SKIN;
        t.fill("tail_tip:top", p -> p.down > (p.fx % 3 == 1 ? 7 : p.fx % 3 == 2 ? 6 : 5) - (p.fx == 6 ? 2 : 0) || p.down < 2 && Math.abs(p.fx - 3.5) > 2 + p.down ? 0
            : p.fx % 3 == 1 ? SOOT.at(0.8) : rag.at(0.8 - 0.1 * p.down));
    }

    /** Soot along the back, and at the tail. */
    private static double spine(Tex.Px p) {
        String box = p.box.name;
        return box.startsWith("ear") ? 0 : p.face == Face.TOP && Math.abs(p.x) < 1.6 ? 0.35 : box.equals("tail_end") ? 0.3 : 0;
    }

    private static double ribs(Tex.Px p) {
        if (p.face != Face.LEFT && p.face != Face.RIGHT) return 0;
        return p.box.name.equals("chest") && p.back > 2 && p.back % 2 == 1 && p.fy > 1 ? 0.25 : p.box.name.equals("waist") ? 0.16 : 0;
    }

    /** A pale snout like a bare skull, wrinkled in a snarl, with black round eyes that burn. */
    private static void face(Tex t, boolean rare) {
        Ramp pale = rare ? BONE : PALE;
        String eye = rare ? "#E9FFF0/#D8FFE4" : "#C6F04A/#C6F85A";
        t.pens("k", "#0B090E", "p", rare ? "#CFC3A5" : "#B0AA95", "d", rare ? "#6E6350" : "#5F5A50", "r", "#6B1D22", "e", eye);
        if (rare) t.fill("skull:front+left+right,brow_l", p -> BONE.at(p.tone() + 0.1));
        t.stamp("skull", Face.FRONT, 0, 0, "...k...", "kkk.kkk", "kkkkkkk", "pkk.kkp");
        t.flanks("skull", 0, 0, "", "kkk", "kkkk", "pkk", "ppk");
        t.fill("brow_l", p -> p.face == Face.FRONT ? SOOT.at(rare ? 0.9 : 0.3) : Tex.KEEP);
        t.fill("eye_l", p -> Ramp.hex(eye.split("/")[0]));
        t.light("eye_l", p -> p.side() ? Ramp.hex(eye.split("/")[1]) : 0);
        t.fill("snout,snout_tip,bridge", p -> p.face == Face.BOTTOM ? Ramp.hex("#3A0F14") : pale.at(p.tone() + 0.14 + 0.2 * Pattern.coat(p, 0.4, 9)));
        t.flanks("snout", 0, 0, "d.d", ".d.", "rrr");
        t.flanks("snout_tip", 0, 0, "..d.", "rrrr");
        t.stamp("snout_tip", Face.FRONT, 0, 0, "...", "rkr");
        t.fill("nose", p -> Ramp.hex(p.up > 0.5 ? "#2A242E" : "#0B090E"));
        // Every second pixel is a tooth, above and below, so the rows bite into each other.
        t.fill("gums", p -> p.side() && p.face != Face.BACK && (p.face == Face.FRONT ? p.fx % 2 == 0 : p.back % 2 == 0) ? TOOTH.at(0.95) : 0);
        t.fill("teeth_low", p -> p.side() && p.face != Face.BACK && (p.face == Face.FRONT ? p.fx % 2 == 0 : p.back % 2 == 1) ? TOOTH.at(0.8) : 0);
        t.fill("jaw", p -> p.up > 0.5 ? Ramp.hex("#6B1D22") : pale.at(p.tone() - 0.05));
        t.fill("fang_l,tusk_l", p -> TOOTH.at(1 - 0.18 * p.fy));
        ears(t, rare);
    }

    /** Long and thin like a bat's, dark red inside, with bites out of the edges. */
    private static void ears(Tex t, boolean rare) {
        t.stamp("ear_l", Face.FRONT, 0, 0, "__k_", "_kk_", "_rkk", "krr_", "krrk", "_rrk", "krrk", "krrk", "krrk");
        t.fill("ear_l:back", p -> {
            int x = p.fw - 1 - p.fx;
            boolean gone = p.fy == 0 ? x != 2 : p.fy == 1 ? x == 0 || x == 3 : x == 0 && (p.fy == 2 || p.fy == 5) || x == 3 && p.fy == 3;
            return gone ? 0 : Tex.KEEP;
        });
        t.fill("ear_l:left+right+top", p -> p.up > 0.5 || p.fy < 2 || p.fy == 3 || p.fy == 5 ? 0 : SOOT.at(0.5));
    }

    private static void claws(Tex t) {
        t.fill("claw_l,toe_l", p -> p.face == Face.BACK || (!p.side() || p.face == Face.FRONT) && p.fx % 2 == 1 ? 0
            : p.side() && p.face != Face.FRONT ? TOOTH.at(0.25 + 0.2 * p.back) : TOOTH.at(0.25 + 0.2 * p.down));
    }

    /** Blades of bone, and a red kite broken over its back with the string still round its ribs. */
    private static void wreck(Tex t) {
        t.fill("spine_*,blade_l", p -> BONE.at(p.tone() + 0.25 - (p.side() && p.fh > 1 ? 0.06 * p.fy : 0)));
        t.fill("stick_*", p -> WOOD.at(p.tone() + 0.15));
        t.fill("cloth:front", p -> {
            // A diamond, of which the wind has left the upper part and some rags.
            double wide = p.fy < 5 ? 6 - 0.6 * p.fy : 6 - 1.0 * p.fy;
            boolean torn = Pattern.hash(p.fx / 2, p.fy, 8) < 0.16 + 0.07 * p.fy;
            return Math.abs(p.fx - 5.5) > wide || torn && p.fy > 0 ? 0 : CLOTH.at(0.85 - 0.08 * p.fy - (p.fx % 4 == 0 ? 0.25 : 0));
        });
        t.fill("string:left", p -> p.back == (p.fy / 2) % 3 ? BONE.at(0.7) : 0);
    }

    /** One sheet over two boxes: veins fan out from the flank, and the free edge hangs in rags between the paws. */
    private static void skins(Tex t, boolean rare, boolean wind) {
        Ramp skin = rare ? BLACK_SKIN : SKIN;
        t.fill("skin_l:top,hem_l:top", p -> outside(p) ? 0 : vein(p) ? Ramp.hex(rare ? "#6F8C80" : "#93B15C") : skin.at(0.95 - 0.07 * out(p)));
        t.light("skin_l:top,hem_l:top", p -> !wind || outside(p) || !vein(p) ? 0
            : Ramp.hex(rare ? out(p) < 7 ? "#D8FFE4" : "#8FD8B4" : out(p) < 7 ? "#E6FFB0" : "#B4E07A"));
    }

    /** Pixels from the flank. The sheets are folded at rest, so their place on the creature says nothing. */
    private static int out(Tex.Px p) {
        return p.fx + (p.box.name.startsWith("hem") ? 6 : 0);
    }

    /** The torn edge, and holes. */
    private static boolean outside(Tex.Px p) {
        int edge = p.down < 2 || p.down > 13 ? 11 : 10 - (int) (4 * Pattern.hash(p.down / 2, 3, 40));
        boolean hole = out(p) > 3 && !vein(p) && Pattern.hash(out(p) / 2, p.down / 2, 12) < 0.16;
        return out(p) > edge || hole;
    }

    /** A middle vein, and two to each paw. */
    private static boolean vein(Tex.Px p) {
        double side = Math.abs(p.down - 7.5);
        return side < 1 && p.down == 7 && out(p) > 0 || (int) side == 2 + out(p) / 3 || (int) side == 4 + out(p) / 3 && out(p) > 2;
    }
}
