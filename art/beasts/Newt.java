package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * A great crested newt: wet, warty and nearly black, with a burning orange belly that says it is poisonous. Light the colour of
 * experience runs down its tail, which is where it keeps its healing, and looks out of its eyes. The rare one has been in pieces
 * more than once: seams of the same light hold it together.
 */
public final class Newt implements Creature {
    private static final Ramp HIDE = Ramp.of("#15191A", "#212827", "#303936", "#434E45", "#5A6656", "#78836C");
    private static final Ramp BELLY = Ramp.of("#8A3210", "#B84A12", "#DE681A", "#F28A2C");
    private static final Ramp COMB = Ramp.of("#1C1F20", "#2C2E2A", "#454232", "#6B5A34", "#94763C");
    private static final Ramp FLESH = Ramp.of("#5E2A30", "#8A4248", "#B4666A", "#D29490");
    private static final Ramp BONE = Ramp.of("#9C9478", "#C9C2A4", "#ECE7D0");
    private static final Ramp IRON = Ramp.of("#4A3A34", "#6A5A54", "#8C8A8A", "#B4B8BA");
    private static final Ramp WOOD = Ramp.of("#3E2C1C", "#5C4228", "#7A5A38");
    private static final int DIM = Ramp.hex("#5E9A2C"), LIT = Ramp.hex("#A6F04A"), BRIGHT = Ramp.hex("#E4FFB0");

    @Override public String id() { return "newt"; }

    @Override public List<Look> looks() {
        return List.of(new Look("usual", "newt", "newt_glow", 1), new Look("rare", "newt_rare", "newt_rare_glow", 1));
    }

    @Override public List<String> hidden(Look look) { return look.name().equals("rare") ? List.of() : List.of("extra_*"); }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().equals("rare");
        t.fill("hips,ridge*,chest,neck,skull,snout,crown,jaw,arm_l,fore_l,thigh_l,shin_l,paw_l,foot_l,extra_arm,extra_fore,extra_hand", Newt::hide);
        t.fill("comb*", p -> comb(p, COMB, 0.75));
        belly(t);
        face(t);
        t.fill("claws_l,toes_l,extra_claws", p -> p.fx % 2 == 0 || p.fy == p.fh - 1 && p.face == Face.TOP ? Ramp.hex(p.fx % 2 == 0 ? "#F28A2C" : "#B84A12") : 0);
        // What is left when the tail is off: raw, with the light still in the middle.
        t.fill("stump", p -> FLESH.at(p.tone() + 0.1));
        t.light("stump:back", p -> p.fx > 0 && p.fx < p.fw - 1 && p.fy > 0 && p.fy < p.fh - 1 ? LIT : 0);
        t.fill("stump:back", p -> p.fx > 0 && p.fx < p.fw - 1 && p.fy > 0 && p.fy < p.fh - 1 ? LIT : FLESH.at(0.6));
        tail(t, "");
        tail(t, "extra_");
        extras(t);
        if (rare) seams(t);
    }

    /** Wet black skin with round warts, and the fine white dots a crested newt has along its flanks. */
    private static int hide(Tex.Px p) {
        double wart = wart(p.u, p.v);
        if (p.side() && p.y < 7 && p.y > 3.5 && Pattern.hash(p.u, p.v, 21) > 0.9) return Ramp.hex("#A9B09A");
        boolean wet = p.up > 0.5 && Pattern.hash(p.u / 2, p.v, 4) > 0.86;
        return HIDE.at(p.tone() - 0.08 + wart + (wet ? 0.24 : 0) + 0.08 * Pattern.patches(p.x, p.y, p.z, 4, 5));
    }

    /** Bumps two pixels wide, lit from the upper left. */
    private static double wart(int u, int v) {
        int col = Math.floorDiv(u, 4), slid = v + (col & 1) * 2, row = Math.floorDiv(slid, 4), x = Math.floorMod(u, 4), y = Math.floorMod(slid, 4);
        if (Pattern.hash(col, row, 13) > 0.5 || x > 2 || y > 2) return 0;
        return x == 0 && y == 0 ? 0.24 : x < 2 && y < 2 ? 0.1 : -0.1;
    }

    /** A flat sheet with a torn upper edge, held up by darker rays. */
    private static int comb(Tex.Px p, Ramp ramp, double tone) {
        // Every spike is three pixels long: it rises, stands and is torn off behind. Some are shorter, where something bit it.
        int spike = Math.floorMod(p.back, 3), cut = (spike == 1 ? 0 : spike == 0 ? 2 : 3) + (Pattern.hash(p.back / 3, p.fw, 8) > 0.6 ? 1 : 0);
        if (p.fy < Math.min(cut, p.fh - 1)) return 0;
        return ramp.at(tone - 0.5 * p.fy / p.fh - (spike == 2 ? 0.18 : 0));
    }

    /** Orange below, with black blots like ink, climbing a little up the flanks. */
    private static void belly(Tex t) {
        t.fill("chest,hips,neck,jaw,arm_l,thigh_l", p -> {
            boolean low = p.up < -0.5 || p.side() && p.fy >= p.fh - 1 - (int) (Pattern.hash(p.fx / 2, p.box.d, 9) * (p.fh > 5 ? 3.4 : 1.8));
            if (!low) return Tex.KEEP;
            if (Pattern.field(p.x / 2.2, p.y / 2.2, p.z / 2.2, 17) > 0.64) return HIDE.step(0);
            return BELLY.at(p.tone() + (p.up < -0.5 ? 0.55 : 0.2));
        });
    }

    /** A wide flat mouth with too many teeth, and eyes like lamps on top, each with a lying pupil. */
    private static void face(Tex t) {
        t.fill("skull:sides,snout:sides", p -> p.fy == p.fh - 1 && p.face != Face.BACK ? HIDE.step(0) : Tex.KEEP);
        t.fill("jaw:top", p -> FLESH.at(0.3));
        t.fill("teeth_top:sides", p -> Math.floorMod(p.fx, 2) == 0 ? BONE.at(0.9) : 0);
        t.fill("teeth_low:sides", p -> Math.floorMod(p.fx, 2) == 1 ? BONE.at(0.7) : 0);
        t.fill("teeth_top:bottom+top,teeth_low:bottom+top", p -> FLESH.at(0.1));
        t.pens("n", "#0C0E10", "k", "#101410", "e", "#A6F04A/#A6F04A", "f", "#5E9A2C/#5E9A2C", "h", "#E4FFB0/#E4FFB0");
        t.stamp("snout", Face.FRONT, 0, 0, ".n...n.");
        t.fill("eye_l", p -> HIDE.at(p.tone() + 0.1));
        t.stamp("eye_l", Face.FRONT, 0, 1, "eh", "kk");
        t.flanks("eye_l", 0, 1, "hee", "kkf");
    }

    /**
     * A tail with its fins: dark, with one broad band of light from root to tip. The struck-off one is painted with it too.
     *
     * @param extra what the names of its boxes begin with
     */
    static void tail(Tex t, String extra) {
        String boxes = extra.isEmpty() ? "tail,tail_2,tail_3" : "extra_tail_*", fins = extra.isEmpty() ? "fin_*" : "extra_fin_*";
        t.fill(boxes, Newt::hide);
        t.fill(boxes, p -> p.up < -0.5 ? BELLY.at(0.5) : Tex.KEEP);
        for (String box : boxes.split(",")) {
            t.fill(box + ":left+right", p -> isBand(p) ? isCore(p) ? LIT : DIM : Tex.KEEP);
            t.light(box + ":left+right", p -> isBand(p) ? isCore(p) ? LIT : DIM : 0);
        }
        t.fill(fins, p -> {
            boolean top = !p.box.name.contains("low");
            int along = top ? p.fy : p.fh - 1 - p.fy, spike = Math.floorMod(p.back, 3);
            if (along < (spike == 1 ? 0 : spike == 0 ? 1 : 2) && along < p.fh - 1) return 0;
            return (top ? COMB : BELLY).at(0.8 - 0.5 * along / p.fh - (spike == 2 ? 0.2 : 0));
        });
        // The light shows through the skin of the fins as thin veins.
        t.light(fins, p -> {
            boolean top = !p.box.name.contains("low");
            int along = top ? p.fy : p.fh - 1 - p.fy;
            return top && Math.floorMod(p.back, 3) == 1 && along >= p.fh / 2 ? DIM : 0;
        });
    }

    /** How far this pixel is below the line of light, which wavers by a pixel. */
    private static int offLine(Tex.Px p) { return p.fy - p.fh / 2 + (Pattern.hash(p.back / 3, p.box.d, 12) > 0.5 ? 1 : 0); }

    /** The bright middle of the band. */
    private static boolean isCore(Tex.Px p) { return offLine(p) == 0; }

    /** The band with its frayed edges. */
    private static boolean isBand(Tex.Px p) {
        int off = offLine(p);
        return off == 0 || p.fh > 4 && Math.abs(off) == 1 && Pattern.hash(p.back / 2, off, 31) > 0.62;
    }

    /** What only the rare one has besides more of itself: weapons that others left in it. */
    private static void extras(Tex t) {
        t.fill("extra_eye_a,extra_eye_c", p -> p.fx == p.fw / 2 ? Ramp.hex("#101410") : LIT);
        t.light("extra_eye_a,extra_eye_c", p -> p.fx == p.fw / 2 ? 0 : LIT);
        t.fill("extra_blade", p -> p.fy == 0 || Pattern.hash(p.fx, p.fy / 2, 3) > 0.7 ? IRON.at(0.1) : IRON.at(p.fx == 0 ? 0.95 : 0.6));
        t.fill("extra_guard", p -> IRON.at(p.tone()));
        t.fill("extra_grip", p -> WOOD.at(p.fy % 2 == 0 ? 0.3 : 0.8));
        // A shaft with feathers at its upper end.
        t.fill("extra_arrow,extra_arrow_b", p -> p.fx == 1 ? WOOD.at(0.8) : p.fy < 3 ? Ramp.hex(p.fy == 1 ? "#A8A8A0" : "#D8D8D0") : 0);
    }

    /** Where it was torn, it knitted: ragged lines of light with stitches across, and pink new skin beside them. */
    private static void seams(Tex t) {
        seam(t, "chest", 4, 5);
        seam(t, "hips", 5, 6);
        seam(t, "skull", 3, 7);
        seam(t, "neck", 2, 8);
        for (String box : new String[] {"arm_l", "thigh_l", "extra_arm"}) seam(t, box, 2, 9);
    }

    private static void seam(Tex t, String box, int at, int seed) {
        java.util.function.ToIntFunction<Tex.Px> kind = p -> {
            if (p.face == Face.FRONT || p.face == Face.BACK || p.up < -0.5) return 0;
            // One coordinate runs along the seam and one across it, the same on the flank and on the back.
            int along = p.side() ? p.fy : p.fx, off = p.back - at - (Pattern.hash(along / 2, 1, seed) > 0.5 ? 1 : 0);
            return off == 0 ? 1 : Math.abs(off) == 1 ? along % 3 == 1 ? 2 : 3 : 0;
        };
        t.fill(box, p -> switch (kind.applyAsInt(p)) { case 1 -> LIT; case 2 -> BRIGHT; case 3 -> FLESH.at(p.tone()); default -> Tex.KEEP; });
        t.light(box, p -> switch (kind.applyAsInt(p)) { case 1 -> LIT; case 2 -> DIM; default -> 0; });
    }
}
