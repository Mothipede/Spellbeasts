package beasts;

import java.util.List;
import java.util.Map;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * A mountain hare in its winter coat: white with a slate saddle, black ear tips and hard amber eyes. Only its eyes and
 * the tips of the ice it fights with glow. The rare one is a dark old buck with antlers of deep blue ice. In the second skin the usual one is still half in its
 * brown summer coat, and the rare one is white with dark points.
 */
public final class Rimehare implements Creature {
    private static final Ramp WINTER = Ramp.of("#66727C", "#8E9BA5", "#B8C2C8", "#D9E0E2", "#F1F4F3");
    private static final Ramp SLATE = Ramp.of("#39444F", "#55626E", "#74828E", "#94A1AB", "#B4BFC6");
    private static final Ramp SUMMER = Ramp.of("#33281F", "#4D3D2F", "#6B5540", "#8B7156", "#AC9273");
    private static final Ramp DARK = Ramp.of("#14171D", "#20252D", "#2F3640", "#424B57", "#5C6672");
    private static final Ramp ASH = Ramp.of("#3E4650", "#5A646F", "#78838D", "#98A2AA", "#B9C1C6");
    private static final Ramp POINTS = Ramp.of("#1B2430", "#2A3645", "#3D4C5E", "#566779", "#738496");
    private static final Ramp ICE = Ramp.of("#5F9DBB", "#83C2DA", "#A9DDF0", "#D3F1FA", "#F4FDFF");
    private static final Ramp DEEP_ICE = Ramp.of("#123A5C", "#1F5F8A", "#3C8FBC", "#7CC8E6", "#DDF7FF");
    private static final Ramp TOOTH = Ramp.of("#8A7B5C", "#B9A982", "#DDD0AE", "#F0E8D0");
    private static final Ramp CLAW = Ramp.of("#1B1D22", "#30343B", "#4B5159", "#6A717A");

    /** What is left of the light in the ice while it sleeps. */
    private static final Ramp DIM = Ramp.of("#1C3A48", "#284E5F", "#356274", "#457789");

    /** The colours of one skin: belly and legs, back, ears and face, and the ice. */
    private record Coat(Ramp fur, Ramp back, Ramp mask, Ramp ice) { }

    private static final Coat USUAL = new Coat(WINTER, SLATE, WINTER, ICE);
    private static final Map<String, Coat> COATS = Map.of("b", new Coat(WINTER, SUMMER, SUMMER, ICE),
        "rare", new Coat(ASH, DARK, DARK, DEEP_ICE), "rare b", new Coat(WINTER, WINTER, POINTS, DEEP_ICE));

    @Override public String id() { return "rimehare"; }

    @Override public List<Look> looks() {
        return List.of(new Look("rimehare", "rimehare", "rimehare_glow", 1), new Look("asleep", "rimehare_asleep", "rimehare_asleep_glow", 1),
            new Look("b", "rimehare_b", "rimehare_b_glow", 1), new Look("rare", "rimehare_rare", "rimehare_rare_glow", 1),
            new Look("rare b", "rimehare_rare_b", "rimehare_rare_b_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        return look.name().startsWith("rare") ? List.of() : List.of("horn_*");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean asleep = look.name().equals("asleep");
        Coat coat = COATS.getOrDefault(look.name(), USUAL);
        Ramp light = asleep ? DIM : coat.ice;
        t.fill("*", p -> p.box.plane() ? 0 : colour(p, coat).at(p.tone() + 0.2 - muscles(p) + 0.24 * Pattern.coat(p, 0.65, 21)));
        t.fringe("bib:left", coat.fur, true, 0.8);
        t.fringe("cheek_l:left", coat.mask, true, 0.75);
        hackles(t, coat.back);
        ears(t);
        face(t, asleep, coat);
        t.fill("claw_l", p -> p.face == Face.BACK || p.fx % 2 == 1 && p.face != Face.LEFT && p.face != Face.RIGHT ? 0 : CLAW.at(p.tone() + 0.2));
        t.fill("ice_*,horn_*", p -> ice(p, coat.ice));
        t.light("ice_*,horn_*", p -> glow(p, light));
        // Gaps between the spikes on its toes.
        t.fill("ice_toe_l", p -> p.fx % 2 == 1 && p.face != Face.LEFT && p.face != Face.RIGHT ? 0 : Tex.KEEP);
        t.light("ice_toe_l", p -> p.fx % 2 == 1 && p.face != Face.LEFT && p.face != Face.RIGHT ? 0 : glow(p, light));
    }

    /** A saddle over the back that runs down the haunches, with a ragged edge, and the points: ears, face and forelegs. */
    private static Ramp colour(Tex.Px p, Coat coat) {
        String box = p.box.name;
        if (box.startsWith("ear") || box.equals("head") || box.equals("muzzle") || box.startsWith("brow")) return coat.mask;
        if (box.startsWith("fore") || box.startsWith("hand") || box.startsWith("shin") || box.startsWith("foot")) return coat.mask == POINTS ? POINTS : coat.fur;
        if (box.equals("scut")) return coat.fur;
        double edge = (box.startsWith("thigh") ? 8.4 : 9.6) + 2.4 * Pattern.patches(p.x, p.y, p.z, 2.6, 22);
        return p.y > edge ? coat.back : coat.fur;
    }

    /** Shade under the big muscle of the haunch and behind the shoulder. */
    private static double muscles(Tex.Px p) {
        if (p.face != Face.LEFT && p.face != Face.RIGHT) return 0;
        if (p.box.name.equals("chest")) return p.back > 6 ? 0.14 : 0;
        if (!p.box.name.startsWith("thigh")) return 0;
        return Math.abs(p.fy - 6 + p.back / 3) < 1 ? 0.16 : p.fy < 3 && p.back > 1 && p.back < 6 ? -0.1 : 0;
    }

    /** A stiff crest between the shoulders, standing up. */
    private static void hackles(Tex t, Ramp fur) {
        t.fill("hackles:left", p -> {
            int spike = Math.floorMod(p.back, 3), top = spike == 1 ? 0 : spike == 2 ? 1 : 2;
            return p.fy < top + (p.back > 6 ? 1 : 0) ? 0 : fur.at(0.05 + 0.12 * (p.fh - p.fy) - (spike == 0 ? 0.1 : 0));
        });
    }

    /** Black at the tips, as on every hare. Other bucks have torn a piece out of the right one. */
    private static void ears(Tex t) {
        t.fill("ear_l:front,ear_r:front,ear_tip_l:front,ear_tip_r:front", p -> p.fx == 1 ? Ramp.hex(p.fy % 3 == 0 ? "#6E5A58" : "#8A716C") : Tex.KEEP);
        t.fill("ear_tip_l,ear_tip_r", p -> p.up > 0.5 || p.side() && p.fy < 3 ? DARK.at(p.tone() - 0.1) : Tex.KEEP);
        hole(t, "ear_tip_r", 0, 2);
        hole(t, "ear_tip_r", 0, 3);
    }

    /** Takes a pixel out of the front of an ear and the one behind it. */
    private static void hole(Tex t, String ear, int x, int y) {
        t.fill(ear + ":front", p -> p.fx == x && p.fy == y ? 0 : Tex.KEEP);
        t.fill(ear + ":back", p -> p.fx == p.fw - 1 - x && p.fy == y ? 0 : Tex.KEEP);
    }

    /** Amber eyes in a dark ring under a heavy brow, a split lip, and the two gnawing teeth of a hare, no longer than they should be. */
    private static void face(Tex t, boolean asleep, Coat coat) {
        t.pens("k", "#17191F", "e", asleep ? "#2A2B33" : "#F2B23E/#C07A1C", "d", hex(coat.mask, 1), "m", hex(coat.mask, 2), "n", "#3A2F33");
        t.flanks("head", 0, 1, "kkk.", "keek", ".kkd", "d.d.");
        t.stamp("head", Face.FRONT, 0, 1, "kk...kk", "ek...ke", "kd...dk");
        t.fill("brow_l", p -> coat.mask.at(p.tone() - 0.22));
        // The roots of its whiskers, and the split in the lip.
        t.flanks("muzzle", 0, 1, "d.d.", ".d..", "mmm.");
        t.stamp("muzzle", Face.FRONT, 0, 1, ".dnd.", "..n..", "mmnmm");
        t.fill("nose", p -> Ramp.hex(p.up > 0.5 ? "#5B4A4E" : "#3A2F33"));
        t.fill("tooth_l", p -> TOOTH.at(0.95 - 0.2 * p.fy - (p.face == Face.LEFT ? 0.15 : 0)));
        t.fill("jaw", p -> p.up > 0.5 ? Ramp.hex("#4A2C30") : coat.fur.at(p.tone() - 0.05));
    }

    private static String hex(Ramp ramp, int step) { return String.format("#%06X", ramp.step(step) & 0xFFFFFF); }

    /** Clear at the tip, deeper at the foot, with one bright edge. */
    private static int ice(Tex.Px p, Ramp ice) {
        return ice.at(p.up > 0.5 ? 1 : 0.85 - 0.75 * p.fy / Math.max(1, p.fh) + (p.fx == 0 ? 0.12 : 0));
    }

    /** Only the tips are lit, or every spike would be one white patch. */
    private static int glow(Tex.Px p, Ramp ice) {
        return p.up > 0.5 || p.fy < 2 && p.side() ? ice.at(0.75 - 0.25 * p.fy) : 0;
    }
}
