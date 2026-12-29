package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Wild boar in coarse grizzled bristle, dirty to the knees, with horn blades down its back that end in a steel edge. */
public final class Razorback implements Creature {
    private static final Ramp BRISTLE = Ramp.of("#33241C", "#4A3528", "#5E4433", "#7A5A42", "#977455");
    private static final Ramp SKIN = Ramp.of("#4B332B", "#6B4A3E", "#8C6555", "#A87F6A");
    private static final Ramp HORN = Ramp.of("#8E7C62", "#C9B79A", "#EFE6CF", "#FBF6E8");
    private static final Ramp BLADE = Ramp.of("#2E241F", "#47392F", "#665446", "#857261");

    @Override public String id() { return "razorback"; }

    @Override public List<Look> looks() {
        return List.of(new Look("razorback", "razorback", "razorback_glow", 1), new Look("asleep", "razorback_asleep", null, 1));
    }

    @Override public void scar(Tex t) { t.scar("skull", 2, 2, "#EBCDBB"); }

    @Override public void paint(Tex t, Look look, int frame) {
        // Lightest on the shoulders, darker towards the legs and the rump, a black line along the spine, pale hairs low on the belly.
        t.fill("*", p -> p.box.plane() ? 0 : BRISTLE.at(p.tone() + 0.12 * hair(p) + 0.022 * (p.y - 13) - 0.008 * Math.max(0, p.z)
            + (p.side() && p.y < 8.5 ? 0.1 : 0) - (p.up > 0.5 && p.y > 16 && Math.abs(p.x) < 2.6 ? 0.3 : 0)));
        t.fringe("mantle_l:left", BRISTLE, true, 0.6);
        t.fringe("belly_fur:left,flank_fur_l:left,beard:left,tail_tuft:left", BRISTLE, true, 0.62);
        t.fringe("cheek_l:left", BRISTLE, false, 0.78);
        head(t, look.name().equals("asleep"));
        blades(t);
        t.fill("hoof_*", p -> p.up > 0.5 ? BRISTLE.step(0) : Ramp.hex(p.face == Face.FRONT && (p.fx == 1 || p.fx == 2) ? "#17110F" : p.fy == 0 ? "#4A3F38" : "#2C2420"));
        t.fill("forearm_l,hock_l,shank_l", p -> p.side() && p.y < 4.5 + Pattern.hash(p.u, 3, 8) * 2 ? BRISTLE.at(p.tone() - 0.3) : Tex.KEEP);
    }

    /** Long streaks of bristle. On the flanks they hang steeper than other coats, in tufts two wide, so that the big sides stay calm. */
    private static double hair(Tex.Px p) {
        boolean flank = p.face == Face.LEFT || p.face == Face.RIGHT;
        return flank ? Pattern.bristle(Math.floorDiv(p.back * 2 - p.down, 4), p.down, 11) : Pattern.lay(p, (a, b) -> Pattern.bristle(a, b, 11));
    }

    /** Bare snout, small red eyes under the brow, tusks and torn ears. Asleep, a lid with a dark lash line lies over each eye. */
    private static void head(Tex t, boolean asleep) {
        t.fill("disc", p -> SKIN.at(p.tone() + 0.12));
        t.fill("muzzle:sides,bridge,jaw:front", p -> p.z < -16 ? SKIN.at(p.tone() - 0.02 + 0.2 * Pattern.coat(p, 0.4, 5)) : Tex.KEEP);
        t.pens("k", "#1B1210", "d", "#5A3B32", "e", asleep ? "#6B4A3E" : "#D9412E/#F0523A", "p", "#C08B76", "s", "#B5907C");
        t.stamp("disc", Face.FRONT, 0, 0, ".pppp.", "p....p", ".kddk.", ".kddk.", "d....d");
        t.flanks("skull", 0, 1, "kkkk", "ek", "kk");
        t.stamp("skull", Face.FRONT, 0, 1, "kk......kk", "ek......ke", "k........k");
        t.flanks("muzzle", 1, 1, "s", ".s", "..s");
        t.fill("jaw:left+right", p -> p.fy == 0 ? Ramp.hex("#2A1917") : Tex.KEEP);
        t.fill("tusk_*", p -> HORN.at(p.box.name.equals("tusk_l") ? 0.2 + p.tone() * 0.4 : 0.4 + 0.07 * (p.y - 8) + (p.up > 0.5 ? 0.3 : 0) - (p.face == Face.BACK ? 0.2 : 0)));
        t.fill("ear_*:front", p -> p.fx > 0 && p.fx < p.fw - 1 ? SKIN.at(0.3) : Tex.KEEP);
    }

    /** Horn plates, lighter towards the top, with a worn steel edge above and behind. */
    private static void blades(Tex t) {
        t.fill("blade_*", p -> {
            boolean flank = p.face == Face.LEFT || p.face == Face.RIGHT, tip = p.box.name.endsWith("tip");
            if (p.up > 0.5) return Ramp.hex(p.fx == 0 ? "#DCE3E6" : "#B9C0C4");
            if (p.face == Face.BACK || flank && p.back == p.fw - 1) return Ramp.hex(p.fy == 0 ? "#DCE3E6" : "#A3ABB0");
            return tip ? Ramp.hex("#B9C0C4") : BLADE.at((p.box.name.endsWith("mid") ? 0.95 : 0.7) - 0.13 * p.fy - (p.back == 0 ? 0.2 : 0));
        });
    }
}