package beasts;

import java.util.ArrayList;
import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Rare;
import kit.Tex;

/**
 * A big mountain fox: russet with black stockings, white throat and white tip to its brush. The veins in its skins show how much wind is in them:
 * faint while it glides ("wind"), bright when it is about to let go of it ("charged"). The rare one is pale as the snow line, and the second skins
 * are the dark foxes: a cross fox, and a silver fox for the rare one.
 */
public final class Kitefox implements Creature {
    /** The colours of one skin. */
    private record Coat(Ramp fur, Ramp back, Ramp bib, Ramp legs, Ramp skin, String vein, String eye) { }

    private static final Ramp CLAW = Ramp.of("#3A332F", "#5E544C", "#8C7F72", "#B8AB9A");

    private static final Coat RED = new Coat(Ramp.blend(6, "#5A2A15", "#9C4E22", "#CC7738"), Ramp.blend(5, "#4A2212", "#74371A", "#94502A"), Ramp.blend(5, "#A8937C", "#CDBCA4", "#E6DAC6"), Ramp.blend(4, "#1D1512", "#3B2B24"), Ramp.blend(4, "#3E2622", "#7A5145"), "#B48A74", "#F2A52E");
    private static final Coat CROSS = new Coat(Ramp.blend(6, "#3B3A3B", "#676461", "#94908A"), Ramp.blend(5, "#2C2B2D", "#4D4A49", "#6C6864"), Ramp.blend(5, "#7E7A74", "#A5A098", "#C6C1B7"), Ramp.blend(4, "#1A1A1C", "#36363A"), Ramp.blend(4, "#35343A", "#66646C"), "#97959C", "#F2A52E");
    private static final Coat PALE = new Coat(Ramp.blend(6, "#0C0C0E", "#1A1A1D", "#35353A"), Ramp.blend(5, "#08080A", "#121214", "#242428"), Ramp.blend(5, "#1F1F23", "#3A3A40", "#5A5B63"), Ramp.blend(4, "#07070A", "#161619"), Ramp.blend(4, "#141519", "#2B2E36"), "#BDE4F7", "#DDF4FF");
    private static final Coat SILVER = new Coat(Ramp.blend(6, "#141C2C", "#26344E", "#435878"), Ramp.blend(5, "#0F1522", "#1B263A", "#2F3F5A"), Ramp.blend(5, "#2E3D58", "#54688A", "#8199BA"), Ramp.blend(4, "#0A0F18", "#1B2434"), Ramp.blend(4, "#131D30", "#2E4362"), "#BDE4F7", "#DDF4FF");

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
        if (look.name().startsWith("rare")) storm(t, light);
    }

    /** The wind never leaves a rare one: it shines in the veins of its skins, along its hackles, in its eyes and at the end of its tail. */
    private static void storm(Tex t, int light) {
        int white = Ramp.hex("#CDEEFF");
        if (light == 0) {
            t.light("skin_l:top,hem_l:top", p -> isOutside(p) || !isVein(p) ? 0 : wind(out(p) / 16.0, 1));
            t.light("sail_1:left", p -> t.base[p.v * t.w + p.u] == Ramp.hex("#BDE4F7") ? Rare.dim(white, 0.75) : 0);
        }
        Rare.tips(t, "hackles:left", 3, white);
        Rare.tips(t, "rib_1", 3, white);
        t.fill("tail_tip", p -> Rare.dim(white, p.tone() * 0.6 + 0.4));
        t.light("tail_tip", p -> Rare.dim(white, p.tone() * 0.6 + (light > 0 ? 0.4 : 0.25)));
        t.light("eye_l:front+left+right", p -> t.base[p.v * t.w + p.u] == Ramp.hex("#DDF4FF") ? white : 0);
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
