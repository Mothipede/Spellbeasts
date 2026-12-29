package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** The polar bear under its coat of ice. The bare look, for when the coat is broken, only leaves the plates out. */
public final class SlowWinter implements Creature {
    /** Old ivory in the light and blue grey in the shade, so that the clear ice stands out from it. */
    private static final Ramp FUR = Ramp.of("#4F5A66", "#76828C", "#9DA7AB", "#BFC5C1", "#D9DAD0", "#EDEBDF");
    private static final Ramp ICE = Ramp.of("#3F7FA6", "#5FA6CC", "#86CBE8", "#B4E6F7", "#E8FAFF");
    private static final Ramp CLAW = Ramp.of("#15181C", "#262B31", "#3D444C", "#5A636C");
    private static final String PLATES = "plate_*,spike_*,icicles_*";

    @Override public String id() { return "slow_winter"; }

    @Override public List<Look> looks() {
        return List.of(new Look("coat", "slow_winter", "slow_winter_glow", 1), new Look("bare", "slow_winter_bare", null, 1));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean bare = look.glow() == null;
        fur(t);
        face(t, bare);
        if (bare) t.fill(PLATES, p -> 0);
        else ice(t);
    }

    private static void fur(Tex t) {
        t.fill("*", p -> p.box.plane() ? 0 : FUR.at(light(p) + 0.13 * Pattern.coat(p, 0.6, 4) + 0.05 * Pattern.patches(p.x, p.y, p.z, 8, 11)));
        // Long hair on the neck and the hump, combed out light.
        t.fill("neck,hump", p -> FUR.at(light(p) + 0.04 + 0.18 * Pattern.coat(p, 0.7, 9)));
        // Starved: the ribs show as dark hollows that lean back towards the belly.
        t.fill("flank:left", p -> {
            int along = Math.floorMod(p.back * 2 - p.fy, 8);
            boolean rib = p.fy > 1 && p.fy < 10;
            return FUR.at(light(p) - 0.04 + (rib ? along < 3 ? -0.2 : along == 5 ? 0.1 : 0 : 0) + 0.1 * Pattern.coat(p, 0.5, 4));
        });
        t.fill("chest_fur_l:left,belly_fur:left,neck_fur:left,beard:left", p -> hair(p.back, p.fy, p.fh, 1));
        t.fill("cheek_l:left,elbow_l:left,hock_fur_l:left", p -> hair(p.fy, p.back, p.fw, 2));
        // Yellowed and dirty towards the feet.
        t.fill("paw_l,paw_back_l", p -> FUR.at(light(p) - 0.04 + 0.12 * Pattern.coat(p, 0.5, 6)));
        t.fill("paw_l:front,paw_back_l:front", p -> FUR.at(p.fx % 3 == 2 && p.fy > 0 ? 0.08 : 0.72 - 0.1 * p.fy));
        t.fill("claw_l_1", p -> CLAW.at(p.tone() + 0.1));
        t.pens("s", "#B79E98", "d", "#8E7773");
        // Three old scars over the shoulder blade, where the fur never grew again.
        t.flanks("arm_l", 1, 3, "s..s...", ".s..s..", ".d...s.", "..s..d.", "..d...s", "......d");
        t.fill("ear_l:front", p -> p.fx > 0 && p.fx < p.fw - 1 && p.fy > 0 ? Ramp.hex("#5E5552") : Tex.KEEP);
    }

    /** The plates throw a deep shade on the fur below them. Without them it would look like dirt, so most of it is taken back. */
    private static double light(Tex.Px p) {
        return p.tone() + 0.16 + 0.4 * p.shade;
    }

    /** Hair of uneven length on a flat sheet: light at the root, blue at the ends. */
    private static int hair(int across, int along, int length, int seed) {
        double end = length - 2.5 * Pattern.hash(across / 2, 3, seed) - (across & 1);
        return along >= end ? 0 : FUR.at(0.72 - 0.4 * along / length + ((across & 1) == 0 ? 0.08 : 0));
    }

    /** Small dark eyes far forward, one white with a scar through it, and a long dark nose. */
    private static void face(Tex t, boolean bare) {
        t.fill("snout,snout_ridge,jaw", p -> FUR.at(p.tone() + 0.14 + 0.08 * Pattern.coat(p, 0.5, 6)));
        t.pens("k", "#20262C", "e", bare ? "#5E8CA0" : "#C9F4FF/#8FE3FF", "w", "#F4F6F2", "s", "#B79E98", "m", "#4C3A44", "g", "#6B7780");
        t.stamp("skull", Face.FRONT, 0, 1, "........s.", "gg.....gsg", "kek...kwsk", "gkg....kkg", ".......s..", ".......s..");
        t.stamp("skull", Face.LEFT, 0, 2, "g", "kk", "g");
        t.stamp("skull", Face.RIGHT, 0, 2, ".........g", "........kk", ".........g");
        t.fill("nose", p -> Ramp.hex(p.face == Face.TOP ? "#48525B" : p.face == Face.FRONT && p.fy == 1 && p.fx % 3 == 0 ? "#050607" : "#20262C"));
        t.flanks("snout", 0, 4, "kkkkkkkg");
        t.stamp("snout", Face.FRONT, 0, 3, "..kk..", "kkkkkk");
        for (String mouth : new String[] {"snout", "jaw"}) {
            t.stamp(mouth, mouth.equals("jaw") ? Face.TOP : Face.BOTTOM, 0, 0, "wmmmmw", "wmmmmw", "kmmmmk", "kmmmmk", "kmmmmk", "kkkkkk", "kkkkkk", "kkkkkk");
        }
    }

    /** Clear ice: dark in its depth, white along its edges and cracks, and lit from inside along the cracks. */
    private static void ice(Tex t) {
        t.fill("plate_*,spike_*", p -> {
            boolean edge = p.fx == 0 || p.fy == 0 || p.fx == p.fw - 1;
            if (crack(p)) return ICE.at(0.98);
            return ICE.at(p.tone() - 0.12 + (edge ? 0.3 : 0) + 0.3 * Pattern.patches(p.x, p.y, p.z, 3.5, 21) + (Math.floorMod(p.fx - p.fy, 7) == 0 ? 0.14 : 0));
        });
        t.fill("icicles_side_l:left,icicles_hip_l:left", p -> {
            int length = 1 + (int) (p.fh * Pattern.hash(p.fx / 2, 7, p.box.name.length()) + (p.fx & 1));
            return p.fy < length ? ICE.at(0.9 - 0.5 * p.fy / p.fh) : 0;
        });
        t.light("plate_*", p -> crack(p) ? Ramp.hex("#2F6E8C") : 0);
    }

    private static boolean crack(Tex.Px p) {
        int bend = p.fx + (int) (3 * Pattern.hash(p.fx / 2, p.box.name.length(), 5));
        return p.fw > 4 && p.fh > 4 && Math.floorMod(bend + 2 * p.fy, 13) == 0;
    }
}
