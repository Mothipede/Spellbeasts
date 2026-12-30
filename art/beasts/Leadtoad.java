package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Warty toad the colour of old lead, light or dark, with a sour mouth. The light lies under its plates, so it shows
 * only while they are open. A rare one is black or violet with a light in every crack, which blazes up when it
 * strains.
 */
public final class Leadtoad implements Creature {
    private static final Ramp IRON = Ramp.of("#2E2B2C", "#474345", "#666164", "#8A8587", "#B3AEAE", "#D6D2CF");
    private static final Ramp TONGUE = Ramp.of("#7E3B46", "#A6525C", "#C46F74", "#DB9390");

    /**
     * The colours of a skin: its hide, plates and underside, and the light in it from dark to bright. For a rare one that is
     * molten metal.
     */
    private record Colours(Ramp hide, Ramp plate, Ramp belly, Ramp light, String eye, String eyeLow) { }

    private static final Ramp AMETHYST = Ramp.of("#5E4A9A", "#8E74D6", "#CDB8FF", "#F2EAFF");
    private static final Ramp BLAZE = Ramp.of("#3A1F7A", "#6A3FD0", "#9E6BFF", "#CDB0FF", "#F6EEFF");
    /** Old lead with a violet light. */
    private static final Colours LEAD = new Colours(Ramp.blend(6, "#33353C", "#5E626D", "#9A9FAA"), Ramp.blend(6, "#3A3D45", "#6E7380", "#B4B9C4"),
        Ramp.blend(4, "#6B6A6E", "#939298", "#BFBEC2"), AMETHYST, "#CDB8FF", "#8E74D6");
    /** Brown as mud, with nearly black plates and a cold light. */
    private static final Colours MUD = new Colours(Ramp.blend(6, "#1C1D22", "#383A42", "#656873"), Ramp.blend(6, "#25262C", "#494C56", "#7F838F"),
        Ramp.blend(4, "#4A4A50", "#6C6C74", "#92929A"), AMETHYST, "#CDB8FF", "#8E74D6");
    /** Black slag, orange inside. */
    private static final Colours SLAG = new Colours(Ramp.blend(6, "#0A090B", "#19171A", "#37333A"), Ramp.blend(6, "#0E0D10", "#211F23", "#454148"),
        Ramp.blend(4, "#0E0C13", "#262130"), BLAZE, "#EADCFF", "#A884F0");
    /** A crust of rust, dark red inside. */
    private static final Colours RUST = new Colours(Ramp.blend(6, "#120B1E", "#2A1D42", "#4E3B70"), Ramp.blend(6, "#170F26", "#34264F", "#5E4A82"),
        Ramp.blend(4, "#150D22", "#35254C"), BLAZE, "#EADCFF", "#A884F0");

    @Override public String id() { return "leadtoad"; }

    @Override public List<Look> looks() {
        return List.of(new Look("leadtoad", "leadtoad", "leadtoad_glow", 1), new Look("rare", "leadtoad_rare", "leadtoad_rare_glow", 1),
            new Look("B", "leadtoad_b", "leadtoad_b_glow", 1), new Look("rare, B", "leadtoad_rare_b", "leadtoad_rare_b_glow", 1),
            new Look("rare, hot", "leadtoad_rare", "leadtoad_rare_glow_hot", 1), new Look("rare, B, hot", "leadtoad_rare_b", "leadtoad_rare_b_glow_hot", 1));
    }

    @Override public List<String> hidden(Look look) { return look.name().startsWith("rare") ? List.of() : List.of("ball*", "slag_*", "fist_l", "fist_r"); }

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
        ball(t, c);
        if (rare) {
            melt(t, c, hot);
        }
    }

    /** Cast lead, dull and dented, with blunt spikes worn bright at the ends. */
    private static void ball(Tex t, Colours c) {
        t.fill("ball", p -> IRON.at(0.8 * p.tone() - 0.2 + 0.1 * Pattern.patches(p.x, p.y, p.z, 1.8, 13)));
        t.fill("ball_top", p -> IRON.at(p.up > 0.5 ? 1 : 0.9 - 0.2 * p.fy));
        t.fill("ball_l", p -> IRON.at(p.face == Face.LEFT ? 1 : p.face == Face.FRONT ? 0.45 + 0.2 * p.fx : p.tone() + 0.25));
        t.fill("ball_front", p -> IRON.at(p.face == Face.FRONT ? 1 : 0.85 - 0.15 * p.back));
    }

    /** How far a pixel is from the middle of the nearest crack: thin lines that carry on round the corners. */
    private static double crackAt(Tex.Px p) {
        return Math.abs(Pattern.field(p.x / 4.2, p.y / 4.2, p.z / 4.2, 21) - 0.5);
    }

    /**
     * Cracks full of molten metal, hottest under the plates. When it strains they open wider and are white in the middle.
     *
     * @param hot only changes the light, because both share the skin below it
     */
    private static void melt(Tex t, Colours c, boolean hot) {
        String cracked = "plate_*:sides+top,slag_*,fist_l,torso:sides+back,rump:sides+top,head:sides+top";
        t.fill(cracked, p -> {
            double crack = crackAt(p);
            return crack < 0.014 ? c.light.at(0.6) : crack < 0.026 ? c.light.at(0.1) : Tex.KEEP;
        });
        t.light(cracked, p -> {
            double crack = crackAt(p);
            return hot ? crack < 0.012 ? c.light.at(0.95) : crack < 0.026 ? c.light.at(0.55) : crack < 0.036 ? c.light.at(0.05) : 0
                : crack < 0.014 ? c.light.at(0.6) : crack < 0.026 ? c.light.at(0.2) : 0;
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
        return x == 0 && y == 0 ? 0.18 : x < 2 && y < 2 ? 0.08 : -0.07;
    }

    /** Cast plates with a worn rim and a dent or two. Below them and on their inside is the light. */
    private static void plates(Tex t, Colours c) {
        t.fill("plate_*", p -> {
            boolean rim = p.fy == 0;
            boolean dent = Pattern.hash(p.u, p.v, 5) > 0.85;
            return c.plate.at(p.tone() + (rim ? 0.12 : dent ? -0.13 : -0.08));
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
