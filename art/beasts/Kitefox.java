package beasts;

import java.util.ArrayList;
import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * A big mountain fox: russet with black stockings, white throat and white tip to its brush. The veins in its skins show how much wind is in them:
 * faint while it glides ("wind"), bright when it is about to let go of it ("charged"). The rare one is pale as the snow line, and the second skins
 * are the dark foxes: a cross fox, and a silver fox for the rare one.
 */
public final class Kitefox implements Creature {
    /** The colours of one skin. */
    private record Coat(Ramp fur, Ramp back, Ramp bib, Ramp legs, Ramp skin, String vein, String eye) { }

    private static final Ramp WHITE = Ramp.of("#9A8F86", "#C2B8AD", "#DED6CB", "#F1ECE3", "#FBF8F2");
    private static final Ramp SOOT = Ramp.of("#141014", "#1F1A1E", "#2D262A", "#3D3437");
    private static final Ramp CLAW = Ramp.of("#3A332F", "#5E544C", "#8C7F72", "#B8AB9A");

    private static final Coat RED = new Coat(Ramp.of("#5B2614", "#803818", "#A54D1E", "#C5672B", "#DC8640"), Ramp.of("#3F1D13", "#5B2817", "#79371B", "#964A22"),
        WHITE, SOOT, Ramp.of("#3E2622", "#573630", "#734A40", "#8F6153"), "#B48A74", "#F2A52E");
    private static final Coat CROSS = new Coat(Ramp.of("#33241D", "#4A3427", "#664833", "#866142", "#A67E58"), Ramp.of("#15110F", "#211A17", "#302622", "#43352D"),
        Ramp.of("#5B5048", "#7F7266", "#A39583", "#C2B5A0", "#D8CDB9"), SOOT, Ramp.of("#23201F", "#33302E", "#474340", "#5D5853"), "#8D8579", "#E8C24A");
    private static final Coat PALE = new Coat(Ramp.of("#77787F", "#9A9BA0", "#BDBDBF", "#D9D8D6", "#EFEEEA"), Ramp.of("#4C5059", "#666B75", "#838892", "#A2A6AD"),
        Ramp.of("#A9A9AB", "#C9C9C8", "#E2E1DD", "#F3F2EE", "#FFFFFF"), Ramp.of("#24262D", "#343740", "#474B55", "#5D626D"),
        Ramp.of("#2A3440", "#3B4856", "#50606F", "#687A8A"), "#93A9B8", "#7FC4E8");
    private static final Coat SILVER = new Coat(Ramp.of("#131419", "#1E2027", "#2B2E37", "#3D414C", "#5A5F6C"), Ramp.of("#4A4E59", "#696E7A", "#8E939E", "#B9BDC4"),
        Ramp.of("#3B3E48", "#575B66", "#7C818C", "#A5A9B1", "#CACDD2"), Ramp.of("#0C0D11", "#14151A", "#1E2026", "#2B2D35"),
        Ramp.of("#1C2230", "#2A3344", "#3C475B", "#525F75"), "#7F93AB", "#F0D070");

    @Override public String id() { return "kitefox"; }

    @Override public List<Look> looks() {
        List<Look> looks = new ArrayList<>();
        for (String skin : List.of("", "b", "rare", "rare_b")) {
            String file = skin.isEmpty() ? "kitefox" : "kitefox_" + skin, name = skin.isEmpty() ? "" : skin + "_";
            looks.add(new Look(skin.isEmpty() ? "usual" : skin, file, file + "_glow", 1));
            looks.add(new Look(name + "wind", file, file + "_wind_glow", 1));
            looks.add(new Look(name + "charged", file, file + "_charged_glow", 1));
        }
        return looks;
    }

    @Override public List<String> hidden(Look look) {
        return look.name().startsWith("rare") ? List.of() : List.of("rib_*", "sail_*");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        Coat coat = switch (look.base()) { case "kitefox_b" -> CROSS; case "kitefox_rare" -> PALE; case "kitefox_rare_b" -> SILVER; default -> RED; };
        coat(t, coat);
        face(t, coat);
        claws(t);
        int light = look.name().endsWith("charged") ? 2 : look.name().endsWith("wind") ? 1 : 0;
        skins(t, coat, light);
        sails(t, coat, light);
    }

    /** Thick winter fur, darker down the back, and white from the chin to the belly. */
    private static void coat(Tex t, Coat c) {
        t.fill("*", p -> p.box.plane() ? 0 : fur(p, isBack(p) ? c.back : c.fur));
        t.fill("chest:bottom,waist:bottom,ruff:bottom", p -> fur(p, c.bib));
        // The bib ends in points, like hair does.
        t.fill("ruff:front", p -> Math.abs(p.x) < 3.6 - (p.fy % 3 == 2 ? 1 : 0) ? fur(p, c.bib) : Tex.KEEP);
        t.fill("chest:front", p -> Math.abs(p.x) < 3 ? fur(p, c.bib) : Tex.KEEP);
        t.fill("ruff:left+right", p -> p.down > 5 + (p.back % 3 == 1 ? 1 : 0) - (p.back < 2 ? 2 : 0) ? fur(p, c.bib) : Tex.KEEP);
        // Black stockings with a ragged upper end.
        t.fill("shin_l,paw_l,hock_l,foot_l", p -> fur(p, c.legs));
        t.fill("arm_l,shank_l", p -> p.side() && p.down > p.fh - 4 + (p.fx % 3 == 1 ? 1 : p.fx % 3 == 2 ? -1 : 0) ? fur(p, c.legs) : Tex.KEEP);
        t.fill("hackles:left", p -> {
            int top = Math.floorMod(p.back, 3) == 1 ? 0 : 1;
            return p.fy < top || p.back == 0 && p.fy < 2 || p.back > p.fw - 3 && p.fy < 2 ? 0 : c.back.at(0.75 - 0.2 * p.fy);
        });
        // Three pointed locks on each cheek, the middle one the longest.
        t.fill("cheek_l:left", p -> p.fy > new int[] {3, 5, 7, 5, 4, 2}[p.back] ? 0 : (p.fy < 2 ? c.fur : c.bib).at(0.9 - 0.07 * p.fy - (p.back % 2 == 0 ? 0.12 : 0)));
        t.fill("tail_tip", p -> fur(p, c.bib));
        t.fill("tail_end", p -> p.back + p.down % 2 > 4 && p.face != Face.FRONT && p.face != Face.BACK || p.face == Face.BACK ? fur(p, c.bib) : fur(p, c.back));
    }

    private static int fur(Tex.Px p, Ramp ramp) {
        return ramp.at(p.tone() + 0.1 + 0.24 * Pattern.coat(p, 0.55, 4));
    }

    /** The dark saddle, with an uneven lower edge. */
    private static boolean isBack(Tex.Px p) {
        String box = p.box.name;
        if (!List.of("chest", "waist", "rump", "ruff", "tail", "tail_mid").contains(box)) return false;
        return p.face == Face.TOP || (p.face == Face.LEFT || p.face == Face.RIGHT) && p.down < 1 + (p.back % 4 == 1 ? 1 : 0);
    }

    /** A long muzzle, white below, with a dark line from the eye to the nose, and eyes that look forward from under a heavy brow. */
    private static void face(Tex t, Coat c) {
        t.fill("skull:left+right", p -> p.down > 3 && p.back + (p.down - 4) < 6 ? fur(p, c.bib) : Tex.KEEP);
        t.fill("skull:front", p -> p.down > 4 && Math.abs(p.x) > 2 ? fur(p, c.bib) : Tex.KEEP);
        t.fill("skull:bottom,snout:bottom,snout_tip:bottom", p -> fur(p, c.bib));
        t.fill("snout:left+right+front", p -> p.down > 1 ? fur(p, c.bib) : Tex.KEEP);
        t.fill("snout_tip:left+right+front", p -> p.down > 0 ? fur(p, c.bib) : Tex.KEEP);
        t.pens("k", "#120E10", "l", "#2A2024");
        t.flanks("snout", 0, 0, "...l", "..ll");
        t.stamp("snout_tip", Face.FRONT, 0, 0, "....", ".kk.", ".ll.");
        t.fill("nose", p -> Ramp.hex(p.up > 0.5 ? "#3A3136" : "#151114"));
        t.fill("brow_l", p -> fur(p, c.back));
        // The eye itself is small: amber towards the outside, a black pupil towards the nose, and a dark lid below.
        t.fill("eye_l", p -> Ramp.hex("#120E10"));
        t.fill("eye_l:front,eye_l:left+right", p -> p.fy == 0 && (p.face == Face.FRONT ? p.x > 0 == p.fx < 1 : p.back == 0) ? Ramp.hex(c.eye) : Tex.KEEP);
        t.fill("jaw", p -> p.face == Face.TOP ? Ramp.hex("#7A3B40") : fur(p, c.bib));
        t.light("eye_l:front", p -> t.base[p.v * t.w + p.u] == Ramp.hex(c.eye) ? dim(Ramp.hex(c.eye), 0.75) : 0);
        // Ears: black behind, pale hair inside.
        t.fill("ear_l,ear_tip_l", p -> fur(p, c.legs));
        t.fill("ear_l:front", p -> p.fx > 0 && p.fx < 3 ? c.bib.at(0.55 - 0.1 * p.fy) : fur(p, c.fur));
        t.fill("ear_tip_l:front", p -> p.fy > 1 ? c.bib.at(0.35) : fur(p, c.legs));
    }

    private static void claws(Tex t) {
        t.fill("claw_l,toe_l", p -> p.face == Face.BACK || (!p.side() || p.face == Face.FRONT) && p.fx % 2 == 1 ? 0 : CLAW.at(0.3 + 0.25 * (p.side() ? 1 : p.down)));
    }

    /** One sheet over two boxes: dark veins fan out from the flank to the paws, and the edge is drawn in between them. */
    private static void skins(Tex t, Coat c, int light) {
        t.fill("skin_l:top,hem_l:top", p -> isOutside(p) ? 0 : isVein(p) ? Ramp.hex(c.vein) : c.skin.at(0.95 - 0.05 * out(p) - (p.down % 4 == 0 ? 0.1 : 0)));
        if (light > 0) t.light("skin_l:top,hem_l:top", p -> isOutside(p) || !isVein(p) ? 0 : wind(out(p) / 16.0, light));
    }

    /** Pixels from the flank. The sheets are folded at rest, so their place on the creature says nothing. */
    private static int out(Tex.Px p) {
        return p.fx + (p.box.name.startsWith("hem") ? 8 : 0);
    }

    /** The free edge is a curve from paw to paw. */
    private static boolean isOutside(Tex.Px p) {
        double middle = 1 - Math.abs(p.down - 10.5) / 10.5;
        return out(p) > 15.5 - 4.5 * Math.sin(Math.PI / 2 * middle);
    }

    /** One in the middle, and two that run to each paw. */
    private static boolean isVein(Tex.Px p) {
        double side = Math.abs(p.down - 10.5);
        return p.down == 10 && out(p) > 1 || (int) side == 3 + out(p) / 3 || (int) side == 6 + out(p) / 4 && out(p) > 2;
    }

    /** What only the rare one has: a spar, and a sheet of the same skin behind it that is widest halfway up. */
    private static void sails(Tex t, Coat c, int light) {
        t.fill("rib_1", p -> c.legs.at(p.tone() + 0.2));
        t.fill("sail_1:left", p -> {
            int up = p.fh - 1 - p.fy;
            boolean vein = (up - p.back / 3) % 4 == 2;
            if (p.back > sailWidth(up)) return 0;
            return vein ? Ramp.hex(c.vein) : c.skin.at(0.85 - 0.06 * p.back);
        });
        if (light > 0) t.light("sail_1:left", p -> t.base[p.v * t.w + p.u] == Ramp.hex(c.vein) ? wind(p.back / 8.0, light) : 0);
        if (light > 1) t.light("rib_1", p -> p.side() ? wind(1 - p.fy / 12.0, 2) : 0);
    }

    private static double sailWidth(int up) {
        return up < 7 ? 7.5 - 0.3 * Math.abs(up - 4) : 7 - 1.7 * (up - 6);
    }

    /** The light of the wind: nearly white at the root, blue towards the edge. */
    private static int wind(double out, int light) {
        int full = Ramp.hex(out < 0.35 ? "#EAF8FF" : out < 0.7 ? "#BDE4F7" : "#8CC4E4");
        return light == 2 ? full : dim(full, 0.38);
    }

    private static int dim(int colour, double by) {
        return 0xFF000000 | (int) ((colour >> 16 & 255) * by) << 16 | (int) ((colour >> 8 & 255) * by) << 8 | (int) ((colour & 255) * by);
    }
}
