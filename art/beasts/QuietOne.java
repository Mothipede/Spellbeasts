package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * The first Hushmoth. Its wings carry a face with open eyes, and it has scythes for forelegs. The second skin has the brown and the
 * yellow of a death's-head moth. A super rare one is white, with black bones, and its eyes are golden.
 */
public final class QuietOne implements Creature {
    /** The colours of one skin: its hair, its bones, its borders and holes, and its eyes. */
    private record Colours(Ramp dust, Ramp bone, Ramp dark, Ramp eye) { }

    private static final Colours GREY = new Colours(Ramp.of("#15121F", "#211C30", "#302943", "#423958", "#574C70", "#75688E", "#A294B8"),
        Ramp.of("#4B4438", "#80745F", "#B5A78D", "#DBCFB6", "#F6EEDC"), Ramp.of("#07060B", "#0E0B16", "#171225", "#231B36", "#33284A"), Ramp.of("#5A1030", "#B01F48", "#F0486A", "#FF9A9C", "#FFF0E2"));
    private static final Colours BROWN = new Colours(Ramp.of("#1A100A", "#2C1B10", "#43291A", "#5E3C24", "#7E5430", "#A47642", "#D3AC66"),
        Ramp.of("#4A4030", "#7E7052", "#B4A47C", "#DCCFA6", "#F8F0D2"), Ramp.of("#080504", "#100A07", "#1C120C", "#2B1C12", "#3D2A1B"), Ramp.of("#1B4A3A", "#2F9A72", "#5FE0A6", "#B4FFD6", "#F2FFF6"));
    private static final Colours WHITE = new Colours(Ramp.of("#97918F", "#B4AEAB", "#CCC7C3", "#DFDBD7", "#ECE9E5", "#F6F4F1", "#FFFFFF"),
        Ramp.of("#0C0B10", "#1E1B23", "#322E39", "#4A4553", "#6E6878"), Ramp.of("#0C0A10", "#17141C", "#25212C", "#8A5208", "#C27A08"), Ramp.of("#7A4300", "#C27A08", "#FFC02E", "#FFE48A", "#FFFDF0"));

    /** Set at the start of each painting. */
    private Colours c;

    @Override public String id() { return "quiet_one"; }

    /** In the journal it lies spread out like the Hushmoth, so that the sleeping face in its wings shows. */
    @Override public String head() { return "body"; }

    @Override public double[] headTurn() { return new double[] {180, 90}; }

    @Override public List<Look> looks() {
        return List.of(new Look("quiet_one", "quiet_one", "quiet_one_glow", 1), new Look("b", "quiet_one_b", "quiet_one_b_glow", 1), new Look("rare", "quiet_one_rare", "quiet_one_rare_glow", 1));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        c = look.name().equals("b") ? BROWN : look.name().equals("rare") ? WHITE : GREY;
        String iris = pen(2), light = pen(4), coal = pen(1);
        body(t);
        t.fill("wing_l:top", p -> upper(p.fx, p.back));
        t.fill("wingtip_l:top", p -> upper(p.fx + 22, p.back));
        t.fill("lower_l:top", p -> lower(p.fx, p.back));
        t.fill("streamer_l:top", p -> streamer(p.fx, p.back));
        // A skull for a face, and the scythes are of the same bone.
        t.fill("head", p -> c.bone.at(p.tone() + 0.25 + 0.12 * Pattern.patches(p.x, p.y, p.z, 2, 3)));
        t.pens("k", "#0B0810", "d", "#80745F");
        t.stamp("head", Face.FRONT, 0, 1, "kkk...kkk", "kkkk.kkkk", "kkkk.kkkk", "kkkk.kkkk", ".kk.k.kk.", "...kdk...", ".kdkdkdk.");
        // Two beads of wet black stone, set into the sockets as blocks of their own, with a coal behind them.
        t.fill("eye_l", p -> c.dark.at(p.up > 0.5 ? 0.75 : p.up < -0.5 ? 0 : 0.2));
        t.pens("k", "#0B0810", "e", iris, "w", light, "d", coal);
        t.stamp("eye_l", Face.FRONT, 0, 0, "kkw", "kek", "dkk");
        t.stamp("eye_l", Face.LEFT, 0, 0, "wkk", "kkk", "kdk");
        t.fill("jaw_l", p -> c.bone.at(p.tone() + 0.2 - 0.12 * p.fy));
        t.fill("ridge_*", p -> c.bone.at(p.tone() + 0.15 - (p.fx % 5 == 4 ? 0.22 : 0)));
        t.fill("crown_*", p -> c.bone.at(0.35 + 0.5 * p.tone() + 0.03 * (p.fh - p.fy)));
        t.fill("reaper_l,sickle_arm_l", p -> c.dust.at(p.tone() + 0.1));
        // A blade that curves forwards, sharp along its inner edge.
        t.fill("sickle_l:left", p -> {
            double y = p.fy / 21.0, middle = 1.5 + 7.5 * y * y, half = 3.1 * (1 - y * 0.85);
            double off = p.back - (9 - middle);
            return Math.abs(off) > half ? 0 : c.bone.at(off < -half + 1.2 ? 0.98 : 0.6 - 0.3 * Math.abs(off) / 3);
        });
        t.fringe("ruff_bib:front", c.bone, true, 0.6);
        t.light("wing_l:top", p -> { double r = eye(p.fx, p.back); return r < 1 ? open(p.fx, p.back, r, true) : 0; });
    }

    private String pen(int step) {
        String colour = String.format("#%06X", c.eye.step(step) & 0xFFFFFF);
        return colour + "/" + colour;
    }

    /** Long pale hair on the ruff, going grey towards the skin; soft rings on the abdomen; eyes like wet stones. */
    private void body(Tex t) {
        t.fill("thorax,ruff*,head", p -> p.box.plane() ? 0 : c.dust.at(p.tone() + 0.14 + 0.17 * Pattern.coat(p, 0.8, 5) - 0.012 * p.down));
        t.fill("ruff_crest:front", p -> hair(p.fx, p.fh - 1 - p.fy, p.fh, Math.abs(p.fx - (p.fw - 1) / 2.0) / p.fw * 3));
        t.fill("ruff_bib:front", p -> hair(p.fx, p.fy, p.fh, Math.abs(p.fx - (p.fw - 1) / 2.0) / p.fw * 9));
        t.fill("ruff_side_l:front", p -> hair(p.fy, p.fx, p.fw, Math.abs(p.fy - 5) * 0.25));
        t.fill("abdomen,abdomen_mid,abdomen_tip", p -> {
            boolean end = p.face == Face.FRONT || p.face == Face.BACK;
            // Soft rings of hair, and dark spots down the middle of the back.
            if (p.up > 0.5 && p.back % 4 > 1 && Math.abs(p.fx - (p.fw - 1) / 2.0) < 1.6) return c.dark.at(0.75);
            return c.dust.at(p.tone() + 0.08 - (!end && p.back % 4 == 3 ? 0.22 : 0) + 0.1 * Pattern.coat(p, 0.6, 8));
        });
        t.fill("brush:top", p -> hair(p.fx, p.back, p.fh, Math.abs(p.fx - 3.5) * 0.8));
        t.fill("rib_l", p -> c.dust.at(p.tone() - 0.06));
        t.fill("palp_l", p -> c.dust.at(p.tone() - 0.1));
        t.fill("tongue:left", p -> Math.abs(Math.hypot(p.back - 2.4, p.fy - 2.4) - 2) < 0.55 ? c.dust.at(0.12) : 0);
        t.fill("leg_l_*,shin_l_*", p -> c.dust.at(p.y > 2 && p.side() ? 0.42 : 0.16));
        // A feather: a dark shaft with teeth on both sides, longest in its middle.
        t.fill("antenna_l:top", p -> {
            double reach = 1 + 3.6 * Math.sin(Math.PI * Math.min(1, (p.fh - 1 - p.back + 3) / 18.0));
            return p.fx == 4 ? c.dark.at(0.7) : p.back % 2 == 0 && Math.abs(p.fx - 4) <= reach ? c.dust.at(0.86 - 0.08 * Math.abs(p.fx - 4)) : 0;
        });
    }

    /** Hair of uneven length on a flat sheet: grey at the root, pale at the tips. */
    private int hair(int across, int along, int length, double shorter) {
        double end = length - shorter - 2.4 * Pattern.hash(across / 2, length, 3) - (across % 2);
        return along >= end ? 0 : c.dust.at(0.5 + 0.45 * along / length + (across % 2 == 0 ? 0.1 : -0.06));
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
    private int upper(int a, int b) {
        double front = 5 * Math.pow(1 - a / 35.0, 1.6), out = b < 8 ? 34.5 - 0.06 * b * b : 30.6 - 0.02 * (b - 8) * (b - 8);
        double hem = 17 + 4.4 * Math.sin(Math.min(1, a / 26.0) * Math.PI * 0.62);
        // Tears run in from the outer edge and the hem.
        if (Pattern.hash(b / 2, 5, 4) > 0.72) out -= 2.6;
        if (Pattern.hash(a / 2, 6, 4) > 0.8) hem -= 2.4;
        double hole = eaten(a, b, UPPER_HOLES);
        if (b < Math.floor(front) || a > out || b > hem || hole < 0) return 0;
        double r = eye(a, b);
        if (r < 1) return open(a, b, r, false);
        if (hole < 0.9) return c.dark.at(0.8);
        // The brow, a dark bow over the eye, thickest above its middle.
        double brow = b - (4.4 + 0.045 * (a - 13) * (a - 13));
        if (a > 5 && a < 22 && Math.abs(brow) < 0.9 - 0.03 * Math.abs(a - 13)) return c.dark.at(0.5);
        if (a > out - 2 || b > hem - 1.2) return c.dark.at(0.45 + 0.4 * Pattern.hash(a, b, 8));
        double tone = 0.86 - 0.02 * (b - front);
        // A smoky band inside the border, a soft shadow round the eye, and veins that fan out from the root.
        if (a > out - 5.5 && a < out - 3.4) tone -= 0.42;
        else if (r < 1.5) tone -= 0.34 - 0.2 * (r - 1);
        else if (Math.floorMod((int) Math.round(Math.atan2(b - 9, a + 4) * 22), 5) == 0) tone -= 0.17;
        return c.dust.at(tone);
    }

    /** Distance from the middle of the eye, 1 at the lids: 15 pixels wide and 9 high, a little pointed. */
    private static double eye(int a, int b) { return Math.pow(Math.abs(a - 13) / 7.6, 1.6) + Math.pow(Math.abs(b - 11) / 4.6, 1.8); }

    /** An open eye: dark, with a pale ring and a long pupil that has caught a light. */
    private int open(int a, int b, double r, boolean lit) {
        double ring = Math.hypot(a - 13, b - 11);
        if (a == 11 && b == 9) return c.eye.at(1);
        if (Math.abs(a - 13) < 2 && ring < 2.9) return lit ? 0 : c.dark.at(0);
        if (ring < 4.3) return c.eye.at(0.2 + 0.16 * ring);
        if (r > 0.72) return lit ? 0 : c.dark.at(0.1);
        return c.eye.at(0.08);
    }

    /** The lower wing: a fan with half of a small closed mouth, holes, and a dark hem. */
    private int lower(int a, int b) {
        // Straight behind where the tail goes on, cut away towards the body and the outer corner.
        double hem = a < 3 ? 10 + 2 * a : a > 16 ? 15 - 2.2 * (a - 16) - (a % 2) : 16, hole = eaten(a, b, LOWER_HOLES), r = Math.hypot(a * 0.78, b);
        if (b > hem || hole < 0) return 0;
        if (hole < 0.9 || b > hem - 1.6 && (a < 3 || a > 16)) return c.dark.at(0.75);
        if (a < 9 && Math.abs(b - (10 - 0.05 * a * a)) < 0.6) return c.dark.at(0.4);
        double tone = 0.72 - 0.018 * b;
        if (r > 10 && r < 11.4) tone -= 0.34;
        else if (Math.floorMod((int) Math.round(Math.atan2(b, a + 2) * 16), 5) == 0) tone -= 0.15;
        return c.dust.at(tone);
    }

    /** The long tail of the lower wing, torn into two uneven ribbons that get thin and dark towards the end. */
    private int streamer(int a, int b) {
        double middle = 6 + 0.01 * b * b, half = b < 4 ? 6.5 - b : 3 - 0.07 * b;
        double off = a - middle;
        if (Math.abs(off) > half || b > 4 && Math.abs(off - 0.4) < 0.6 || off > 0 && b > 14) return 0;
        return b > 17 ? c.dark.at(0.7) : c.dust.at(0.66 - 0.022 * b - (Math.abs(off) > half - 1 ? 0.18 : 0));
    }
}
