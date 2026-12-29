package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Velvet-black mole with bare pink hands. Ore dust shines in its fur, which with its eyes is all you see of it in a dark mine. */
public final class Quarrymole implements Creature {
    private static final Ramp FUR = Ramp.of("#2A2321", "#3B322F", "#4F4440", "#695B54", "#84746A");
    private static final Ramp SKIN = Ramp.of("#7E4A4B", "#A5676A", "#C98385", "#DE9F9C", "#EDBDB4");
    private static final Ramp CLAW = Ramp.of("#8A8272", "#B3AB99", "#D8D3C4", "#EFECE0");

    @Override public String id() { return "quarrymole"; }

    @Override public List<Look> looks() { return List.of(new Look("usual", "quarrymole", "quarrymole_glow", 1)); }

    @Override public void scar(Tex t) { t.scar("barrel", 1, 2, "#E8C9C0"); }

    @Override public void paint(Tex t, Look look, int frame) {
        fur(t);
        skin(t);
        face(t);
        claws(t);
    }

    /** Short dense velvet: a broad sheen along the back, hardly any strokes, and ragged hems where the coat meets the ground. */
    private static void fur(Tex t) {
        t.fill("shoulders,withers,barrel,saddle,rump*,skull,crown,muzzle,jaw,arm_l,fore_l,thigh_l,shank_l", p -> {
            double sheen = p.up > 0.5 ? 0.12 - 0.02 * Math.abs(p.x) : 0;
            return FUR.at(p.tone() + 0.05 + sheen + 0.016 * (p.y - 6) + 0.14 * Pattern.coat(p, 0.5, 9));
        });
        t.fill("fringe_front:front,skirt_l:left,tail_hair:left", p ->
            p.fy >= p.fh - (p.fx % 3 == 1 ? 0 : p.fx % 3 == 2 ? 1 : 2) ? 0 : FUR.at(0.5 - 0.3 * p.fy / p.fh));
    }

    /** Bare pink skin, palest on the star. */
    private static void skin(Tex t) {
        t.fill("paw_l,foot_l,tail", p -> SKIN.at(p.tone() - 0.02 + 0.08 * Pattern.patches(p.x, p.y, p.z, 2.5, 3)));
        t.fill("nose,ray_*", p -> SKIN.at(p.tone() + 0.12));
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

    /** Bone spades with a faint glint of ore on the very tips, and brighter ore dust in the fur of the back. */
    private static void claws(Tex t) {
        t.fill("claw_*", p -> CLAW.at(p.tone() + 0.1));
        t.light("claw_*:front+left+right+top+bottom", p -> p.face == Face.FRONT || p.back == 0 ? Ramp.hex("#3F8579") : 0);
        t.pens("o", "#4DB9A8/#4DB9A8", "p", "#7FD6C2/#7FD6C2");
        t.flanks("shoulders", 1, 0, "o", "po", "..", "...o");
        t.flanks("barrel", 1, 1, "", "o..", "po", "", "....o");
        t.stamp("withers", Face.TOP, 2, 2, "o", "po", "", ".....o");
        t.stamp("saddle", Face.TOP, 5, 2, "..o", "..po", "", "o");
    }
}