package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Smoke-grey lynx that comes apart towards the tail. The glow holds nothing but the eyes, so drawing it alone shows two eyes in the dark. */
public final class GoneCat implements Creature {
    private static final Ramp SMOKE = Ramp.of("#2A313A", "#3A434E", "#4C5764", "#5F6B7A", "#788594", "#97A3B0");
    private static final int STRIPE = Ramp.hex("#262C34"), DARK = Ramp.hex("#191D23");

    @Override public String id() { return "gone_cat"; }

    @Override public List<Look> looks() { return List.of(new Look("usual", "gone_cat", "gone_cat_glow", 1)); }

    @Override public void paint(Tex t, Look look, int frame) {
        coat(t);
        face(t);
        tail(t);
    }

    /** Thin fur, pale below, with broken stripes that wrap round the back and legs. */
    private static void coat(Tex t) {
        t.fill("chest,waist,rump,blade_l,neck,skull,muzzle,bridge,jaw,ear_l,arm_l,shin_l,paw_l,thigh_l,shank_l,hock_l,paw_back_l", p ->
            SMOKE.at(p.tone() + 0.16 - (p.box.name.equals("thigh_l") && (p.face == Face.FRONT || !p.side()) ? 0.25 : 0) + 0.1 * Pattern.coat(p, 0.4, 3)));
        t.fill("chest:left+right+top,waist:left+right+top,rump:left+right+top,thigh_l:left", p -> {
            boolean top = p.face == Face.TOP;
            // One stripe every four pixels; they lean back and every other one stops half-way down.
            int along = (int) Math.floor(p.z + 40) + (top ? 0 : p.down / 3), stripe = Math.floorDiv(along, 4);
            return along % 4 == 0 && (top || p.down < (stripe % 2 == 0 ? 5 : 3)) ? STRIPE : Tex.KEEP;
        });
        t.fill("arm_l:sides,shin_l:sides,shank_l:sides,hock_l:sides", p -> p.fy % 3 == 1 && p.face != Face.BACK ? STRIPE : Tex.KEEP);
        t.fill("paw_l:front,paw_back_l:front", p -> p.fx == 1 && p.fy == 1 ? DARK : Tex.KEEP);
        t.fringe("belly:left", SMOKE, true, 0.6);
    }

    /** Striped brow, pale muzzle and cheek ruffs, black ear tufts, and amber eyes with a slit. */
    private static void face(Tex t) {
        t.pens("k", "#191D23", "s", "#262C34", "w", "#97A3B0", "l", "#788594", "n", "#6B4A4C");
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
        t.pens("a", "#FFC24A/#FFC24A", "y", "#FFE08A/#FFE08A", "o", "#D98A2A/#D98A2A", "k", "#191D23");
        t.fill("eye_l", p -> p.side() && p.face != Face.BACK ? Tex.KEEP : DARK);
        t.stamp("eye_l", Face.FRONT, 0, 0, "ka", "yo");
        t.flanks("eye_l", 0, 0, "a", "k");
    }

    /** The tail goes out like smoke: more and more pixels are missing towards the end. */
    private static void tail(Tex t) {
        t.fill("tail,tail_mid,tail_end", p -> {
            double gone = (p.z - 12) / 10;
            if (gone > 0 && (Pattern.hash(p.u, p.v, 7) < gone || p.face == Face.BACK && !p.box.name.equals("tail"))) return 0;
            return p.back % 4 == 2 ? STRIPE : SMOKE.at(p.tone() + 0.1);
        });
    }
}
