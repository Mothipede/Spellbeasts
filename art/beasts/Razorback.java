package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Wild boar in coarse grizzled bristle, dirty to the knees, with horn blades down its back that end in a steel edge. A rare one is
 * nearly black and grey with age, scarred, and full of old swords.
 *
 * <p>The second skin, to choose from: an old grey boar of the dry steppe, pale over the shoulders and black in the face and on the legs, with
 * a bristle line of black and yellowed tusks. The rare one of it is rust red gone white along the back, and its swords are green old bronze.
 */
public final class Razorback implements Creature {
    private static final Ramp BRISTLE = Ramp.of("#33241C", "#4A3528", "#5E4433", "#7A5A42", "#977455");
    private static final Ramp OLD_BRISTLE = Ramp.of("#17110F", "#251C19", "#352A26", "#4C403A", "#726660");
    private static final Ramp SILVER = Ramp.of("#26262A", "#45444A", "#66646A", "#8D8A8C", "#B7B2AE");
    private static final Ramp FROSTED_RUST = Ramp.of("#241511", "#3D251C", "#59382A", "#775040", "#96705A");
    private static final Ramp WHITE_MANE = Ramp.of("#6B625C", "#958A80", "#BDB2A5", "#DDD4C6");
    private static final Ramp DARK_SKIN = Ramp.of("#1D191B", "#2F2A2C", "#453E40", "#5E5556");
    private static final Ramp OLD_HORN = Ramp.of("#6E5330", "#A88650", "#D8BC82", "#F1DFB4");
    private static final Ramp SKIN = Ramp.of("#4B332B", "#6B4A3E", "#8C6555", "#A87F6A");
    private static final Ramp HORN = Ramp.of("#8E7C62", "#C9B79A", "#EFE6CF", "#FBF6E8");
    private static final Ramp BLADE = Ramp.of("#2E241F", "#47392F", "#665446", "#857261");

    /** The steel of the three kinds of sword: spotted with rust, nearly eaten away, and gone dull. */
    private static final Ramp[] STEEL = {Ramp.of("#5B4A42", "#8A8683", "#B4B9BB", "#D5DBDD"), Ramp.of("#4A2C1E", "#74452B", "#965F3B", "#B08058"), Ramp.of("#3A4146", "#59636A", "#7E8A91", "#A3AEB4")};
    private static final Ramp[] FITTINGS = {Ramp.of("#6E5320", "#A07C31", "#CBA550"), Ramp.of("#3B3532", "#59504B", "#7A6F68"), Ramp.of("#4C4F55", "#74787F", "#9DA1A8")};
    /** The same for the second skin: green bronze, black iron and pale worn steel. */
    private static final Ramp[] STEEL_B = {Ramp.of("#2E4038", "#49635A", "#6B877B", "#99B0A4"), Ramp.of("#17181C", "#2B2D33", "#454952", "#6A707B"), Ramp.of("#6B6A66", "#9A9993", "#C6C5BD", "#EAE8DF")};
    private static final Ramp[] FITTINGS_B = {Ramp.of("#5B3A1C", "#8C5E2E", "#B98647"), Ramp.of("#2F3A36", "#4B5F57", "#73897F"), Ramp.of("#4A3B2A", "#6E5A40", "#94805F")};
    private static final String[] GRIPS = {"#5A2A22", "#4B3A28", "#2C3346"};

    @Override public String id() { return "razorback"; }

    @Override public List<Look> looks() {
        return List.of(new Look("razorback", "razorback", "razorback_glow", 1), new Look("asleep", "razorback_asleep", null, 1),
            new Look("rare", "razorback_rare", "razorback_rare_glow", 1),
            new Look("b", "razorback_b", "razorback_b_glow", 1), new Look("rare_b", "razorback_rare_b", "razorback_rare_b_glow", 1));
    }

    @Override public List<String> hidden(Look look) { return look.name().startsWith("rare") ? List.of() : List.of("rare_*"); }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().startsWith("rare"), second = look.name().endsWith("b");
        Ramp coat = second ? rare ? FROSTED_RUST : SILVER : rare ? OLD_BRISTLE : BRISTLE;
        // Lightest on the shoulders, darker towards the legs and the rump, a black line along the spine, pale hairs low on the belly.
        t.fill("*", p -> p.box.plane() ? 0 : coat.at(p.tone() + 0.12 * hair(p) + 0.022 * (p.y - 13) - 0.008 * Math.max(0, p.z)
            + (p.side() && p.y < 8.5 ? 0.1 : 0) - (p.up > 0.5 && p.y > 16 && Math.abs(p.x) < 2.6 ? 0.3 : 0)));
        if (second) markings(t, rare);
        t.fringe("mantle_l:left", coat, true, 0.6);
        if (second && rare) t.fill("mantle_l:left", p -> {
            double left = 1 + 7 * Pattern.hash(p.back, 5, 54) - p.down;
            return left > 0 ? WHITE_MANE.at(0.42 + 0.35 * Pattern.hash(p.back, 6, 55) - 0.03 * p.down - (left < 1.5 ? 0.2 : 0)) : Tex.KEEP;
        });
        t.fringe("belly_fur:left,flank_fur_l:left,beard:left,tail_tuft:left", coat, true, 0.62);
        t.fringe("cheek_l:left", coat, false, 0.78);
        head(t, look.name().equals("asleep"), second);
        blades(t);
        // On every look: the parts of a rare one are in the same model file.
        swords(t, second);
        if (rare) scars(t);
        t.fill("hoof_*", p -> p.up > 0.5 ? coat.step(0) : Ramp.hex(p.face == Face.FRONT && (p.fx == 1 || p.fx == 2) ? "#17110F" : p.fy == 0 ? "#4A3F38" : "#2C2420"));
        t.fill("forearm_l,hock_l,shank_l", p -> p.side() && p.y < 4.5 + Pattern.hash(p.u, 3, 8) * 2 ? coat.at(p.tone() - 0.3) : Tex.KEEP);
    }

    /** Long streaks of bristle. On the flanks they hang steeper than other coats, in tufts two wide, so that the big sides stay calm. */
    private static double hair(Tex.Px p) {
        boolean flank = p.face == Face.LEFT || p.face == Face.RIGHT;
        return flank ? Pattern.bristle(Math.floorDiv(p.back * 2 - p.down, 4), p.down, 11) : Pattern.lay(p, (a, b) -> Pattern.bristle(a, b, 11));
    }

    /** Only the second skin. An ordinary one has a black face, black legs and a black line down its back; a rare one is white where the other is black. */
    private static void markings(Tex t, boolean rare) {
        Ramp mark = rare ? WHITE_MANE : DARK_SKIN;
        t.fill("hump,slope,shoulders:top,rump:top", p -> Math.abs(p.x) < 2.8 + 2 * Pattern.hash(p.u, p.v, 51) || rare && p.box.name.equals("hump")
            ? mark.at(p.tone() + 0.15 * hair(p)) : Tex.KEEP);
        if (rare) {
            // The white runs down over the shoulder in locks of different length, and gets thin towards their ends.
            t.fill("shoulders:left+right", p -> {
                double left = 7 * Pattern.hash(p.back / 2, 3, 52) + 3 * Pattern.hash(p.back, 4, 52) - p.down;
                return left > 0 ? mark.at(p.tone() - (left < 3 ? 0.35 : 0.12) + 0.15 * hair(p)) : Tex.KEEP;
            });
        } else {
            t.fill("skull,brow,foreleg_*,forearm_*,haunch_*,shank_*,hock_*", p -> p.box.name.startsWith("haunch") && p.y > 10 + 3 * Pattern.hash(p.u, 4, 53)
                || p.box.name.startsWith("foreleg") && p.y > 11 ? Tex.KEEP : mark.at(p.tone() + 0.15 * hair(p)));
        }
    }

    /** Bare snout, small red eyes under the brow, tusks and torn ears. Asleep, a lid with a dark lash line lies over each eye. */
    private static void head(Tex t, boolean asleep, boolean second) {
        Ramp skin = second ? DARK_SKIN : SKIN, horn = second ? OLD_HORN : HORN;
        t.fill("disc", p -> skin.at(p.tone() + (second ? 0.3 : 0.12)));
        t.fill("muzzle:sides,bridge,jaw:front", p -> p.z < -16 ? skin.at(p.tone() - 0.02 + 0.2 * Pattern.coat(p, 0.4, 5)) : Tex.KEEP);
        t.pens("k", "#1B1210", "d", second ? "#2A2426" : "#5A3B32", "e", asleep ? "#6B4A3E" : second ? "#E09A2C/#F5B544" : "#D9412E/#F0523A", "p", second ? "#776C6B" : "#C08B76", "s", second ? "#8C8281" : "#B5907C");
        t.stamp("disc", Face.FRONT, 0, 0, ".pppp.", "p....p", ".kddk.", ".kddk.", "d....d");
        t.flanks("skull", 0, 1, "kkkk", "ek", "kk");
        t.stamp("skull", Face.FRONT, 0, 1, "kk......kk", "ek......ke", "k........k");
        t.flanks("muzzle", 1, 1, "s", ".s", "..s");
        t.fill("jaw:left+right", p -> p.fy == 0 ? Ramp.hex("#2A1917") : Tex.KEEP);
        t.fill("tusk_*", p -> horn.at(p.box.name.equals("tusk_l") ? 0.2 + p.tone() * 0.4 : 0.4 + 0.07 * (p.y - 8) + (p.up > 0.5 ? 0.3 : 0) - (p.face == Face.BACK ? 0.2 : 0)));
        t.fill("ear_*:front", p -> p.fx > 0 && p.fx < p.fw - 1 ? skin.at(0.3) : Tex.KEEP);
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

    /** Boxes 1, 2 and 3 have the texture of all nine. Notched blades, darker where they go into the hide. */
    private static void swords(Tex t, boolean second) {
        for (int i = 0; i < 3; i++) {
            Ramp steel = (second ? STEEL_B : STEEL)[i], fitting = (second ? FITTINGS_B : FITTINGS)[i];
            int grip = Ramp.hex(GRIPS[i]), kind = i;
            String sword = "rare_" + (i + 1);
            t.fill(sword + "_blade", p -> p.box.h - p.fy <= 3 && p.side() ? steel.step(0)
                : steel.at(p.tone() + (Pattern.hash(p.u, p.v, 41 + kind) > 0.7 ? -0.3 : 0.1) + (p.fx == 0 ? 0.2 : 0)));
            t.fill(sword + "_guard," + sword + "_pommel", p -> fitting.at(p.tone() + 0.15));
            t.fill(sword + "_grip", p -> p.fy % 2 == 0 ? grip : Ramp.hex("#1E1714"));
        }
    }

    /** Bald pale lines where the hide has healed. */
    private static void scars(Tex t) {
        t.pens("s", "#A58A7C", "d", "#6E5348");
        t.flanks("haunch_l", 1, 2, "s...", "ds..", ".ds.", "..ds");
        t.flanks("rump", 2, 1, "s..s", "ds.d", ".s..", ".ds.");
        t.stamp("skull", Face.TOP, 1, 1, "s....", "ds...", ".ds..", "..ds.");
        t.stamp("bridge", Face.TOP, 0, 1, "..s..", ".sd..", "sd...");
        t.stamp("rump", Face.BACK, 2, 2, "s.....", "ds....", ".dss..", "...ds.");
    }
}
