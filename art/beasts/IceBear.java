package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * The Icemaul, a polar bear under plates of ice. The game hides the plates while its coat is broken. The rare one is the same
 * bear, grown old: grey, starved, scarred and blind in one eye, with a glacier on its back and the weapons of others in its hide.
 */
public final class IceBear implements Creature {
    private static final Ramp YOUNG = Ramp.of("#5B6670", "#8A959B", "#B4BAB8", "#D6D6CB", "#EAE7DA", "#F8F5EA");
    private static final Ramp OLD = Ramp.of("#2C343D", "#48535E", "#66727B", "#87929A", "#A6AEB0", "#C5C9C5");
    private static final Ramp ICE = Ramp.of("#3F7FA6", "#5FA6CC", "#86CBE8", "#B4E6F7", "#E8FAFF");
    private static final Ramp DEEP_ICE = Ramp.of("#123A5C", "#1F5F8A", "#3C8FBC", "#7CC8E6", "#DDF7FF");
    private static final Ramp CLAW = Ramp.of("#15181C", "#262B31", "#3D444C", "#5A636C");
    private static final Ramp IRON = Ramp.of("#2A2422", "#4A3A32", "#6E6660", "#94989A", "#C2CACD");
    private static final Ramp WOOD = Ramp.of("#2B1D14", "#443022", "#5E4531", "#7A5C42");
    private static final String PLATES = "plate_*,spike_*,icicles_*", RARE_ICE = "rare_ice_*";

    @Override public String id() { return "ice_bear"; }

    @Override public List<Look> looks() {
        return List.of(new Look("coat", "ice_bear", "ice_bear_glow", 1), new Look("bare", "ice_bear", "ice_bear_glow", 1),
            new Look("rare", "ice_bear_rare", "ice_bear_rare_glow", 1), new Look("rare, bare", "ice_bear_rare", "ice_bear_rare_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        return switch (look.name()) {
            case "coat" -> List.of("rare_*");
            case "bare" -> List.of("rare_*", "plate_*", "spike_*", "icicles_*");
            case "rare" -> List.of();
            default -> List.of(RARE_ICE, "plate_*", "spike_*", "icicles_*");
        };
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean old = look.name().startsWith("rare");
        fur(t, old ? OLD : YOUNG, old);
        face(t, old ? OLD : YOUNG, old);
        ice(t, PLATES.replace(",icicles_*", ""), old ? DEEP_ICE : ICE, old);
        icicles(t, old ? DEEP_ICE : ICE);
        if (old) {
            ice(t, RARE_ICE, DEEP_ICE, true);
            weapons(t);
        } else {
            t.fill("rare_*", p -> 0);
        }
    }

    private static void fur(Tex t, Ramp fur, boolean old) {
        t.fill("*", p -> p.box.plane() ? 0 : fur.at(light(p) + 0.13 * Pattern.coat(p, 0.6, 4) + 0.05 * Pattern.patches(p.x, p.y, p.z, 8, 11)));
        // Long hair on the neck and the hump, combed out light.
        t.fill("neck,hump", p -> fur.at(light(p) + 0.04 + 0.18 * Pattern.coat(p, 0.7, 9)));
        t.fill("chest_fur_l:left,belly_fur:left,neck_fur:left,beard:left", p -> hair(fur, p.back, p.fy, p.fh, 1));
        t.fill("cheek_l:left,elbow_l:left,hock_fur_l:left", p -> hair(fur, p.fy, p.back, p.fw, 2));
        t.fill("paw_l,paw_back_l", p -> fur.at(light(p) - 0.04 + 0.12 * Pattern.coat(p, 0.5, 6)));
        t.fill("paw_l:front,paw_back_l:front", p -> fur.at(p.fx % 3 == 2 && p.fy > 0 ? 0.08 : 0.72 - 0.1 * p.fy));
        t.fill("claw_l_1", p -> old ? DEEP_ICE.at(p.tone() + 0.3) : CLAW.at(p.tone() + 0.1));
        t.fill("ear_l:front", p -> p.fx > 0 && p.fx < p.fw - 1 && p.fy > 0 ? Ramp.hex("#5E5552") : Tex.KEEP);
        if (old) {
            // Starved: the ribs show as dark hollows that lean back towards the belly.
            t.fill("flank:left", p -> {
                int along = Math.floorMod(p.back * 2 - p.fy, 8);
                boolean rib = p.fy > 1 && p.fy < 11;
                return fur.at(light(p) - 0.04 + (rib ? along < 3 ? -0.3 : along == 5 ? 0.16 : 0 : 0) + 0.1 * Pattern.coat(p, 0.5, 4));
            });
            // Scars where the fur never grew again.
            t.pens("s", "#A8766E", "d", "#6E4440");
            t.flanks("arm_l", 1, 3, "s..s...", ".s..s..", ".d...s.", "..s..d.", "..d...s", "......d");
            t.flanks("rump", 2, 3, "ss.......", "..dss....", ".s...ds..", "..ds...s.");
        }
    }

    /** The plates throw a deep shade on the fur below them. Without them it would look like dirt, so most of it is taken back. */
    private static double light(Tex.Px p) {
        return p.tone() + 0.16 + 0.4 * p.shade;
    }

    /** Hair of uneven length on a flat sheet: light at the root, darker at the ends. */
    private static int hair(Ramp fur, int across, int along, int length, int seed) {
        double end = length - 2.5 * Pattern.hash(across / 2, 3, seed) - (across & 1);
        return along >= end ? 0 : fur.at(0.72 - 0.4 * along / length + ((across & 1) == 0 ? 0.08 : 0));
    }

    /** Small eyes far forward under a dark frown, a long black nose, and teeth. The old one is blind in its left eye. */
    private static void face(Tex t, Ramp fur, boolean old) {
        t.fill("snout,snout_ridge,jaw", p -> fur.at(p.tone() + 0.14 + 0.08 * Pattern.coat(p, 0.5, 6)));
        String eye = old ? "#FFE3D6/#FF5A3C" : "#C9F4FF/#8FE3FF";
        t.pens("k", "#171B20", "e", eye, "w", "#F4F6F2", "s", "#A8766E", "m", "#4C2A34", "g", old ? "#39424B" : "#7D8890", "b", "#D9DEDA");
        if (old) t.stamp("skull", Face.FRONT, 0, 1, "kk....s.kk", "gkk...skkg", "kek...kskk", "gkg...kbsg", ".......s..", "......s...");
        else t.stamp("skull", Face.FRONT, 0, 1, "kk......kk", "gkk....kkg", "kek....kek", "gkg....gkg");
        t.stamp("skull", Face.LEFT, 0, 2, "g", "kk", "g");
        t.stamp("skull", Face.RIGHT, 0, 2, ".........g", "........kk", ".........g");
        t.fill("nose", p -> Ramp.hex(p.face == Face.TOP ? "#48525B" : p.face == Face.FRONT && p.fy == 1 && p.fx % 3 == 0 ? "#050607" : "#20262C"));
        // The lip is drawn back from the teeth.
        t.flanks("snout", 0, 3, "kkkkkk..", "wkwkwkkg");
        t.stamp("snout", Face.FRONT, 0, 3, "kkkkkk", "wkwwkw");
        for (String mouth : new String[] {"snout", "jaw"}) {
            t.stamp(mouth, mouth.equals("jaw") ? Face.TOP : Face.BOTTOM, 0, 0, "wmmmmw", "wmmmmw", "kmmmmk", "kmmmmk", "kmmmmk", "kkkkkk", "kkkkkk", "kkkkkk");
        }
    }

    /** Clear ice: dark in its depth, white along its edges and cracks, and lit from inside along the cracks. */
    private static void ice(Tex t, String boxes, Ramp ice, boolean old) {
        t.fill(boxes, p -> {
            boolean edge = p.fx == 0 || p.fy == 0 || p.fx == p.fw - 1;
            if (crack(p)) return ice.at(0.98);
            return ice.at(p.tone() - 0.12 + (edge ? 0.3 : 0) + 0.3 * Pattern.patches(p.x, p.y, p.z, 3.5, 21) + (Math.floorMod(p.fx - p.fy, 7) == 0 ? 0.14 : 0));
        });
        // The spikes of the old one glow from the root up, so that its back is seen from far away at night.
        t.light(boxes, p -> crack(p) ? Ramp.hex(old ? "#4FB4DE" : "#2F6E8C")
            : old && p.box.name.startsWith("rare_ice") && p.side() && p.fy > p.fh / 2 ? Ramp.hex(p.fy > p.fh * 3 / 4 ? "#1D5674" : "#10344A") : 0);
    }

    private static void icicles(Tex t, Ramp ice) {
        t.fill("icicles_side_l:left,icicles_hip_l:left", p -> {
            int length = 1 + (int) (p.fh * Pattern.hash(p.fx / 2, 7, p.box.name.length()) + (p.fx & 1));
            return p.fy < length ? ice.at(0.9 - 0.5 * p.fy / p.fh) : 0;
        });
    }

    private static boolean crack(Tex.Px p) {
        int bend = p.fx + (int) (3 * Pattern.hash(p.fx / 2, p.box.name.length(), 5));
        return p.fw > 2 && p.fh > 4 && Math.floorMod(bend + 2 * p.fy, 13) == 0;
    }

    /** What hunters have left in it: three broken shafts, one with a rag, and a rusty sword. */
    private static void weapons(Tex t) {
        t.fill("rare_shaft_*", p -> WOOD.at(p.tone() + (p.fy % 5 == 0 ? -0.2 : 0.1)));
        t.fill("rare_blade_1", p -> IRON.at(p.tone() + 0.1 + 0.4 * Pattern.patches(p.x, p.y, p.z, 3, 8)));
        t.fill("rare_guard_1", p -> IRON.at(p.tone() - 0.1));
        t.fill("rare_grip_1", p -> WOOD.at(p.tone() + (p.fy % 2 == 0 ? 0.2 : -0.1)));
        t.fill("rare_rope_1", p -> p.fy >= p.fh - 3 * Pattern.hash(p.back, 4, 2) - (p.back & 1) ? 0
            : Ramp.hex(p.fy % 4 == 3 ? "#5A1C1E" : p.back % 3 == 0 ? "#7A2A28" : "#963932"));
    }
}
