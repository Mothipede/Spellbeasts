package beasts;

import java.util.ArrayList;
import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * An aurochs, so old that its forelock and its muzzle have gone grey. White scars run over the dark hide, and nine rusty
 * hilts stand in it. The hilt that is loose glints; every one has a picture of its own for that.
 */
public final class NineSwords implements Creature {
    private static final Ramp HIDE = Ramp.of("#120E0D", "#1E1715", "#2B211D", "#3A2D26", "#4C3B31", "#614C3F");
    private static final Ramp STRIPE = Ramp.of("#5A4632", "#7D6446", "#A0835C");
    private static final Ramp GREY = Ramp.of("#4E4741", "#6E665E", "#8B837A", "#A39A90", "#C2BAAF");
    private static final Ramp NOSE = Ramp.of("#14100F", "#2A2220", "#443835");
    private static final Ramp HORN = Ramp.of("#241C18", "#6E5F47", "#B9A67F", "#DDD0AE", "#F1E8D2");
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
        // Short hair, nearly black on the neck and the legs, a little browner over the hips.
        t.fill("*", p -> p.box.plane() ? 0 : HIDE.at(p.tone() + 0.12 + 0.1 * hair(p) + 0.01 * (p.y - 16) + 0.006 * Math.max(0, p.z)));
        // The pale line that every wild bull has along its back.
        t.fill("hump:top,slope:top,rump:top", p -> Math.abs(p.fx - (p.fw - 1) / 2.0) < 1.2 ? STRIPE.at(0.3 + 0.5 * Pattern.hash(p.fx, p.fy, 7)) : Tex.KEEP);
        t.fringe("mantle_l:left", HIDE, true, 0.5);
        t.fringe("dewlap:left", HIDE, true, 0.4);
        scars(t);
        head(t);
        hilts(t, look);
        t.fill("tail_tuft", p -> HIDE.at(0.1 + 0.3 * Pattern.hash(p.fx, p.fy / 3, 5)));
        // Cloven, with the split in the middle of the front.
        t.fill("hoof_*", p -> p.up > 0.5 ? HIDE.at(0.1) : Ramp.hex(p.face == Face.FRONT && p.fx == p.fw / 2 ? "#0F0C0B" : p.fy == 0 ? "#4A413A" : "#2B2521"));
    }

    private static double hair(Tex.Px p) {
        boolean flank = p.face == Face.LEFT || p.face == Face.RIGHT;
        return flank ? Pattern.bristle(Math.floorDiv(p.back * 2 - p.down, 4), p.down, 23) : Pattern.lay(p, (a, b) -> Pattern.bristle(a, b, 23));
    }

    /** Old cuts that have healed white, with a dark edge behind: two over the shoulder, which its long hair there shows too, and one on the hip. */
    private static void scars(Tex t) {
        t.fill("mantle_l:left,rump:left+right", p -> {
            boolean hip = p.box.name.equals("rump");
            int slant = p.back - p.down / 2;
            int cut = hip ? 4 : p.down < 6 ? 8 : 2;
            boolean isLong = hip ? p.down > 1 && p.down < 9 : p.down > 0 && p.down < 5 || p.down > 5 && p.down < 9;
            return !isLong ? Tex.KEEP : slant == cut ? GREY.at(0.85) : slant == cut + 1 ? HIDE.at(0) : Tex.KEEP;
        });
    }

    /** A grey curly forelock, a pale ring round a black nose, and small eyes, one of them with a scar across. */
    private static void head(Tex t) {
        t.fill("forelock", p -> GREY.at(p.tone() - 0.1 + 0.5 * (Pattern.hash((p.fx + p.fy / 2) / 2, p.fy / 2, 11) - 0.3)));
        t.fill("face,bridge,jaw", p -> p.z < -23 ? GREY.at(p.tone() + 0.12 + 0.1 * hair(p)) : Tex.KEEP);
        t.fill("nose", p -> p.face == Face.FRONT ? NOSE.at(0.9) : GREY.at(p.tone() + 0.25));
        t.pens("k", "#0A0808", "d", "#51433D", "e", "#C9803A/#FFB45A", "s", "#C2BAAF", "g", "#8B837A");
        t.stamp("nose", Face.FRONT, 0, 0, "gddddddg", "ddkddkdd", "dkkddkkd", "gddddddg", "ggggkggg", "gggggggg");
        t.flanks("skull", 1, 3, "kkkk", "keek", ".kk.");
        t.stamp("skull", Face.LEFT, 4, 1, "..s", ".s.", "s..", "s..", "s..");
        t.fill("jaw:left+right", p -> p.fy == 0 ? Ramp.hex("#0F0B0A") : Tex.KEEP);
        // Pale at the root, black at the tips, with rings close to the skull.
        t.fill("horn_l", p -> HORN.at(0.62 + p.tone() * 0.2 - (Math.floorMod((int) Math.round(p.x), 3) == 0 ? 0.22 : 0)));
        t.fill("horn_mid_l", p -> HORN.at(0.95 - 0.05 * (p.x - 10) - (p.up < -0.5 ? 0.2 : 0)));
        t.fill("horn_tip_l", p -> HORN.at(0.5 - 0.1 * (p.x - 17)));
        t.fill("ear_*:front", p -> p.fx > 0 && p.fx < p.fw - 1 && p.fy > 0 ? STRIPE.at(0.2) : Tex.KEEP);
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