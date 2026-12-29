package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Dust-grey moth whose wings stare. Only the rings round its eye spots glow, so in a dark cave two eyes hang behind you. */
public final class Hushmoth implements Creature {
    private static final Ramp DUST = Ramp.of("#5E5868", "#7A7484", "#918B9A", "#A9A3B3", "#C2BCCB", "#DAD5DF");
    private static final int SPOT = Ramp.hex("#2A2438"), DEEP = Ramp.hex("#171322"), RING = Ramp.hex("#A79BC9"), SHINE = Ramp.hex("#DCD3F5");

    @Override public String id() { return "hushmoth"; }

    /** In the journal it lies spread out like a pinned moth, because the face people remember is the one on its wings. */
    @Override public String head() { return "body"; }

    @Override public double[] headTurn() { return new double[] {180, 90}; }

    /** The false moths it leaves behind are told by their shut eye spots, which don't glow. */
    @Override public List<Look> looks() {
        return List.of(new Look("usual", "hushmoth", "hushmoth_glow", 1), new Look("false", "hushmoth_false", null, 1));
    }

    @Override public void scar(Tex t) { t.scar("ruff", 0, 0, "#7A4A52"); }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean shut = look.name().equals("false");
        body(t);
        t.fill("wing_l:top", p -> upper(p.fx, p.back, shut));
        t.fill("wingtip_l:top", p -> upper(p.fx + 8, p.back, shut));
        t.fill("lower_l:top", p -> lower(p.fx, p.back));
        if (!shut) t.light("wingtip_l:top", p -> glow(p.fx + 8, p.back));
    }

    /** Soft hair on thorax and ruff, dark bands on the abdomen, big dark eyes. */
    private static void body(Tex t) {
        t.fill("thorax,ruff,head", p -> DUST.at(p.tone() + 0.06 + 0.16 * Pattern.coat(p, 0.75, 5)));
        t.fill("abdomen,abdomen_tip", p -> {
            boolean end = p.face == Face.FRONT || p.face == Face.BACK;
            return DUST.at(p.tone() - 0.04 - (!end && p.back % 3 == 2 ? 0.24 : 0));
        });
        t.fill("rib_l", p -> DUST.at(p.tone() - 0.1));
        // A bib that is longest in the middle.
        t.fill("collar:front", p -> p.fy > 3.4 - Math.abs(p.fx - 4) * 0.6 - p.fx % 2 * 0.5 ? 0 : DUST.at(0.72 - 0.14 * p.fy));
        t.fill("ruff_front:left", p -> hair(p.fx, p.fh - 1 - p.fy, p.fh));
        t.fill("ruff_side_l:top,tuft:left", p -> hair(p.fy, p.fx, p.fw));
        t.fill("eye_l", p -> p.fx == 1 && p.fy == 0 && p.face == Face.FRONT ? SHINE : p.up > 0.3 ? SPOT : DEEP);
        t.fill("tongue:left", p -> p.back == 2 - p.fy / 2 ? Ramp.hex("#3A3246") : 0);
        t.fill("legs_l:left", p -> p.back % 2 == 0 && p.fy < 4 - p.back / 4 ? DUST.at(0.25 - 0.05 * p.fy) : 0);
        // A feather: a dark shaft with teeth on both sides, shorter towards the end.
        t.fill("antenna_l:top", p -> p.fx == 2 ? DUST.at(0.45) : p.back % 2 == 1 && Math.abs(p.fx - 2) <= (p.back < 3 ? 1 : 2) ? DUST.at(0.8) : 0);
    }

    /** One pixel of a ragged fringe, pale at the root. */
    private static int hair(int across, int along, int length) {
        return along >= length - (across % 2 == 0 ? 0 : 1) ? 0 : DUST.at(0.92 - 0.12 * along);
    }

    /** Distance from the middle of the eye spot. */
    private static double spot(int a, int b) { return Math.hypot(a - 11.5, b - 5.5); }

    /**
     * The upper wing: a hooked tip, a hollow outer edge, fine veins, a dark band and the eye spot.
     *
     * @param a pixels from the root outwards
     * @param b pixels from the leading edge backwards
     */
    private static int upper(int a, int b, boolean shut) {
        double front = 4.5 * Math.pow(1 - a / 17.0, 1.4), out = b < 7 ? 16.5 - 0.09 * b * b : 12 + 0.55 * (b - 7), hem = 8.6 + 2.8 * Math.min(1, a / 9.0);
        if (b < Math.floor(front) || a > out || b > hem) return 0;
        double r = spot(a, b);
        if (r < 3.2) {
            if (shut) return b == 6 && r < 3 ? SPOT : DUST.at(b > 6 ? 0.42 : 0.62);
            return r < 1 ? DEEP : r < 2.3 ? (a == 10 && b == 4 ? SHINE : SPOT) : RING;
        }
        double tone = 0.72 - 0.02 * (b - front);
        if (a > out - 1.3 || b > hem - 1) tone -= 0.3;
        else if (Math.abs(a - 5.5 - Math.sin(b * 0.9)) < 0.8) tone -= 0.26;
        else if ((a * 2 + b * 3) % 9 == 0) tone -= 0.12;
        return DUST.at(tone);
    }

    /** The lit ring and the glint in the open eye spot. */
    private static int glow(int a, int b) {
        double r = spot(a, b);
        return r >= 2.3 && r < 3.2 ? RING : a == 10 && b == 4 ? SHINE : 0;
    }

    /** The lower wing: a round fan with a scalloped hem and one dark band. */
    private static int lower(int a, int b) {
        double r = Math.hypot(a, b * 1.15), edge = 11.6 - (int) (Math.atan2(b, a + 0.5) * 7) % 2;
        if (r > edge || b < 1 - a) return 0;
        return DUST.at(0.62 - (r > edge - 1.2 ? 0.28 : r > 6.5 && r < 8 ? 0.22 : 0) - ((a * 3 + b * 2) % 7 == 0 ? 0.1 : 0));
    }
}
