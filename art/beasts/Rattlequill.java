package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Crested porcupine: a coat nearly black, a pale mane, and ivory quills in dark rings whose tips glow like a cactus flower. A rare one is
 * black as soot with an ashen mane, its eyes burn, and seven of its quills are half as long again.
 *
 * <p>The second skin, to choose from: a sand coloured one of the savanna with a dark brow, a dark mane with pale ends, and one broad black
 * band on its quills. The rare one of it is brown like burnt earth.
 */
public final class Rattlequill implements Creature {
    private static final Ramp COAT = Ramp.of("#191413", "#29211F", "#3B302C", "#51433C", "#6B5A4F");
    private static final Ramp SOOT = Ramp.of("#0C0A0A", "#161213", "#221C1D", "#322A2A", "#463C3B");
    private static final Ramp ASH = Ramp.of("#4C4648", "#70686A", "#958C8D", "#B8AFAE", "#D3CCCA");
    private static final Ramp MANE = Ramp.of("#8C8073", "#BDB1A2", "#DDD3C4", "#F4EDE0", "#FFFBF2");
    private static final Ramp SAND = Ramp.of("#4A3521", "#6B4F31", "#8D6D46", "#AE8D60", "#CDB083");
    private static final Ramp BURNT = Ramp.of("#1E120C", "#332015", "#4B3020", "#65432D", "#845C40");
    /** The other way round, because a fringe gets darker towards its end and this one gets paler. */
    private static final Ramp DARK_MANE = Ramp.of("#F3E8D0", "#DCCBA8", "#6B5340", "#35281F", "#1F1713");
    private static final Ramp IVORY = Ramp.of("#A3937B", "#CBBCA2", "#E5D9C1", "#F8F1E1");
    private static final Ramp RING = Ramp.of("#1A1413", "#2A201E", "#3E302C");
    private static final Ramp TIP = Ramp.of("#B8446A", "#E86A8C", "#FF9DB8");

    /** From the tip down: where the dark rings begin and end on a quill, in pixels. */
    private static final int[][] RINGS = {{3, 5}, {8, 10}, {12, 20}};
    private static final int[][] BROAD_RINGS = {{4, 9}, {12, 20}};
    private static final int TIP_LENGTH = 2;

    @Override public String id() { return "rattlequill"; }

    /** Bald is the same animal without its rows: what is left when all quills are shot. */
    @Override public List<Look> looks() {
        return List.of(new Look("rattlequill", "rattlequill", "rattlequill_glow", 1), new Look("bald", "rattlequill", "rattlequill_glow", 1),
            new Look("rare", "rattlequill_rare", "rattlequill_rare_glow", 1), new Look("b", "rattlequill_b", "rattlequill_b_glow", 1),
            new Look("rare_b", "rattlequill_rare_b", "rattlequill_rare_b_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        return switch (look.name()) {
            case "bald" -> List.of("quill_*", "veil_*", "rare_*");
            case "rare", "rare_b" -> List.of();
            default -> List.of("rare_*");
        };
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().startsWith("rare"), second = look.name().endsWith("b");
        Ramp coat = second ? rare ? BURNT : SAND : rare ? SOOT : COAT, mane = second ? DARK_MANE : rare ? ASH : MANE;
        t.fill("*", p -> p.box.plane() ? 0 : coat.at(p.tone() + 0.08 + 0.12 * Pattern.lay(p, (a, b) -> Pattern.bristle(a, b, 31))));
        // Short stubble on the back, so that it isn't smooth when the quills are gone.
        t.fill("rump:top+left+right,hump:top,chest:top", p -> stubble(p) ? IVORY.step(0) : Tex.KEEP);
        t.fringe("crest:left,crest_l:left,crest_fan", mane, false, 0.72);
        t.fringe("whisker_l:left", MANE, true, 0.5);
        int[][] rings = second ? BROAD_RINGS : RINGS;
        t.fill("quill_*", p -> quill(fromTip(p), p.tone(), rings));
        t.light("quill_*", p -> tip(fromTip(p)));
        // On every look: the parts of a rare one are in the same model file. Their tips are twice as long.
        t.fill("rare_1", p -> quill(fromTip(p) / 2, p.tone(), rings));
        t.light("rare_1", p -> tip(fromTip(p) / 2));
        t.fill("veil_*", p -> inVeil(p) < 0 ? 0 : quill(inVeil(p), 0.45, rings));
        t.light("veil_*", p -> inVeil(p) < 0 ? 0 : tip(inVeil(p)));
        // Along the flank they lie one above the other and point backwards.
        t.fill("skirt_l", p -> inSkirt(p) < 0 ? 0 : quill(inSkirt(p), 0.4, rings));
        t.light("skirt_l", p -> inSkirt(p) < 0 ? 0 : tip(inSkirt(p)));
        // The quills of the tail are hollow and pale all over.
        t.fill("rattle*", p -> p.face == Face.BACK ? RING.step(0) : IVORY.at(p.tone() + 0.25));
        face(t, rare, second);
        t.fill("hand_l,foot_l", p -> p.face == Face.FRONT ? (p.fx % 2 == 0 ? MANE.step(2) : coat.step(0)) : coat.at(p.tone() - 0.15));
    }

    private static boolean stubble(Tex.Px p) {
        return p.y > 8 && Math.floorMod(p.u + p.v * 2, 5) == 0 && Pattern.hash(p.u, p.v, 33) > 0.35;
    }

    private static int fromTip(Tex.Px p) { return p.face == Face.TOP ? 0 : p.face == Face.BOTTOM ? p.box.h : p.fy; }

    /** The colour of a quill this far from its tip. */
    private static int quill(int fromTip, double tone, int[][] rings) {
        if (fromTip < TIP_LENGTH) return TIP.step(1);
        for (int[] ring : rings) {
            if (fromTip >= ring[0] && fromTip < ring[1]) return RING.at(tone);
        }
        return IVORY.at(tone + 0.15);
    }

    private static int tip(int fromTip) { return fromTip == 0 ? TIP.step(2) : fromTip < TIP_LENGTH ? TIP.step(1) : 0; }

    /** The sheet behind a row: quills of uneven length with air between them. How far from its tip this pixel is, or less than 0. */
    private static int inVeil(Tex.Px p) {
        // Counted from the middle, because both sides of a sheet have to show the same quills.
        int column = (int) Math.floor(Math.abs(p.x));
        return column % 2 == 0 ? p.fy - (int) (Pattern.hash(column, p.fh, 35) * 3) - column / 3 : -1;
    }

    private static int inSkirt(Tex.Px p) {
        return p.fy % 2 == 0 ? p.fw - 1 - p.back - (int) (Pattern.hash(p.fy, 5, 36) * 4) : -1;
    }

    /** Small eyes in a pale ring, a broad grey nose and yellow teeth. */
    private static void face(Tex t, boolean rare, boolean second) {
        Ramp coat = second ? rare ? BURNT : SAND : rare ? SOOT : COAT;
        // The brow. Its mane begins there.
        if (second) t.fill("skull:sides+top", p -> p.y > 11.5 - (p.z > -11 ? 1.5 : 0) ? COAT.at(p.tone()) : Tex.KEEP);        t.pens("k", "#0E0A0A", "e", rare ? "#FF7FA0/#FF9DB8" : "#C2476B/#E86A8C", "r", second ? rare ? "#8A7560" : "#D9C39A" : "#7D7067", "n", "#574A46", "l", "#75645D", "o", "#2B211F");
        t.flanks("skull", 1, 1, ".rr", "rek", ".rr");
        t.stamp("skull", Face.FRONT, 0, 1, "r.....r", "k.....k", "r.....r");
        t.stamp("nose", Face.FRONT, 0, 0, "lnl", "ono");
        t.fill("nose:top", p -> Ramp.hex("#6B5B55"));
        t.fill("muzzle", p -> p.face == Face.FRONT || p.side() && p.back < 2 ? coat.at(p.tone() + 0.4) : Tex.KEEP);

        t.fill("teeth", p -> Ramp.hex(p.face == Face.FRONT && p.fx == 1 ? "#C98A35" : "#E0A34A"));
        t.fill("ear_l:front+left", p -> Ramp.hex(p.fy == 0 ? "#51433C" : "#6E5750"));
    }
}
