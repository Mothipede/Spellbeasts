package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Ash-grey moth whose wings stare, with a skull in the hair of its back. The rings round its eye spots glow, and faintly its
 * own eyes, so in a dark cave a face hangs behind you. The rare one is black, its rings and its skull burn.
 */
public final class Hushmoth implements Creature {
    private static final Ramp ASH = Ramp.of("#2C2833", "#433D4C", "#5C5566", "#787182", "#9790A1", "#BBB4C3");
    private static final Ramp SOOT = Ramp.of("#0C0A0E", "#17131A", "#251F28", "#362D38", "#4B3F4B", "#66565F");
    private static final Ramp HOOK = Ramp.of("#120F16", "#251F2C", "#473E50", "#8F8698");
    private static final int SPOT = Ramp.hex("#2A2438"), DEEP = Ramp.hex("#0F0C17");

    // Of the look that is being painted.
    private Ramp dust = ASH;
    private int ring, shine, bone;

    @Override public String id() { return "hushmoth"; }

    /** In the journal it lies spread out like a pinned moth, because the face people remember is the one on its wings. */
    @Override public String head() { return "body"; }

    @Override public double[] headTurn() { return new double[] {180, 90}; }

    /** The false moths it leaves behind are told by their shut eye spots, which don't glow. */
    @Override public List<Look> looks() {
        return List.of(new Look("usual", "hushmoth", "hushmoth_glow", 1), new Look("false", "hushmoth_false", null, 1),
            new Look("rare", "hushmoth_rare", "hushmoth_rare_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        return look.name().equals("rare") ? List.of() : List.of("thorns_ruff", "streamer_*");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean shut = look.name().equals("false"), rare = look.name().equals("rare");
        dust = rare ? SOOT : ASH;
        ring = Ramp.hex(rare ? "#E2452F" : "#A79BC9");
        shine = Ramp.hex(rare ? "#FFC7A0" : "#DCD3F5");
        bone = Ramp.hex(rare ? "#D9552F" : "#D6CFC0");
        body(t);
        t.fill("wing_l:top", p -> upper(p.fx, p.back, shut));
        t.fill("wingtip_l:top", p -> upper(p.fx + 8, p.back, shut));
        t.fill("lower_l:top", p -> lower(p.fx, p.back));
        t.fill("streamer_l:top", p -> rag(p.fx, p.back, p.fw, p.fh));
        t.fill("thorns_ruff:front", p -> p.fx % 2 == 0 && p.fy >= Math.abs(p.fx - 4) / 2 ? HOOK.at(0.95 - 0.2 * p.fy) : 0);
        skull(t, rare);
        if (!shut) {
            t.light("wingtip_l:top", p -> glow(p.fx + 8, p.back));
            t.light("eye_l", p -> p.face == Face.FRONT && p.fx == 1 && p.fy <= 1 ? ring : p.face == Face.LEFT && p.fy == 0 && p.fx <= 1 ? ring : 0);
        }
    }

    /** Soft hair on thorax and ruff, dark bands on the abdomen, big dark eyes. */
    private void body(Tex t) {
        t.fill("thorax,ruff,head", p -> dust.at(p.tone() + 0.06 + 0.16 * Pattern.coat(p, 0.75, 5)));
        t.fill("abdomen,abdomen_tip", p -> {
            boolean end = p.face == Face.FRONT || p.face == Face.BACK;
            return dust.at(p.tone() - 0.04 - (!end && p.back % 3 == 2 ? 0.24 : 0));
        });
        t.fill("rib_l", p -> dust.at(p.tone() - 0.1));
        // A bib that is longest in the middle.
        t.fill("collar:front", p -> p.fy > 3.4 - Math.abs(p.fx - 4) * 0.6 - p.fx % 2 * 0.5 ? 0 : dust.at(0.72 - 0.14 * p.fy));
        t.fill("ruff_front:left", p -> hair(p.fx, p.fh - 1 - p.fy, p.fh));
        t.fill("ruff_side_l:top,tuft:left", p -> hair(p.fy, p.fx, p.fw));
        t.fill("eye_l", p -> p.fx == 1 && p.fy == 0 && p.face == Face.FRONT ? shine : p.up > 0.3 ? SPOT : DEEP);
        t.fill("tongue:left", p -> p.back == 2 - p.fy / 3 ? Ramp.hex(p.fy > 3 ? "#B9AFC6" : "#3A3246") : 0);
        t.fill("legs_l:left", p -> p.back % 2 == 0 && p.fy < 4 - p.back / 4 ? dust.at(0.25 - 0.05 * p.fy) : 0);
        t.fill("hook_l,sickle_l", p -> HOOK.at(p.tone() + 0.1 + (p.box.name.startsWith("sickle") && p.y < -3 ? 0.5 : 0)));
        t.fill("thorns_l:left", p -> p.fy % 2 == 0 && p.back == 1 || p.fy % 4 == 0 ? HOOK.at(0.8) : 0);
        // Widest where it begins to bend, like the claw of a mantis.
        t.fill("barb_l:left", p -> p.fy > 1 && p.back >= 4 - p.fy || p.fy % 2 == 0 && p.back == 1 ? HOOK.at(0.55 + 0.12 * p.fy) : 0);
        // A feather: a dark shaft with teeth on both sides, shorter towards the end.
        t.fill("antenna_l:top", p -> p.fx == 2 ? dust.at(0.45) : p.back % 2 == 1 && Math.abs(p.fx - 2) <= (p.back < 3 ? 1 : 2) ? dust.at(0.8) : 0);
    }

    /** The death's head: a pale skull across the hair of its back, eyes and teeth dark. */
    private void skull(Tex t, boolean rare) {
        t.fill("thorax:top", p -> {
            String[] rows = {".ssss.", "skssks", "skssks", ".skks.", ".s.ss."};
            char c = rows[Math.clamp(p.back, 0, 4)].charAt(p.fx);
            return c == 's' ? bone : c == 'k' ? DEEP : Tex.KEEP;
        });
        if (rare) t.light("thorax:top", p -> t.base[p.v * t.w + p.u] == bone ? bone : 0);
    }

    /** A torn streamer that gets thinner towards its end. */
    private int rag(int across, int along, int wide, int length) {
        double half = wide / 2.0 * (1 - 0.75 * along / length);
        if (Math.abs(across - (wide - 1) / 2.0 - Math.sin(along * 0.9) * 0.8) > half || Pattern.hash(across, along, 31) > 0.9) return 0;
        return along > length - 6 ? ring : dust.at(0.75 - 0.35 * along / length);
    }

    /** One pixel of a ragged fringe, pale at the root. */
    private int hair(int across, int along, int length) {
        return along >= length - (across % 2 == 0 ? 0 : 1) ? 0 : dust.at(0.92 - 0.12 * along);
    }

    /** Distance from the middle of the eye spot. */
    private static double spot(int a, int b) { return Math.hypot(a - 11.5, b - 5.5); }

    /**
     * The upper wing: a hooked tip, a hollow outer edge, fine veins, a dark band and the eye spot.
     *
     * @param a pixels from the root outwards
     * @param b pixels from the leading edge backwards
     */
    private int upper(int a, int b, boolean shut) {
        double front = 4.5 * Math.pow(1 - a / 17.0, 1.4), out = b < 7 ? 16.5 - 0.09 * b * b : 12 + 0.55 * (b - 7), hem = 8.6 + 2.8 * Math.min(1, a / 9.0);
        if (b < Math.floor(front) || a > out || b > hem) return 0;
        double r = spot(a, b);
        // Bites out of the hem.
        if (r > 3.6 && (a == 5 || a == 15) && b > hem - 2) return 0;
        if (r < 3.2) {
            if (shut) return b == 6 && r < 3 ? SPOT : dust.at(b > 6 ? 0.42 : 0.62);
            return r < 1 ? DEEP : r < 2.3 ? (a == 10 && b == 4 ? shine : SPOT) : ring;
        }
        double tone = 0.72 - 0.02 * (b - front);
        if (a > out - 1.3 || b > hem - 1) tone -= 0.3;
        else if (Math.abs(a - 5.5 - Math.sin(b * 0.9)) < 0.8) tone -= 0.26;
        else if ((a * 2 + b * 3) % 9 == 0) tone -= 0.12;
        return dust.at(tone);
    }

    /** The lit ring and the glint in the open eye spot. */
    private int glow(int a, int b) {
        double r = spot(a, b);
        return r >= 2.3 && r < 3.2 ? ring : a == 10 && b == 4 ? shine : 0;
    }

    /** The lower wing: a round fan with a scalloped hem and one dark band. */
    private int lower(int a, int b) {
        double r = Math.hypot(a, b * 1.15), edge = 11.6 - (int) (Math.atan2(b, a + 0.5) * 7) % 2;
        if (r > edge || b < 1 - a) return 0;
        return dust.at(0.62 - (r > edge - 1.2 ? 0.28 : r > 6.5 && r < 8 ? 0.22 : 0) - ((a * 3 + b * 2) % 7 == 0 ? 0.1 : 0));
    }
}
