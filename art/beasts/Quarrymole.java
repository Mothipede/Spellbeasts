package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Velvet-black mole with two spades for hands. The ore it digs through has stuck in its fur and on its claws. It lights up
 * when it strikes, the way redstone does. A rare one is older: scarred, with the picks of dead miners in its back.
 */
public final class Quarrymole implements Creature {
    /**
     * The colours of one skin.
     *
     * @param hands bare skin of hands, feet and nose
     * @param ore   dark while it is quiet, bright while it lights up
     * @param iron  the heads of the picks in its back
     */
    private record Skin(Ramp fur, Ramp hands, Ramp claw, Ramp ore, Ramp iron, int eye) { }

    private static final Ramp FLESH = Ramp.of("#6E4143", "#93595B", "#B47674", "#CB908B", "#DDABA1");
    private static final Ramp BONE = Ramp.of("#6E6758", "#8E8674", "#B8B09D", "#DAD4C2", "#EFECE0");
    private static final Ramp HORN = Ramp.of("#27201C", "#463B33", "#6D5F51", "#978775", "#BFB09B");
    private static final Ramp IRON = Ramp.of("#3C3E42", "#5D6066", "#83878D", "#A9ADB1", "#CFD2D4");
    private static final Ramp BRONZE = Ramp.of("#4A2A1C", "#7A4630", "#A8643F", "#CC8656", "#E8AE7C");
    private static final Ramp WOOD = Ramp.of("#2E2114", "#4A3620", "#69502F", "#866A41");
    private static final Ramp VERDIGRIS = Ramp.of("#1E4A43", "#2F7468", "#4DB9A8", "#8FEBD6");
    private static final Ramp RAW_COPPER = Ramp.of("#5E2F1C", "#9A5230", "#E2793F", "#FFB57A");
    private static final Ramp REDSTONE = Ramp.of("#4E0A08", "#7E120D", "#DE2A1A", "#FF7A55");
    private static final Ramp GOLD = Ramp.of("#5C3F10", "#8E6518", "#F0B52C", "#FFE48A");

    private static final Skin BLACK = new Skin(Ramp.of("#221C1B", "#322A28", "#463B38", "#5F524C", "#7A6B61"), FLESH, BONE, VERDIGRIS, IRON,
        Ramp.hex("#BFE8DC"));
    /** The colour of the clay it digs in. */
    private static final Skin CLAY = new Skin(Ramp.of("#2E1C15", "#472C20", "#643F2D", "#84583F", "#A47656"),
        Ramp.of("#5B4A46", "#7B6660", "#9C857C", "#B9A297", "#D3C0B4"), HORN, RAW_COPPER, IRON, Ramp.hex("#F2DDB8"));
    private static final Skin OLD = new Skin(Ramp.of("#15100F", "#231B19", "#332825", "#483934", "#625049"),
        Ramp.of("#4A2A2B", "#6A4040", "#875653", "#A26F69", "#BA8B82"), HORN, REDSTONE, IRON, Ramp.hex("#D9DDD8"));
    /** Gone grey. */
    private static final Skin GRIZZLED = new Skin(Ramp.of("#2F2E30", "#474548", "#646165", "#858186", "#ABA6A8"),
        Ramp.of("#40302F", "#5C4543", "#785C58", "#947570", "#AE8F88"), BONE, GOLD, BRONZE, Ramp.hex("#F4E9C8"));

    // Of the look that is being painted.
    private Skin skin;
    private boolean flares;

    @Override public String id() { return "quarrymole"; }

    /** Each "flare" is what lies over a skin while it strikes; its base is the same picture once more. */
    @Override public List<Look> looks() {
        return List.of(new Look("usual", "quarrymole", "quarrymole_glow", 1), new Look("b", "quarrymole_b", "quarrymole_b_glow", 1),
            new Look("rare", "quarrymole_rare", "quarrymole_rare_glow", 1), new Look("rare_b", "quarrymole_rare_b", "quarrymole_rare_b_glow", 1),
            new Look("flare", "quarrymole", "quarrymole_flare", 1), new Look("b_flare", "quarrymole_b", "quarrymole_b_flare", 1),
            new Look("rare_flare", "quarrymole_rare", "quarrymole_rare_flare", 1),
            new Look("rare_b_flare", "quarrymole_rare_b", "quarrymole_rare_b_flare", 1));
    }

    /** The picks in its hands are only there while it uses them. */
    @Override public List<String> hidden(Look look) {
        return look.name().startsWith("rare") ? List.of("held_*") : List.of("held_*", "pick_*", "stump");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().startsWith("rare"), second = look.base().endsWith("_b");
        flares = look.name().endsWith("flare");
        skin = rare ? second ? GRIZZLED : OLD : second ? CLAY : BLACK;
        fur(t);
        skin(t);
        face(t);
        claws(t, rare);
        ore(t, rare);
        if (rare) scars(t);
        picks(t);
    }

    /** Short dense velvet: a broad sheen along the back, hardly any strokes, and ragged hems where the coat meets the ground. */
    private void fur(Tex t) {
        t.fill("shoulders,withers,barrel,saddle,rump*,skull,crown,muzzle,jaw,arm_l,fore_l,thigh_l,shank_l", p -> {
            double sheen = p.up > 0.5 ? 0.12 - 0.02 * Math.abs(p.x) : 0;
            return skin.fur.at(p.tone() + 0.05 + sheen + 0.016 * (p.y - 6) + 0.14 * Pattern.coat(p, 0.5, 9));
        });
        t.fill("fringe_front:front,skirt_l:left,tail_hair:left", p ->
            p.fy >= p.fh - (p.fx % 3 == 1 ? 0 : p.fx % 3 == 2 ? 1 : 2) ? 0 : skin.fur.at(0.5 - 0.3 * p.fy / p.fh));
    }

    /** Bare skin, calloused on the hands, palest on the star. */
    private void skin(Tex t) {
        t.fill("paw_l,foot_l,tail", p -> skin.hands.at(p.tone() - 0.06 + 0.12 * Pattern.patches(p.x, p.y, p.z, 2.5, 3)));
        // The knuckles.
        t.fill("paw_l:top", p -> skin.hands.at(p.fx % 2 == 0 && p.back < 4 ? 0.3 : 0.62 + 0.12 * Pattern.patches(p.x, p.y, p.z, 2.5, 3)));
        t.fill("nose,ray_*", p -> skin.hands.at(p.tone() + 0.08));
        t.pens("k", "#3E2224");
        t.stamp("nose", Face.FRONT, 0, 0, "...", "k.k");
    }

    /** Small milky eyes that can't stand light, sunk in dark rings beside the muzzle, under a heavy brow. */
    private void face(Tex t) {
        t.fill("eye_l", p -> skin.eye);
        t.light("eye_l", p -> skin.eye);
        t.pens("k", "#120E0D");
        t.stamp("skull", Face.FRONT, 0, 0, "kk......kk", ".kk....kk.", "k.k....k.k", "kkk....kkk");
        t.flanks("skull", 0, 0, "kk", "k.k", ".kk", "kk");
    }

    /** Bone spades, worn pale along the edge, with a crust of ore. Those of an old one are chipped. */
    private void claws(Tex t, boolean rare) {
        t.fill("claw_*", p -> crusted(p) ? skin.ore.at(0.3) : rare && Pattern.hash(p.u, p.v, 41) > 0.86 ? skin.claw.at(0)
            : skin.claw.at(p.tone() + (p.box.name.contains("tip") ? 0.22 : 0) - (p.side() ? 0.08 * p.fy : 0)));
        t.light("claw_*", p -> crusted(p) && flares ? skin.ore.at(0.7) : 0);
    }

    private static boolean crusted(Tex.Px p) {
        // Thickest where they grow out of the hand, because digging wears it off the points.
        return !p.box.name.contains("tip") && p.up > -0.5 && p.back >= p.box.d - 4 && Pattern.hash(p.u, p.v, 3) > 0.45;
    }

    /** Ore in the fur of its back. An old one has whole veins of it. It takes a blow to make it shine. */
    private void ore(Tex t, boolean rare) {
        t.pens("o", pen(1, 2), "p", pen(2, 3));
        if (rare) {
            t.flanks("shoulders", 1, 0, "o....", ".op..", "...o..", "....p...", "..oo", ".p");
            t.flanks("barrel", 0, 1, "..o", "op", "......", ".......o", ".o....p", "..p");
            t.flanks("rump", 0, 1, ".p", "o.o", "...p");
            t.stamp("withers", Face.TOP, 1, 1, "..o..p", ".opo", "....o", "..p.oo");
            t.stamp("saddle", Face.TOP, 1, 1, "o..p", ".oo..o", "...p.o", "..o...p", ".o");
        } else {
            t.flanks("shoulders", 1, 0, "o", "po", "..", "...o");
            t.flanks("barrel", 1, 1, "", "o..", "po", "", "....o");
            t.stamp("withers", Face.TOP, 2, 2, "o", "po", "", ".....o");
            t.stamp("saddle", Face.TOP, 5, 2, "..o", "..po", "", "o");
        }
    }

    /** A pen for ore: this step of its colours, and that one as light. While it is quiet only a glimmer is left of that. */
    private String pen(int quiet, int lit) {
        return css(skin.ore.step(quiet)) + "/" + css(skin.ore.step(flares ? lit : lit - 2));
    }

    private static String css(int colour) { return String.format("#%06X", colour & 0xFFFFFF); }

    /** Bald scars where the coat never grew back. */
    private void scars(Tex t) {
        t.pens("s", css(skin.hands.step(1)), "d", css(skin.hands.step(0)));
        t.flanks("shoulders", 6, 0, "s", "ds", ".ds", "..d");
        t.flanks("barrel", 3, 3, "ds", ".ds", "..dh".replace('h', 's'));
        t.stamp("skull", Face.TOP, 1, 1, "..s", "...d", "...s");
        t.stamp("muzzle", Face.TOP, 0, 0, "s", ".d", "..s", "...d");
    }

    /** Rusty picks and broken shafts. */
    private void picks(Tex t) {
        t.fill("pick_shaft,stump", p -> WOOD.at(p.tone() + 0.05 + 0.3 * (Pattern.hash(p.fx, p.fy / 2, 7) - 0.5)));
        t.fill("pick_head,pick_tip_a", p -> skin.iron == IRON && Pattern.hash(p.u, p.v, 23) > 0.78 ? Ramp.hex("#7A4A2C")
            : skin.iron.at(p.tone() + 0.15 * (Pattern.hash(p.u, p.v, 5) - 0.5)));
    }
}
