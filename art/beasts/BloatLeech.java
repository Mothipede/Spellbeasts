package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Olive black with rust stripes, like the ones doctors kept in jars, or pale. Old blood shines through its middle. */
public final class BloatLeech implements Creature {
    private record Skin(Ramp hide, Ramp lips, Ramp blood, Ramp stripe) { }
    private static final Skin USUAL = new Skin(Ramp.blend(6, "#14100F", "#2E2522", "#54453C"), Ramp.blend(5, "#4A1A1E", "#8A403E", "#C07A6E"),
        Ramp.blend(4, "#4A0E12", "#8E1A1A", "#D23A2A"), Ramp.blend(3, "#6A3A1A", "#A8622A"));
    private static final Skin SECOND = new Skin(Ramp.blend(6, "#5E4E4A", "#9A8880", "#CFC0B2"), Ramp.blend(5, "#3A1A1E", "#6E3A3E", "#A06A68"),
        Ramp.blend(4, "#5A1012", "#A8221E", "#E8503A"), Ramp.blend(3, "#4A1A1E", "#7A2A2A"));
    @Override public String id() { return "bloat_leech"; }
    @Override public List<Look> looks() {
        return List.of(new Look("usual", "bloat_leech", "bloat_leech_glow", 1), new Look("b", "bloat_leech_b", "bloat_leech_b_glow", 1));
    }
    @Override public void paint(Tex t, Look look, int frame) {
        Skin s = look.name().equals("b") ? SECOND : USUAL;
        t.fill("mid,mid_top,back_*,front_*,sucker", p -> {
            boolean flank = p.face == Face.LEFT || p.face == Face.RIGHT;
            double groove = (flank || p.face == Face.TOP) && p.back % 2 == 1 ? -0.16 : 0;
            if (p.face == Face.TOP && Math.abs(Math.abs(p.x) - p.fw * 0.3) < 0.6) return s.stripe.at(0.6 + groove);
            return s.hide.at(p.tone() + 0.12 + groove);
        });
        Tex.Paint full = p -> p.face != Face.LEFT && p.face != Face.RIGHT || p.down < 1 || p.down > 3 || p.back % 2 == 1 || p.back < 1 || p.back > 6 ? Tex.KEEP : s.blood.at(p.down == 2 ? 0.9 : 0.6);
        t.fill("mid", full); t.light("mid", full);
        t.fill("lip_*", p -> s.lips.at(p.tone() + (p.face == Face.FRONT ? 0.3 : 0.05)));
        t.fill("gullet", p -> p.face != Face.FRONT ? s.hide.at(0.3) : Ramp.hex(p.fx % 2 == 1 && p.fy % 2 == 1 ? "#5C463C" : p.fx > 0 && p.fx < 4 && p.fy > 0 && p.fy < 4 ? "#120306" : "#3A0A10"));
        // A full ring of teeth, two on each side, and darker ones deeper in the throat.
        t.pens("t", "#EFE6CF");
        t.stamp("teeth", Face.FRONT, 0, 0, "_t_t_", "t___t", "_____", "t___t", "_t_t_");
        t.stamp("teeth", Face.BACK, 0, 0, "_____", "_____", "_____", "_____", "_____");
    }
}
