package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Smoke-grey lynx that comes apart towards the tail. The glow holds nothing but the eyes, so drawing it alone shows two eyes in the dark.
 * The second skin is ash-white with coal stripes and green eyes. */
public final class GoneCat implements Creature {
    private static final Ramp SMOKE = Ramp.of("#2A313A", "#3A434E", "#4C5764", "#5F6B7A", "#788594", "#97A3B0");
    private static final Ramp ASH = Ramp.of("#5A5E60", "#777B7C", "#959997", "#B1B4AF", "#CBCDC6", "#E2E3DB");
    private static final Ramp CLAW = Ramp.of("#8C8672", "#C9C2A8", "#EFE9D2");
    private static final int DARK = Ramp.hex("#191D23");

    /** The colours of the look that is being painted. */
    private Ramp smoke;
    private int stripe;

    @Override public String id() { return "gone_cat"; }

    @Override public List<Look> looks() { 
        return List.of(new Look("usual", "gone_cat", "gone_cat_glow", 1), new Look("b", "gone_cat_b", "gone_cat_b_glow", 1));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean second = look.name().equals("b");
        smoke = second ? ASH : SMOKE;
        stripe = Ramp.hex(second ? "#35383B" : "#262C34");
        coat(t);
        face(t, second);
        tail(t);
    }

    /** Thin fur, pale below, with broken stripes that wrap round the back and legs. */
    private void coat(Tex t) {
        t.fill("chest,waist,rump,blade_l,neck,skull,muzzle,bridge,jaw,ear_l,arm_l,shin_l,paw_l,thigh_l,shank_l,hock_l,paw_back_l", p ->
            smoke.at(p.tone() + 0.16 - (p.box.name.equals("thigh_l") && (p.face == Face.FRONT || !p.side()) ? 0.25 : 0) + 0.1 * Pattern.coat(p, 0.4, 3)));
        t.fill("chest:left+right+top,waist:left+right+top,rump:left+right+top,thigh_l:left", p -> {
            boolean top = p.face == Face.TOP;
            // One stripe every four pixels; they lean back and every other one stops half-way down.
            int along = (int) Math.floor(p.z + 40) + (top ? 0 : p.down / 3), stripe = Math.floorDiv(along, 4);
            return along % 4 == 0 && (top || p.down < (stripe % 2 == 0 ? 5 : 3)) ? stripe : Tex.KEEP;
        });
        t.fill("arm_l:sides,shin_l:sides,shank_l:sides,hock_l:sides", p -> p.fy % 3 == 1 && p.face != Face.BACK ? stripe : Tex.KEEP);
        t.fill("paw_l:front,paw_back_l:front", p -> p.fx == 1 && p.fy == 1 ? DARK : Tex.KEEP);
        t.fill("claw_a_l", p -> CLAW.at(p.tone() + 0.3));
        t.fringe("belly:left", smoke, true, 0.6);
    }

    /** Striped brow, pale muzzle and cheek ruffs, black ear tufts, and amber eyes with a slit. */
    private void face(Tex t, boolean second) {
        if (second) t.pens("k", "#191D23", "s", "#35383B", "w", "#E2E3DB", "l", "#CBCDC6", "n", "#8A6A68");
        else t.pens("k", "#191D23", "s", "#262C34", "w", "#97A3B0", "l", "#788594", "n", "#6B4A4C");
        t.stamp("skull", Face.FRONT, 0, 0, "s.ss.s", "k....k", "kk..kk", ".w..w.");
        t.stamp("skull", Face.TOP, 0, 0, ".s..s.", ".s..s.", "s.ss.s", "..ss..");
        t.flanks("skull", 0, 0, "", "kk", "ks.s", "ww.", "w.s");
        t.stamp("muzzle", Face.FRONT, 0, 0, "wkw", "wkw");
        t.flanks("muzzle", 0, 0, "ww", "kk");
        t.fill("nose", p -> Ramp.hex("#6B4A4C"));
        t.fill("tuft_l:front", p -> DARK);
        t.stamp("ear_l", Face.FRONT, 0, 0, ".k", ".n", ".n");
        t.stamp("ear_l", Face.BACK, 0, 0, "k.", "k.", "..");
        t.stamp("cheek_l", Face.LEFT, 0, 0, "l__", "ws_", "wws", "lw_", "_l_");
        if (second) t.pens("a", "#8FD65A/#8FD65A", "y", "#D2F7A0/#D2F7A0", "o", "#4F9A3C/#4F9A3C", "k", "#191D23");
        else t.pens("a", "#FFC24A/#FFC24A", "y", "#FFE08A/#FFE08A", "o", "#D98A2A/#D98A2A", "k", "#191D23");
        t.fill("eye_l", p -> p.side() && p.face != Face.BACK ? Tex.KEEP : DARK);
        t.stamp("eye_l", Face.FRONT, 0, 0, "ka", "yo");
        t.flanks("eye_l", 0, 0, "a", "k");
    }

    /** The tail goes out like smoke: more and more pixels are missing towards the end. */
    private void tail(Tex t) {
        t.fill("tail,tail_mid,tail_end", p -> {
            double gone = (p.z - 12) / 10;
            if (gone > 0 && (Pattern.hash(p.u, p.v, 7) < gone || p.face == Face.BACK && !p.box.name.equals("tail"))) return 0;
            return p.back % 4 == 2 ? stripe : smoke.at(p.tone() + 0.1);
        });
    }
}
