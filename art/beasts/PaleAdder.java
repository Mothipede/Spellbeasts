package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** A viper with the zigzag of an adder down its back: bone white with a red one, or black with a golden one. */
public final class PaleAdder implements Creature {
    /** The colours of one skin: scales, belly, the zigzag and its dark edge, and the eyes. */
    private record Skin(Ramp scales, Ramp belly, Ramp zigzag, String edge, String eye, String shine) { }

    private static final Skin PALE = new Skin(Ramp.blend(6, "#6E645C", "#B3A89B", "#EAE2D4"), Ramp.blend(5, "#8A7B70", "#C9BBAC", "#F3EBDD"),
        Ramp.blend(4, "#4E0D12", "#8E1A20", "#C93A36"), "#2A1214", "#FF4038", "#FFB0A0");
    private static final Skin BLACK = new Skin(Ramp.blend(6, "#0F0D0E", "#231E1F", "#443A39"), Ramp.blend(5, "#3A2A1C", "#6B4E30", "#A07A48"),
        Ramp.blend(4, "#6A4312", "#B07A1E", "#E7B23C"), "#080607", "#FFC94A", "#FFEBA8");

    @Override public String id() { return "pale_adder"; }

    @Override public List<Look> looks() {
        return List.of(new Look("usual", "pale_adder", "pale_adder_glow", 1), new Look("b", "pale_adder_b", "pale_adder_b_glow", 1));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        Skin skin = look.name().equals("b") ? BLACK : PALE;
        body(t, skin);
        head(t, skin);
    }

    private static void body(Tex t, Skin skin) {
        t.fill("front_*,back_*,tail,tail_tip", p -> {
            if (p.face == Face.BOTTOM) return skin.belly.at(0.5 - (p.back % 2 == 0 ? 0.25 : 0));
            // Counted along the whole snake, so that the pattern runs on from one part to the next.
            int along = (int) Math.floor(p.z + 80);
            if (p.face == Face.TOP) {
                int swing = Math.floorMod(along, 12), middle = (swing < 6 ? swing : 12 - swing) - 3;
                double off = Math.abs(p.x - middle * p.fw / 9.0);
                double wide = p.fw / 6.0;
                if (off < wide) return skin.zigzag.at(0.45 + 0.35 * Pattern.scales(p.fx, p.back, 3, 2));
                if (off < wide + 1) return Ramp.hex(skin.edge);
            }
            // One dark spot low on the side in every bend of the zigzag.
            if ((p.face == Face.LEFT || p.face == Face.RIGHT) && Math.floorMod(along, 12) > 8 && p.down > 1 && p.down < 4) return skin.zigzag.at(0.2);
            boolean low = p.side() && p.down >= p.fh - 1;
            return low ? skin.belly.at(p.tone() + 0.1) : skin.scales.at(p.tone() + (p.side() ? 0.3 : 0.1) + 0.2 * Pattern.scales(p.face == Face.TOP ? p.fx : along, p.face == Face.TOP ? along : p.down, 3, 2));
        });
    }

    /** A flat triangle of a head with a dark V, scowling plates over the eyes, a horn on the nose, and long folding fangs. */
    private static void head(Tex t, Skin skin) {
        t.fill("skull,snout,brow_l,nose_horn", p -> skin.scales.at(p.tone() + 0.14 + 0.16 * Pattern.scales(p.fx, p.fy, 3, 2)));
        t.fill("skull:top", p -> Math.abs(Math.abs(p.x) - (p.z + 39) * 0.55) < 0.8 ? skin.zigzag.at(0.5) : Tex.KEEP);
        t.fill("nose_horn", p -> skin.zigzag.at(p.tone() + 0.2));
        t.fill("brow_l", p -> p.side() && p.face != Face.BACK ? Ramp.hex(skin.edge) : skin.zigzag.at(p.tone() - 0.1));
        t.pens("k", "#0A0707", "e", skin.eye + "/" + skin.eye, "s", skin.shine + "/" + skin.shine);
        t.flanks("skull", 0, 0, "kkkk", "kesk", "kekk");
        t.stamp("skull", Face.FRONT, 0, 0, "kk......kk", "e........e", "e........e");
        t.stamp("snout", Face.FRONT, 0, 0, ".......", ".k...k.");
        t.fill("snout:bottom,skull:bottom,jaw:top", p -> Ramp.hex(p.fx == 0 || p.fx == p.fw - 1 ? "#7A2226" : "#4C1216"));
        t.fill("jaw", p -> p.face == Face.TOP ? Tex.KEEP : skin.belly.at(p.tone() + 0.05));
        t.fill("fang_l", p -> Ramp.hex(p.side() && p.down == 2 ? "#FFFDF4" : "#E8DFC8"));
        // Forked at the end.
        t.fill("tongue:top+bottom", p -> p.z < -45.5 ? (p.back == 0 || p.back == 1 || p.back == 2 ? Ramp.hex("#8E1A20") : 0) : p.fx == 0 ? Ramp.hex("#8E1A20") : 0);
    }
}
