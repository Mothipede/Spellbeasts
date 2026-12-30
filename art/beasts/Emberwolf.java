package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Charred wolf with fire showing through its ribs, black or rust brown. The flames exist only in the glow layer, so a
 * soaked wolf loses them by itself. The fire of a rare one is blue.
 */
public final class Emberwolf implements Creature {
    private static final Ramp COAT = Ramp.blend(5, "#121011", "#2A2526", "#4E4646");
    private static final Ramp WET = Ramp.of("#0F0D0D", "#161312", "#1E1A19", "#2A2524", "#3E3937");
    private static final Ramp FIRE = Ramp.of("#C22F12", "#E8421A", "#FF7A1F", "#FFB347", "#FFE08A");
    private static final Ramp WHITE_FIRE = Ramp.of("#FFC873", "#FFE3A1", "#FFF3C4", "#FFFFFF", "#FFFFFF");

    /** The rare one burns so hot that it is blue, and its coat has gone to ash. */
    private static final Ramp BLUE_FIRE = Ramp.blend(5, "#1230B8", "#2460F0", "#58A8FF", "#D8F2FF");
    private static final Ramp ASH = Ramp.blend(5, "#07070A", "#13141A", "#2C2F3A");

    /** The second skin: the dark red of netherrack, with a deeper fire. */
    private static final Ramp RED_COAT = Ramp.blend(5, "#4A1C18", "#85392F", "#BC6652");
    private static final Ramp RED_FIRE = Ramp.of("#8E1410", "#CC2A14", "#F2541B", "#FF8F2E", "#FFD36B");
    /** The second rare skin: black as blackstone, with the fire of the soul sand valleys. */
    private static final Ramp BLACK_COAT = Ramp.blend(5, "#25262B", "#4C4E56", "#85878F");
    private static final Ramp SOUL_FIRE = Ramp.blend(5, "#4A78D8", "#8CBCFF", "#D4ECFF", "#FFFFFF");

    @Override public String id() { return "emberwolf"; }

    @Override public List<Look> looks() {
        return List.of(new Look("packmate", "emberwolf", "emberwolf_glow", 4), new Look("leader", "emberwolf", "emberwolf_leader_glow", 4),
            new Look("soaked", "emberwolf_soaked", null, 1), new Look("rare", "emberwolf_rare", "emberwolf_rare_glow", 4), new Look("asleep", "emberwolf_asleep", "emberwolf_asleep_glow", 1),
            new Look("rare, asleep", "emberwolf_rare_asleep", "emberwolf_rare_asleep_glow", 1), new Look("asleep, second skin", "emberwolf_b_asleep", "emberwolf_b_asleep_glow", 1),
            new Look("rare, asleep, second skin", "emberwolf_rare_b_asleep", "emberwolf_rare_b_asleep_glow", 1),
            new Look("packmate, second skin", "emberwolf_b", "emberwolf_b_glow", 4), new Look("leader, second skin", "emberwolf_b", "emberwolf_leader_b_glow", 4),
            new Look("rare, second skin", "emberwolf_rare_b", "emberwolf_rare_b_glow", 4));
    }

    @Override public List<String> hidden(Look look) {
        return look.name().startsWith("rare") ? List.of() : List.of("spine_high", "mane_high", "tail_high", "hackles*");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean wet = look.name().equals("soaked"), asleep = look.name().contains("asleep"), rare = look.name().startsWith("rare"),
            second = look.name().endsWith("second skin");
        coat(t, wet ? WET : rare ? second ? BLACK_COAT : ASH : second ? RED_COAT : COAT);
        face(t, wet, rare);
        if (wet) return;
        embers(t, asleep, rare, second);
        if (asleep) {
            eyesShut(t, rare);
            return;
        }
        flames(t, rare ? second ? SOUL_FIRE : BLUE_FIRE : look.name().startsWith("leader") ? WHITE_FIRE : second ? RED_FIRE : FIRE, frame);
    }

    /** Burnt fur: light backs and shoulders, black belly and feet, and ragged fringes. */
    private static void coat(Tex t, Ramp coat) {
        t.fill("*", p -> p.box.plane() ? 0 : coat.at(p.tone() + 0.06 + 0.014 * (p.y - 8) + 0.1 * Pattern.coat(p, 0.7, 4)));
        t.fringe("ruff_fringe:front,ruff_low:front,belly_fur:left,jaw_fur:left", coat, true, 0.68);
        t.fringe("cheek_l:left,ruff_side_l:left,elbow_l:left,thigh_fur_l:left", coat, false, 0.68);
        t.fringe("hackles_tips_l:left,hackles_tips_r:left", coat, false, 0.8);
        t.fill("paw_*:front", p -> coat.at(p.fy == 1 ? (p.fx == 1 ? 0.1 : 0.75) : 0.45));
    }

    /** Eyes under a heavy brow, a dry nose, teeth, and the furnace in its throat. */
    private static void face(Tex t, boolean wet, boolean rare) {
        t.pens("k", "#0E0B0A", "n", "#5A4A44", "e", wet ? "#C9A24E" : rare ? "#D8F2FF/#D8F2FF" : "#FFE08A/#FFE08A", "o", wet ? "#4A2A20" : rare ? "#2460F0/#2460F0" : "#FF7A1F/#FF7A1F", "t", "#E8DCC8", "s", "#A8957F",
            "m", wet ? "#3A1D18" : rare ? "#2460F0/#2460F0" : "#E8421A/#E8421A");
        t.stamp("skull", Face.FRONT, 0, 0, "k....k", "ek..ke", "k....k");
        t.flanks("skull", 0, 0, "kk", "ok", "k");
        t.stamp("nose", Face.FRONT, 0, 0, "kk");
        t.stamp("nose", Face.TOP, 0, 0, "..", "nn");
        t.stamp("snout", Face.FRONT, 0, 0, "k.k", "...", "kkk");
        t.flanks("snout", 0, 0, "", "", "kkkkk");
        t.stamp("snout", Face.BOTTOM, 0, 0, "mmm", "mmm", "kmk", "kkk", "kkk");
        t.stamp("jaw", Face.TOP, 0, 0, "mm", "mm", "mm", "kk", "kk");
        t.fill("teeth", p -> 0);
        t.stamp("teeth", Face.FRONT, 0, 0, "t_t");
        t.flanks("teeth", 0, 0, "t_s_s");
        t.fill("ear_l:front,ear_mid_l:front", p -> p.fx == p.fw / 2 ? Ramp.hex(wet || rare ? "#1A1A22" : "#7A3420") : Tex.KEEP);
    }

    /** Asleep: no flames, only a line of coals along the roots of the mane and spine. The mouth is dark, the eyes are two slits. */
    private static void eyesShut(Tex t, boolean rare) {
        t.light("mane_mid:left,spine_flame:left", p -> p.fy < p.fh - 1 || Pattern.hash(p.back, 5, 9) < 0.35 ? 0 : Ramp.hex(p.back % 3 == 0 ? rare ? "#2F6FB8" : "#B8481A" : rare ? "#1B3A78" : "#7A2712"));
        t.pens("k", "#0E0B0A", "f", "#3A2D27", "d", "#2A1512/#000000");
        t.stamp("skull", Face.FRONT, 0, 0, "f....f", "fk..kf", "f....f");
        t.flanks("skull", 0, 0, "ff", "kf", "f");
        t.stamp("snout", Face.BOTTOM, 0, 0, "ddd", "ddd");
        t.stamp("jaw", Face.TOP, 0, 0, "dd", "dd", "dd");
    }

    /** Cracks that let the fire out: ribs, thighs and shins. They sink to a dull glow while it sleeps. */
    private static void embers(Tex t, boolean asleep, boolean rare, boolean second) {
        if (asleep && rare) t.pens("r", "#14234F/#101C40", "o", "#1F3F80/#1A356E", "y", "#2F6FB8/#2A62A3");
        else if (asleep) t.pens("r", "#4A1C12/#3A120A", "o", "#7A2F17/#6E2410", "y", "#A3491F/#A03C16");
        else if (rare && second) t.pens("r", "#3A66C8/#3A66C8", "o", "#8CBCFF/#8CBCFF", "y", "#E8F6FF/#E8F6FF");
        else if (second) t.pens("r", "#7A1812/#A3201A", "o", "#D93A1A/#EE4A1E", "y", "#FF9A3C/#FFA64A");
        else if (rare) t.pens("r", "#1E3FA8/#2350D8", "o", "#3C94F5/#4AA6FF", "y", "#B0EEFF/#C8F6FF");
        else t.pens("r", "#8A2A14/#B53216", "o", "#E8621A/#FF7A1F", "y", "#FFB347/#FFC766");
        t.flanks("chest", 5, 1, ".r", ".o", "y.", "o.", "o.r", "r");
        t.flanks("loin", 0, 0, ".r..r", ".y..o", "o..y.", "o..o.", "r..r");
        t.flanks("thigh_l", 1, 1, ".r", ".o", "oy", "r.o", "..r");
        t.flanks("arm_l", 0, 3, ".r", "o", "r");
    }

    /** Four moments of the same fire on every flame plane. */
    private static void flames(Tex t, Ramp fire, int frame) {
        t.light("mane_mid:left,mane_l:left,tail_flame_l:left,spine_flame:left,spine_high:left,mane_high:left,tail_high:left", p -> flame(fire, p.back, p.fh - 1 - p.fy, p.fw, p.fh, frame, p.box.name.length(), 0.55));
        t.light("mane_cross:front", p -> flame(fire, p.fx, p.fh - 1 - p.fy, p.fw, p.fh, frame, 3, 0));
    }

    /**
     * Tongues of fire: a pale root, orange middle and red tips.
     *
     * @param x    place along the root, y height above it
     * @param lean how far the tongues trail back for each pixel of height
     */
    private static int flame(Ramp fire, int x, int y, int w, int h, int frame, int seed, double lean) {
        double best = 0;
        for (int i = 0; i < Math.max(2, w / 4 + 1); i++) {
            double flicker = Pattern.hash(i, frame, seed), root = i * 4.0 + 1 - (i & 1);
            double tall = h * ((i & 1) == 0 ? 0.7 + 0.3 * flicker : 0.4 + 0.3 * flicker);
            double part = y / tall;
            if (part >= 1) continue;
            double inside = 1 - Math.abs(x - root - y * lean) / (2.6 * Math.pow(1 - part, 0.7) + 0.2);
            if (inside > 0) best = Math.max(best, 0.1 + 0.95 * (1 - part) * (0.55 + 0.45 * inside));
        }
        return best == 0 ? 0 : fire.at(best);
    }
}
