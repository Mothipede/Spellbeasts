package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Velvet-black mole with bare pink hands. Ore dust shines in its fur, which with its eyes is all you see of it in a dark mine.
 * A rare one is older: scarred, with the picks of dead miners in its back, and redstone grown through its skin.
 */
public final class Quarrymole implements Creature {
    private static final Ramp FUR = Ramp.of("#2A2321", "#3B322F", "#4F4440", "#695B54", "#84746A");
    private static final Ramp SKIN = Ramp.of("#7E4A4B", "#A5676A", "#C98385", "#DE9F9C", "#EDBDB4");
    private static final Ramp CLAW = Ramp.of("#8A8272", "#B3AB99", "#D8D3C4", "#EFECE0");

    @Override public String id() { return "quarrymole"; }

    private static final Ramp OLD_FUR = Ramp.of("#17100F", "#241A18", "#322523", "#443330", "#5C4640");
    private static final Ramp OLD_SKIN = Ramp.of("#4A2224", "#6E3436", "#8F4A48", "#AD6660", "#C58A7C");
    private static final Ramp IRON = Ramp.of("#3C3E42", "#5D6066", "#83878D", "#A9ADB1", "#CFD2D4");
    private static final Ramp WOOD = Ramp.of("#2E2114", "#4A3620", "#69502F", "#866A41");
    private static final Ramp REDSTONE = Ramp.of("#4E0A08", "#8A120D", "#C41E14", "#F04A2E", "#FF9A78");
    /** Everything that only a rare one carries. */
    private static final List<String> TROPHIES = List.of("pick_*", "stump", "crystal_*", "fang_*");

    @Override public List<Look> looks() {
        return List.of(new Look("usual", "quarrymole", "quarrymole_glow", 1), new Look("rare", "quarrymole_rare", "quarrymole_rare_glow", 1));
    }

    @Override public List<String> hidden(Look look) { return look.name().equals("rare") ? List.of() : TROPHIES; }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().equals("rare");
        fur(t, rare ? OLD_FUR : FUR);
        skin(t, rare ? OLD_SKIN : SKIN);
        face(t);
        claws(t);
        if (rare) {
            scars(t);
        } else {
            oreDust(t);
        }
        trophies(t);
    }

    /** Bald scars, and veins of redstone that shine through the coat. They take the place of the ore dust. */
    private static void scars(Tex t) {
        t.fill("eye_l", p -> Ramp.hex("#FF5A3C"));
        t.light("eye_l", p -> Ramp.hex("#FF5A3C"));
        t.fill("claw_*", p -> p.face == Face.FRONT || p.back < 2 ? REDSTONE.at(0.35 + 0.2 * p.tone()) : IRON.at(p.tone() - 0.1));
        t.light("claw_*", p -> 0);
        t.light("claw_*:front+left+right+top", p -> p.face == Face.FRONT || p.back == 0 ? Ramp.hex("#C41E14") : 0);
        t.pens("r", "#C41E14/#C41E14", "h", "#F04A2E/#FF6A48", "s", "#8F4A48", "d", "#5A2C2C");
        t.flanks("shoulders", 1, 0, "r....s", ".hr..ds", "...r..ds", "....h..d", "..rr", ".h");
        t.flanks("barrel", 0, 1, "..r", "rh", "...ds", "....ds.r", ".r...dh", "..h");
        t.flanks("rump", 0, 1, ".h", "r.r", "...h");
        t.stamp("withers", Face.TOP, 1, 1, "..r..h", ".rhr", "....r", "..h.rr");
        t.stamp("saddle", Face.TOP, 1, 1, "r..h", ".rr..r", "...h.r", "..r...h", ".r");
        t.stamp("skull", Face.TOP, 1, 1, "..s", "...d", "...s");
        t.stamp("muzzle", Face.TOP, 0, 0, "s", ".d", "..s", "...d");
    }

    /** Rusty picks, broken shafts, crystals that are brightest at the tip, and yellow teeth. */
    private static void trophies(Tex t) {
        t.fill("pick_shaft,stump", p -> WOOD.at(p.tone() + 0.05 + 0.3 * (Pattern.hash(p.fx, p.fy / 2, 7) - 0.5)));
        t.fill("pick_head,pick_tip_a", p -> Pattern.hash(p.u, p.v, 23) > 0.78 ? Ramp.hex("#7A4A2C") : IRON.at(p.tone() + 0.15 * (Pattern.hash(p.u, p.v, 5) - 0.5)));
        t.fill("crystal_*", p -> REDSTONE.at(p.up > 0.5 ? 0.95 : p.side() ? 0.85 - 0.6 * p.fy / p.fh + (p.fx == 0 ? 0.15 : 0) : 0.1));
        t.light("crystal_*", p -> p.up > 0.5 ? Ramp.hex("#FF9A78") : p.side() && p.fy < p.fh - 2 ? REDSTONE.at(0.8 - 0.6 * p.fy / p.fh) : 0);
        t.fill("fang_l", p -> CLAW.at(p.tone() + 0.05 - 0.3 * (p.side() ? 1 - (double) p.fy / p.fh : 0)));
    }

    /** Short dense velvet: a broad sheen along the back, hardly any strokes, and ragged hems where the coat meets the ground. */
    private static void fur(Tex t, Ramp coat) {
        t.fill("shoulders,withers,barrel,saddle,rump*,skull,crown,muzzle,jaw,arm_l,fore_l,thigh_l,shank_l", p -> {
            double sheen = p.up > 0.5 ? 0.12 - 0.02 * Math.abs(p.x) : 0;
            return coat.at(p.tone() + 0.05 + sheen + 0.016 * (p.y - 6) + 0.14 * Pattern.coat(p, 0.5, 9));
        });
        t.fill("fringe_front:front,skirt_l:left,tail_hair:left", p ->
            p.fy >= p.fh - (p.fx % 3 == 1 ? 0 : p.fx % 3 == 2 ? 1 : 2) ? 0 : coat.at(0.5 - 0.3 * p.fy / p.fh));
    }

    /** Bare pink skin, palest on the star. */
    private static void skin(Tex t, Ramp hands) {
        t.fill("paw_l,foot_l,tail", p -> hands.at(p.tone() - 0.02 + 0.08 * Pattern.patches(p.x, p.y, p.z, 2.5, 3)));
        t.fill("nose,ray_*", p -> hands.at(p.tone() + 0.12));
        t.pens("k", "#5C3235");
        t.stamp("nose", Face.FRONT, 0, 0, "...", "k.k");
    }

    /** Small milky eyes that can't stand light, sunk in dark rings beside the muzzle. */
    private static void face(Tex t) {
        t.fill("eye_l", p -> Ramp.hex("#C4F5E6"));
        t.light("eye_l", p -> Ramp.hex("#A9E8D8"));
        t.pens("k", "#1C1716");
        t.stamp("skull", Face.FRONT, 0, 1, ".k......k.", "k........k", "kk......kk");
        t.flanks("skull", 0, 1, "k", ".k", "kk");
    }

    /** Bone spades with a faint glint of ore on the very tips. */
    private static void claws(Tex t) {
        t.fill("claw_*", p -> CLAW.at(p.tone() + 0.1));
        t.light("claw_*:front+left+right+top+bottom", p -> p.face == Face.FRONT || p.back == 0 ? Ramp.hex("#3F8579") : 0);
    }

    /** Bright ore dust in the fur of the back. */
    private static void oreDust(Tex t) {
        t.pens("o", "#4DB9A8/#4DB9A8", "p", "#7FD6C2/#7FD6C2");
        t.flanks("shoulders", 1, 0, "o", "po", "..", "...o");
        t.flanks("barrel", 1, 1, "", "o..", "po", "", "....o");
        t.stamp("withers", Face.TOP, 2, 2, "o", "po", "", ".....o");
        t.stamp("saddle", Face.TOP, 5, 2, "..o", "..po", "", "o");
    }
}