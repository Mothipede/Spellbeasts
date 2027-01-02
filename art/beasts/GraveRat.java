package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Mangy soot fur, bald pink ears, hands and tails, and yellow teeth. */
public final class GraveRat implements Creature {
    private record Skin(Ramp fur, Ramp bald, String eye) { }
    private static final Skin USUAL = new Skin(Ramp.blend(6, "#171214", "#352B2C", "#5E4E4A"), Ramp.blend(5, "#4E2426", "#8E5450", "#C49084"), "#FF4A38");
    private static final Skin SECOND = new Skin(Ramp.blend(6, "#6E625A", "#A89A8E", "#DCD0C2"), Ramp.blend(5, "#5A2428", "#A05650", "#D89A8C"), "#E8432E");
    @Override public String id() { return "grave_rat"; }
    @Override public List<Look> looks() {
        return List.of(new Look("usual", "grave_rat", "grave_rat_glow", 1), new Look("b", "grave_rat_b", "grave_rat_b_glow", 1));
    }
    @Override public void paint(Tex t, Look look, int frame) {
        Skin s = look.name().equals("b") ? SECOND : USUAL;
        t.fill("chest,hump,rump,skull,snout,jaw,arm_l,thigh_l", p -> s.fur.at(p.tone() + 0.1 + 0.4 * Pattern.fur(p.fx, p.fy, 0.5, 5)));
        // Where the mange has got to.
        t.fill("hump:left+right+top,rump:left+right", p -> Pattern.patches(p.x + 9, p.y, p.z, 3, 11) > 0.72 ? s.bald.at(p.tone() + 0.1) : Tex.KEEP);
        t.fill("knob_a", p -> s.bald.at(0.7));
        t.fill("ear_l", p -> p.fy == 0 && (p.fx == 0 || p.fx == 2) && (p.face == Face.FRONT || p.face == Face.BACK) ? 0 : p.face == Face.FRONT ? s.bald.at(0.65) : s.bald.at(0.3));
        t.fill("nose", p -> s.bald.at(0.85));
        t.fill("tail_*,end_*,knot,turn_*,loop_*,hand_l,foot_l", p -> s.bald.at(p.tone() + 0.15 - ((p.fx + p.fy) % 3 == 0 && !p.box.name.endsWith("d_l") ? 0.25 : 0)));
        t.fill("hand_l:front,foot_l:front", p -> p.fx % 2 == 0 ? Ramp.hex("#17120F") : Tex.KEEP);
        t.fill("teeth", p -> p.face == Face.FRONT && p.fx == 1 && p.fy == 2 ? Ramp.hex("#8A6428") : Ramp.of("#A88238", "#E0C070").at(p.tone() + 0.3));
        t.fill("whisker_*", p -> p.fy == p.fx / 2 ? Ramp.hex("#0F0B0D") : 0);
        t.pens("k", "#080506", "e", s.eye + "/" + s.eye);
        t.flanks("skull", 0, 1, ".kk", ".ek");
    }
}
