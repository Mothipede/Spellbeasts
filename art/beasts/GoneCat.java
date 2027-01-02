package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** A starved stray, soot black or dirty white, with ribs, scars and one torn ear. */
public final class GoneCat implements Creature {
    private record Skin(Ramp fur, String eye, String shine) { }
    private static final Skin USUAL = new Skin(Ramp.blend(6, "#0E0B10", "#241E27", "#463B4B"), "#E8B02E", "#FFE9A0");
    private static final Skin SECOND = new Skin(Ramp.blend(6, "#6E625A", "#A89A8E", "#DCD0C2"), "#E8432E", "#FFB49A");
    @Override public String id() { return "gone_cat"; }
    @Override public List<Look> looks() {
        return List.of(new Look("usual", "gone_cat", "gone_cat_glow", 1), new Look("b", "gone_cat_b", "gone_cat_b_glow", 1));
    }
    @Override public void paint(Tex t, Look look, int frame) {
        Skin s = look.name().equals("b") ? SECOND : USUAL;
        t.fill("chest,waist,rump,blade_l,knob_a,neck,skull,ear_*,jaw,arm_l,shin_l,paw_l,thigh_l,shank_l,hock_l,paw_back_l,tail,tail_mid,tail_end",
            p -> s.fur.at(p.tone() + 0.08 + 0.35 * Pattern.fur(p.fx, p.fy, 0.5, 5)));
        // Ribs under the skin.
        t.fill("chest:left+right,waist:left+right", p -> p.back % 2 == 1 && p.down > 0 && p.down < p.fh - 1 ? s.fur.at(0.75) : Tex.KEEP);
        t.fill("ear_l:front,ear_r:front", p -> p.fx == 1 ? Ramp.hex("#5A2A2A") : Tex.KEEP);
        // Raggedy whiskers, from the cheek outwards. They are drawn by hand, because no two of a stray's are alike.
        whiskers(t, s, "whisker_l", ".##...", "#.....", ".##..#", "...##.");
        whiskers(t, s, "whisker_r", "...##.", "..#..#", "##....", ".#....", "..##..");
        t.pens("e", s.eye + "/" + s.eye, "w", s.shine + "/" + s.shine, "k", "#080608", "r", "#3E0D12", "t", "#E6DCC4/#8A8068");
        // The grin is a zigzag: a tooth from above, a tooth from below, all the way round and up the cheeks. The jaw is its lower row.
        t.stamp("skull", Face.FRONT, 0, 0, ".......", ".......", ".......", ".......", "trtrtrt");
        t.stamp("eye_l", Face.FRONT, 0, 0, "kee", "eke", "eke", "eee");
        t.stamp("jaw", Face.FRONT, 0, 0, "rtrtrtr");
        t.flanks("skull", 0, 3, "..t...", "rtrt..");
        t.flanks("jaw", 0, 0, "trt...");
        t.fill("nose", p -> Ramp.hex("#7A3838"));
        t.fill("skull:bottom,jaw:top", p -> Ramp.hex("#4A1016"));
        t.fill("claw_a_l", p -> Ramp.hex("#EFE6CF"));
        t.fill("paw_l:front,paw_back_l:front", p -> p.fx % 2 == 0 ? Ramp.hex("#CFC4AC") : Tex.KEEP);
    }

    private static void whiskers(Tex t, Skin s, String box, String... rows) {
        t.fill(box, p -> rows[p.fy].charAt(Math.clamp((int) (Math.abs(p.x) - 3.5), 0, 5)) == '#' ? s.fur.at(0.95) : 0);
    }
}
