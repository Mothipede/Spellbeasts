package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Rare;
import kit.Tex;

/**
 * A cave bat in rust-brown fur with wings like old leather. The inside of its ears is bare skin with veins, which light up a little
 * because that is what it hunts with. The rare one has lived in the deep dark: pale as bone, and what sound touches in it glows.
 */
public final class Bat implements Creature {
    private static final Ramp RUST = Ramp.blend(6, "#1C1512", "#43332A", "#7C6351");
    private static final Ramp SLATE = Ramp.blend(6, "#1B1C20", "#3D3F47", "#73767F");
    private static final Ramp BONE = Ramp.blend(6, "#05080C", "#101820", "#27363F");
    private static final Ramp EMBER = Ramp.blend(6, "#0C0806", "#1E1611", "#3C2F26");
    private static final Ramp LEATHER = Ramp.blend(5, "#1C1412", "#3B2C27", "#64504A");
    private static final Ramp SMOKE = Ramp.blend(5, "#141518", "#2E3037", "#555963");
    private static final Ramp VEIL = Ramp.blend(5, "#06090E", "#101A22", "#22343E");
    private static final Ramp CHAR = Ramp.blend(5, "#0A0706", "#1B1310", "#352822");
    private static final Ramp HORN = Ramp.of("#1A1716", "#3A332F", "#6B6058", "#A3968A", "#D5CABB");

    @Override public String id() { return "bat"; }

    @Override public List<Look> looks() {
        return List.of(new Look("usual", "bat", "bat_glow", 1), new Look("rare", "bat_rare", "bat_rare_glow", 1),
            new Look("b", "bat_b", "bat_b_glow", 1), new Look("rare_b", "bat_rare_b", "bat_rare_b_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        return look.name().startsWith("rare") ? List.of() : List.of("frill", "fang_*", "ear_tip_*", "mane", "hook_*");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().startsWith("rare"), second = look.name().endsWith("b");
        Ramp fur = rare ? second ? EMBER : BONE : second ? SLATE : RUST;
        Ramp skin = rare ? second ? CHAR : VEIL : second ? SMOKE : LEATHER;
        int light = Ramp.hex(rare ? "#3FE0D8" : "#3AA8A8");
        int dim = Ramp.hex(rare ? "#1C8F94" : "#1B5558");

        t.fill("*", p -> p.box.plane() ? 0 : fur.at(p.tone() + 0.03 + 0.1 * Pattern.coat(p, 0.7, 5)));
        // Paler on the breast, darkest along the back.
        t.fill("ruff,torso", p -> p.face == Face.BOTTOM || p.face == Face.FRONT && p.up < 0.5 ? fur.at(0.75 + 0.2 * Pattern.coat(p, 0.7, 8))
            : p.face == Face.TOP && Math.abs(p.fx - p.fw / 2.0) < 1.5 ? fur.at(0.2) : Tex.KEEP);
        t.fill("arm_l,finger_l,shank_l,muzzle,leaf,jaw", p -> skin.at(p.tone() + 0.18));
        t.fill("leaf:front,leaf:back", p -> p.fy == 0 && p.fx != 1 ? 0 : p.fx == 1 ? skin.at(0.2) : skin.at(0.95));
        t.fill("muzzle:front", p -> p.fy == 1 && p.fx != 1 && p.fx != 2 ? skin.at(0.05) : Tex.KEEP);
        t.fill("claws_l,thumb_l,hook_l,hook_tip_l", p -> HORN.at(p.tone() + 0.15 + (p.box.name.startsWith("hook_tip") && p.up < 0.4 ? 0.3 : 0)));
        t.fill("skull:front", p -> p.fy == 1 && (p.fx == 0 || p.fx == 5) ? light : p.fy <= 1 && (p.fx <= 1 || p.fx >= 4) ? fur.at(0.05) : Tex.KEEP);

        // The sails: skin between long bones, with a hem that hangs in arcs from bone to bone.
        t.fill("sail_l:top", p -> sail(skin, p.fx, p.back, 5.5, 12.6));
        t.fill("sail_tip_l:top", p -> sail(skin, p.fx, p.back, 6.5, 12.6 - 0.04 * p.fx * p.fx));
        if (rare) {
            // What sound touches in it glows: the bones of its wings, brightest at the hem.
            bones(t, "sail_l:top", 5.5, light, dim);
            bones(t, "sail_tip_l:top", 6.5, light, dim);
        }
        t.fill("tail:top", p -> p.back > 4 - Math.abs(p.fx - 2.5) ? 0 : skin.at(0.55 - (p.fx == 2 ? 0.2 : 0)));

        t.fill("ear_l", p -> ear(p.fx, p.fy) ? fur.at(p.tone() + (p.face == Face.BACK ? 0 : 0.1)) : p.face == Face.FRONT || p.face == Face.BACK || p.side() && p.fy == 0 || p.face == Face.TOP && p.fx != 2 && p.fx != 3 ? 0 : fur.at(0.4));
        t.fill("ear_in_l:front", p -> innerEar(p.fx, p.fy) ? skin.at(0.75 - 0.05 * p.fy) : 0);
// Veins that run up from the ear hole and fork.
        t.light("ear_in_l:front", p -> !innerEar(p.fx, p.fy) || !(p.fx == 2 && p.fy > 2 || p.fx == 1 && p.fy < 3 || p.fx == 3 && p.fy == 2) ? 0 : p.fy > 4 ? light : dim);
        t.light("skull:front", p -> p.fy == 1 && (p.fx == 0 || p.fx == 5) ? light : 0);

        // The frill: stiff hair in long points, like a second pair of ears, with a vein of light in every third.
        t.fill("frill:front", p -> frill(p) < 0 ? 0 : frill(p) < 1.5 ? skin.at(0.95) : isRay(p) ? skin.at(0.75) : skin.at(0.4 - 0.02 * frill(p)));
        t.light("frill:front", p -> frill(p) >= 0 && isRay(p) && frill(p) < 5 ? Rare.dim(light, 1 - 0.15 * frill(p)) : 0);
        t.fill("mane:left", p -> p.fy < new int[] {0, 1, 2, 3}[p.back % 4] ? 0 : fur.at(0.85 - 0.18 * p.fy));
        t.fill("fang_l", p -> HORN.at(p.fy < 1 ? 0.6 : 1));
        t.fill("ear_tip_l", p -> p.fy == 0 && p.fx == 0 && p.face != Face.TOP ? 0 : fur.at(p.tone() + 0.05));
    }

    private static void bones(Tex t, String box, double bay, int light, int dim) {
        t.light(box, p -> {
            if (t.base[p.v * t.w + p.u] >>> 24 == 0) return 0;
            double between = p.fx % bay / bay;
            if (between < 1 / bay) return p.back > 6 ? light : dim;
            return 0;
        });
        t.fill(box, p -> t.glow[p.v * t.w + p.u] >>> 24 == 0 ? Tex.KEEP : t.glow[p.v * t.w + p.u]);
    }

    /** How many pixels inside the points of the frill this is, less than 0 outside of it. */
    private static double frill(Tex.Px p) {
        double x = p.fx - 9.5, y = p.fy - 8, turn = Math.atan2(y, x), point = Math.abs(Math.floorMod((int) Math.round(Math.toDegrees(turn)) + 360, 30) - 15) / 15.0;
        return 10 - 4.5 * point - Math.hypot(x, y * 1.05);
    }

    private static boolean isRay(Tex.Px p) {
        int turn = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(p.fy - 8, p.fx - 9.5))) + 360, 60);
        return Math.min(Math.abs(turn - 15), 60 - Math.abs(turn - 15)) < 5;
    }

    /** Round at the top, narrow where it grows out of the head. */
    private static boolean ear(int x, int y) {
        return !(y == 0 && x != 2 && x != 3 || y == 1 && x == 0 || y == 8 && (x == 0 || x == 4));
    }

    private static boolean innerEar(int x, int y) { return !(y == 0 && x != 2 || y == 6 && (x == 0 || x == 3)); }

    /**
     * Skin between long finger bones.
     *
     * @param bay    from one bone to the next
     * @param length how far back the skin reaches here, at a bone
     */
    private static int sail(Ramp skin, int across, int along, double bay, double length) {
        double between = across % bay / bay;
        double hem = length - 4 * Math.sin(Math.PI * between);
        if (along > hem) return 0;
        if (between < 1 / bay) return skin.at(0.9 - 0.025 * along);
        // Thinnest, and so palest, in the middle of each bay, with a crease or two running back along it.
        return skin.at(0.3 + 0.2 * Math.sin(Math.PI * between) + 0.012 * along + 0.08 * Pattern.hash(across, along / 5, 12) - (along > hem - 1.2 ? 0.22 : 0));
    }
}
