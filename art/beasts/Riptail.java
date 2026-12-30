package beasts;

import java.util.List;
import java.util.stream.Stream;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Rare;
import kit.Tex;

/**
 * A river wolf, always wet, with the torn pale throat of a giant otter. The teeth of its saw are like a guardian's spines: dull
 * while they lie flat, and lit while it works with them. A rare one is old, blind in one eye, scarred, and has a trident and
 * two harpoons in its back. The second skin is chestnut, and its rare one overgrown with weed.
 */
public final class Riptail implements Creature {
    private static final Ramp SKIN = Ramp.of("#17120F", "#261D19", "#3A2D27", "#51413A");
    private static final Ramp BONE = Ramp.of("#8E7E5E", "#C2B38C", "#E2D7B6", "#F4EDD6");
    private static final Ramp WOOD = Ramp.of("#33241A", "#4E3828", "#6D5138", "#8A6B4B");
    private static final Ramp IRON = Ramp.of("#3A2A24", "#63463A", "#8F6048", "#B98560");
    private static final Ramp TRIDENT = Ramp.of("#1B4744", "#2A6C66", "#3F948A", "#6FC5B4", "#B7F0DC");
    private static final int GUMS = Ramp.hex("#5A2A28");
    private static final int SCAR = Ramp.hex("#3FC4AE");

    /** The colours of one look. */
    private record Colours(Ramp fur, Ramp throat, Ramp saw) { }

    private static final Ramp TEAL = Ramp.of("#1C6663", "#2F9E9A", "#45C4BD", "#A6F2EA");
    private static final Ramp LIT = Ramp.blend(4, "#1E7A70", "#3FC4AE", "#C6FFF0");
    private static final Colours BLACK = new Colours(Ramp.blend(6, "#1F1510", "#3C2A20", "#614736"), Ramp.blend(5, "#4E3B2C", "#7A604A", "#A1856A"), TEAL);
    private static final Colours CHESTNUT = new Colours(Ramp.blend(6, "#2B1A10", "#573822", "#865C3C"), Ramp.blend(5, "#5E452F", "#8E6E4E", "#B8966E"), TEAL);
    private static final Colours GREY = new Colours(Ramp.blend(6, "#07090A", "#13191B", "#2B3538"), Ramp.blend(5, "#12181A", "#232D30", "#3A474A"), LIT);
    private static final Colours WEED = new Colours(Ramp.blend(6, "#051211", "#0D2625", "#1D4643"), Ramp.blend(5, "#0D2221", "#1C3E3B", "#33605B"), LIT);

    @Override public String id() { return "riptail"; }

    /** Each skin twice: with its saw at rest, and at work. */
    @Override public List<Look> looks() {
        return Stream.of("", "_b", "_rare", "_rare_b").flatMap(skin -> Stream.of("", "_saw")
            .map(saw -> new Look("riptail" + skin + saw, "riptail" + skin, "riptail" + skin + saw + "_glow", 1))).toList();
    }

    @Override public List<String> hidden(Look look) {
        return look.name().contains("rare") ? List.of() : List.of("shaft_*", "fork_1", "prong_*", "barb_*");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().contains("rare"), second = look.name().contains("_b"), works = look.name().endsWith("_saw");
        Colours c = rare ? second ? WEED : GREY : second ? CHESTNUT : BLACK;
        Ramp fur = c.fur;
        t.fill("*", p -> p.box.plane() ? 0 : fur.at(p.tone() + 0.08 + wet(p)));
        // A bib with a torn edge, as every giant otter has one.
        t.fill("neck,chest", p -> p.up < -0.5 && p.box.name.equals("neck") || p.side() && p.face != Face.BACK && p.y < bib(p)
            ? c.throat.at(p.tone() + 0.1 + wet(p)) : Tex.KEEP);
        t.fill("hand_l,foot_l", p -> SKIN.at(p.tone() + 0.05 + (p.up > 0.5 && p.fx % 2 == 1 ? 0.25 : 0)));
        // Claws, with a gap in between.
        t.fill("claw_*", p -> p.fx == 1 ? 0 : BONE.at(p.back == 0 ? 0.9 : 0.4));
        t.fringe("crest:left", fur, false, 0.75);
        t.fringe("crest_neck:left", fur, false, 0.75);
        face(t, c, rare);
        saw(t, c, works);
        t.fill("stone", p -> Stone.colour(p, -1.5));
        irons(t, works);
        if (rare) {
            scars(t);
            // Its saw never goes dull, the sea is in its wounds, and the trident hums.
            if (!works) {
                t.light("saw_*", p -> tooth(p) < 0 ? 0 : c.saw.at(tooth(p) - 0.25));
                t.light("fork_1,prong_*", p -> TRIDENT.at(0.3 + 0.3 * p.tone()));
            }
            Rare.gashes(t, "hips", 1, 1, 7, Ramp.hex("#3FC4AE"), Ramp.hex("#2A9A88"));
        }
    }

    /** Long wet locks: light strokes that run back along the body. */
    private static double wet(Tex.Px p) { return 0.2 * Pattern.coat(p, 0.5, 42); }

    /** How high the pale throat reaches here: high at the jaw, gone behind the arms, and ragged everywhere. */
    private static double bib(Tex.Px p) {
        double edge = 2.4 * Pattern.hash((int) Math.floor(p.x * 0.5 + p.z), 3, 43);
        return p.box.name.equals("neck") ? 8.2 + edge : p.face == Face.FRONT ? 8 + edge : p.z < -7 ? 5 + edge : 0;
    }

    /** A heavy brow over small amber eyes, and a broad blunt muzzle with a hunter's teeth behind its lips. A rare one's left eye is white and dead. */
    private static void face(Tex t, Colours c, boolean rare) {
        Ramp fur = c.fur;
        t.fill("brow", p -> fur.at(p.tone() + 0.02 + (p.face == Face.FRONT ? -0.25 : 0.1)));
        t.fill("snout", p -> p.side() && p.fy >= 2 ? c.throat.at(p.tone() - 0.1 + wet(p)) : fur.at(p.tone() + 0.16 + wet(p)));
        t.fill("skull", p -> p.side() && p.face != Face.BACK && p.fy >= 4 ? c.throat.at(p.tone() - 0.1 + wet(p)) : Tex.KEEP);
        t.fill("nose", p -> Ramp.hex(p.up > 0.5 ? "#3A2B28" : "#120D0C"));
        t.fill("jaw", p -> p.up > 0.5 ? GUMS : c.throat.at(p.tone() - 0.05 + wet(p)));
        // Every second pixel is a tooth, the rest is air.
        t.fill("teeth,teeth_low", p -> !p.side() ? Ramp.hex("#3A1518") : (p.face == Face.FRONT ? p.fx : p.back) % 2 == 0 ? BONE.at(0.8) : Ramp.hex("#3A1518"));
        t.fill("fang_l", p -> BONE.at(p.fy == 0 ? 0.3 : 0.6 + 0.12 * p.fy));
        t.pens("k", "#0C0908", "e", "#E0A03A", "o", "#7A4A1C", "d", "#D8FFF6/#D8FFF6", "f", "#3FC4AE/#3FC4AE", "w", "#C9BFAA");
        // Under the brow. The front of the skull shows on both sides of the snout.
        t.stamp("skull", Face.FRONT, 0, 1, rare ? "eok..kfd" : "eok..koe", rare ? "ke....fk" : "ke....ek");
        t.flanks("skull", 0, 1, "eok", "kk.");
        t.fill("ear_l", p -> p.face == Face.FRONT ? SKIN.at(0.2) : fur.at(p.tone() + 0.05));
        t.stamp("whisker_l", Face.FRONT, 0, 0, "ww__", "__ww", "ww__");
    }

    /** Its tail: hide above, and along both edges teeth like those of a shark, longer towards the tip. At rest only the points shine. */
    private static void saw(Tex t, Colours c, boolean works) {
        t.fill("saw_*", p -> tooth(p) < 0 ? 0 : c.saw.at(tooth(p) - 0.1));
        t.light("saw_*", p -> tooth(p) < 0 ? 0 : works ? c.saw.at(tooth(p)) : tooth(p) > 0.9 ? c.saw.at(0.1) : 0);
        t.fill("tail_2,tail_3", p -> p.up > 0.5 && p.fx == p.fw / 2 ? SKIN.at(0.7) : Tex.KEEP);
    }

    /** How bright a tooth is here, from its root to its point, or -1 where there is none. Teeth are four pixels long and lean back. */
    private static double tooth(Tex.Px p) {
        if (p.box.name.equals("saw_tip")) {
            return Math.abs(p.x) < 2.2 - (p.z - 30.2) * 0.5 ? 0.4 + 0.12 * (p.z - 30.2) : -1;
        }
        double out = Math.abs(p.x) - (p.box.name.startsWith("saw_3") ? 2 : 2.5), length = 1 + Math.floorMod((int) Math.floor(p.z), 4) * 0.8;
        return out > length ? -1 : out > length - 1 ? 0.95 : 0.3 + 0.12 * Math.max(out, 0);
    }

    /** A trident out of a ruin in the sea, which lights up when it is driven in, and two harpoons of ash wood and rusty iron. */
    private static void irons(Tex t, boolean works) {
        t.fill("shaft_*", p -> WOOD.at(p.tone() + (p.fy % 5 == 0 ? -0.2 : 0.1)));
        t.fill("barb_*", p -> IRON.at(p.tone() + 0.3 * Pattern.patches(p.x, p.y, p.z, 2, 9)));
        t.fill("shaft_1,fork_1,prong_*", p -> TRIDENT.at(p.tone() + (p.box.name.equals("shaft_1") && p.fy % 4 == 1 ? -0.3 : 0.05)));
        if (works) t.light("shaft_1,fork_1,prong_*", p -> p.box.name.equals("shaft_1") && p.fy % 4 == 1 ? 0 : TRIDENT.at(0.55 + 0.3 * p.tone()));
    }

    /** Water weed that has taken root in the fur of its back. */
    private static void weed(Tex t) {
        t.fill("chest,hips,neck,tail,skull,brow", p -> p.y > 9 - 2 * Pattern.hash(p.u, 5, 61) && Pattern.field(p.x / 3, p.y / 4, p.z / 3, 62) > 0.56
            ? Ramp.of("#26401F", "#3B5E2B", "#56803A", "#7BA24E").at(p.tone() + 0.1 + wet(p)) : Tex.KEEP);
    }

    /** Long healed cuts across the shoulder, the hip and the face. */
    private static void scars(Tex t) {
        t.fill("chest:left+right,hips:left+right", p -> {
            int slant = p.back - p.fy / 2;
            boolean cut = (slant == 3 || slant == 6 && p.box.name.equals("chest")) && p.fy > 1 && p.fy < 8;
            return cut && p.box.name.equals("chest") ? SCAR : Tex.KEEP;
        });
        t.light("chest:left+right", p -> t.base[p.v * t.w + p.u] == SCAR ? Rare.dim(SCAR, 0.8) : 0);
        t.fill("snout:top", p -> p.fx + p.back / 2 == 4 ? SCAR : Tex.KEEP);
        t.fill("brow:top+front", p -> p.fx == 6 ? SCAR : Tex.KEEP);
    }
}
