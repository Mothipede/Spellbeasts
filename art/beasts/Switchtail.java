package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Violet ring-tailed lemur. Only the eyes and the tail tip glow: the tip is the warning, so nothing else may compete with it.
 * A rare one is darker, scarred, and has light between the rings of its tail too.
 */
public final class Switchtail implements Creature {
    private static final Ramp FUR = Ramp.of("#2C2438", "#43375A", "#5F4F7C", "#776696", "#8E7EAC");
    private static final Ramp PALE = Ramp.of("#8D819F", "#B1A5C6", "#D9CFE8", "#EFE9F6");
    private static final Ramp LIGHT = Ramp.of("#6A34A0", "#A65FD6", "#CB94F2", "#EBD2FF");
    private static final Ramp NIGHT = Ramp.of("#14101C", "#211A2B", "#30263F", "#443658", "#5A4874");
    private static final Ramp BONE = Ramp.of("#7C6F66", "#A89A88", "#D2C6B0", "#EFE6D2");
    private static final Ramp IRON = Ramp.of("#26232A", "#3A363E", "#565158", "#7A747A");
    private static final String RARE = "rare";
    private static final int DARK = Ramp.hex("#211A2B");

    @Override public String id() { return "switchtail"; }

    @Override public List<Look> looks() { return List.of(new Look("usual", "switchtail", "switchtail_glow", 1), new Look(RARE, "switchtail_rare", "switchtail_rare_glow", 1)); }

    @Override public List<String> hidden(Look look) { return look.name().equals(RARE) ? List.of() : List.of("rare_*", "claws_*"); }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean isRare = look.name().equals(RARE);
        coat(t, isRare ? NIGHT : FUR);
        face(t, isRare ? NIGHT : FUR);
        tail(t, isRare ? NIGHT : FUR);
        if (isRare) {
            wild(t);
        }
    }

    /** Woolly back, pale front, and dark gloves and socks. */
    private static void coat(Tex t, Ramp fur) {
        t.fill("chest,waist,rump,neck,skull,arm_l,shin_l,thigh_l,shank_l,hock_l", p ->
            fur.at(p.tone() + 0.06 + 0.12 * Pattern.coat(p, 0.5, 6)));
        t.fill("bib", p -> PALE.at(p.tone() + 0.2));
        t.fill("chest:left+right,waist:left+right,rump:left+right", p -> p.fy >= p.fh - 1 - p.fx % 2 ? PALE.at(0.3) : Tex.KEEP);
        t.fill("chest:bottom,waist:bottom", p -> PALE.at(0.3));
        t.fill("hand_l,foot_l", p -> p.face == Face.FRONT && p.fx % 2 == 1 ? DARK : fur.at(p.tone() - 0.25));
    }

    /** A white heart of a face with black round the eyes, a dark pointed snout and white-tufted ears. */
    private static void face(Tex t, Ramp fur) {
        t.pens("w", "#EFE9F6", "l", "#D9CFE8", "m", "#B1A5C6", "k", "#211A2B", "f", "#43375A", "p", "#7C6480");
        t.stamp("skull", Face.FRONT, 0, 0, "ffffff", "wkffkw", "kkwwkk", "kkwwkk", "lwwwwl");
        t.flanks("skull", 0, 0, "f", "wl", "kwl", "kwl", "lwm");
        t.fill("snout", p -> PALE.at(p.tone() + (p.face == Face.TOP ? -0.15 : 0.15)));
        t.fill("jaw", p -> PALE.at(p.tone()));
        t.fill("nose", p -> DARK);
        t.fill("ear_l", p -> fur.at(p.tone()));
        t.stamp("ear_l", Face.FRONT, 0, 0, "lll", "ppl", "ppl");
        t.fill("ear_tuft_l:front", p -> p.fy == 0 && p.fx != 1 ? 0 : PALE.at(0.85));
        t.fringe("ruff_l:left", PALE, true, 0.85);
        t.fill("eye_l", p -> DARK);
        t.pens("e", "#CB94F2/#CB94F2", "v", "#A65FD6/#A65FD6");
        t.stamp("eye_l", Face.FRONT, 0, 0, "ve", "vv");
    }

    /** Rings of two pixels, counted along the whole tail, and a tip that shines more towards the end. */
    private static void tail(Tex t, Ramp fur) {
        t.fill("tail,tail_b,tail_c,tail_d", p -> along(p) / 2 % 2 == 0 ? fur.at(p.tone() - 0.15) : PALE.at(p.tone() + 0.15));
        t.fill("tail_e", p -> LIGHT.at(p.face == Face.BACK ? 1 : 0.1 + 0.28 * p.back));
        t.light("tail_e", p -> LIGHT.at(p.face == Face.BACK ? 1 : 0.1 + 0.28 * p.back));
    }

    /** What only a rare one has: fangs, claws, barbs, a crest of stiff hair, a broken collar, and scars. */
    private static void wild(Tex t) {
        t.fill("rare_fang_*,rare_sting_a", p -> BONE.at(p.tone() + 0.15));
        t.fill("claws_l", p -> p.fx % 2 == 0 ? BONE.at(p.fy == 0 ? 0.9 : 0.5) : 0);
        // Stiff locks that stand up, every third one to its full length.
        t.fill("rare_crest_*", p -> p.fy < new int[] {2, 0, 1}[p.back % 3] ? 0 : p.fy < 2 ? PALE.at(0.35) : NIGHT.at(1.1 - 0.2 * p.fy));
        // Each barb is a thorn that points to the tip of the tail.
        t.fill("rare_barb_*", p -> p.back >= p.fy && p.back <= p.fy + 1 ? BONE.at(0.9 - 0.25 * p.fy) : 0);
        t.fill("rare_collar", p -> IRON.at(p.tone() + 0.3 * (Pattern.hash(p.u, p.v, 31) - 0.5)));
        t.fill("rare_chain", p -> p.fy % 2 == 0 ? IRON.at(0.9) : IRON.at(0.4));
        // The sting has the light of the tip, and it is brightest at its point.
        t.fill("rare_sting_b", p -> LIGHT.at(1));
        t.light("rare_sting_b", p -> LIGHT.at(1));
        // Light seeps out between the rings, dimmer than the tip.
        t.light("tail_b,tail_c,tail_d", p -> along(p) == 2 ? LIGHT.at(0.2) : 0);
        // Its eyes burn nearly white.
        t.pens("w", "#EBD2FF/#EBD2FF", "v", "#CB94F2/#CB94F2");
        t.stamp("eye_l", Face.FRONT, 0, 0, "vw", "wv");
        // An old cut over one eye, and more on the flank.
        t.pens("s", "#B98A98");
        t.stamp("skull", Face.FRONT, 0, 0, "....s.", "...s..");
        t.stamp("rump", Face.LEFT, 0, 1, ".s..", "..s.", ".s..", "..s.");
    }

    private static int along(Tex.Px p) {
        return switch (p.face) { case FRONT -> 0; case BACK -> 3; default -> p.back; };
    }
}
