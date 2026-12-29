package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Cream fennec with see-through green skins. The veins are lit only in the "wind" look, so you can tell at night when it rides the air. */
public final class Kitefox implements Creature {
    private static final Ramp FUR = Ramp.of("#A8955F", "#C0B07A", "#D2C795", "#E6DFB6", "#F4F0D6");
    private static final Ramp VIOLET = Ramp.of("#40354C", "#5C4F6C", "#7B6A8C", "#978AA6");
    private static final Ramp SKIN = Ramp.of("#AFC084", "#C1D097", "#CFDCA8", "#DDE8BA");

    @Override public String id() { return "kitefox"; }

    @Override public List<Look> looks() {
        return List.of(new Look("usual", "kitefox", "kitefox_glow", 1), new Look("wind", "kitefox", "kitefox_wind_glow", 1));
    }

    @Override public void scar(Tex t) { t.scar("skull", 1, 0, "#8C5048"); }

    @Override public void paint(Tex t, Look look, int frame) {
        coat(t);
        face(t);
        skins(t, look.name().equals("wind"));
    }

    /** Soft fur, a violet stripe from the brow to the tail, and violet socks that make the legs read against the skins. */
    private static void coat(Tex t) {
        t.fill("chest,waist,rump,tail,tail_mid,tail_end,ruff,skull,snout,jaw,ear_l,arm_l,shin_l,paw_l,thigh_l,shank_l,hock_l,foot_l", p ->
            FUR.at(p.tone() + 0.28 + 0.1 * Pattern.coat(p, 0.4, 4)));
        t.fill("chest:top,waist:top,rump:top,tail:top,tail_mid:top,tail_end:top,ruff:top", p ->
            Math.abs(p.x) < 1.1 ? VIOLET.at(0.62 + 0.2 * Pattern.coat(p, 0.5, 2)) : Tex.KEEP);
        t.fill("shin_l,paw_l,hock_l,foot_l", p -> p.box.name.startsWith("shin") && p.fy == 0 ? Tex.KEEP : VIOLET.at(p.tone() + 0.1));
        // The tail darkens to its end, with a ragged border.
        t.fill("tail_end", p -> p.side() && p.face != Face.BACK && p.back < 1 + p.fx % 2 ? Tex.KEEP : VIOLET.at(p.tone() + 0.15));
        t.fill("tail_tip:top", p -> p.z < 18.6 + p.fx * 2 % 3 ? VIOLET.at(0.75) : 0);
    }

    /** A pointed pale face, dark tear lines, and ears that are violet inside. */
    private static void face(Tex t) {
        t.pens("v", "#7B6A8C", "d", "#40354C", "w", "#F1EDD0", "k", "#2C2435", "p", "#A98C9E");
        t.stamp("skull", Face.TOP, 0, 0, "..vv..", "..vv..", "..vv..", "..vv..", "...v..");
        t.stamp("skull", Face.FRONT, 0, 0, "..vv..", "......", "kd..dk", "wd..dw", "wwwwww");
        t.flanks("skull", 0, 0, "", "", "k", "d", "ww");
        t.fill("snout:left+right+front", p -> p.fy == 1 ? Ramp.hex("#F1EDD0") : Tex.KEEP);
        // One small lens a side, so the glow never reads as two eyes.
        t.fill("eye_l", p -> Ramp.hex("#5B3F78"));
        t.light("eye_l", p -> Ramp.hex("#A583D6"));
        t.fill("nose", p -> Ramp.hex("#2C2435"));
        t.stamp("ear_l", Face.FRONT, 0, 0, "_v_", ".pv", ".pv", ".pv", ".p.");
        t.stamp("ear_l", Face.BACK, 0, 0, "_v_", "vv.", ".v.", "...", "...");
        t.fill("ear_l:left+right+top", p -> p.fy == 0 ? 0 : Tex.KEEP);
    }

    /** One sheet over two boxes: veins fan out from the flank, and the free edge curves in between the paws. */
    private static void skins(Tex t, boolean wind) {
        t.fill("skin_l:top,hem_l:top", p -> outside(p) ? 0 : vein(p) ? Ramp.hex("#9DBA72") : SKIN.at(0.95 - 0.09 * out(p)));
        t.light("skin_l:top,hem_l:top", p -> !wind || outside(p) || !vein(p) ? 0 : Ramp.hex(out(p) < 5 ? "#E6FFB0" : "#B4E07A"));
    }

    /** Pixels from the flank. The sheets are folded at rest, so their place on the creature says nothing. */
    private static int out(Tex.Px p) {
        return p.fx + (p.box.name.startsWith("hem") ? 4 : 0);
    }

    private static boolean outside(Tex.Px p) {
        int side = Math.abs(p.down - 5);
        return out(p) > (side < 4 ? 6 : 7);
    }

    /** A middle vein, and one to each paw. */
    private static boolean vein(Tex.Px p) {
        int side = Math.abs(p.down - 5);
        return side == 0 && out(p) > 0 || side == 2 + out(p) / 2;
    }
}
