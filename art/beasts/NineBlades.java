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
public final class NineBlades implements Creature {
    static final Ramp RUST = Ramp.of("#3A1E14", "#5E3220", "#8A4B2A", "#B8693A", "#D08A52");
    private static final Ramp NOSE = Ramp.of("#14100F", "#2A2220", "#443835");
    private static final Ramp LEATHER = Ramp.of("#2A1A12", "#4A2F1F", "#6B4730");
    private static final int GLINT = Ramp.hex("#FFB45A"), GOLD = Ramp.hex("#FFC02E"), DIM_GOLD = Ramp.hex("#A8680C");

    /**
     * The colours of one skin: hide, the line along the back, forelock and scars, horns, and the hilts.
     *
     * @param burns whether its scars glow
     */
    private record Colours(Ramp hide, Ramp stripe, Ramp grey, Ramp horn, Ramp iron, boolean burns) { }

    private static final Ramp PALE_HORN = Ramp.of("#241C18", "#6E5F47", "#B9A67F", "#DDD0AE", "#F1E8D2");
    private static final Colours OLD = new Colours(Ramp.of("#120E0D", "#1E1715", "#2B211D", "#3A2D26", "#4C3B31", "#614C3F"),
        Ramp.of("#5A4632", "#7D6446", "#A0835C"), Ramp.of("#4E4741", "#6E665E", "#8B837A", "#A39A90", "#C2BAAF"), PALE_HORN, RUST, false);
    /** The red of dry earth, with a dark mane over its eyes. */
    private static final Colours RED = new Colours(Ramp.of("#24100B", "#3A1A11", "#532619", "#6C3421", "#85452D", "#9E5A3C"),
        Ramp.of("#7E5A36", "#A67C4C", "#C79C66"), Ramp.of("#2A211E", "#443630", "#6B5A50", "#97857A", "#C9BCB0"), PALE_HORN, RUST, false);
    /** White, with black horns, and its nine blades are as golden as on the day they were lost in it. */
    private static final Colours WHITE = new Colours(Ramp.of("#A29D9C", "#BFBAB7", "#D5D1CD", "#E6E3DF", "#F3F1ED", "#FFFFFF"),
        Ramp.of("#B98A32", "#DDB050", "#F3D27E"), Ramp.of("#C9AE72", "#E3D2A6", "#F3EACF", "#FCF8EA", "#FFFFFF"),
        Ramp.of("#0C0B10", "#1A181F", "#2A2731", "#3D3946", "#565060"), Ramp.of("#7A4300", "#B87008", "#E8A320", "#FFD25E", "#FFF0B8"), true);

    private static final int BLADES = 9;

    /** Set at the start of each painting. */
    private Colours c;

    @Override public String id() { return "nine_blades"; }

    @Override public List<Look> looks() {
        List<Look> looks = new ArrayList<>(List.of(new Look("nine_blades", "nine_blades", "nine_blades_glow", 1),
            new Look("b", "nine_blades_b", "nine_blades_b_glow", 1), new Look("rare", "nine_blades_rare", "nine_blades_rare_glow", 1)));
        for (int i = 0; i < BLADES; i++) {
            looks.add(new Look("loose_" + i, "nine_blades", "nine_blades_loose_" + i, 1));
            looks.add(new Look("rare_loose_" + i, "nine_blades_rare", "nine_blades_rare_loose_" + i, 1));
        }
        return looks;
    }

    @Override public void paint(Tex t, Look look, int frame) {
        c = look.name().equals("b") ? RED : look.name().startsWith("rare") ? WHITE : OLD;
        // Short hair, nearly black on the neck and the legs, a little browner over the hips.
        t.fill("*", p -> p.box.plane() ? 0 : c.hide.at(p.tone() + 0.12 + 0.1 * hair(p) + 0.01 * (p.y - 16) + 0.006 * Math.max(0, p.z)));
        // The pale line that every wild bull has along its back.
        t.fill("hump:top,slope:top,rump:top", p -> Math.abs(p.fx - (p.fw - 1) / 2.0) < 1.2 ? c.stripe.at(0.3 + 0.5 * Pattern.hash(p.fx, p.fy, 7)) : Tex.KEEP);
        t.fringe("mantle_l:left", c.hide, true, 0.5);
        t.fringe("dewlap:left", c.hide, true, 0.4);
        scars(t);
        head(t);
        hilts(t, look);
        t.fill("tail_tuft", p -> c.hide.at(0.1 + 0.3 * Pattern.hash(p.fx, p.fy / 3, 5)));
        // Cloven, with the split in the middle of the front.
        t.fill("hoof_*", p -> p.up > 0.5 ? c.hide.at(0.1) : Ramp.hex(p.face == Face.FRONT && p.fx == p.fw / 2 ? "#0F0C0B" : p.fy == 0 ? "#4A413A" : "#2B2521"));
    }

    private static double hair(Tex.Px p) {
        boolean flank = p.face == Face.LEFT || p.face == Face.RIGHT;
        return flank ? Pattern.bristle(Math.floorDiv(p.back * 2 - p.down, 4), p.down, 23) : Pattern.lay(p, (a, b) -> Pattern.bristle(a, b, 23));
    }

    /** Old cuts that have healed white, with a dark edge behind: two over the shoulder, which its long hair there shows too, and one on the hip. */
    private void scars(Tex t) {
        t.fill("mantle_l:left,rump:left+right", p -> {
            boolean hip = p.box.name.equals("rump");
            int slant = p.back - p.down / 2;
            int cut = hip ? 4 : p.down < 6 ? 8 : 2;
            boolean isLong = hip ? p.down > 1 && p.down < 9 : p.down > 0 && p.down < 5 || p.down > 5 && p.down < 9;
            return !isLong ? Tex.KEEP : slant == cut ? c.burns ? GOLD : c.grey.at(0.85) : slant == cut + 1 ? c.hide.at(0) : Tex.KEEP;
        });
        if (c.burns) t.light("mantle_l:left,rump:left+right", p -> t.base[p.v * t.w + p.u] == GOLD ? DIM_GOLD : 0);
    }

    /** A grey curly forelock, a pale ring round a black nose, and small eyes, one of them with a scar across. */
    private void head(Tex t) {
        t.fill("forelock", p -> c.grey.at(p.tone() - 0.1 + 0.5 * (Pattern.hash((p.fx + p.fy / 2) / 2, p.fy / 2, 11) - 0.3)));
        t.fill("face,bridge,jaw", p -> p.z < -23 ? c.grey.at(p.tone() + 0.12 + 0.1 * hair(p)) : Tex.KEEP);
        t.fill("nose", p -> p.face == Face.FRONT ? NOSE.at(0.9) : c.grey.at(p.tone() + 0.25));
        t.pens("k", "#0A0808", "d", "#51433D", "e", "#C9803A/#FFB45A", "s", "#C2BAAF", "g", "#8B837A");
        t.stamp("nose", Face.FRONT, 0, 0, "gddddddg", "ddkddkdd", "dkkddkkd", "gddddddg", "ggggkggg", "gggggggg");
        t.flanks("skull", 1, 3, "kkkk", "keek", ".kk.");
        t.stamp("skull", Face.LEFT, 4, 1, "..s", ".s.", "s..", "s..", "s..");
        t.fill("jaw:left+right", p -> p.fy == 0 ? Ramp.hex("#0F0B0A") : Tex.KEEP);
        // Pale at the root, black at the tips, with rings close to the skull.
        t.fill("horn_l", p -> c.horn.at(0.62 + p.tone() * 0.2 - (Math.floorMod((int) Math.round(p.x), 3) == 0 ? 0.22 : 0)));
        t.fill("horn_mid_l", p -> c.horn.at(0.95 - 0.05 * (p.x - 10) - (p.up < -0.5 ? 0.2 : 0)));
        t.fill("horn_tip_l", p -> c.horn.at(0.5 - 0.1 * (p.x - 17)));
        t.fill("ear_*:front", p -> p.fx > 0 && p.fx < p.fw - 1 && p.fy > 0 ? c.stripe.at(0.2) : Tex.KEEP);
    }
    /** Rusty iron, a worn grip, and a glint on the one that can be pulled. */
    private void hilts(Tex t, Look look) {
        t.fill("iron_*,guard_*,pommel_*", p -> c.iron.at(p.tone() + 0.1 + 0.4 * (Pattern.hash(p.u, p.v, 31) - 0.5)));
        t.fill("grip_*", p -> LEATHER.at(Math.floorMod(p.u, 2) == 0 ? 0.35 : 0.8));
        for (int i = 0; i < BLADES; i++) {
            if (look.name().endsWith("loose_" + i)) t.light("guard_" + i + ",pommel_" + i + ",grip_" + i + ",iron_" + i, p -> GLINT);
        }
    }
}