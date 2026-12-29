package beasts;

import java.util.List;
import java.util.function.Predicate;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Wet hide coat with a raw red lining and nothing in the hood but the dark and two pale dots. */
public final class Clinger implements Creature {
    private static final Ramp HIDE = Ramp.of("#3E3430", "#54473F", "#6E5F58", "#87766E", "#A3928A");
    private static final Ramp LINING = Ramp.of("#3B1F22", "#552D31", "#6F3D41", "#8A4F52", "#A2696A");
    private static final Ramp BONE = Ramp.of("#5C504A", "#8A7B70", "#B5A798", "#D6CAB8");

    @Override public String id() { return "clinger"; }

    @Override public String head() { return "hood"; }

    @Override public List<Look> looks() { return List.of(new Look("usual", "clinger", "clinger_glow", 1)); }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("yoke,collar,back,back_tail,side_l,flap_l,flap_tail_l,hood_*,peak*,arm_l,fore_l,cuff_l", Clinger::hide);
        t.fill("back:front,back_tail:front,flap_l:back,flap_tail_l:back,side_l:right,hood_back:front,hood_side_l:right,hood_top:bottom,yoke:bottom",
            p -> LINING.at(0.5 - 0.02 * p.fy + 0.16 * fold(p.fx, p.fy, 11)));
        t.fringe("back_hem:front,flap_hem_l:front,brow:front", HIDE, true, 0.55);
        t.fill("finger_*,thumb_l", p -> BONE.at(p.tone() + 0.15));
        t.fill("void", p -> Ramp.hex("#0E0A0C"));
        // One dot hangs lower than the other, so it never looks like a face that belongs to somebody.
        t.pens("o", "#F4F0DC/#F4F0DC");
        t.fill("dots", p -> 0);
        t.stamp("dots", Face.FRONT, 0, 0, "o...", "...o");
        stitches(t);
    }

    /** Soaked leather: long folds, a wet shine on their ridges, and darker the nearer to the ground. */
    private static int hide(Tex.Px p) {
        double fold = p.side() ? fold(p.fx, p.fy, p.box.name.length()) : 0;
        double wet = Math.clamp((10 - p.y) * 0.025, 0, 0.2);
        // Creeping flat shows the sides, which the arms cover when it stands, so they are painted without the arms' shade.
        double shade = p.box.name.equals("side_l") ? 0.45 * p.shade : 0;
        return HIDE.at(p.tone() + shade + 0.1 + 0.1 * fold - wet + (fold == 1 && Pattern.hash(p.fx, p.fy / 3, 8) > 0.72 ? 0.22 : 0));
    }

    /** Folds that run down the cloth and wander a little: 1 on a ridge, -1 in a valley. */
    private static double fold(int x, int y, int seed) {
        double v = Pattern.hash(x + (int) (1.2 * Math.sin(y * 0.45 + seed)), y / 7, seed);
        return v > 0.7 ? 1 : v < 0.35 ? -1 : 0;
    }

    /**
     * Coarse stitches along the front edges, the cuffs and the middle of the back. The thread shines faintly, like the dots, so that
     * the pose can be read in the dark.
     */
    private static void stitches(Tex t) {
        t.fill("flap_l:front,flap_tail_l:front", p -> p.fx == 0 ? LINING.at(0.55) : Tex.KEEP);
        t.fill("back:back,back_tail:back", p -> p.fx == 6 && p.fy % 4 != 1 ? HIDE.step(0) : Tex.KEEP);
        thread(t, "flap_l:front,flap_tail_l:front", p -> p.fx == 1 && p.fy % 4 == 1);
        thread(t, "back:back,back_tail:back", p -> p.fx == 6 && p.fy % 4 == 1);
        thread(t, "cuff_l:sides", p -> p.fy == 0 && p.fx % 2 == 0);
    }

    /** Puts a stitch on every pixel that belongs to the seam. */
    private static void thread(Tex t, String faces, Predicate<Tex.Px> seam) {
        t.fill(faces, p -> seam.test(p) ? Ramp.hex("#D8D2BE") : Tex.KEEP);
        t.light(faces, p -> seam.test(p) ? Ramp.hex("#8A8673") : 0);
    }
}
