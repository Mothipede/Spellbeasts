package beasts;

import java.util.ArrayList;
import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * The first Razorback, so old that its muzzle and its crest have gone grey. White scars run over the dark hide, and nine
 * rusty hilts stand in it. The hilt that is loose glints; every one has a picture of its own for that.
 */
public final class NineSwords implements Creature {
    private static final Ramp HIDE = Ramp.of("#1B1614", "#2B2320", "#3A2F2A", "#4A3D36", "#5C4D44", "#6E5F55");
    private static final Ramp GREY = Ramp.of("#4E4741", "#6E665E", "#8B837A", "#A39A90", "#C2BAAF");
    private static final Ramp SKIN = Ramp.of("#3B2B27", "#594039", "#755850", "#927168");
    private static final Ramp HORN = Ramp.of("#6E5F47", "#A8946F", "#D6C7A1", "#EFE6CF");
    static final Ramp RUST = Ramp.of("#3A1E14", "#5E3220", "#8A4B2A", "#B8693A", "#D08A52");
    private static final Ramp LEATHER = Ramp.of("#2A1A12", "#4A2F1F", "#6B4730");
    private static final int GLINT = Ramp.hex("#FFB45A");

    private static final int BLADES = 9;

    @Override public String id() { return "nine_swords"; }

    @Override public List<Look> looks() {
        List<Look> looks = new ArrayList<>();
        looks.add(new Look("nine_swords", "nine_swords", "nine_swords_glow", 1));
        for (int i = 0; i < BLADES; i++) looks.add(new Look("loose_" + i, "nine_swords", "nine_swords_loose_" + i, 1));
        return looks;
    }

    @Override public void paint(Tex t, Look look, int frame) {
        // Lighter on the shoulders, dark along the belly and the legs, in long coarse strokes.
        t.fill("*", p -> p.box.plane() ? 0 : HIDE.at(p.tone() + 0.08 + 0.14 * hair(p) + 0.012 * (p.y - 16) - 0.008 * Math.max(0, p.z)));
        t.fringe("mantle_l:left", HIDE, true, 0.66);
        t.fringe("belly_fur:left,flank_fur_l:left,tail_tuft:left", HIDE, true, 0.5);
        t.fill("crest:left,crest_back:left", p -> crest(p));
        t.fringe("beard:left", GREY, true, 0.7);
        t.fringe("cheek_l:left", GREY, false, 0.6);
        scars(t);
        head(t);
        hilts(t, look);
        t.fill("hoof_*", p -> p.up > 0.5 ? HIDE.at(0.1) : Ramp.hex(p.face == Face.FRONT && p.fx == p.fw / 2 ? "#0F0C0B" : p.fy == 0 ? "#3F3833" : "#241F1C"));
    }

    /** Long streaks of bristle that hang steeply on the flanks, as on the young ones. */
    private static double hair(Tex.Px p) {
        boolean flank = p.face == Face.LEFT || p.face == Face.RIGHT;
        return flank ? Pattern.bristle(Math.floorDiv(p.back * 2 - p.down, 4), p.down, 23) : Pattern.lay(p, (a, b) -> Pattern.bristle(a, b, 23));
    }

    /** Stiff grey bristles that stand up in tufts of uneven height, lower at both ends of the ridge and pale at the tips. */
    private static int crest(Tex.Px p) {
        double middle = 1 - Math.abs(p.back - p.fw * 0.4) / (p.fw * 0.6);
        double height = p.fh * (0.5 + 0.5 * middle) - 2.4 * Pattern.hash(p.back / 2, 4, 23) - (p.back % 2);
        int up = p.fh - p.fy;
        return up > height ? 0 : GREY.at(0.12 + 0.75 * up / p.fh - (p.back % 3 == 0 ? 0.18 : 0));
    }

    /** Old cuts that have healed white, with a dark edge behind: two over the shoulder, which its long coat shows too, and one on the hip. */
    private static void scars(Tex t) {
        t.fill("mantle_l:left,rump:left+right", p -> {
            boolean hip = p.box.name.equals("rump");
            int slant = p.back - p.down / 2;
            int cut = hip ? 4 : p.down < 6 ? 8 : 2;
            boolean isLong = hip ? p.down > 1 && p.down < 9 : p.down > 0 && p.down < 5 || p.down > 5 && p.down < 9;
            return !isLong ? Tex.KEEP : slant == cut ? GREY.at(0.85) : slant == cut + 1 ? HIDE.at(0) : Tex.KEEP;
        });
    }

    /** Grey from the nose up to the eyes. Small eyes under a heavy brow, one of them with a scar across. */
    private static void head(Tex t) {
        t.fill("muzzle,bridge,jaw,brow", p -> GREY.at(p.tone() - 0.12 + 0.16 * hair(p) - 0.03 * Math.max(0, p.z + 24)));
        t.fill("skull", p -> p.z < -16 ? GREY.at(p.tone() - 0.22 + 0.14 * hair(p)) : Tex.KEEP);
        t.fill("disc", p -> SKIN.at(p.tone() + 0.1));
        t.pens("k", "#120D0B", "d", "#3B2B27", "e", "#C9803A/#FFB45A", "p", "#927168", "s", "#C2BAAF");
        t.stamp("disc", Face.FRONT, 0, 0, "..ppp..", ".p...p.", ".kd.dk.", ".kd.dk.", "d.....d");
        t.flanks("skull", 0, 2, "kkkkk", "kek..", ".kk..");
        t.stamp("skull", Face.FRONT, 0, 2, "kkk......kkk", "ke........ek", ".k........k.");
        t.stamp("skull", Face.LEFT, 3, 0, "..s", ".s.", "s..", "s..", "s..");
        t.fill("jaw:left+right", p -> p.fy == 0 ? Ramp.hex("#1E1311") : Tex.KEEP);
        t.fill("tusk_*", p -> HORN.at(0.25 + 0.05 * (p.y - 9) + (p.up > 0.5 ? 0.3 : 0) - (p.face == Face.BACK ? 0.2 : 0)));
        t.fill("ear_*:front", p -> p.fx > 0 && p.fx < p.fw - 1 ? SKIN.at(0.3) : Tex.KEEP);
    }

    /** Rusty iron, a worn grip, and a glint on the one that can be pulled. */
    private static void hilts(Tex t, Look look) {
        t.fill("iron_*,guard_*,pommel_*", p -> RUST.at(p.tone() + 0.1 + 0.4 * (Pattern.hash(p.u, p.v, 31) - 0.5)));
        t.fill("grip_*", p -> LEATHER.at(Math.floorMod(p.u, 2) == 0 ? 0.35 : 0.8));
        for (int i = 0; i < BLADES; i++) {
            if (look.name().equals("loose_" + i)) t.light("guard_" + i + ",pommel_" + i + ",grip_" + i + ",iron_" + i, p -> GLINT);
        }
    }
}