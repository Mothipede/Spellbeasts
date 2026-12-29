package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * The first Stormheron, the colour of a cloud before it breaks. Lightning has struck it so often that the burns branch
 * all over its wings. Sparks jump along its quills, and while it gathers lightning the quills and the burns light up.
 */
public final class LongThunder implements Creature {
    private static final Ramp STORM = Ramp.of("#1F2837", "#2E3A4F", "#3A495F", "#465872", "#587089", "#6B82A0", "#8499B3");
    private static final Ramp DARK = Ramp.of("#10141D", "#19202D", "#232C3D", "#2E3A4F");
    private static final Ramp PALE = Ramp.of("#71808F", "#94A5B3", "#B0C1CD", "#C9D8E2", "#E6EFF4");
    private static final Ramp BEAK = Ramp.of("#6E5020", "#A67B28", "#D9A62E", "#EFCB69");
    private static final Ramp LEG = Ramp.of("#2F2E2A", "#45433A", "#5E5B4C", "#7B7761");
    private static final Ramp SPARK = Ramp.of("#1F4E6E", "#2F7BA8", "#6FC7F2", "#B4E6FF", "#F2FCFF");

    @Override public String id() { return "long_thunder"; }

    @Override public List<Look> looks() {
        return List.of(new Look("long_thunder", "long_thunder", "long_thunder_glow", 4), new Look("charged", "long_thunder", "long_thunder_charged", 4));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        body(t);
        wings(t);
        neckAndHead(t);
        t.fill("knee_l,shin_l,toe_*,spur_l", p -> LEG.at(p.tone() + (p.box.name.equals("shin_l") && p.fy % 3 == 0 ? -0.22 : 0.05)));
        sparks(t, look.name().equals("charged"), frame);
    }

    /** Overlapping dark feathers above, pale breast, and long ragged plumes that hang from it. */
    private static void body(Tex t) {
        t.fill("*", p -> p.box.plane() ? 0 : STORM.at(p.tone() - 0.04 + 0.17 * Pattern.scales(p.u, p.v, 4, 3) + 0.07 * Pattern.patches(p.x, p.y, p.z, 5, 31)));
        t.fill("hump", p -> STORM.at(p.tone() - 0.2 + 0.15 * Pattern.scales(p.u, p.v, 4, 3)));
        t.fill("breast,torso:front+bottom", p -> PALE.at(p.tone() - 0.02 + 0.2 * Pattern.scales(p.u, p.v, 3, 4) - 0.012 * (30 - p.y)));
        t.fill("plume:left,plume_l:left", p -> strands(PALE, p.back, p.fy, p.fh - Math.abs(p.back - 2) * 0.9, 0.72));
        t.fill("skirt_l:left", p -> strands(STORM, p.back, p.fy, p.fh - Math.abs(p.back - 6) * 0.35, 0.5));
        t.fill("mane:left", p -> strands(STORM, p.fy, p.back, p.fw - 1, 0.6));
        t.fill("thigh_l,drum_l", p -> STORM.at(p.tone() + 0.02 + 0.2 * Pattern.scales(p.u, p.v, 3, 3)));
        t.fill("tail", p -> STORM.at(p.tone() + (p.fx % 3 == 2 ? -0.25 : 0.05)));
        t.fill("tail_fan:top", p -> feather(p.fx, p.back, 9.5 - Math.abs(p.fx - 4.5) * 0.7));
    }

    /** Long hair-like feathers of uneven length on a flat sheet, thinner towards the ends. */
    private static int strands(Ramp ramp, int across, int along, double length, double tone) {
        double end = length - 4 * Pattern.hash(across / 2, 9, 7) - (across & 1);
        return along >= end || along > end * 0.55 && across % 3 == 2 ? 0 : ramp.at(tone - 0.35 * along / length + (across % 3 == 0 ? 0.16 : 0));
    }

    /** One pixel of a row of flight feathers, four wide: a light shaft, a vane, a dark gap, and a torn end. */
    private static int feather(int across, int along, double length) {
        int x = Math.floorMod(across, 4), one = Math.floorDiv(across, 4);
        double end = length - 3.5 * Pattern.hash(one, 1, 6) - (x == 3 ? 1.5 : x == 0 ? 0.5 : 0);
        if (along > end || x == 3 && along > end * 0.6) return 0;
        return DARK.at((x == 1 ? 0.95 : x == 3 ? 0.1 : 0.62) - 0.03 * along + 0.1 * Pattern.hash(one, 2, 6));
    }

    /** Slate shoulders in rows, black flight feathers behind them, and pale burns that branch over both. */
    private static void wings(Tex t) {
        t.fill("wing_arm_l,hand_l", p -> STORM.at(p.tone() + 0.08 + 0.18 * Pattern.scales(p.fx, p.fy, 4, 2)));
        t.fill("coverts_l:top", p -> {
            if (p.back >= 7) return feather(p.fx, p.back, 15.8);
            return p.back == 6 && p.fx % 4 == 3 ? DARK.at(0.2) : STORM.at(0.5 + 0.24 * Pattern.scales(p.fx, p.back, 4, 3) - 0.02 * p.back);
        });
        // The hand feathers fan out: each starts further along than the last and slants to the tip.
        t.fill("primaries_l:top", p -> {
            int across = p.fx - p.back / 2;
            double length = 14.5 - Math.max(0, p.fx - 13) * 1.5;
            return across < -7 || p.fx > 18 ? 0 : p.back < 3 && p.fx < 10 ? STORM.at(0.5 + 0.2 * Pattern.scales(p.fx, p.back, 4, 3)) : feather(across + 8, p.back, length);
        });
        t.fill("coverts_l:top,primaries_l:top", p -> t.base[p.v * t.w + p.u] != 0 && burn(p) ? PALE.at(p.back < 7 ? 0.2 : 0.05) : Tex.KEEP);
    }

    /** Whether a pixel of a wing lies on a burn: a crooked line out from the shoulder with branches to the hem. */
    private static boolean burn(Tex.Px p) {
        int a = p.fx + (p.box.name.startsWith("primaries") ? 22 : 0);
        // Lightning has corners, not curves.
        int line = new int[] {4, 5, 5, 6, 7, 6, 5, 5, 4, 3, 3}[Math.floorMod(a / 2, 11)], from = p.back - line;
        if (from == 0) return true;
        // Every eight pixels a branch leaves it, slanting outwards and getting lost before the end of the feathers.
        return from > 0 && from < 9 && Math.floorMod(a - from / 2 - (from > 4 ? 1 : 0), 8) == 3;
    }

    /** Pale throat with dark dashes, black cap and eye stripe, a long yellow dagger of a beak that has gone dark at the tip. */
    private static void neckAndHead(Tex t) {
        t.fill("neck_*", p -> {
            boolean dash = p.v % 5 < 3 && (p.fx == 1 || p.fx == p.fw - 2);
            if (p.face == Face.FRONT) return dash ? DARK.at(0.6) : PALE.at(0.5 + (p.fx == p.fw / 2 ? 0.2 : 0));
            if ((p.face == Face.LEFT || p.face == Face.RIGHT) && p.back == 0) return PALE.at(0.22);
            return STORM.at(p.tone() + 0.04 + 0.18 * Pattern.scales(p.u, p.v, 3, 3));
        });
        t.fill("skull", p -> PALE.at(p.tone() + (p.up > 0.5 ? 0.2 : 0.12)));
        t.fill("cap", p -> DARK.at(p.tone() - 0.05));
        t.fringe("beard:left", PALE, true, 0.6);
        t.pens("k", "#10141D", "w", "#C9D8E2", "g", "#94A5B3", "e", "#6FC7F2/#B4E6FF", "o", "#2F7BA8/#2F7BA8");
        t.flanks("skull", 0, 0, "kkkkkkkk", "keokkkkk", "wkkkkkk.", "wwggk...");
        t.stamp("skull", Face.FRONT, 0, 0, "kkkkkk", "e....e", "kw..wk");
        t.fill("beak,beak_base", p -> p.z < -27 ? DARK.at(0.5) : BEAK.at(p.tone() + 0.3 - (p.side() && p.fy == p.fh - 1 ? 0.2 : 0) + 0.12 * Pattern.patches(p.x, p.y, p.z, 2.5, 41)));
        t.fill("jaw", p -> p.z < -25 ? DARK.at(0.4) : BEAK.at(p.tone() + 0.05));
    }

    /** The comb. At rest the tips glow and a spark climbs one quill after another; charged, every quill is lit and crackles. */
    private static void sparks(Tex t, boolean charged, int frame) {
        t.fill("quill_*", p -> p.back > p.box.d - 3 ? SPARK.at(p.back > p.box.d - 2 ? 0.6 : 0.3) : DARK.at(p.back % 4 == 3 ? 0.2 : 0.55));
        t.light("quill_*", p -> {
            int number = p.box.name.charAt(6) - '0', length = p.box.d;
            boolean hot = Pattern.hash(p.back / 2, number, 50 + frame) > 0.72;
            if (charged) return SPARK.at(hot ? 1 : 0.4 + 0.25 * p.back / length);
            if (p.back > length - 3) return SPARK.at(0.5);
            return number % 4 == frame && p.back / 3 == 1 + number % 3 ? SPARK.at(0.75) : 0;
        });
        if (!charged) return;
        t.light("coverts_l:top,primaries_l:top", p -> t.base[p.v * t.w + p.u] != 0 && burn(p) ? SPARK.at(0.2 + 0.6 * Pattern.hash(p.fx / 3, p.back / 3, 60 + frame)) : 0);
        t.light("neck_*:front", p -> p.v % 5 < 3 && (p.fx == 1 || p.fx == p.fw - 2) ? SPARK.at(0.45) : 0);
    }
}
