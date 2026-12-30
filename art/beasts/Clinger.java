package beasts;

import java.util.List;
import java.util.function.Predicate;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Wet hide coat with a raw red lining and nothing in the hood but the dark and two pale dots. The second skin is black oilcloth lined with ochre. */
public final class Clinger implements Creature {
    private static final Ramp HIDE = Ramp.of("#3E3430", "#54473F", "#6E5F58", "#87766E", "#A3928A");
    private static final Ramp LINING = Ramp.of("#3B1F22", "#552D31", "#6F3D41", "#8A4F52", "#A2696A");
    private static final Ramp OILCLOTH = Ramp.of("#15191C", "#20272B", "#2E383D", "#435157", "#64757B");
    private static final Ramp OCHRE = Ramp.of("#3A2913", "#573F1D", "#775A2B", "#96763D", "#B39556");
    private static final Ramp BONE = Ramp.of("#5C504A", "#8A7B70", "#B5A798", "#D6CAB8");

    /** The colours of the look that is being painted. */
    private Ramp hide;
    private Ramp lining;
    /** How bright its thread shines. */
    private int thread;

    @Override public String id() { return "clinger"; }

    @Override public String head() { return "hood"; }

    @Override public List<Look> looks() { 
        return List.of(new Look("usual", "clinger", "clinger_glow", 1), new Look("tight", "clinger", "clinger_tight_glow", 1),
            new Look("b", "clinger_b", "clinger_b_glow", 1), new Look("b, tight", "clinger_b", "clinger_b_tight_glow", 1));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean second = look.name().startsWith("b");
        hide = second ? OILCLOTH : HIDE;
        lining = second ? OCHRE : LINING;
        thread = Ramp.hex(look.name().endsWith("tight") ? "#FFF6D8" : "#8A8673");
        t.fill("yoke,collar,back,back_tail,side_l,flap_l,flap_tail_l,hood_*,peak*,arm_l,fore_l,cuff_l", this::hide);
        t.fill("back:front,back_tail:front,flap_l:back,flap_tail_l:back,side_l:right,hood_back:front,hood_side_l:right,hood_top:bottom,yoke:bottom",
            p -> lining.at(0.5 - 0.02 * p.fy + 0.16 * fold(p.fx, p.fy, 11)));
        t.fringe("back_hem:front,flap_hem_l:front,brow:front", hide, true, 0.55);
        t.fill("finger_*,thumb_l", p -> BONE.at(p.tone() + 0.15));
        t.fill("void", p -> Ramp.hex("#0E0A0C"));
        // One dot hangs lower than the other, so it never looks like a face that belongs to somebody.
        t.pens("o", "#F4F0DC/#F4F0DC");
        t.fill("dots", p -> 0);
        t.stamp("dots", Face.FRONT, 0, 0, "o...", "...o");
        stitches(t);
    }

    /** Soaked leather: long folds, a wet shine on their ridges, and darker the nearer to the ground. */
    private int hide(Tex.Px p) {
        double fold = p.side() ? fold(p.fx, p.fy, p.box.name.length()) : 0;
        double wet = Math.clamp((10 - p.y) * 0.025, 0, 0.2);
        // Creeping flat shows the sides, which the arms cover when it stands, so they are painted without the arms' shade.
        double shade = p.box.name.equals("side_l") ? 0.45 * p.shade : 0;
        return hide.at(p.tone() + shade + 0.1 + 0.1 * fold - wet + (fold == 1 && Pattern.hash(p.fx, p.fy / 3, 8) > 0.72 ? 0.22 : 0));
    }

    /** Folds that run down the cloth and wander a little: 1 on a ridge, -1 in a valley. */
    private static double fold(int x, int y, int seed) {
        double v = Pattern.hash(x + (int) (1.2 * Math.sin(y * 0.45 + seed)), y / 7, seed);
        return v > 0.7 ? 1 : v < 0.35 ? -1 : 0;
    }

    /**
     * Coarse stitches along the front edges, the cuffs and the middle of the back. The thread shines faintly, like the dots, so that
     * the pose can be read in the dark. While it squeezes, every seam is pulled tight and shines.
     */
    private void stitches(Tex t) {
        t.fill("flap_l:front,flap_tail_l:front", p -> p.fx == 0 ? lining.at(0.55) : Tex.KEEP);
        t.fill("back:back,back_tail:back", p -> p.fx == 6 && p.fy % 4 != 1 ? hide.step(0) : Tex.KEEP);
        thread(t, "flap_l:front,flap_tail_l:front", p -> p.fx == 1 && p.fy % 4 == 1);
        thread(t, "back:back,back_tail:back", p -> p.fx == 6 && p.fy % 4 == 1);
        thread(t, "cuff_l:sides", p -> p.fy == 0 && p.fx % 2 == 0);
    }

    /** Puts a stitch on every pixel that belongs to the seam. */
    private void thread(Tex t, String faces, Predicate<Tex.Px> seam) {
        t.fill(faces, p -> seam.test(p) ? Ramp.hex("#D8D2BE") : Tex.KEEP);
        t.light(faces, p -> seam.test(p) ? thread : 0);
    }
}
