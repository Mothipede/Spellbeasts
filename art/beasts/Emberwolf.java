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
    private static final Ramp WHITE_FIRE = Ramp.of("#F0601F", "#FF9A3C", "#FFD27A", "#FFF3C4", "#FFFFFF");

    @Override public String id() { return "emberwolf"; }

    @Override public List<Look> looks() {
        return List.of(new Look("packmate", "emberwolf", "emberwolf_glow", 4), new Look("leader", "emberwolf", "emberwolf_leader_glow", 4),
            new Look("soaked", "emberwolf_soaked", null, 1));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean wet = look.name().equals("soaked");
        coat(t, wet ? WET : COAT);
        face(t, wet);
        if (wet) return;
        embers(t);
        flames(t, look.name().equals("leader") ? WHITE_FIRE : FIRE, frame);
    }

    /** Burnt fur: light backs and shoulders, black belly and feet, and ragged fringes. */
    private static void coat(Tex t, Ramp coat) {
        t.fill("*", p -> p.box.plane() ? 0 : coat.at(p.tone() + 0.06 + 0.014 * (p.y - 8) + 0.2 * Pattern.coat(p, 0.7, 4)));
        t.fill("ruff_fringe:front,ruff_low:front,cheek_l:left,ruff_side_l:left,belly_fur:left,elbow_l:left,thigh_fur_l:left,jaw_fur:left", p -> {
            boolean hangs = p.face == Face.FRONT || p.box.name.equals("belly_fur") || p.box.name.equals("jaw_fur");
            int along = hangs ? p.fy : p.back, length = hangs ? p.fh : p.fw, across = hangs ? p.fx : p.fy;
            double end = length - (across % 3 == 1 ? 0 : across % 3 == 2 ? 1 : 2);
            return along >= end ? 0 : coat.at(0.68 - 0.4 * along / length + (across % 3 == 1 ? 0.12 : 0));
        });
        t.fill("paw_*:front", p -> coat.at(p.fy == 1 ? (p.fx == 1 ? 0.1 : 0.75) : 0.45));
    }

    /** Eyes under a heavy brow, a dry nose, teeth, and the furnace in its throat. */
    private static void face(Tex t, boolean wet) {
        t.pens("k", "#0E0B0A", "n", "#5A4A44", "e", wet ? "#C9A24E" : "#FFE08A/#FFE08A", "o", wet ? "#4A2A20" : "#FF7A1F/#FF7A1F", "t", "#E8DCC8", "s", "#A8957F",
            "m", wet ? "#3A1D18" : "#E8421A/#E8421A");
        t.stamp("skull", Face.FRONT, 0, 0, "k....k", "ek..ke", "ke..ek");
        t.flanks("skull", 0, 0, "kk", "eok", "k.");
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

    /** Cracks that let the fire out: ribs, thighs and shins. */
    private static void embers(Tex t) {
        t.pens("r", "#8A2A14/#B53216", "o", "#E8621A/#FF7A1F", "y", "#FFB347/#FFC766");
        t.flanks("chest", 5, 1, ".r", ".o", "y.", "o.", "o.r", "r");
        t.flanks("loin", 0, 0, ".r..r", ".y..o", "o..y.", "o..o.", "r..r");
        t.flanks("thigh_l", 1, 1, ".r", ".o", "oy", "r.o", "..r");
        t.flanks("arm_l", 0, 3, ".r", "o", "r");
    }

    /** Four moments of the same fire on every flame plane. */
    private static void flames(Tex t, Ramp fire, int frame) {
        t.light("mane_mid:left,mane_l:left,tail_flame_l:left,spine_flame:left", p -> flame(fire, p.back, p.fh - 1 - p.fy, p.fw, p.fh, frame, p.box.name.length(), 0.55));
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
