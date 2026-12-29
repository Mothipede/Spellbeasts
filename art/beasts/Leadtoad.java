package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Warty toad the colour of old lead, with a sour mouth. The light lies under its plates, so it shows only while they are open.
 * A rare one is slag with molten metal in every crack, which blazes up when it strains.
 */
public final class Leadtoad implements Creature {
    private static final Ramp IRON = Ramp.of("#2E2B2C", "#474345", "#666164", "#8A8587", "#B3AEAE", "#D6D2CF");
    private static final Ramp WOOD = Ramp.of("#3A2A1E", "#54402D", "#70573D", "#8B7050");
    private static final Ramp TONGUE = Ramp.of("#7E3B46", "#A6525C", "#C46F74", "#DB9390");

    /**
     * The colours of a skin: its hide, plates and underside, and the light in it from dark to bright. For a rare one that is
     * molten metal.
     */
    private record Colours(Ramp hide, Ramp plate, Ramp belly, Ramp light, String eye, String eyeLow) { }

    /** Old lead with a violet light. */
    private static final Colours LEAD = new Colours(
        Ramp.of("#30313C", "#3D3F4C", "#4A4C5A", "#646778", "#7C7F92", "#989BAC"),
        Ramp.of("#3A3B47", "#525463", "#6C6F81", "#888B9D", "#A9ACBA", "#C6C8D2"),
        Ramp.of("#7C6A58", "#9C8872", "#B8A48C", "#CDBBA3"),
        Ramp.of("#5E4A9A", "#8E74D6", "#CDB8FF", "#F2EAFF"), "#F2A93B", "#C97F24");
    /** Brown as mud, with nearly black plates and a cold light. */
    private static final Colours MUD = new Colours(
        Ramp.of("#26231F", "#36312B", "#494238", "#625949", "#7F745D", "#9C9075"),
        Ramp.of("#1E2026", "#2D3038", "#40444E", "#585D69", "#787E8B", "#9BA2AE"),
        Ramp.of("#6E6A5C", "#8D8874", "#A9A48C", "#C2BDA6"),
        Ramp.of("#1F6F78", "#36A7AC", "#8FE6DF", "#E6FFFA"), "#D8D27A", "#A39A45");
    /** Black slag, orange inside. */
    private static final Colours SLAG = new Colours(
        Ramp.of("#121114", "#1C1A1E", "#29262B", "#3A363C", "#524C52", "#6E666B"),
        Ramp.of("#1A181C", "#2A272C", "#3E3A40", "#575157", "#746D72", "#948C8F"),
        Ramp.of("#3A1F1A", "#56302A", "#74463A", "#93604E"),
        Ramp.of("#8E1F0A", "#D4430F", "#FF7A1F", "#FFB347", "#FFE9A8"), "#FFE9A8", "#FF7A1F");
    /** A crust of rust, dark red inside. */
    private static final Colours RUST = new Colours(
        Ramp.of("#1C1412", "#2C1F1B", "#412D26", "#5A4035", "#785747", "#96725E"),
        Ramp.of("#2A2523", "#3E3734", "#574E49", "#736862", "#91857D", "#B0A49B"),
        Ramp.of("#2E2523", "#463936", "#5F4F4A", "#7B6861"),
        Ramp.of("#6A0F0A", "#B3200F", "#EB4318", "#FF7C35", "#FFC98A"), "#FFC98A", "#EB4318");

    @Override public String id() { return "leadtoad"; }

    @Override public List<Look> looks() {
        return List.of(new Look("leadtoad", "leadtoad", "leadtoad_glow", 1), new Look("rare", "leadtoad_rare", "leadtoad_rare_glow", 1),
            new Look("B", "leadtoad_b", "leadtoad_b_glow", 1), new Look("rare, B", "leadtoad_rare_b", "leadtoad_rare_b_glow", 1),
            new Look("rare, hot", "leadtoad_rare", "leadtoad_rare_glow_hot", 1), new Look("rare, B, hot", "leadtoad_rare_b", "leadtoad_rare_b_glow_hot", 1));
    }

    @Override public List<String> hidden(Look look) { return look.name().startsWith("rare") ? List.of() : List.of("mace_*", "slag_*", "fist_l", "fist_r"); }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().startsWith("rare"), second = look.name().contains("B"), hot = look.name().endsWith("hot");
        Colours c = rare ? second ? RUST : SLAG : second ? MUD : LEAD;
        t.fill("*", p -> c.hide.at(p.tone() + 0.12 + (p.up < -0.5 ? 0 : wart(p.u, p.v))));
        // Pale and mottled underneath, with a ragged border.
        t.fill("torso,rump,throat,jaw", p -> p.up < -0.5 || p.box.name.equals("throat") || p.side() && p.fy >= p.fh - 1 - (Pattern.hash(p.fx / 2, 1, 9) > 0.5 ? 1 : 0)
            ? c.belly.at(p.tone() + 0.25 + 0.12 * Pattern.patches(p.x, p.y, p.z, 2.4, 6)) : Tex.KEEP);
        plates(t, c);
        face(t, c);
        t.fill("hand_l,foot_l", p -> p.face == Face.FRONT || p.box.name.equals("foot_l") && p.face == Face.BACK ? c.hide.at(p.fx % 2 == 0 ? 0.75 : 0.05)
            : p.up > 0.5 && p.fx % 2 == 1 && p.back < 2 ? c.hide.step(0) : c.hide.at(p.tone() + 0.05));
        t.fill("tongue,tongue_tip", p -> TONGUE.at(p.tone() + 0.2 + (p.fx == p.fw / 2 ? 0.12 : 0)));
        // Lumpy, with the light edge that metal has where it set last.
        t.fill("slag_*,fist_l", p -> c.plate.at(p.tone() + 0.05 + 0.22 * Pattern.patches(p.x, p.y, p.z, 1.6, 17) + (p.side() && p.fy == 0 ? 0.14 : 0)));
        mace(t);
        if (rare) {
            melt(t, c, hot);
        }
    }

    /** Good iron on a wooden handle, like the one that players make. */
    private static void mace(Tex t) {
        t.fill("mace_*", p -> IRON.at(p.tone() + 0.05 + 0.18 * Pattern.patches(p.x, p.y, p.z, 1.8, 13) + (p.side() && p.fy == 0 ? 0.15 : 0)));
        t.fill("mace_flange_*", p -> IRON.at(p.tone() + 0.2));
        t.fill("mace_shaft", p -> WOOD.at(0.2 + 0.4 * p.tone() + (p.fy % 3 == 0 ? 0.2 : 0)));
    }

    /** How far a pixel is from the middle of the nearest crack: thin lines that carry on round the corners. */
    private static double crackAt(Tex.Px p) {
        return Math.abs(Pattern.field(p.x / 2.6, p.y / 2.6, p.z / 2.6, 21) - 0.5);
    }

    /**
     * Cracks full of molten metal, hottest under the plates. When it strains they open wider and are white in the middle.
     *
     * @param hot only changes the light, because both share the skin below it
     */
    private static void melt(Tex t, Colours c, boolean hot) {
        String cracked = "plate_*:sides+top,slag_*,fist_l,torso:sides+back,rump:sides+top,head:sides+top,thigh_l,arm_l";
        t.fill(cracked, p -> {
            double crack = crackAt(p);
            return crack < 0.02 ? c.light.at(0.6) : crack < 0.045 ? c.light.at(0.1) : Tex.KEEP;
        });
        t.light(cracked, p -> {
            double crack = crackAt(p);
            return hot ? crack < 0.03 ? c.light.at(0.95) : crack < 0.055 ? c.light.at(0.55) : crack < 0.085 ? c.light.at(0.05) : 0
                : crack < 0.02 ? c.light.at(0.45) : crack < 0.045 ? c.light.at(0.05) : 0;
        });
        // The skin of the throat is thin: the melt shows between dark blotches, most where it hangs lowest.
        t.fill("throat", p -> throat(p) < 0.42 ? c.belly.at(p.tone() * 0.6) : c.light.at(throat(p) < 0.62 ? 0.02 : 0.3));
        t.light("throat", p -> throat(p) < 0.42 ? 0 : c.light.at((throat(p) < 0.62 ? 0.02 : 0.3) + (hot ? 0.3 : 0)));
    }

    private static double throat(Tex.Px p) {
        return Pattern.hash((int) Math.floor(p.x), (int) Math.floor(p.y) * 57 + (int) Math.floor(p.z) * 131, 4) * 0.75 + (p.up < -0.5 ? 0.25 : p.fh > 1 ? 0.2 * p.fy / (p.fh - 1) : 0);
    }

    /** Round bumps two pixels wide, light on the upper left and dark below, scattered so that none touch. */
    private static double wart(int u, int v) {
        int col = Math.floorDiv(u, 4), row = Math.floorDiv(v + (col & 1) * 2, 4), x = Math.floorMod(u, 4), y = Math.floorMod(v + (col & 1) * 2, 4);
        if (Pattern.hash(col, row, 3) > 0.45 || x > 2 || y > 2 || x == 2 && y == 0) return 0;
        return x == 0 && y == 0 ? 0.26 : x < 2 && y < 2 ? 0.12 : -0.12;
    }

    /** Cast plates with a worn rim and a dent or two. Below them and on their inside is the light. */
    private static void plates(Tex t, Colours c) {
        t.fill("plate_*", p -> {
            boolean rim = p.fy == 0;
            boolean dent = Pattern.hash(p.u, p.v, 5) > 0.85;
            return c.plate.at(p.tone() + (rim ? 0.12 : dent ? -0.2 : -0.08));
        });
        t.fill("core:top", p -> c.light.at(core(p)));
        t.light("core:top", p -> c.light.at(core(p)));
        t.fill("plate_*:bottom", p -> c.light.at(0.3));
        t.light("plate_*:bottom", p -> c.light.at(p.fx == 0 || p.fx == p.fw - 1 ? 0.3 : 0.6));
    }

    /** Brighter towards the middle line of its back, in waves. */
    private static double core(Tex.Px p) {
        int in = Math.min(p.fx, p.fw - 1 - p.fx);
        return Math.min(0.95, 0.3 + 0.28 * in + (p.fy % 3 == 1 ? 0.12 : 0));
    }

    /** A mouth that turns down at the corners, small nostrils, and eyes under heavy lids, each with one lying pupil around its corner. */
    private static void face(Tex t, Colours c) {
        t.pens("k", "#16161C", "e", c.eye + "/" + c.eye, "f", c.eyeLow + "/" + c.eyeLow, "n", "#1B1B22");
        t.fill("head:sides,lip:sides", p -> p.fy == p.fh - 1 && p.face != Face.BACK ? Ramp.hex("#1E1E26") : Tex.KEEP);
        t.fill("jaw:front+left+right", p -> p.fy == 0 ? c.hide.at(0.62 + (p.fx % 3 == 1 ? 0.12 : 0)) : Tex.KEEP);
        t.stamp("jaw", Face.FRONT, 0, 0, "k........k");
        t.stamp("lip", Face.FRONT, 0, 0, "..n..n..");
        t.stamp("eye_l", Face.FRONT, 0, 0, "eee", "eke", "fkf");
        t.flanks("eye_l", 0, 0, "ee.", "ke.", "kf.");
        t.fill("lid_l", p -> c.hide.at(p.tone() + 0.05));
    }
}
