package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * A river wolf, nearly black and always wet, with the torn pale throat of a giant otter. The teeth of its saw glow teal.
 * A rare one has gone grey, is blind in one eye, and carries the irons and the scars of everyone who has tried.
 */
public final class Riptail implements Creature {
    private static final Ramp FUR = Ramp.of("#15100E", "#201815", "#2E231D", "#3F3028", "#574337");
    private static final Ramp OLD_FUR = Ramp.of("#101214", "#1A1D20", "#272B2F", "#383D41", "#545A5D");
    private static final Ramp THROAT = Ramp.of("#6E5A45", "#93795D", "#B89C7B", "#D3BB99");
    private static final Ramp SKIN = Ramp.of("#17120F", "#261D19", "#3A2D27", "#51413A");
    private static final Ramp BONE = Ramp.of("#8E7E5E", "#C2B38C", "#E2D7B6", "#F4EDD6");
    private static final Ramp SAW = Ramp.of("#1C6663", "#2F9E9A", "#45C4BD", "#A6F2EA");
    private static final Ramp WOOD = Ramp.of("#33241A", "#4E3828", "#6D5138", "#8A6B4B");
    private static final Ramp IRON = Ramp.of("#3A2A24", "#63463A", "#8F6048", "#B98560");
    private static final Ramp CLOTH = Ramp.of("#4A1E1C", "#6E2C28", "#8E3F36", "#A8584A");
    private static final int GUMS = Ramp.hex("#6E2A2C");
    private static final int SCAR = Ramp.hex("#A08A80");

    @Override public String id() { return "riptail"; }

    @Override public List<Look> looks() {
        return List.of(new Look("riptail", "riptail", "riptail_glow", 1), new Look("rare", "riptail_rare", "riptail_rare_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        return look.name().equals("rare") ? List.of() : List.of("shaft_*", "fork_1", "prong_*", "barb_*", "collar", "chain", "spine_*", "hook", "line", "rag_2");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().equals("rare");
        Ramp fur = rare ? OLD_FUR : FUR;
        t.fill("*", p -> p.box.plane() ? 0 : fur.at(p.tone() + 0.08 + wet(p)));
        // A bib with a torn edge, as every giant otter has one.
        t.fill("neck,chest", p -> p.up < -0.5 && p.box.name.equals("neck") || p.side() && p.face != Face.BACK && p.y < bib(p)
            ? THROAT.at(p.tone() + 0.1 + wet(p) - (rare ? 0.2 : 0)) : Tex.KEEP);
        t.fill("hand_l,foot_l", p -> SKIN.at(p.tone() + 0.05 + (p.up > 0.5 && p.fx % 2 == 1 ? 0.25 : 0)));
        // Claws, with a gap in between.
        t.fill("claw_*", p -> p.fx == 1 ? 0 : BONE.at(p.back == 0 ? 0.9 : 0.4));
        t.fringe("crest:left", fur, false, 0.75);
        t.fringe("crest_back:left", fur, false, 0.7);
        t.fringe("crest_neck:left", fur, false, 0.75);
        face(t, rare);
        saw(t, rare);
        t.fill("stone", p -> Stone.colour(p, -1.5));
        irons(t);
        if (rare) scars(t);
    }

    /** Long wet locks: light strokes that run back along the body. */
    private static double wet(Tex.Px p) { return 0.2 * Pattern.coat(p, 0.5, 42); }

    /** How high the pale throat reaches here: high at the jaw, gone behind the arms, and ragged everywhere. */
    private static double bib(Tex.Px p) {
        double edge = 2.4 * Pattern.hash((int) Math.floor(p.x * 0.5 + p.z), 3, 43);
        return p.box.name.equals("neck") ? 8.2 + edge : p.face == Face.FRONT ? 8 + edge : p.z < -7 ? 5 + edge : 0;
    }

    /** A heavy brow over small burning eyes, a scarred muzzle, and teeth that no lip covers. A rare one's left eye is white and dead. */
    private static void face(Tex t, boolean rare) {
        Ramp fur = rare ? OLD_FUR : FUR;
        t.fill("brow", p -> fur.at(p.tone() + 0.02 + (p.face == Face.FRONT ? -0.25 : 0.1)));
        t.fill("snout", p -> p.side() && p.fy >= 2 ? THROAT.at(p.tone() - 0.1 + wet(p)) : fur.at(p.tone() + 0.16 + wet(p)));
        t.fill("snout", p -> p.side() && p.fy == p.fh - 1 ? GUMS : Tex.KEEP);
        t.fill("skull", p -> p.side() && p.face != Face.BACK && p.fy >= 4 ? THROAT.at(p.tone() - 0.1 + wet(p)) : Tex.KEEP);
        t.fill("nose", p -> Ramp.hex(p.up > 0.5 ? "#3A2B28" : "#120D0C"));
        t.fill("jaw", p -> p.up > 0.5 ? GUMS : p.side() && p.fy == 0 ? GUMS : THROAT.at(p.tone() - 0.05 + wet(p)));
        // Every second pixel is a tooth, the rest is air.
        t.fill("teeth,teeth_low", p -> !p.side() ? Ramp.hex("#3A1518") : (p.face == Face.FRONT ? p.fx : p.back) % 2 == 0 ? BONE.at(0.8) : Ramp.hex("#3A1518"));
        t.fill("fang_l", p -> BONE.at(p.fy == 0 ? 0.3 : 0.6 + 0.12 * p.fy));
        t.pens("k", "#0C0908", "e", "#2F9E9A/#7BF0E6", "o", "#17413F/#2F9E9A", "d", "#B9C0BE", "f", "#6F7674", "w", "#C9BFAA");
        // Under the brow. The front of the skull shows on both sides of the snout.
        t.stamp("skull", Face.FRONT, 0, 1, rare ? "eok..kfd" : "eok..koe", rare ? "ke....fk" : "ke....ek");
        t.flanks("skull", 0, 1, "eok", "kk.");
        t.fill("ear_l", p -> p.face == Face.FRONT ? GUMS : fur.at(p.tone() + 0.05));
        t.stamp("whisker_l", Face.FRONT, 0, 0, "ww__", "__ww", "ww__");
    }

    /** Its tail: hide above, and along both edges teeth like those of a shark, longer towards the tip. */
    private static void saw(Tex t, boolean rare) {
        t.fill("saw_*", p -> tooth(p) < 0 ? 0 : SAW.at(tooth(p)));
        t.light("saw_*", p -> tooth(p) < 0 ? 0 : SAW.at(tooth(p) - (rare ? 0 : 0.15)));
        t.fill("tail_2,tail_3", p -> p.up > 0.5 && p.fx == p.fw / 2 ? SKIN.at(0.7) : Tex.KEEP);
    }

    /** How bright a tooth is here, from its root to its point, or -1 where there is none. Teeth are four pixels long and lean back. */
    private static double tooth(Tex.Px p) {
        if (p.box.name.equals("saw_tip")) {
            return Math.abs(p.x) < 2.2 - (p.z - 30.2) * 0.5 ? 0.4 + 0.12 * (p.z - 30.2) : -1;
        }
        boolean isTip = p.box.name.startsWith("saw_3");
        double out = Math.abs(p.x) - (isTip ? 2 : 2.5), length = 1 + Math.floorMod((int) Math.floor(p.z), 4) * (isTip ? 1 : 0.67);
        return out > length ? -1 : out > length - 1 ? 0.95 : 0.3 + 0.12 * out;
    }

    /** Ash wood gone grey and iron gone red. */
    private static void irons(Tex t) {
        t.fill("shaft_*", p -> WOOD.at(p.tone() + (p.fy % 5 == 0 ? -0.2 : 0.1)));
        t.fill("barb_*,fork_1,prong_*,collar,hook", p -> IRON.at(p.tone() + 0.3 * Pattern.patches(p.x, p.y, p.z, 2, 9)));
        t.fill("chain", p -> p.back == 1 ? IRON.at(p.fy % 2 == 0 ? 0.8 : 0.4) : p.fy % 4 == 1 ? IRON.at(0.5) : 0);
        t.fringe("rag_2:left", CLOTH, true, 0.6);
        t.fill("line", p -> p.back == (p.fy < 3 ? 0 : p.fy < 5 ? 1 : 2) ? Ramp.hex("#B7AD97") : 0);
        t.fill("spine_*", p -> SAW.at(p.fy == 0 ? 0.95 : 0.6 - 0.12 * p.fy));
        t.light("spine_*", p -> SAW.at(p.fy == 0 ? 0.9 : 0.5 - 0.1 * p.fy));
    }

    /** Long healed cuts across the shoulder, the hip and the face. */
    private static void scars(Tex t) {
        t.fill("chest:left+right,hips:left+right", p -> {
            int slant = p.back - p.fy / 2;
            boolean cut = (slant == 3 || slant == 6 && p.box.name.equals("chest")) && p.fy > 1 && p.fy < 8;
            return cut ? SCAR : Tex.KEEP;
        });
        t.fill("snout:top", p -> p.fx + p.back / 2 == 4 ? SCAR : Tex.KEEP);
        t.fill("brow:top+front", p -> p.fx == 6 ? SCAR : Tex.KEEP);
    }
}
