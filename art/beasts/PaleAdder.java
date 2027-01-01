package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Bone white with a red zigzag, or black with a golden one. A row of small teeth shows all along the grin. */
public final class PaleAdder implements Creature {
    private record Skin(Ramp scales, Ramp belly, Ramp zigzag, String edge, String eye) { }
    private static final Skin PALE = new Skin(Ramp.blend(6, "#6E645C", "#B3A89B", "#EAE2D4"), Ramp.blend(5, "#8A7B70", "#C9BBAC", "#F3EBDD"),
        Ramp.blend(4, "#4E0D12", "#8E1A20", "#C93A36"), "#2A1214", "#FF4038");
    private static final Skin BLACK = new Skin(Ramp.blend(6, "#0F0D0E", "#231E1F", "#443A39"), Ramp.blend(5, "#3A2A1C", "#6B4E30", "#A07A48"),
        Ramp.blend(4, "#6A4312", "#B07A1E", "#E7B23C"), "#080607", "#FFC94A");
    @Override public String id() { return "pale_adder"; }
    @Override public List<Look> looks() {
        return List.of(new Look("usual", "pale_adder", "pale_adder_glow", 1), new Look("b", "pale_adder_b", "pale_adder_b_glow", 1));
    }
    @Override public void paint(Tex t, Look look, int frame) {
        Skin s = look.name().equals("b") ? BLACK : PALE;
        t.fill("front_*,back_*,tail,tail_tip", p -> {
            if (p.face == Face.BOTTOM) return s.belly.at(0.5 - (p.back % 2 == 0 ? 0.25 : 0));
            int along = (int) Math.floor(p.z + 80);
            if (p.face == Face.TOP) {
                int swing = Math.floorMod(along, 8), middle = (swing < 4 ? swing : 8 - swing) - 2;
                double off = Math.abs(p.x - middle * p.fw / 7.0);
                if (off < p.fw / 7.0 + 0.3) return s.zigzag.at(0.6);
                if (off < p.fw / 7.0 + 1.2) return Ramp.hex(s.edge);
            }
            if ((p.face == Face.LEFT || p.face == Face.RIGHT) && Math.floorMod(along, 8) > 5 && p.down > 0 && p.down < 3) return s.zigzag.at(0.2);
            return p.side() && p.down == p.fh - 1 ? s.belly.at(p.tone() + 0.1)
                : s.scales.at(p.tone() + (p.side() ? 0.25 : 0.1) + 0.2 * Pattern.scales(p.face == Face.TOP ? p.fx : along, p.face == Face.TOP ? along : p.down, 3, 2));
        });
        t.fill("knob_*", p -> Ramp.hex(s.edge));
        t.fill("skull,crown,snout,brow_l", p -> s.scales.at(p.tone() + 0.14 + 0.16 * Pattern.scales(p.fx, p.fy, 3, 2)));
        t.fill("crown:top,skull:top", p -> Math.abs(Math.abs(p.x) - (p.z + 30) * 0.45) < 0.7 ? s.zigzag.at(0.5) : Tex.KEEP);
        t.fill("brow_l", p -> p.side() ? Ramp.hex(s.edge) : s.zigzag.at(p.tone()));
        t.pens("k", "#0A0707", "e", s.eye + "/" + s.eye, "t", "#EFE6CF", "r", "#6E1820");
        t.flanks("skull", 0, 0, ".kkkk..", ".keek..", "trtrtrt");
        t.flanks("snout", 0, 2, "rtr");
        // The grin goes on where a snake's head ends.
        t.flanks("front_4", 0, 1, "trt...", ".rr...");
        t.stamp("snout", Face.FRONT, 0, 0, "......", ".k..k.", "rtrrtr");
        t.fill("snout:bottom,skull:bottom,jaw:top", p -> Ramp.of("#3A0A10", "#6E1820", "#A62E30").at(0.8 - p.back * 0.08));
        t.fill("jaw", p -> p.face == Face.TOP ? Tex.KEEP : s.belly.at(p.tone() + 0.15));
        t.fill("jaw_teeth", p -> p.side() && p.face != Face.BACK && (p.face == Face.FRONT ? p.fx % 2 == 0 : p.back % 2 == 0) ? Ramp.hex("#EFE6CF") : 0);
        t.fill("fang_l", p -> Ramp.of("#C9BC9C", "#FBF5E4").at(p.tone() + 0.3));
        t.fill("tongue", p -> p.fy < 2 && p.fx == 1 ? 0 : Ramp.hex("#1A0C10"));
    }
}
