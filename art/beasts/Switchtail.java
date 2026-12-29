package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Violet ring-tailed lemur. Only the eyes and the tail tip glow: the tip is the warning, so nothing else may compete with it. */
public final class Switchtail implements Creature {
    private static final Ramp FUR = Ramp.of("#2C2438", "#43375A", "#5F4F7C", "#776696", "#8E7EAC");
    private static final Ramp PALE = Ramp.of("#8D819F", "#B1A5C6", "#D9CFE8", "#EFE9F6");
    private static final Ramp LIGHT = Ramp.of("#6A34A0", "#A65FD6", "#CB94F2", "#EBD2FF");
    private static final int DARK = Ramp.hex("#211A2B");

    @Override public String id() { return "switchtail"; }

    @Override public List<Look> looks() { return List.of(new Look("usual", "switchtail", "switchtail_glow", 1)); }

    @Override public void scar(Tex t) { t.scar("chest", 0, 0, "#E8D4DA"); }

    @Override public void paint(Tex t, Look look, int frame) {
        coat(t);
        face(t);
        tail(t);
    }

    /** Woolly back, pale front, and dark gloves and socks. */
    private static void coat(Tex t) {
        t.fill("chest,waist,rump,neck,skull,arm_l,shin_l,thigh_l,shank_l,hock_l", p ->
            FUR.at(p.tone() + 0.06 + 0.12 * Pattern.coat(p, 0.5, 6)));
        t.fill("bib", p -> PALE.at(p.tone() + 0.2));
        t.fill("chest:left+right,waist:left+right,rump:left+right", p -> p.fy >= p.fh - 1 - p.fx % 2 ? PALE.at(0.3) : Tex.KEEP);
        t.fill("chest:bottom,waist:bottom", p -> PALE.at(0.3));
        t.fill("hand_l,foot_l", p -> p.face == Face.FRONT && p.fx % 2 == 1 ? DARK : FUR.at(p.tone() - 0.25));
    }

    /** A white heart of a face with black round the eyes, a dark pointed snout and white-tufted ears. */
    private static void face(Tex t) {
        t.pens("w", "#EFE9F6", "l", "#D9CFE8", "m", "#B1A5C6", "k", "#211A2B", "f", "#43375A", "p", "#7C6480");
        t.stamp("skull", Face.FRONT, 0, 0, "ffffff", "wkffkw", "kkwwkk", "kkwwkk", "lwwwwl");
        t.flanks("skull", 0, 0, "f", "wl", "kwl", "kwl", "lwm");
        t.fill("snout", p -> PALE.at(p.tone() + (p.face == Face.TOP ? -0.15 : 0.15)));
        t.fill("jaw", p -> PALE.at(p.tone()));
        t.fill("nose", p -> DARK);
        t.fill("ear_l", p -> FUR.at(p.tone()));
        t.stamp("ear_l", Face.FRONT, 0, 0, "lll", "ppl", "ppl");
        t.fill("ear_tuft_l:front", p -> p.fy == 0 && p.fx != 1 ? 0 : PALE.at(0.85));
        t.fringe("ruff_l:left", PALE, true, 0.85);
        t.fill("eye_l", p -> DARK);
        t.pens("e", "#CB94F2/#CB94F2", "v", "#A65FD6/#A65FD6");
        t.stamp("eye_l", Face.FRONT, 0, 0, "ve", "vv");
    }

    /** Rings of two pixels, counted along the whole tail, and a tip that shines more towards the end. */
    private static void tail(Tex t) {
        t.fill("tail,tail_b,tail_c,tail_d", p -> along(p) / 2 % 2 == 0 ? FUR.at(p.tone() - 0.15) : PALE.at(p.tone() + 0.15));
        t.fill("tail_e", p -> LIGHT.at(p.face == Face.BACK ? 1 : 0.1 + 0.28 * p.back));
        t.light("tail_e", p -> LIGHT.at(p.face == Face.BACK ? 1 : 0.1 + 0.28 * p.back));
    }

    private static int along(Tex.Px p) {
        return switch (p.face) { case FRONT -> 0; case BACK -> 3; default -> p.back; };
    }
}
