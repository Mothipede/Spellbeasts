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
 * A great crested newt: wet, warty and nearly black, with a burning orange belly that says it is poisonous. Light the colour of
 * experience runs down its tail, which is where it keeps its healing, and looks out of its eyes. The rare one has been in pieces
 * more than once: seams of the same light hold it together, and its comb is a sail.
 *
 * <p>It glows in three ways. Usually only the tail and the eyes do. Each time it mends, the tail and all the seams light up. Before its
 * skin bursts, its warts fill with poison.
 *
 * <p>The second skin is a marbled newt: black and moss green, with an orange line down its back.
 */
public final class Newt implements Creature {
    /** The colours of one of the two skins. {@code marbled}: the green of the second one, or null. */
    record Skin(Ramp hide, Ramp marbled, Ramp belly, Ramp comb) { }

    /** What glows besides eyes and tail. */
    enum Mood { USUAL, MEND, POISON }

    static final Skin CRESTED = new Skin(Ramp.blend(6, "#1B2119", "#3A4632", "#64744F"), null,
        Ramp.of("#8A3210", "#B84A12", "#DE681A", "#F28A2C"), Ramp.blend(5, "#20281A", "#3E4C30", "#667850"));
    static final Skin MARBLED = new Skin(Ramp.blend(6, "#241F15", "#4A402C", "#786A4A"), null,
        Ramp.of("#8A3210", "#B84A12", "#DE681A", "#F28A2C"), Ramp.blend(5, "#2A2418", "#50452E", "#7C6D4B"));
    /** The rare ones: black as bog water, and black green. */
    static final Skin BLACK = new Skin(Ramp.blend(6, "#070907", "#121611", "#2A3226"), null, Ramp.blend(4, "#0C0F0A", "#1E2418"), Ramp.blend(5, "#0A0D08", "#182013", "#2E3C22")), GREEN = new Skin(Ramp.blend(6, "#07120A", "#122A18", "#26502E"), null, Ramp.blend(4, "#0A160C", "#1C3A22"), Ramp.blend(5, "#0A180C", "#183A1C", "#2E6034"));
    private static final Ramp FLESH = Ramp.of("#5E2A30", "#8A4248", "#B4666A", "#D29490");
    private static final Ramp BONE = Ramp.of("#9C9478", "#C9C2A4", "#ECE7D0");
    private static final int DIM = Ramp.hex("#5E9A2C"), LIT = Ramp.hex("#A6F04A"), BRIGHT = Ramp.hex("#E4FFB0");

    @Override public String id() { return "newt"; }

    @Override public List<Look> looks() {
        List<Look> looks = new ArrayList<>();
        for (String skin : new String[] {"", "_rare", "_b", "_rare_b"}) {
            String name = skin.isEmpty() ? "usual" : skin.substring(1);
            looks.add(new Look(name, "newt" + skin, "newt" + skin + "_glow", 1));
            looks.add(new Look(name + "_mend", "newt" + skin, "newt" + skin + "_mend_glow", 1));
            looks.add(new Look(name + "_poison", "newt" + skin, "newt" + skin + "_poison_glow", 1));
        }
        return looks;
    }

    @Override public List<String> hidden(Look look) { return look.name().startsWith("rare") ? List.of() : List.of("extra_*"); }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().startsWith("rare");
        Skin skin = look.base().endsWith("_b") ? rare ? GREEN : MARBLED : rare ? BLACK : CRESTED;
        Mood mood = look.name().endsWith("_mend") ? Mood.MEND : look.name().endsWith("_poison") ? Mood.POISON : Mood.USUAL;
        t.fill("hips,ridge*,chest,neck,skull,snout,crown,jaw,arm_l,fore_l,thigh_l,shin_l,paw_l,foot_l", p -> hide(p, skin));
        t.fill("comb*", p -> comb(p, skin.comb, 0.75));
        belly(t, skin);
        face(t, skin);
        t.fill("claws_l,toes_l", p -> p.fx % 2 == 0 || p.fy == p.fh - 1 && p.face == Face.TOP ? skin.belly.step(p.fx % 2 == 0 ? 3 : 1) : 0);
        // What is left when the tail is off: raw, with the light still in the middle.
        t.fill("stump", p -> FLESH.at(p.tone() + 0.1));
        t.light("stump:back", p -> p.fx > 0 && p.fx < p.fw - 1 && p.fy > 0 && p.fy < p.fh - 1 ? LIT : 0);
        t.fill("stump:back", p -> p.fx > 0 && p.fx < p.fw - 1 && p.fy > 0 && p.fy < p.fh - 1 ? LIT : FLESH.at(0.6));
        tail(t, skin, mood, "");
        tail(t, skin, mood, "extra_");
        sail(t, skin, mood);
        if (rare) {
            seams(t, skin, mood);
            Rare.tips(t, "comb,comb_hips,comb_head", 3, mood == Mood.POISON ? Ramp.hex("#F28A2C") : LIT);
            t.fill("claws_l,toes_l", p -> p.fx % 2 == 0 ? LIT : 0);
            t.light("claws_l,toes_l", p -> p.fx % 2 == 0 ? DIM : 0);
        }
        if (mood == Mood.POISON) poison(t, skin);
    }

    /** Wet black skin with round warts, and the fine white dots a crested newt has along its flanks. */
    private static int hide(Tex.Px p, Skin s) {
        double wart = wart(p.u, p.v);
        
        boolean wet = p.up > 0.5 && Pattern.hash(p.u / 2, p.v, 4) > 0.86;
        if (s.marbled != null) {
            // Along the middle of the back, as wide as the ridge.
            if (p.up > 0.5 && Math.abs(p.x) < 1.1 && p.box.name.matches("ridge.*|crown|tail.*")) return s.belly.at(p.tone() + 0.1 + wart);
            // Broad green blots with ragged edges, and black between them.
            if (Pattern.field(p.x / 3.2, p.y / 3.2, p.z / 3.2, 29) + 0.1 * (Pattern.hash(p.u, p.v, 6) - 0.5) > 0.5) {
                return s.marbled.at(p.tone() + 0.05 + wart + (wet ? 0.2 : 0));
            }
        }
        return s.hide.at(p.tone() - 0.08 + wart + (wet ? 0.12 : 0) + 0.06 * Pattern.patches(p.x, p.y, p.z, 4, 5));
    }

    /** Bumps two pixels wide, lit from the upper left. */
    private static double wart(int u, int v) {
        int col = Math.floorDiv(u, 4), slid = v + (col & 1) * 2, row = Math.floorDiv(slid, 4), x = Math.floorMod(u, 4), y = Math.floorMod(slid, 4);
        if (Pattern.hash(col, row, 13) > 0.5 || x > 2 || y > 2) return 0;
        return x == 0 && y == 0 ? 0.18 : x < 2 && y < 2 ? 0.08 : -0.06;
    }

    /** A flat sheet with a torn upper edge, held up by darker rays. */
    private static int comb(Tex.Px p, Ramp ramp, double tone) {
        // Every spike is three pixels long: it rises, stands and is torn off behind. Some are shorter, where something bit it.
        int spike = Math.floorMod(p.back, 3), cut = (spike == 1 ? 0 : spike == 0 ? 2 : 3) + (Pattern.hash(p.back / 3, p.fw, 8) > 0.6 ? 1 : 0);
        if (p.fy < Math.min(cut, p.fh - 1)) return 0;
        return ramp.at(tone - 0.5 * p.fy / p.fh - (spike == 2 ? 0.18 : 0));
    }

    /** Orange below, with black blots like ink, climbing a little up the flanks. */
    private static void belly(Tex t, Skin s) {
        t.fill("chest,hips,neck,jaw,arm_l,thigh_l", p -> {
            boolean low = p.up < -0.5 || p.side() && p.fy >= p.fh - 1 - (int) (Pattern.hash(p.fx / 2, p.box.d, 9) * (p.fh > 5 ? 3.4 : 1.8));
            if (!low) return Tex.KEEP;
            if (Pattern.field(p.x / 2.2, p.y / 2.2, p.z / 2.2, 17) > 2) return s.hide.step(0);
            return s.belly.at(p.tone() + (p.up < -0.5 ? 0.55 : 0.2));
        });
    }

    /** A wide flat mouth with a row of small teeth, and eyes like lamps on top, each with a lying pupil. */
    private static void face(Tex t, Skin s) {
        t.fill("skull:sides,snout:sides", p -> p.fy == p.fh - 1 && p.face != Face.BACK ? s.hide.step(0) : Tex.KEEP);
        t.fill("jaw:top", p -> FLESH.at(0.3));
        t.fill("teeth_top:sides", p -> Math.floorMod(p.fx, 2) == 0 ? BONE.at(0.9) : 0);
        t.fill("teeth_low:sides", p -> Math.floorMod(p.fx, 2) == 1 ? BONE.at(0.7) : 0);
        t.fill("teeth_top:bottom+top,teeth_low:bottom+top", p -> FLESH.at(0.1));
        t.pens("n", "#0C0E10", "k", "#101410", "e", "#A6F04A/#A6F04A", "f", "#5E9A2C/#5E9A2C", "h", "#E4FFB0/#E4FFB0");
        t.stamp("snout", Face.FRONT, 0, 0, ".n...n.");
        t.fill("eye_l", p -> s.hide.at(p.tone() + 0.1));
        t.stamp("eye_l", Face.FRONT, 0, 1, "eh", "kk");
        t.flanks("eye_l", 0, 1, "hee", "kkf");
    }

    /**
     * A tail with its fins: dark, with one broad band of light from root to tip. The struck-off one is painted with it too.
     *
     * @param extra what the names of its boxes begin with
     */
    static void tail(Tex t, Skin s, Mood mood, String extra) {
        String boxes = extra.isEmpty() ? "tail,tail_2,tail_3" : "extra_tail_*", fins = extra.isEmpty() ? "fin_*" : "extra_fin_*";
        t.fill(boxes, p -> hide(p, s));
        t.fill(boxes, p -> p.up < -0.5 ? s.belly.at(0.5) : Tex.KEEP);
        for (String box : boxes.split(",")) {
            t.fill(box + ":left+right", p -> isBand(p) ? isCore(p) ? LIT : DIM : Tex.KEEP);
            // While it mends, the light is twice as broad and white in the middle.
            t.light(box + ":left+right", p -> mood != Mood.MEND ? isBand(p) ? isCore(p) ? LIT : DIM : 0
                : isCore(p) ? BRIGHT : Math.abs(offLine(p)) == 1 ? LIT : isBand(p) ? DIM : 0);
        }
        t.fill(fins, p -> {
            boolean top = !p.box.name.contains("low");
            int along = top ? p.fy : p.fh - 1 - p.fy, spike = Math.floorMod(p.back, 3);
            if (along < (spike == 1 ? 0 : spike == 0 ? 1 : 2) && along < p.fh - 1) return 0;
            return (top ? s.comb : s.belly).at(0.8 - 0.5 * along / p.fh - (spike == 2 ? 0.2 : 0));
        });
        // The light shows through the skin of the fins as thin veins.
        t.light(fins, p -> {
            boolean top = !p.box.name.contains("low");
            int along = top ? p.fy : p.fh - 1 - p.fy;
            return top && Math.floorMod(p.back, 3) == 1 && along >= p.fh / 2 ? mood == Mood.MEND ? LIT : DIM : 0;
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

    /** The second and third comb of a rare one, taller than the usual, with the light of its seams running up the rays. */
    private static void sail(Tex t, Skin s, Mood mood) {
        t.fill("extra_sail_*", p -> comb(p, s.comb, 0.9));
        t.light("extra_sail_*", p -> Math.floorMod(p.back, 3) == 1 && p.fy >= p.fh * (mood == Mood.USUAL ? 0.7 : 0.25)
            ? mood == Mood.POISON ? s.belly.step(3) : mood == Mood.MEND ? LIT : DIM : 0);
    }

    /** Its warts swell with orange poison, on the back and the flanks, and the edge of the comb drips with it. */
    private static void poison(Tex t, Skin s) {
        t.light("hips,chest,neck,skull,crown,ridge*,arm_l,thigh_l", p -> p.up > -0.5 && isWart(p.u, p.v) ? s.belly.step(wart(p.u, p.v) > 0.2 ? 3 : 2) : Tex.KEEP);
        t.light("comb*", p -> comb(p, s.comb, 1) != 0 && Math.floorMod(p.back, 3) == 1 ? s.belly.step(p.fy < 2 ? 3 : 1) : 0);
    }

    /** Whether this pixel is the lit part of a wart. */
    private static boolean isWart(int u, int v) { return wart(u, v) > 0; }

    /** Where it was torn, it knitted: ragged scars with stitches across. They light up each time it mends, and hardly show in between. */
    private static void seams(Tex t, Skin s, Mood mood) {
        seam(t, s, mood, "chest", 4, 5);
        seam(t, s, mood, "hips", 5, 6);
        seam(t, s, mood, "skull", 3, 7);
        seam(t, s, mood, "neck", 2, 8);
        for (String box : new String[] {"arm_l", "thigh_l"}) seam(t, s, mood, box, 2, 9);
    }

    private static void seam(Tex t, Skin s, Mood mood, String box, int at, int seed) {
        java.util.function.ToIntFunction<Tex.Px> kind = p -> {
            if (p.face == Face.FRONT || p.face == Face.BACK || p.up < -0.5) return 0;
            // One coordinate runs along the seam and one across it, the same on the flank and on the back.
            int along = p.side() ? p.fy : p.fx, off = p.back - at - (Pattern.hash(along / 2, 1, seed) > 0.5 ? 1 : 0);
            return off == 0 ? 1 : Math.abs(off) == 1 ? along % 3 == 1 ? 2 : 3 : 0;
        };
        t.fill(box, p -> switch (kind.applyAsInt(p)) { case 1 -> LIT; case 2 -> s.hide.at(0.95); case 3 -> s.hide.at(0.05); default -> Tex.KEEP; });
        t.light(box, p -> switch (kind.applyAsInt(p)) {
            case 1 -> mood == Mood.MEND ? BRIGHT : LIT;
            case 2 -> mood == Mood.MEND ? LIT : 0;
            default -> 0;
        });
    }
}
