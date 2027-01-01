package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Mud black and mottled, with glassy teeth. Its own eyes are white and dead. */
public final class LureAngler implements Creature {
    private record Skin(Ramp hide, Ramp fin, String iris, String white) { }
    private static final Skin USUAL = new Skin(Ramp.blend(6, "#0F0C0E", "#2A2222", "#524440"), Ramp.blend(4, "#1C1416", "#4A2A28", "#7A4438"), "#FF7A2A", "#FFE9B0");
    private static final Skin SECOND = new Skin(Ramp.blend(6, "#3A1414", "#6E2A26", "#A85444"), Ramp.blend(4, "#1C0C0E", "#4A1A1C", "#7A302C"), "#FFC23A", "#FFF6D8");
    @Override public String id() { return "lure_angler"; }
    @Override public String head() { return "body"; }

    @Override public List<Look> looks() {
        return List.of(new Look("usual", "lure_angler", "lure_angler_glow", 1), new Look("b", "lure_angler_b", "lure_angler_b_glow", 1));
    }
    @Override public void paint(Tex t, Look look, int frame) {
        Skin s = look.name().equals("b") ? SECOND : USUAL;
        t.fill("hull,back,rear,tail_root,upper,rod_*,jaw", p -> s.hide.at(p.tone() + 0.08 + 0.35 * Pattern.patches(p.x, p.y, p.z, 2, 4) - (Pattern.hash(p.fx, p.fy, 8) > 0.88 ? 0.2 : 0)));
        t.fill("jaw:top,upper:bottom,hull:front", p -> Ramp.hex(p.face == Face.TOP && p.back < 3 ? "#5A1A1C" : "#24080A"));
        t.fill("jaw_teeth", p -> teeth(p, true)); t.fill("upper_teeth", p -> teeth(p, false));
        t.fill("tail_fin,fin_back,fin_low", p -> {
            boolean low = p.box.name.equals("fin_low"), tail = p.box.name.equals("tail_fin");
            int ray = tail ? p.down : p.back, out = tail ? p.back : low ? p.down : p.fh - 1 - p.down, end = (tail ? 6 : low ? 4 : 5) - (ray % 2 == 1 ? 2 : 0);
            return out >= end ? 0 : s.fin.at(ray % 2 == 0 ? 0.35 : 0.7);
        });
        t.fill("fin_l", p -> p.fx > 4 && p.fy % 2 == 1 ? 0 : s.fin.at(p.fy % 2 == 0 ? 0.35 : 0.7));
        t.fill("eye_l", p -> Ramp.hex("#B8B4A8"));
        int white = Ramp.hex(s.white), iris = Ramp.hex(s.iris), black = Ramp.hex("#140606");
        Tex.Paint eye = p -> p.face == Face.FRONT ? p.fx == 1 && p.fy == 1 ? black : p.fx == 1 || p.fy == 1 ? iris : white : white;
        t.fill("lure", eye); t.light("lure", eye);
    }
    private static int teeth(Tex.Px p, boolean up) {
        if (!p.side() || p.face == Face.BACK || p.fx % 2 == 1) return 0;
        int from = up ? p.fh - 1 - p.fy : p.fy;
        return from >= 2 + (int) (Pattern.hash(p.fx, up ? 1 : 2, 9) * (up ? 3 : 2)) ? 0 : Ramp.hex(from == 0 ? "#A89A84" : "#E2DAC6");
    }
}
