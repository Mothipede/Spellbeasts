package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** The first Hushmoth. Its wings carry a sleeping face, and the eyes in it open when it has been found. Its false moths stay asleep. */
public final class TheQuietOne implements Creature {
    private static final Ramp DUST = Ramp.of("#6F6880", "#8B8599", "#A29CB0", "#B8B2C4", "#C8C2D1", "#D6D1DD", "#E6E2EA");
    private static final Ramp DARK = Ramp.of("#1B1729", "#2A243D", "#3A3350", "#514866", "#6C6282");
    private static final Ramp EYE = Ramp.of("#5E5088", "#8475AE", "#A79BC9", "#CBC2E6", "#F1ECFF");

    @Override public String id() { return "the_quiet_one"; }

    /** In the journal it lies spread out like the Hushmoth, so that the sleeping face in its wings shows. */
    @Override public String head() { return "body"; }

    @Override public double[] headTurn() { return new double[] {180, 90}; }

    @Override public List<Look> looks() {
        return List.of(new Look("asleep", "the_quiet_one", null, 1), new Look("awake", "the_quiet_one_awake", "the_quiet_one_glow", 1));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean awake = look.glow() != null;
        body(t);
        t.fill("wing_l:top", p -> upper(p.fx, p.back, awake));
        t.fill("wingtip_l:top", p -> upper(p.fx + 22, p.back, awake));
        t.fill("lower_l:top", p -> lower(p.fx, p.back));
        t.fill("streamer_l:top", p -> streamer(p.fx, p.back));
        if (!awake) return;
        t.light("wing_l:top", p -> { double r = eye(p.fx, p.back); return r < 1 ? open(p.fx, p.back, r, true) : 0; });
        t.pens("e", "#8475AE/#8475AE", "s", "#F1ECFF/#F1ECFF");
        t.flanks("eye_l", 2, 1, "s.", ".e");
    }

    /** Long pale hair on the ruff, going grey towards the skin; soft rings on the abdomen; eyes like wet stones. */
    private static void body(Tex t) {
        t.fill("thorax,ruff*,head", p -> p.box.plane() ? 0 : DUST.at(p.tone() + 0.14 + 0.17 * Pattern.coat(p, 0.8, 5) - 0.012 * p.down));
        t.fill("ruff_crest:front,tuft:front", p -> hair(p.fx, p.fh - 1 - p.fy, p.fh, Math.abs(p.fx - (p.fw - 1) / 2.0) / p.fw * 3));
        t.fill("ruff_bib:front", p -> hair(p.fx, p.fy, p.fh, Math.abs(p.fx - (p.fw - 1) / 2.0) / p.fw * 9));
        t.fill("ruff_side_l:front", p -> hair(p.fy, p.fx, p.fw, Math.abs(p.fy - 5) * 0.25));
        t.fill("abdomen,abdomen_mid,abdomen_tip", p -> {
            boolean end = p.face == Face.FRONT || p.face == Face.BACK;
            // Soft rings of hair, and dark spots down the middle of the back.
            if (p.up > 0.5 && p.back % 4 > 1 && Math.abs(p.fx - (p.fw - 1) / 2.0) < 1.6) return DARK.at(0.75);
            return DUST.at(p.tone() + 0.08 - (!end && p.back % 4 == 3 ? 0.22 : 0) + 0.1 * Pattern.coat(p, 0.6, 8));
        });
        t.fill("brush:top", p -> hair(p.fx, p.back, p.fh, Math.abs(p.fx - 3.5) * 0.8));
        t.fill("rib_l", p -> DUST.at(p.tone() - 0.06));
        t.fill("eye_l", p -> DARK.at(p.up > 0.3 ? 0.62 : p.side() && p.fy == 1 && p.fx == 1 ? 1 : 0.1 + 0.3 * p.tone()));
        t.fill("palp_l", p -> DUST.at(p.tone() - 0.1));
        t.fill("tongue:left", p -> Math.abs(Math.hypot(p.back - 2.4, p.fy - 2.4) - 2) < 0.55 ? DUST.at(0.12) : 0);
        t.fill("leg_l_*,shin_l_*", p -> DUST.at(p.y > 2 && p.side() ? 0.42 : 0.16));
        // A feather: a dark shaft with teeth on both sides, longest in its middle.
        t.fill("antenna_l:top", p -> {
            double reach = 1 + 3.6 * Math.sin(Math.PI * Math.min(1, (p.fh - 1 - p.back + 3) / 18.0));
            return p.fx == 4 ? DARK.at(0.7) : p.back % 2 == 0 && Math.abs(p.fx - 4) <= reach ? DUST.at(0.86 - 0.08 * Math.abs(p.fx - 4)) : 0;
        });
    }

    /** Hair of uneven length on a flat sheet: grey at the root, pale at the tips. */
    private static int hair(int across, int along, int length, double shorter) {
        double end = length - shorter - 2.4 * Pattern.hash(across / 2, length, 3) - (across % 2);
        return along >= end ? 0 : DUST.at(0.5 + 0.45 * along / length + (across % 2 == 0 ? 0.1 : -0.06));
    }

    /** Where a wing has been eaten: a few ragged holes with a brown rim. Below 0 is a hole, up to 1 its rim. */
    private static double eaten(int a, int b, int[][] holes) {
        double near = 9;
        for (int[] h : holes) near = Math.min(near, Math.hypot(a - h[0], (b - h[1]) * 1.2) - h[2] / 10.0);
        return near + 0.9 * Pattern.hash(a, b, 12) - 0.45;
    }

    private static final int[][] UPPER_HOLES = {{26, 14, 17}, {29, 7, 9}, {5, 15, 10}, {23, 17, 8}};
    private static final int[][] LOWER_HOLES = {{14, 5, 14}, {17, 11, 9}};

    /**
     * The upper wing: a hooked tip, a hollow outer edge with torn notches, veins, a dark border, and the eye of the face.
     *
     * @param a pixels from the root outwards, over both parts of the wing
     * @param b pixels from the leading edge backwards
     */
    private static int upper(int a, int b, boolean awake) {
        double front = 5 * Math.pow(1 - a / 35.0, 1.6), out = b < 8 ? 34.5 - 0.06 * b * b : 30.6 - 0.02 * (b - 8) * (b - 8);
        double hem = 17 + 4.4 * Math.sin(Math.min(1, a / 26.0) * Math.PI * 0.62);
        // Tears run in from the outer edge and the hem.
        if (Pattern.hash(b / 2, 5, 4) > 0.72) out -= 2.6;
        if (Pattern.hash(a / 2, 6, 4) > 0.8) hem -= 2.4;
        double hole = eaten(a, b, UPPER_HOLES);
        if (b < Math.floor(front) || a > out || b > hem || hole < 0) return 0;
        double r = eye(a, b);
        if (r < 1) return awake ? open(a, b, r, false) : shut(a, b);
        if (hole < 0.9) return DARK.at(0.8);
        // The brow, a dark bow over the eye, thickest above its middle.
        double brow = b - (4.4 + 0.045 * (a - 13) * (a - 13));
        if (a > 5 && a < 22 && Math.abs(brow) < 0.9 - 0.03 * Math.abs(a - 13)) return DARK.at(0.5);
        if (a > out - 2 || b > hem - 1.2) return DARK.at(0.45 + 0.4 * Pattern.hash(a, b, 8));
        double tone = 0.86 - 0.02 * (b - front);
        // A smoky band inside the border, a soft shadow round the eye, and veins that fan out from the root.
        if (a > out - 5.5 && a < out - 3.4) tone -= 0.42;
        else if (r < 1.5) tone -= 0.34 - 0.2 * (r - 1);
        else if (Math.floorMod((int) Math.round(Math.atan2(b - 9, a + 4) * 22), 5) == 0) tone -= 0.17;
        return DUST.at(tone);
    }

    /** Distance from the middle of the eye, 1 at the lids: 15 pixels wide and 9 high, a little pointed. */
    private static double eye(int a, int b) { return Math.pow(Math.abs(a - 13) / 7.6, 1.6) + Math.pow(Math.abs(b - 11) / 4.6, 1.8); }

    /** A shut eye: a pale lid over one dark, bowed line of lashes. */
    private static int shut(int a, int b) {
        double line = 13.4 - 0.05 * (a - 13) * (a - 13);
        if (Math.abs(b - line) < 0.7) return DARK.at(0.2);
        if (b > line) return Math.abs(a - 13) % 3 == 0 && b < line + 2.2 ? DARK.at(0.4) : DUST.at(0.62);
        return DUST.at(0.66 + 0.05 * (b - 7));
    }

    /** An open eye: dark, with a pale ring and a long pupil that has caught a light. */
    private static int open(int a, int b, double r, boolean lit) {
        double ring = Math.hypot(a - 13, b - 11);
        if (a == 11 && b == 9) return EYE.at(1);
        if (Math.abs(a - 13) < 2 && ring < 2.9) return lit ? 0 : DARK.at(0);
        if (ring < 4.3) return EYE.at(0.2 + 0.16 * ring);
        if (r > 0.72) return lit ? 0 : DARK.at(0.1);
        return EYE.at(0.08);
    }

    /** The lower wing: a fan with half of a small closed mouth, holes, and a dark hem. */
    private static int lower(int a, int b) {
        // Straight behind where the tail goes on, cut away towards the body and the outer corner.
        double hem = a < 3 ? 10 + 2 * a : a > 16 ? 15 - 2.2 * (a - 16) - (a % 2) : 16, hole = eaten(a, b, LOWER_HOLES), r = Math.hypot(a * 0.78, b);
        if (b > hem || hole < 0) return 0;
        if (hole < 0.9 || b > hem - 1.6 && (a < 3 || a > 16)) return DARK.at(0.75);
        if (a < 9 && Math.abs(b - (10 - 0.05 * a * a)) < 0.6) return DARK.at(0.4);
        double tone = 0.72 - 0.018 * b;
        if (r > 10 && r < 11.4) tone -= 0.34;
        else if (Math.floorMod((int) Math.round(Math.atan2(b, a + 2) * 16), 5) == 0) tone -= 0.15;
        return DUST.at(tone);
    }

    /** The long tail of the lower wing, torn into two uneven ribbons that get thin and dark towards the end. */
    private static int streamer(int a, int b) {
        double middle = 6 + 0.01 * b * b, half = b < 4 ? 6.5 - b : 3 - 0.07 * b;
        double off = a - middle;
        if (Math.abs(off) > half || b > 4 && Math.abs(off - 0.4) < 0.6 || off > 0 && b > 14) return 0;
        return b > 17 ? DARK.at(0.7) : DUST.at(0.66 - 0.022 * b - (Math.abs(off) > half - 1 ? 0.18 : 0));
    }
}
