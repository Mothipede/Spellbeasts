package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Charred wolf with fire showing through its ribs. The flames exist only in the glow layer, so a soaked wolf loses them by itself. */
public final class Emberwolf implements Creature {
    private static final Ramp COAT = Ramp.of("#261E1B", "#382C27", "#4D3D35", "#675247", "#887362");
    private static final Ramp WET = Ramp.of("#0F0D0D", "#161312", "#1E1A19", "#2A2524", "#3E3937");
    private static final Ramp FIRE = Ramp.of("#C22F12", "#E8421A", "#FF7A1F", "#FFB347", "#FFE08A");
    private static final Ramp WHITE_FIRE = Ramp.of("#FFC873", "#FFE3A1", "#FFF3C4", "#FFFFFF", "#FFFFFF");

    /** The rare one burns so hot that it is blue, and its coat has gone to ash. */
    private static final Ramp BLUE_FIRE = Ramp.of("#1A3FC4", "#2C78F2", "#58BEFF", "#B0EEFF", "#FFFFFF");
    private static final Ramp ASH = Ramp.of("#1B1C20", "#2F3137", "#4A4C54", "#6C6E77", "#97989F");
    private static final Ramp WOOD = Ramp.of("#1A1210", "#33231B", "#4F382A", "#6E5140", "#8A6A54");
    private static final Ramp IRON = Ramp.of("#17181C", "#2B2D34", "#454851", "#666A75", "#9A9FAB");

    @Override public String id() { return "emberwolf"; }

    @Override public List<Look> looks() {
        return List.of(new Look("packmate", "emberwolf", "emberwolf_glow", 4), new Look("leader", "emberwolf", "emberwolf_leader_glow", 4),
            new Look("soaked", "emberwolf_soaked", null, 1), new Look("rare", "emberwolf_rare", "emberwolf_rare_glow", 4), new Look("asleep", "emberwolf_asleep", "emberwolf_asleep_glow", 1));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean wet = look.name().equals("soaked"), asleep = look.name().equals("asleep"), rare = look.name().equals("rare");
        coat(t, wet ? WET : rare ? ASH : COAT);
        face(t, wet);
        spoils(t);
        if (wet) return;
        embers(t, asleep, rare);
        if (asleep) {
            eyesShut(t);
            return;
        }
        flames(t, rare ? BLUE_FIRE : look.name().equals("leader") ? WHITE_FIRE : FIRE, frame);
    }

    /** Burnt fur: light backs and shoulders, black belly and feet, and ragged fringes. */
    private static void coat(Tex t, Ramp coat) {
        t.fill("*", p -> p.box.plane() ? 0 : coat.at(p.tone() + 0.06 + 0.014 * (p.y - 8) + 0.2 * Pattern.coat(p, 0.7, 4)));
        t.fringe("ruff_fringe:front,ruff_low:front,belly_fur:left,jaw_fur:left", coat, true, 0.68);
        t.fringe("cheek_l:left,ruff_side_l:left,elbow_l:left,thigh_fur_l:left", coat, false, 0.68);
        t.fill("paw_*:front", p -> coat.at(p.fy == 1 ? (p.fx == 1 ? 0.1 : 0.75) : 0.45));
    }

    /** Eyes under a heavy brow, a dry nose, teeth, and the furnace in its throat. */
    private static void face(Tex t, boolean wet) {
        t.pens("k", "#0E0B0A", "n", "#5A4A44", "e", wet ? "#C9A24E" : "#FFE08A/#FFE08A", "o", wet ? "#4A2A20" : "#FF7A1F/#FF7A1F", "t", "#E8DCC8", "s", "#A8957F",
            "m", wet ? "#3A1D18" : "#E8421A/#E8421A");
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
        t.fill("ear_l:front,ear_mid_l:front", p -> p.fx == p.fw / 2 ? Ramp.hex(wet ? "#2A1A17" : "#7A3420") : Tex.KEEP);
    }

    /** What only the rare one carries: charred spears with a rag of a banner, a spiked collar with a torn chain, long fangs. */
    private static void spoils(Tex t) {
        t.fill("spear_*", p -> WOOD.at(p.tone() * 0.8 + 0.25 * Pattern.hash(p.fx, p.fy / 2, 7) - (p.fh - p.fy > p.fh - 2 ? 0.3 : 0)));
        t.fringe("rag_a:left", Ramp.of("#2A0E0E", "#4A1616", "#6B1F1B", "#8A2B22", "#A33A2B"), true, 0.6);
        t.fill("collar,spike_*", p -> IRON.at(p.tone() + 0.15 * Pattern.hash(p.fx, p.fy, 3) - 0.05));
        t.fill("chain:front,chain:back", p -> p.fy % 3 == 2 ? (p.fx == 0 ? IRON.at(0.5) : 0) : IRON.at(p.fx == 0 ? 0.75 : 0.35));
        t.fill("fang_*", p -> Ramp.hex(p.fy == 0 ? "#A8957F" : "#EFE6D2"));
    }

    /** Asleep: no flames, only a line of coals along the roots of the mane and spine. The mouth is dark, the eyes are two slits. */
    private static void eyesShut(Tex t) {
        t.light("mane_mid:left,spine_flame:left", p -> p.fy < p.fh - 1 || Pattern.hash(p.back, 5, 9) < 0.35 ? 0 : Ramp.hex(p.back % 3 == 0 ? "#B8481A" : "#7A2712"));
        t.pens("k", "#0E0B0A", "f", "#3A2D27", "d", "#2A1512/#000000");
        t.stamp("skull", Face.FRONT, 0, 0, "f....f", "fk..kf", "f....f");
        t.flanks("skull", 0, 0, "ff", "kf", "f");
        t.stamp("snout", Face.BOTTOM, 0, 0, "ddd", "ddd");
        t.stamp("jaw", Face.TOP, 0, 0, "dd", "dd", "dd");
    }

    /** Cracks that let the fire out: ribs, thighs and shins. They sink to a dull red while it sleeps. */
    private static void embers(Tex t, boolean asleep, boolean rare) {
        if (asleep) t.pens("r", "#4A1C12/#3A120A", "o", "#7A2F17/#6E2410", "y", "#A3491F/#A03C16");
        else if (rare) t.pens("r", "#1E3FA8/#2350D8", "o", "#3C94F5/#4AA6FF", "y", "#B0EEFF/#C8F6FF");
        else t.pens("r", "#8A2A14/#B53216", "o", "#E8621A/#FF7A1F", "y", "#FFB347/#FFC766");
        t.flanks("chest", 5, 1, ".r", ".o", "y.", "o.", "o.r", "r");
        t.flanks("loin", 0, 0, ".r..r", ".y..o", "o..y.", "o..o.", "r..r");
        t.flanks("thigh_l", 1, 1, ".r", ".o", "oy", "r.o", "..r");
        t.flanks("arm_l", 0, 3, ".r", "o", "r");
    }

    /** Four moments of the same fire on every flame plane. */
    private static void flames(Tex t, Ramp fire, int frame) {
        t.light("mane_mid:left,mane_l:left,tail_flame_l:left,spine_flame:left,spine_high:left,mane_high:left", p -> flame(fire, p.back, p.fh - 1 - p.fy, p.fw, p.fh, frame, p.box.name.length(), 0.55));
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
