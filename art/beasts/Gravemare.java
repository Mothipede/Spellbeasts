package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Black horse with a bare bone nose. Mane, tail and fetlocks are soul fire and exist only in the glow layer, so they go out when it dies. */
public final class Gravemare implements Creature {
    private static final Ramp HIDE = Ramp.of("#1B1B1F", "#26262B", "#37383F", "#4B4D57", "#626570");
    private static final Ramp BONE = Ramp.of("#5E5A50", "#8D8875", "#B9B4A2", "#D6D2C2");
    private static final Ramp FIRE = Ramp.of("#1B6F78", "#2FA3A6", "#52D6D0", "#A6F5EC", "#E9FFFB");

    @Override public String id() { return "gravemare"; }

    @Override public List<Look> looks() { return List.of(new Look("usual", "gravemare", "gravemare_glow", 4)); }

    @Override public void scar(Tex t) { t.scar("chest", 1, 1, "#D8D0C8"); }

    @Override public void paint(Tex t, Look look, int frame) {
        hide(t);
        skull(t);
        fire(t, frame);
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
}
