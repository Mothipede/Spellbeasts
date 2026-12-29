package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Crested porcupine: a coat nearly black, a pale mane, and ivory quills in dark rings whose tips glow like a cactus flower. A rare one is
 * black as soot with an ashen mane, its eyes burn, and the old bone on its longest quills isn't its own.
 */
public final class Rattlequill implements Creature {
    private static final Ramp COAT = Ramp.of("#191413", "#29211F", "#3B302C", "#51433C", "#6B5A4F");
    private static final Ramp SOOT = Ramp.of("#0C0A0A", "#161213", "#221C1D", "#322A2A", "#463C3B");
    private static final Ramp BONE = Ramp.of("#6F6350", "#A89A7F", "#CFC3A6", "#E6DDC6");
    private static final Ramp ASH = Ramp.of("#4C4648", "#70686A", "#958C8D", "#B8AFAE", "#D3CCCA");
    private static final Ramp MANE = Ramp.of("#8C8073", "#BDB1A2", "#DDD3C4", "#F4EDE0", "#FFFBF2");
    private static final Ramp IVORY = Ramp.of("#A3937B", "#CBBCA2", "#E5D9C1", "#F8F1E1");
    private static final Ramp RING = Ramp.of("#1A1413", "#2A201E", "#3E302C");
    private static final Ramp TIP = Ramp.of("#B8446A", "#E86A8C", "#FF9DB8");

    /** From the tip down: where the dark rings begin and end on a quill, in pixels. */
    private static final int[][] RINGS = {{3, 5}, {8, 10}, {12, 20}};
    private static final int TIP_LENGTH = 2;

    @Override public String id() { return "rattlequill"; }

    /** Bald is the same animal without its rows: what is left when all quills are shot. */
    @Override public List<Look> looks() {
        return List.of(new Look("rattlequill", "rattlequill", "rattlequill_glow", 1), new Look("bald", "rattlequill", "rattlequill_glow", 1),
            new Look("rare", "rattlequill_rare", "rattlequill_rare_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        return switch (look.name()) {
            case "bald" -> List.of("quill_*", "veil_*", "rare_*");
            case "rare" -> List.of();
            default -> List.of("rare_*");
        };
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().equals("rare");
        Ramp coat = rare ? SOOT : COAT, mane = rare ? ASH : MANE;
        t.fill("*", p -> p.box.plane() ? 0 : coat.at(p.tone() + 0.08 + 0.12 * Pattern.lay(p, (a, b) -> Pattern.bristle(a, b, 31))));
        // Short stubble on the back, so that it isn't smooth when the quills are gone.
        t.fill("rump:top+left+right,hump:top,chest:top", p -> stubble(p) ? IVORY.step(0) : Tex.KEEP);
        t.fringe("crest:left,crest_l:left,crest_fan", mane, false, 0.72);
        t.fringe("whisker_l:left", MANE, true, 0.5);
        t.fill("quill_*", p -> quill(fromTip(p), p.tone()));
        t.light("quill_*", p -> tip(fromTip(p)));
        // On every look: the parts of a rare one are in the same model file. Their tips are twice as long.
        t.fill("rare_1", p -> quill(fromTip(p) / 2, p.tone()));
        t.light("rare_1", p -> tip(fromTip(p) / 2));
        skulls(t);
        t.fill("veil_*", p -> inVeil(p) < 0 ? 0 : quill(inVeil(p), 0.45));
        t.light("veil_*", p -> inVeil(p) < 0 ? 0 : tip(inVeil(p)));
        // Along the flank they lie one above the other and point backwards.
        t.fill("skirt_l", p -> inSkirt(p) < 0 ? 0 : quill(inSkirt(p), 0.4));
        t.light("skirt_l", p -> inSkirt(p) < 0 ? 0 : tip(inSkirt(p)));
        // The quills of the tail are hollow and pale all over.
        t.fill("rattle*", p -> p.face == Face.BACK ? RING.step(0) : IVORY.at(p.tone() + 0.25));
        face(t, rare);
        t.fill("hand_l,foot_l", p -> p.face == Face.FRONT ? (p.fx % 2 == 0 ? MANE.step(2) : coat.step(0)) : coat.at(p.tone() - 0.15));
    }

    private static boolean stubble(Tex.Px p) {
        return p.y > 8 && Math.floorMod(p.u + p.v * 2, 5) == 0 && Pattern.hash(p.u, p.v, 33) > 0.35;
    }

    private static int fromTip(Tex.Px p) { return p.face == Face.TOP ? 0 : p.face == Face.BOTTOM ? p.box.h : p.fy; }

    /** The colour of a quill this far from its tip. */
    private static int quill(int fromTip, double tone) {
        if (fromTip < TIP_LENGTH) return TIP.step(1);
        for (int[] ring : RINGS) {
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

    /** A man's skull and a fox's, yellow with age. */
    private static void skulls(Tex t) {
        t.fill("rare_skull_*,rare_jaw_big,rare_snout_small", p -> BONE.at(p.tone() + 0.2 + (Pattern.hash(p.u, p.v, 37) > 0.8 ? -0.25 : 0)));
        t.pens("k", "#17110F", "t", "#8C7D63");
        t.stamp("rare_skull_big", Face.FRONT, 0, 1, "kk.kk", "kk.kk", "..k..");
        t.stamp("rare_jaw_big", Face.FRONT, 0, 0, "t.t.");
        t.stamp("rare_skull_small", Face.FRONT, 0, 0, "k.k");
        t.flanks("rare_skull_small", 0, 1, "k");
        t.stamp("rare_snout_small", Face.FRONT, 0, 0, "kk");
    }

    /** Small eyes in a pale ring, a broad grey nose and yellow teeth. */
    private static void face(Tex t, boolean rare) {
        t.pens("k", "#0E0A0A", "e", rare ? "#FF7FA0/#FF9DB8" : "#C2476B/#E86A8C", "r", "#7D7067", "n", "#574A46", "l", "#75645D", "o", "#2B211F");
        t.flanks("skull", 1, 1, ".rr", "rek", ".rr");
        t.stamp("skull", Face.FRONT, 0, 1, "r.....r", "k.....k", "r.....r");
        t.stamp("nose", Face.FRONT, 0, 0, "lnl", "ono");
        t.fill("nose:top", p -> Ramp.hex("#6B5B55"));
        t.fill("muzzle", p -> p.face == Face.FRONT || p.side() && p.back < 2 ? (rare ? SOOT : COAT).at(p.tone() + 0.4) : Tex.KEEP);
        t.fill("teeth", p -> Ramp.hex(p.face == Face.FRONT && p.fx == 1 ? "#C98A35" : "#E0A34A"));
        t.fill("ear_l:front+left", p -> Ramp.hex(p.fy == 0 ? "#51433C" : "#6E5750"));
    }
}
