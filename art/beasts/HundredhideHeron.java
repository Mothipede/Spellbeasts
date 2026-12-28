package beasts;

import kit.Model.Face;
import kit.Tex;

/** Hundredhide in the shape of Long Thunder. The seven quills are pens with ink at the tip, and the wings are cut from pages and hide. */
public final class HundredhideHeron extends Hundredhide {
    public HundredhideHeron() { super("hundredhide_heron"); }

    @Override void shape(Tex t) {
        sew(t, "torso", STORM, WOLF, 0.45);
        sew(t, "hump", MOTH, INK, 0.5);
        sew(t, "breast", SHELL, STAG, 0.5);
        sew(t, "rump,thigh_l", BOAR, INK, 0.6);
        sew(t, "neck_1", INK, MOLE, 0.5);
        sew(t, "neck_3", EAGLE, INK, 0.5);
        hang(t, "coverts_l:top,tail_fan:top,plume:left,plume_l:left,skirt_l:left,beard:left");
        // The hand feathers fan out towards the tip of the wing.
        t.fill("primaries_l:top", p -> p.fx - p.back / 2 < -7 || p.fx > 18 ? 0 : strips(p.fx - p.back / 2 + 8, p.back, 16 - Math.max(0, p.fx - 13), 5));
        t.fill("mane:left", p -> strips(p.fy, p.back, p.fw, 2));
        t.fill("beak*,jaw", p -> INK.at(p.tone() + (p.side() && p.fy == 0 ? 0.35 : 0.1)));
        t.fill("cap", p -> INK.at(p.tone()));
        t.fill("quill_*", p -> p.back > p.box.d - 4 ? INK.at(0.3) : PAPER.at(p.back % 4 == 3 ? 0.4 : 0.85));
        t.fill("shin_l,knee_l,toe_*,spur_l", p -> INK.at(p.tone() + (p.side() && p.fy % 4 == 3 ? 0.3 : 0)));
    }

    @Override void eyes(Tex t) {
        t.flanks("skull", 0, 0, "kkkkk", "pgpkk", "kkkk.");
        t.stamp("skull", Face.FRONT, 0, 0, "kkkkkk", "gk..kg", "kk..kk");
    }
}
