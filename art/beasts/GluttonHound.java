package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Bald, liver-red hound that is mostly mouth. Hunger glows in its throat and its little eyes; spoiled food turns skin and glow green. The second skin is slate grey
 * with an ember-yellow hunger. */
public final class GluttonHound implements Creature {
    private static final Ramp HIDE = Ramp.of("#4A2322", "#602D2B", "#7A3B38", "#96504A", "#AE685E", "#C48476");
    private static final Ramp SICK = Ramp.of("#3D3B2A", "#545238", "#6C6D47", "#848757", "#9CA26C", "#B5BB88");
    private static final Ramp SLATE = Ramp.of("#1E2126", "#2B3037", "#3B424A", "#505962", "#69737C", "#869099");
    private static final Ramp SLATE_BELLY = Ramp.of("#5F5E60", "#7B7878", "#989391", "#B4ADA8", "#CFC8C1");
    private static final Ramp BELLY = Ramp.of("#8A5A50", "#A87166", "#C28B7E", "#D9A79A", "#E8C2B4");
    private static final Ramp SICK_BELLY = Ramp.of("#77784F", "#92955F", "#AAB075", "#C3C98E", "#D6DBA8");
    private static final Ramp MOUTH = Ramp.of("#2B0F12", "#4E1C1D", "#7E302E", "#C4574E", "#DD7D70");
    private static final Ramp HUNGER = Ramp.of("#5A1A18", "#A8332B", "#E8604A", "#FFA07A");
    private static final Ramp EMBER = Ramp.of("#5A3310", "#A8651B", "#E8A33A", "#FFDC8A");
    private static final Ramp NAUSEA = Ramp.of("#33401A", "#62782E", "#9DBB4F", "#D4E88A");

    @Override public String id() { return "glutton_hound"; }

    @Override public List<Look> looks() {
        return List.of(new Look("usual", "glutton_hound", "glutton_hound_glow", 1), new Look("sick", "glutton_hound_sick", "glutton_hound_sick_glow", 1),
            new Look("hungry", "glutton_hound", "glutton_hound_hungry_glow", 1), new Look("whirl", "glutton_hound", "glutton_hound_glow", 1),
            new Look("b", "glutton_hound_b", "glutton_hound_b_glow", 1), new Look("b, hungry", "glutton_hound_b", "glutton_hound_b_hungry_glow", 1));
    }

    /** All of the chain is only there in one attack, instead of its short end. */
    @Override public List<String> hidden(Look look) {
        return look.name().equals("whirl") ? List.of("link_*") : List.of("whip_*");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean sick = look.name().equals("sick"), second = look.name().startsWith("b");
        Ramp light = sick ? NAUSEA : second ? EMBER : HUNGER;
        hide(t, sick ? SICK : second ? SLATE : HIDE, sick ? SICK_BELLY : second ? SLATE_BELLY : BELLY);
        mouth(t, light, look.name().endsWith("hungry"));
        face(t, light, second);
        collar(t);
    }

    /** Bare skin: worn patches, folds where it bends, a pale stretched belly with veins, and dark paws. */
    private static void hide(Tex t, Ramp skin, Ramp pale) {
        t.fill("chest,loin,rump,knob_a,neck,skull,brow,snout,cheek_l,jaw,ear_l,tail,tail_tip,arm_l,shin_l,paw_l,thigh_l,shank_l", p ->
            skin.at(p.tone() + 0.08 + 0.09 * Pattern.patches(p.x, p.y, p.z, 4, 3) - fold(p)));
        t.fill("belly,belly_low", p -> {
            boolean vein = p.side() && Pattern.hash(p.fx / 2 + p.fy, 3, 5) > 0.8 && p.fy > 0;
            double seam = p.side() ? 0.5 * Math.max(0, 1 - p.fy / 2.0) : 0;
            return pale.at(p.tone() + 0.24 - seam - (vein ? 0.2 : 0));
        });
        // The pale skin runs up into the flanks and throat with a ragged edge, so the belly doesn't look strapped on.
        t.fill("chest:sides,loin:left+right,jaw:bottom", p ->
            p.side() && p.y > 8.4 + 1.6 * Pattern.hash((int) Math.floor(p.z), (int) Math.floor(p.x), 9) ? Tex.KEEP : pale.at(p.tone() + 0.1));
        // Jowls hang: darker towards the lip, with the lower edge torn off unevenly.
        t.fill("cheek_l:left+front", p -> p.fy == 5 && p.fx % 3 != 1 ? 0 : p.fy >= 4 ? skin.at(0.12) : p.fy == 2 && p.fx > 0 ? skin.at(p.tone() - 0.12) : Tex.KEEP);
        t.fill("paw_l:front", p -> p.fy == 1 && p.fx % 2 == 0 ? Ramp.hex("#2A1718") : Tex.KEEP);
    }

    /** Skin folds: dark lines across the neck, behind the shoulder, on the legs and over the brow. */
    private static double fold(Tex.Px p) {
        boolean line = switch (p.box.name) {
            case "neck" -> p.side() && p.back % 2 == 1;
            case "chest" -> p.side() && p.face != Face.FRONT && p.back - p.fy / 4 == 5 && p.fy > 0 && p.fy < 8;
            case "loin" -> p.side() && p.back + p.fy / 3 == 4 && p.fy < 7;
            case "skull" -> p.face == Face.TOP && p.back % 2 == 1 && Math.abs(p.x) < 3;
            case "arm_l" -> p.side() && p.fy == 6 - p.back / 2;
            case "thigh_l" -> p.face == Face.LEFT && p.back + p.fy / 2 == 6 && p.fy < 7;
            case "snout" -> p.side() && p.face != Face.FRONT && p.back == 2;
            default -> false;
        };
        return line ? 0.18 : 0;
    }

    /** Wet red inside, lit from the throat, with yellow teeth all round. When it opens wide to eat, the light comes all the way out. */
    private static void mouth(Tex t, Ramp light, boolean hungry) {
        t.fill("skull:bottom,snout:bottom,jaw:top", p -> MOUTH.at(0.72 - 0.05 * p.back));
        t.fill("neck:front", p -> MOUTH.at(0.1));
        int out = hungry ? 0 : 4;
        t.light("jaw:top", p -> p.back > out && p.fx > 0 && p.fx < 10 ? light.at((p.back - out) / (hungry ? 8.0 : 7.0)) : 0);
        t.light("skull:bottom", p -> light.at((hungry ? 0.5 : 0.2) + p.back / 9.0));
        if (hungry) t.light("neck:front", p -> light.at(0.9));
        t.fill("tongue,tongue_tip", p -> MOUTH.at(p.tone() + (p.fx == 1 || p.fx == 2 ? 0.2 : 0.32)));
        Ramp ivory = Ramp.of("#9C8A62", "#C9B684", "#E6D7A8");
        t.fill("teeth", p -> p.side() && p.face != Face.BACK && (p.fx % 2 == 0 ? p.fy < 2 : p.fy < 1 && p.fx % 4 == 1) ? ivory.at(0.8 - 0.3 * p.fy) : 0);
        t.fill("jaw_teeth", p -> p.side() && p.face != Face.BACK && p.fx % 2 == 0 ? ivory.at(0.7) : 0);
        t.fill("fang_l", p -> ivory.at(p.tone() + 0.25));
    }

    /** Small mean eyes under a heavy brow, a wet nose, and lips that never quite shut. */
    private static void face(Tex t, Ramp light, boolean second) {
        t.fill("eye_l", p -> light.step(3));
        t.light("eye_l", p -> light.step(3));
        t.pens("k", "#2A1718", "n", "#53393A");
        t.stamp("skull", Face.FRONT, 0, 0, "", "kkkkkkkkk", "kkkk.kkkk");
        t.fill("nose", p -> Ramp.hex(p.up > 0.5 ? "#53393A" : "#2A1718"));
        t.fill("snout:left+right+front", p -> p.fy == 3 ? Ramp.hex(second ? "#1E2126" : "#4A2322") : Tex.KEEP);
        t.fill("jaw:left+right+front", p -> p.fy == 0 ? Ramp.hex("#8E3834") : Tex.KEEP);
    }

    /** Studded leather and the end of a chain that didn't hold. */
    private static void collar(Tex t) {
        Ramp leather = Ramp.of("#1F191A", "#33292A", "#483A39"), iron = Ramp.of("#5C5F63", "#8C9094", "#B9BDC0");
        t.fill("collar", p -> p.side() && p.face != Face.FRONT && p.face != Face.BACK ? leather.at(p.tone()) : p.fx % 3 == 1 && p.fy % 3 == 1 ? iron.at(0.7) : leather.at(p.tone() + 0.1));
        t.fill("collar:left+right", p -> p.fx == 0 && p.fy % 3 == 1 ? iron.at(0.7) : Tex.KEEP);
        t.pens("a", "#B9BDC0", "b", "#8C9094", "c", "#5C5F63");
        t.stamp("link_a", Face.FRONT, 0, 0, "ab", "bc", "bc");
        t.stamp("link_b", Face.LEFT, 0, 0, "ab", "bc", "cc");
        t.stamp("link_c", Face.FRONT, 0, 0, "ab", "_c");
    }
}
