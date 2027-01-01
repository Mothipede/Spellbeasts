package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Old horn, ringed like a ram's, on a slug of raw red or ash. */
public final class HornSnail implements Creature {
    private record Skin(Ramp slime, Ramp horn) { }
    private static final Skin USUAL = new Skin(Ramp.blend(5, "#2A1214", "#5E2624", "#94504A"), Ramp.blend(6, "#2E221A", "#806A54", "#D6C4A2"));
    private static final Skin SECOND = new Skin(Ramp.blend(5, "#3A3432", "#766A64", "#AFA298"), Ramp.blend(6, "#100D0E", "#332A2A", "#6E5E58"));
    @Override public String id() { return "horn_snail"; }
    @Override public List<Look> looks() {
        return List.of(new Look("usual", "horn_snail", "horn_snail_glow", 1), new Look("b", "horn_snail_b", "horn_snail_b_glow", 1));
    }
    @Override public void paint(Tex t, Look look, int frame) {
        Skin s = look.name().equals("b") ? SECOND : USUAL;
        t.fill("sole,tail,neck,head,stalk_l,feeler_l", p -> s.slime.at(p.tone() + 0.15 + 0.25 * Pattern.patches(p.x, p.y, p.z, 2, 5)));
        t.fill("sole", p -> p.side() && p.fy == 1 ? s.slime.at(p.fx % 2 == 0 ? 0.1 : 0.7) : Tex.KEEP);
        t.fill("disc_*,mid,heart", p -> {
            double y = p.y - 8.4, z = p.z - 1, r = Math.hypot(y, z), a = Math.atan2(y, -z) / (2 * Math.PI);
            // One turn of the horn is three pixels wide, and its rings run across it.
            double turn = r / 3.2 - a, across = turn - Math.floor(turn);
            if (p.face == Face.LEFT || p.face == Face.RIGHT) {
                if (across < 0.26) return s.horn.at(0.02);
                boolean ring = Math.floorMod((int) Math.floor(a * (6 + r * 2.4)), 2) == 0;
                return s.horn.at(0.42 + 0.35 * across + (ring ? 0.16 : -0.06));
            }
            boolean ring = Math.floorMod((int) Math.floor(a * 26), 2) == 0;
            return s.horn.at(p.tone() + (ring ? 0.2 : -0.12));
        });
        t.fill("tip_a,tip_b,tip_c", p -> s.horn.at(p.tone() + 0.15 + (p.side() && p.back % 2 == 1 ? -0.2 : 0.08)));
        t.fill("spike_*", p -> s.horn.at(p.tone() + 0.3));
        // The point is worn pale, with old blood on it.
        t.fill("tip_d", p -> p.back < 2 ? Ramp.hex("#6E1414") : s.horn.at(0.95));
        t.fill("tip_c", p -> p.back == 0 && p.side() ? Ramp.hex("#5A1A16") : Tex.KEEP);
        t.fill("eye_l", p -> Ramp.hex(p.face == Face.FRONT ? "#0A0808" : p.face == Face.BOTTOM ? "#A8A096" : "#ECE6DA"));
        t.light("eye_l", p -> p.face == Face.FRONT ? 0 : Ramp.hex("#8C877D"));
        t.fill("jaw", p -> p.face == Face.TOP ? Ramp.hex("#3A0A10") : s.slime.at(p.tone() + 0.15));
        t.fill("gum", p -> p.side() && (p.face == Face.FRONT ? p.fx : p.back) % 2 == 0 ? Ramp.hex("#E6DCC4") : Ramp.hex("#2A060A"));
    }
}
