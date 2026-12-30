package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Rare;
import kit.Tex;

/**
 * The Icemaul, a polar bear under plates of ice. The game hides the plates while its coat is broken. The rare one is the same
 * bear, grown old and iron grey, with a glacier on its back and ice round its forepaws. In the second skin the usual one has the
 * brown legs and hump of a bear with a grizzly in the family, and the rare one is as dark as a glacier bear.
 */
public final class IceBear implements Creature {
    private static final Ramp YOUNG = Ramp.blend(6, "#7F827F", "#C4C3B8", "#F6F3E8");
    private static final Ramp OLD = Ramp.blend(6, "#0B1826", "#1B3350", "#3E6690");
    private static final Ramp ICE = Ramp.of("#3F7FA6", "#5FA6CC", "#86CBE8", "#B4E6F7", "#E8FAFF");
    private static final Ramp DEEP_ICE = Ramp.of("#123A5C", "#1F5F8A", "#3C8FBC", "#7CC8E6", "#DDF7FF");
    private static final Ramp CLAW = Ramp.of("#15181C", "#262B31", "#3D444C", "#5A636C");
    private static final Ramp HONEY = Ramp.blend(6, "#77603C", "#BFA068", "#EAD3A0");
    private static final Ramp SOOT = Ramp.blend(6, "#0A0D12", "#1A2028", "#3A4552");

    @Override public String id() { return "ice_bear"; }

    @Override public List<Look> looks() {
        return List.of(new Look("coat", "ice_bear", "ice_bear_glow", 1), new Look("bare", "ice_bear", "ice_bear_glow", 1),
            new Look("b", "ice_bear_b", "ice_bear_b_glow", 1), new Look("rare", "ice_bear_rare", "ice_bear_rare_glow", 1),
            new Look("rare, bare", "ice_bear_rare", "ice_bear_rare_glow", 1), new Look("rare b", "ice_bear_rare_b", "ice_bear_rare_b_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        return switch (look.name()) {
            case "coat", "b" -> List.of("rare_*");
            case "rare", "rare b" -> List.of();
            default -> List.of("rare_*", "plate_*", "spike_*", "icicles_*");
        };
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean old = look.name().startsWith("rare"), second = look.name().endsWith("b");
        // The colour of its body, and that of its legs, hump and face.
        Ramp fur = !old ? second ? HONEY : YOUNG : second ? OLD : SOOT, points = fur;
        fur(t, fur, points);
        face(t, points, old);
        ice(t, "plate_*,spike_*", old ? DEEP_ICE : ICE, old);
        icicles(t, old ? DEEP_ICE : ICE);
        ice(t, "rare_*", DEEP_ICE, true);
        // The edge of every spike is lit.
        if (old) {
            Rare.tips(t, "rare_ice_*,spike_*", 6, Ramp.hex("#C6F3FF"));
            Rare.tips(t, "rare_club_*", 2, Ramp.hex("#B6EEFF"));
        }
    }

    private static void fur(Tex t, Ramp fur, Ramp points) {
        t.fill("*", p -> p.box.plane() ? 0 : (hasPoints(p) ? points : fur).at(light(p) + 0.08 * Pattern.coat(p, 0.6, 4) + 0.05 * Pattern.patches(p.x, p.y, p.z, 8, 11)));
        // Long hair on the neck and the hump, combed out light.
        t.fill("neck,hump", p -> (hasPoints(p) ? points : fur).at(light(p) + 0.04 + 0.09 * Pattern.coat(p, 0.7, 9)));
        t.fill("chest_fur_l:left,belly_fur:left,neck_fur:left,beard:left", p -> hair(fur, p.back, p.fy, p.fh, 1));
        t.fill("cheek_l:left,elbow_l:left,hock_fur_l:left", p -> hair(points, p.fy, p.back, p.fw, 2));
        t.fill("paw_l,paw_back_l", p -> points.at(light(p) - 0.04 + 0.12 * Pattern.coat(p, 0.5, 6)));
        t.fill("paw_l:front,paw_back_l:front", p -> points.at(p.fx % 3 == 2 && p.fy > 0 ? 0.08 : 0.72 - 0.1 * p.fy));
        t.fill("claw_l_1", p -> CLAW.at(p.tone() + 0.1));
        t.fill("ear_l:front", p -> p.fx > 0 && p.fx < p.fw - 1 && p.fy > 0 ? Ramp.hex("#5E5552") : Tex.KEEP);
    }

    /** The hump, the head and the legs, with a ragged edge at the shoulder and the hip. */
    private static boolean hasPoints(Tex.Px p) {
        String box = p.box.name;
        if (box.startsWith("arm") || box.startsWith("thigh")) return p.y < 16 + 5 * Pattern.patches(p.x, p.y, p.z, 4, 13);
        return box.equals("hump") || box.equals("skull") || box.startsWith("ear") || box.startsWith("shin") || box.startsWith("shank");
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

    /** Small eyes far forward under a dark frown, a long black nose, and teeth. */
    private static void face(Tex t, Ramp fur, boolean old) {
        t.fill("snout,snout_ridge,jaw", p -> fur.at(p.tone() + 0.14 + 0.08 * Pattern.coat(p, 0.5, 6)));
        t.pens("k", "#171B20", "e", "#C9F4FF/#8FE3FF", "w", "#F4F6F2", "m", "#4C2A34", "g", old ? "#39424B" : "#7D8890");
        t.stamp("skull", Face.FRONT, 0, 1, "kk......kk", "gkk....kkg", "kek....kek", "gkg....gkg");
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
            if (!old && crack(p)) return ice.at(0.98);
            return ice.at(p.tone() - 0.12 + (edge ? 0.3 : 0) + 0.14 * Pattern.patches(p.x, p.y, p.z, 3.5, 21));
        });
        // The spikes of the old one glow from the root up, so that its back is seen from far away at night.
        t.light(boxes, p -> !old && crack(p) ? Ramp.hex("#2F6E8C")
            : old && p.box.name.startsWith("rare_ice") && p.side() && p.fy > p.fh / 2 ? Ramp.hex(p.fy > p.fh * 3 / 4 ? "#4AB4E6" : "#246E98") : 0);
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
}
