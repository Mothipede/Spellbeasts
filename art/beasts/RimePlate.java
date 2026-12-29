package beasts;

import java.util.List;
import kit.Creature;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** A plate of the Rimehare's track: dull until the third thump, then lit along its cracks. A rare hare's is red. */
public final class RimePlate implements Creature {
    private static final Ramp ICE = Ramp.of("#6FA6C0", "#8CC2DA", "#A9DDF0", "#C9ECF7", "#EAF9FE");

    private static final Ramp RED = Ramp.of("#4A070E", "#7A0E17", "#AD1A22", "#D8302E", "#FF6B55");

    @Override public String id() { return "rime_plate"; }

    @Override public List<Look> looks() { return List.of(new Look("plate", "rime_plate", null, 1), new Look("lit", "rime_plate", "rime_plate_lit_glow", 1),
        new Look("red", "rime_plate_red", null, 1), new Look("red, lit", "rime_plate_red", "rime_plate_red_lit_glow", 1)); }

    @Override public List<String> hidden(Look look) { return look.name().equals("plate") || look.name().equals("red") ? List.of("thorn_*", "point_*") : List.of(); }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean red = look.base().equals("rime_plate_red");
        Ramp ice = red ? RED : ICE;
        t.fill("*", p -> ice.at(p.up > 0.5 ? 0.36 + frost(p) : p.tone() - 0.15 + 0.35 * Pattern.hash(p.fx / 2, p.back / 3, 32)));
        if (look.glow() != null) t.light("*", p -> red ? RED.at(p.up < 0.5 ? 0.3 : 0.3 + frost(p)) : Ramp.hex(p.up < 0.5 ? "#5C93AD" : frost(p) > 0.3 ? "#EAF9FE" : frost(p) > 0.1 ? "#A9DDF0" : "#6FB0CC"));
        // Clear at the point, deeper at the foot.
        t.fill("thorn_*,point_*", p -> ice.at(thorn(p)));
        if (look.glow() != null) t.light("thorn_*,point_*", p -> ice.at(thorn(p)));
    }

    private static double thorn(Tex.Px p) {
        return p.box.name.startsWith("point") ? 0.95 : 0.8 - 0.06 * p.fy + (p.fx == 0 ? 0.15 : 0);
    }

    /** Rime along the cracks, thicker in places, and long slanting scratches of feet across all slabs. */
    private static double frost(Tex.Px p) {
        int x = (int) Math.floor(p.x), z = (int) Math.floor(p.z);
        boolean crack = p.fx == 0 && p.x > -6 || p.fy == 0 && p.z > -6 || p.box.name.equals("core");
        if (crack) return Pattern.hash(x / 2, z / 2, 31) > 0.35 ? 0.5 : 0.2;
        int slant = Math.floorMod(x + z, 9);
        return slant == 0 ? 0.35 : slant == 5 && Pattern.hash(x / 3, z / 3, 33) > 0.4 ? 0.18 : 0.06 * Pattern.patches(p.x, 0, p.z, 3, 34);
    }
}