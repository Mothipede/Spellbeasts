package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Dark wet sea otter with a pale face. The rim of its tail glows teal. */
public final class Riptail implements Creature {
    private static final Ramp FUR = Ramp.of("#241913", "#33251D", "#4B372A", "#664D3B", "#8A6D55");
    private static final Ramp FACE = Ramp.of("#8E765C", "#AD9274", "#C9AF8E", "#DEC9AB", "#EFE0C8");
    private static final Ramp PAW = Ramp.of("#1B1411", "#2A1F1A", "#3A2C25", "#4F3E34");

    @Override public String id() { return "riptail"; }

    @Override public List<Look> looks() {
        return List.of(new Look("riptail", "riptail", "riptail_glow", 1), new Look("asleep", "riptail_asleep", "riptail_asleep_glow", 1));
    }

    @Override public void scar(Tex t) { t.scar("chest", 1, 1, "#EBD0C0"); }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("*", p -> p.box.plane() ? 0 : FUR.at(p.tone() + 0.16 + wet(p)));
        // Paler from the throat to the belly, with a soft border.
        t.fill("chest,hips,neck", p -> p.up < -0.5 || p.box.name.equals("neck") && p.y < 5 + pale(p) || p.face == Face.FRONT && p.y < 5.5 + pale(p)
            ? FACE.at(p.tone() + (p.up < -0.5 ? 0.3 : 0.05) + wet(p)) : Tex.KEEP);
        t.fill("hand_l,foot_l", p -> PAW.at(p.tone() + 0.15 + (p.up > 0.5 && p.fx % 2 == 1 && p.back < p.box.d - 1 ? 0.3 : 0)));
        boolean asleep = look.name().equals("asleep");
        face(t, asleep);
        t.fill("fin_*", p -> Ramp.hex("#2F9E9A"));
        t.light("fin_*", p -> Ramp.hex(asleep ? "#174F4D" : Pattern.hash(p.back, p.fx, 41) > 0.5 ? "#45C4BD" : "#2F9E9A"));
        t.fill("stone", p -> Stone.colour(p, -2.5));
    }

    /** Long wet locks: light strokes that run back along the body. */
    private static double wet(Tex.Px p) { return 0.22 * Pattern.coat(p, 0.55, 42); }

    /** Up to one pixel of raggedness for the edge of the pale fur. */
    private static double pale(Tex.Px p) { return Pattern.hash((int) Math.floor(p.x + p.z), 3, 43) > 0.5 ? 1 : 0; }

    /** Pale round face with whisker pads, a wide black nose and small bright eyes far apart. Asleep, the eyes are two dark lines without light. */
    private static void face(Tex t, boolean asleep) {
        t.fill("head", p -> p.face == Face.FRONT && p.fy > 0 || p.side() && p.face != Face.BACK && p.fy > (p.back > 3 ? 2 : 1) || p.up < -0.5
            ? FACE.at(p.tone() + 0.06 + wet(p)) : Tex.KEEP);
        t.fill("cheek_l", p -> FACE.at(p.tone() + 0.12 + wet(p)));
        t.fill("snout,jaw,pad_l", p -> FACE.at(p.tone() + (p.box.name.equals("pad_l") ? 0.36 : 0.22)));
        t.pens("k", "#17100D", "e", asleep ? "#4B372A" : "#17100D/#45C4BD", "n", "#2A1F1C", "l", "#5B4437", "s", "#8A6F56", "w", "#EFE0C8", "m", "#6E3B38");
        t.stamp("head", Face.FRONT, 0, 1, "e.....e");
        t.flanks("head", 0, 1, "k");
        t.stamp("nose", Face.FRONT, 0, 0, "nn");
        t.fill("nose:left+right+top", p -> Ramp.hex("#3A2B26"));
        t.stamp("snout", Face.FRONT, 0, 0, "..n..", "..l..", "ssnss");
        t.stamp("pad_l", Face.FRONT, 0, 0, "..", ".s");
        t.stamp("jaw", Face.TOP, 0, 0, "mmmm", "mmmm", "mmmm", "mmmm");
        t.fill("ear_l", p -> p.face == Face.FRONT ? Ramp.hex("#6E5442") : FUR.at(p.tone() + 0.1));
        t.stamp("whisker_l", Face.FRONT, 0, 0, "ww_", "_ww");
        t.stamp("whisker_l", Face.BACK, 0, 0, "_ww", "ww_");
    }
}
