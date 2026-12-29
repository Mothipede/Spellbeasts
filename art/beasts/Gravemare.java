package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Black horse with a bare bone nose. Mane, tail and fetlocks are soul fire and exist only in the glow layer, so they go out when it dies.
 * A rare one still drags its last rider by the stirrup, and the fire shows between its ribs.
 */
public final class Gravemare implements Creature {
    private static final Ramp HIDE = Ramp.of("#1B1B1F", "#26262B", "#37383F", "#4B4D57", "#626570");
    private static final Ramp BONE = Ramp.of("#5E5A50", "#8D8875", "#B9B4A2", "#D6D2C2");
    private static final Ramp FIRE = Ramp.of("#1B6F78", "#2FA3A6", "#52D6D0", "#A6F5EC", "#E9FFFB");

    private static final Ramp LEATHER = Ramp.of("#24160F", "#3B2418", "#573723", "#744D32");
    private static final Ramp RUST = Ramp.of("#3E2018", "#6B3A24", "#8F5430", "#A97B55");
    private static final Ramp CLOTH = Ramp.of("#2A0E10", "#4A1719", "#6B2422");

    /** Everything that only a rare one carries. */
    private static final List<String> TACK = List.of("saddle", "pommel", "cantle", "girth", "flap_*", "strap", "boot", "shin", "hip", "dead_leg", "spine",
        "rider_*", "arm_a", "arm_b", "helmet", "lance", "pennant", "blade", "guard", "grip", "knob");

    @Override public String id() { return "gravemare"; }

    @Override public List<Look> looks() { 
        return List.of(new Look("usual", "gravemare", "gravemare_glow", 4), new Look("rare", "gravemare_rare", "gravemare_rare_glow", 4));
    }

    @Override public List<String> hidden(Look look) { return look.name().equals("rare") ? List.of() : TACK; }

    @Override public void paint(Tex t, Look look, int frame) {
        hide(t);
        skull(t);
        fire(t, frame);
        tack(t);
        if (look.name().equals("rare")) burn(t, frame);
    }

    /** Short tight hide: broad planes of light, ribs standing out, darker legs and dull hooves. */
    private static void hide(Tex t) {
        t.fill("*", p -> p.box.plane() ? 0 : HIDE.at(p.tone() + 0.1 + 0.012 * (p.y - 14) + 0.08 * Pattern.coat(p, 0.3, 7)));
        // Each rib is a lit edge with a hollow behind it; they lean back and fade out towards the spine.
        t.fill("ribs:left+right", p -> {
            int lean = Math.floorMod(p.back - p.fy / 3, 3);
            return p.fy == 0 || p.fy == 6 ? Tex.KEEP : lean == 0 ? HIDE.at(0.95 - 0.06 * p.fy) : lean == 1 ? HIDE.at(0.05) : Tex.KEEP;
        });
        t.fill("chest:left+right", p -> p.back + p.fy / 3 == 6 && p.fy > 1 && p.fy < 8 ? HIDE.at(0.1) : Tex.KEEP);
        t.fill("hoof_l,hoof_back_l", p -> p.side() && p.fy == 0 ? BONE.at(0.1) : Ramp.of("#121214", "#1E1E22", "#2E2F35").at(p.tone()));
    }

    /** The hide ends in a torn line in front of the eyes. Ahead of it there is bone, with a deep nostril and long teeth. */
    private static void skull(Tex t) {
        t.fill("snout,nose_ridge,jaw,cheekbone", p -> BONE.at(p.tone() + 0.16 + 0.08 * Pattern.patches(p.x, p.y, p.z, 3, 4)));
        t.fill("skull:left+right", p -> p.back < (p.fy % 2 == 0 ? 1 : 2) && p.fy > 0 ? BONE.at(p.tone() + 0.1) : Tex.KEEP);
        t.pens("k", "#141417", "d", "#5E5A50", "b", "#8D8875", "t", "#D6D2C2");
        t.flanks("skull", 0, 0, "", "", "..kk", "..kk");
        t.flanks("snout", 0, 0, ".kk", ".k", "", "tdtdt");
        t.stamp("snout", Face.FRONT, 0, 0, "k..k", "k..k", "....", "tddt");
        t.fill("ear_l:front", p -> p.fy > 0 ? HIDE.at(0) : Tex.KEEP);
        t.fill("eye_l", p -> Ramp.hex("#141417"));
        t.light("eye_l", p -> FIRE.at(0.62));
    }

    /** Hair of fire: long locks that leave the crest and stream back, four moments of the same flow. */
    private static void fire(Tex t, int frame) {
        t.light("mane_a:left,mane_b:left,mane_c:left,fan_a_l:left,fan_b_l:left,tail_fire:left,tail_fire_l:left,forelock:left", p -> {
            double length = p.fw * (0.62 + 0.38 * Pattern.hash(p.fy / 3, frame, p.box.name.length()));
            int across = Math.floorMod(p.fy + (p.back + frame) / 4, 3);
            double end = length - (across == 1 ? 0 : across == 0 ? length * 0.3 : length * 0.5);
            return p.back >= end ? 0 : FIRE.at(0.92 * (1 - p.back / length) + (across == 1 ? 0.12 : 0));
        });
        // One small tongue behind each hoof, bent back by the wind of its stride.
        String[][] tongue = {{"_m__", "_lm_", "hlm_", "hl__"}, {"__m_", "_lm_", "hl__", "hlm_"}, {"____", "_lmm", "hlm_", "hl__"}, {"_m__", "_l_m", "hlm_", "hl__"}};
        t.pens("h", "#00000000/#A6F5EC", "l", "#00000000/#52D6D0", "m", "#00000000/#2FA3A6");
        t.stamp("fetlock_l", Face.LEFT, 0, 0, tongue[frame]);
    }

    /** Rotten leather, rusty iron and old bones. */
    private static void tack(Tex t) {
        t.fill("saddle,pommel,cantle,girth,flap_l,strap,boot,grip", p -> LEATHER.at(p.tone() + 0.1 + 0.25 * (Pattern.hash(p.u, p.v, 17) - 0.5)));
        t.fill("saddle:top", p -> p.fy == 0 || p.fy == p.fh - 1 ? LEATHER.at(0.95) : Tex.KEEP);
        t.fill("shin,hip,dead_leg,spine,rider_skull,arm_a", p -> BONE.at(p.tone() + 0.05 + 0.2 * (Pattern.hash(p.u, p.v, 5) - 0.5)));
        t.fill("rider_ribs", p -> p.side() && p.fy % 2 == 1 ? Ramp.hex("#141417") : BONE.at(p.tone()));
        t.fill("helmet,blade,guard,knob", p -> RUST.at(p.tone() + 0.1 + 0.4 * (Pattern.hash(p.u, p.v, 31) - 0.5)));
        t.pens("k", "#0B0B0D");
        t.stamp("rider_skull", Face.FRONT, 0, 1, "k..k", ".kk.");
        t.stamp("helmet", Face.FRONT, 0, 1, "k__k");
        t.fill("lance", p -> LEATHER.at(0.6 + 0.3 * (Pattern.hash(p.fx, p.fy / 2, 8) - 0.5)));
        t.fill("pennant:left", p -> p.back >= 7 - Math.floorMod(p.fy * 5, 4) - p.fy / 2 ? 0 : CLOTH.at(0.9 - 0.08 * p.back - (p.fy == 2 ? 0.3 : 0)));
    }

    /** The fire inside it: it flickers in every hollow between the ribs, and in the sockets of its rider. */
    private static void burn(Tex t, int frame) {
        t.light("ribs:left+right", p -> Math.floorMod(p.back - p.fy / 3, 3) == 1 && p.fy > 0 && p.fy < 6
            ? FIRE.at(0.15 + 0.12 * p.fy + 0.25 * Pattern.hash(p.back, p.fy, frame)) : 0);
        t.light("chest:left+right", p -> p.back + p.fy / 3 == 6 && p.fy > 1 && p.fy < 8 ? FIRE.at(0.3 + 0.3 * Pattern.hash(p.back, p.fy, frame)) : 0);
    }
}
