package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Small brown macaque with a pale heart for a face. Its shoulder cape lights up while it copies you. */
public final class Mockmonkey implements Creature {
    private static final Ramp FUR = Ramp.of("#3A2416", "#5A3A22", "#7A5230", "#9C6E40", "#BD9159");
    private static final Ramp SKIN = Ramp.of("#A98660", "#CBA77C", "#E9C9A0", "#F6E2C4");
    private static final Ramp BELLY = Ramp.of("#7D5C3E", "#A07A53", "#C19B70", "#D6B78E");
    private static final Ramp HAND = Ramp.of("#241710", "#382419", "#4F3625", "#6B4C36");
    private static final Ramp FRUIT = Ramp.of("#7E2F1C", "#A9442A", "#CF6A35", "#E89A50");

    @Override public String id() { return "mockmonkey"; }

    @Override public List<Look> looks() {
        return List.of(new Look("mockmonkey", "mockmonkey", "mockmonkey_glow", 1), new Look("copying", "mockmonkey", "mockmonkey_copying_glow", 1),
            new Look("throwing", "mockmonkey", "mockmonkey_glow", 1));
    }

    @Override public List<String> hidden(Look look) { return look.name().equals("throwing") ? List.of() : List.of("fruit_*"); }

    @Override public void scar(Tex t) { t.scar("cape", 0, 0, "#EBCDB4"); }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("*", p -> p.box.plane() ? 0 : FUR.at(p.tone() + 0.12 + 0.016 * (p.y - 8) + 0.16 * Pattern.coat(p, 0.6, 11)));
        t.fill("torso:front", p -> p.fx > 0 && p.fx < p.fw - 1 ? BELLY.at(p.tone() + 0.25 + 0.2 * Pattern.coat(p, 0.6, 12)) : Tex.KEEP);
        // The cape is darker along the spine and fringed below.
        t.fill("cape", p -> FUR.at(p.tone() + (p.up > 0.5 || p.face == Face.BACK ? (Math.abs(p.x) < 1 ? -0.22 : 0.06) : 0.1) + 0.24 * Pattern.coat(p, 0.7, 13)));
        t.fringe("cape_side_l:left", FUR, true, 0.62);
        t.fringe("tuft:left", FUR, false, 0.55);
        t.fringe("whisker_l:left", FUR, false, 0.85);
        t.fill("hand_l,thumb_l,foot_l,toe_l", p -> HAND.at(p.tone() + 0.1 + (p.face == Face.FRONT && p.fx % 2 == 1 ? -0.3 : 0)));
        // Rings on the last half of the tail.
        t.fill("tail_3,tail_4", p -> FUR.at(p.tone() + (Math.floorMod((int) Math.floor(p.z), 3) == 0 ? -0.3 : 0.14)));
        t.fill("fruit_l", p -> p.up > 0.5 && p.fx == 1 && p.fy == 1 ? Ramp.hex("#4C5A2A") : FRUIT.at(p.tone() + 0.15 + (p.fx == 0 && p.fy == 0 ? 0.3 : 0)));
        face(t);
        if (look.name().equals("copying")) t.light("cape,cape_side_l,arm_l", p -> glow(t, p));
    }

    /** The pale heart, amber eyes close together, and a dark mouth that shows when it laughs. */
    private static void face(Tex t) {
        t.pens("a", "#E9C9A0", "b", "#CBA77C", "c", "#F6E2C4", "k", "#2A1810", "e", "#D98A3D/#E89A45", "n", "#8A5F44", "d", "#4A2F1C", "m", "#6E4636");
        t.stamp("head", Face.FRONT, 0, 0, "...d...", "dccdccd", "caaaaac", "aekakea", "baaaaab", "dbaaabd");
        t.stamp("muzzle", Face.FRONT, 0, 0, "aca", "nan", "mmm");
        t.fill("muzzle:left+right+top+bottom", p -> SKIN.at(p.tone() + 0.1));
        t.fill("jaw", p -> p.up > 0.5 ? Ramp.hex("#5A2A22") : SKIN.at(p.tone() - 0.05));
        t.fill("ear_l", p -> p.face == Face.FRONT && p.fx == 0 && p.fy == 1 ? SKIN.at(0.2) : SKIN.at(p.tone() + 0.15));
    }

    /** Lights single locks of the cape and the top of the arms, denser towards the shoulders. */
    private static int glow(Tex t, Tex.Px p) {
        boolean arm = p.box.name.startsWith("arm");
        if (t.base[p.v * t.w + p.u] >>> 24 == 0 || arm && (p.side() ? p.fy > 1 : p.up < 0)) return 0;
        double lock = Pattern.hash(p.side() ? p.fx : p.fx / 2, p.side() ? p.fy / 2 : p.fy, 13) + (Math.abs(p.x) > 2 ? 0.2 : -0.1);
        return lock < 0.45 ? 0 : Ramp.hex(lock < 0.8 ? "#A65F22" : "#E89A45");
    }
}