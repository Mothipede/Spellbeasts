package beasts;

import java.util.List;
import java.util.Map;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Rare;
import kit.Tex;

/**
 * A mountain hare, white or grey, with black ear tips and hard amber eyes. Only its eyes and the tips of the ice it
 * fights with glow. The rare one is a black or dark blue old buck with antlers of ice.
 */
public final class Rimehare implements Creature {
    private static final Ramp WINTER = Ramp.blend(5, "#7C8890", "#C3CDD3", "#F3F6F6");
    private static final Ramp SLATE = Ramp.blend(5, "#76838D", "#B0BCC4", "#E2E8EA");
    private static final Ramp SUMMER = Ramp.blend(5, "#3E4A56", "#687886", "#96A5B1");
    private static final Ramp DARK = Ramp.blend(5, "#0B0E13", "#1A2029", "#38424F");
    private static final Ramp ASH = Ramp.blend(5, "#121720", "#242C38", "#465262");
    private static final Ramp POINTS = Ramp.blend(5, "#0A1430", "#182A54", "#33508A");
    private static final Ramp ICE = Ramp.of("#5F9DBB", "#83C2DA", "#A9DDF0", "#D3F1FA", "#F4FDFF");
    private static final Ramp DEEP_ICE = Ramp.blend(5, "#1A5C8C", "#45B0E6", "#E2F9FF");
    private static final Ramp TOOTH = Ramp.of("#8A7B5C", "#B9A982", "#DDD0AE", "#F0E8D0");
    private static final Ramp CLAW = Ramp.of("#1B1D22", "#30343B", "#4B5159", "#6A717A");

    /** What is left of the light in the ice while it sleeps. */
    private static final Ramp DIM = Ramp.of("#1C3A48", "#284E5F", "#356274", "#457789");

    /** The colours of one skin: belly and legs, back, ears and face, and the ice. */
    private record Coat(Ramp fur, Ramp back, Ramp mask, Ramp ice) { }

    private static final Coat USUAL = new Coat(WINTER, SLATE, WINTER, ICE);
    private static final Map<String, Coat> COATS = Map.of("b", new Coat(Ramp.blend(5, "#56636F", "#8695A1", "#B4C0C9"), SUMMER, SUMMER, ICE),
        "rare", new Coat(ASH, DARK, DARK, DEEP_ICE), "rare b", new Coat(Ramp.blend(5, "#0C1838", "#1D3262", "#3E5E9A"), POINTS, POINTS, DEEP_ICE));

    @Override public String id() { return "rimehare"; }

    @Override public List<Look> looks() {
        return List.of(new Look("rimehare", "rimehare", "rimehare_glow", 1), new Look("asleep", "rimehare_asleep", "rimehare_asleep_glow", 1),
            new Look("b asleep", "rimehare_b_asleep", "rimehare_b_asleep_glow", 1), new Look("rare asleep", "rimehare_rare_asleep", "rimehare_rare_asleep_glow", 1),
            new Look("rare b asleep", "rimehare_rare_b_asleep", "rimehare_rare_b_asleep_glow", 1),
            new Look("b", "rimehare_b", "rimehare_b_glow", 1), new Look("rare", "rimehare_rare", "rimehare_rare_glow", 1),
            new Look("rare b", "rimehare_rare_b", "rimehare_rare_b_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        return look.name().startsWith("rare") ? List.of() : List.of("horn_*");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean asleep = look.name().endsWith("asleep");
        Coat coat = COATS.getOrDefault(look.name().replace(" asleep", ""), USUAL);
        Ramp light = asleep ? DIM : coat.ice;
        t.fill("*", p -> p.box.plane() ? 0 : colour(p, coat).at(p.tone() + 0.2 - muscles(p) + 0.12 * Pattern.coat(p, 0.65, 21)));
        t.fringe("bib:left", coat.fur, true, 0.8);
        t.fringe("cheek_l:left", coat.mask, true, 0.75);
        hackles(t, coat.back);
        ears(t);
        boolean rare = look.name().startsWith("rare");
        face(t, asleep, rare, coat);
        t.fill("claw_l", p -> p.face == Face.BACK || p.fx % 2 == 1 && p.face != Face.LEFT && p.face != Face.RIGHT ? 0 : CLAW.at(p.tone() + 0.2));
        t.fill("ice_*,horn_*", p -> ice(p, coat.ice));
        t.light("ice_*,horn_*", p -> glow(p, light));
        if (rare) {
            // The ice of a rare one is lit from the root to the tip, and has crept into its hide.
            t.light("horn_*,ice_*", p -> light.at(p.up > 0.5 ? 1 : 0.95 - 0.7 * p.fy / Math.max(1, p.fh)));
            Rare.veins(t, "chest,thigh_l", 6, 0.03, 31, Ramp.hex("#45B0E6"));
        }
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
    private static void face(Tex t, boolean asleep, boolean rare, Coat coat) {
        t.pens("k", "#17191F", "e", asleep ? "#2A2B33" : rare ? "#C8F3FF/#C8F3FF" : "#F2B23E/#C07A1C", "d", hex(coat.mask, 1), "m", hex(coat.mask, 2), "n", "#3A2F33");
        t.flanks("head", 0, 1, "kkk.", "keek", ".kkd", "d.d.");
        t.stamp("head", Face.FRONT, 0, 1, "kk...kk", "ek...ke", "kd...dk");
        t.fill("brow_l", p -> coat.mask.at(p.tone() - 0.32));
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
