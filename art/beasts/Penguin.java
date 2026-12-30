package beasts;

import java.util.List;
import java.util.Map;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Rare;
import kit.Tex;

/**
 * A giant penguin, soot and old ivory, with the flame of its kind behind each eye. The rare one has frost on every feather, and
 * spines, blades, a lance and a crest of ice. In the second skin the usual one has a slate blue back and a yellow flame, and the
 * rare one is pale all over.
 */
public final class Penguin implements Creature {
    private static final Ramp BACK = Ramp.of("#0A0D13", "#131922", "#1F2833", "#2D3947", "#41505F");
    private static final Ramp FRONT = Ramp.of("#77736A", "#A39D8E", "#C9C2AF", "#E2DBC8", "#F1ECDD");
    private static final Ramp FLAME = Ramp.of("#8A3E0C", "#C8641A", "#F09A2C", "#FFC247", "#FFE08A");
    private static final Ramp SLATE = Ramp.of("#1B2736", "#2B3C51", "#40566F", "#5C738A", "#7F94A7");
    private static final Ramp PALE = Ramp.blend(5, "#060B1C", "#101C3C", "#2A3E6E");
    private static final Ramp HORN = Ramp.of("#17181C", "#282A30", "#3E4148", "#5B5E63");
    private static final Ramp BONE = Ramp.of("#7D7466", "#A89D89", "#CFC4AC", "#EAE2CE");
    private static final Ramp ICE = Ramp.of("#3F7FA6", "#5FA6CC", "#86CBE8", "#B4E6F7", "#E8FAFF");

    /** The colours of one skin: its back, its head, the flame, and whether there is frost on it. */
    private record Coat(Ramp back, Ramp head, Ramp flame, boolean rare) { }

    private static final Map<String, Coat> COATS = Map.of("penguin", new Coat(BACK, BACK, FLAME, false),
        "b", new Coat(SLATE, BACK, FLAME, false), "rare", new Coat(BACK, BACK, FLAME, true), "rare b", new Coat(PALE, PALE, FLAME, true));

    @Override public String id() { return "penguin"; }

    @Override public List<Look> looks() {
        return List.of(new Look("penguin", "penguin", "penguin_glow", 1), new Look("b", "penguin_b", "penguin_b_glow", 1),
            new Look("rare", "penguin_rare", "penguin_rare_glow", 1), new Look("rare b", "penguin_rare_b", "penguin_rare_b_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        return look.name().startsWith("rare") ? List.of() : List.of("ice_*", "teeth_*");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        Coat coat = COATS.get(look.name());
        Ramp back = coat.back;
        t.fill("*", p -> p.box.plane() ? 0 : back.at(p.tone() + 0.06 + 0.08 * Pattern.scales(p.u, p.v, 3, 3)));
        // A rare one is dark in front too, so that nothing shows of it but the flame and the ice.
        Ramp front = !coat.rare ? FRONT : look.name().equals("rare") ? Ramp.blend(5, "#14171C", "#262B33", "#424A56") : Ramp.blend(5, "#101B3A", "#22335E", "#40578C");
        t.fill("belly,chest,shoulders", p -> isFront(p) ? front.at(p.tone() + 0.32 + 0.08 * Pattern.scales(p.u, p.v, 3, 3) - (rim(p) ? 0.3 : 0)) : Tex.KEEP);
        // A dirty hem where it lies on the ice.
        t.fill("belly:front", p -> p.fy > p.fh - 3 && Pattern.hash(p.fx, p.fy, 4) > 0.35 ? front.at(0.3) : Tex.KEEP);
        t.fringe("quills_*:left", back, false, 0.9);
        t.fringe("crest:left", coat.head, false, 0.95);
        // The inner side of a flipper is pale, its front edge as sharp and bright as a blade.
        t.fill("flipper_l:right,hand_l:right,hand_tip_l:right", p -> front.at(p.tone() + 0.1));
        t.fill("flipper_l:front,hand_l:front,hand_tip_l:front", p -> BONE.at(p.tone() + 0.25));
        t.fill("flipper_l:left,hand_l:left", p -> p.back == 0 ? BONE.at(0.6) : Tex.KEEP);
        feet(t, back);
        throat(t, coat.flame, front, coat.rare);
        beak(t, coat.flame);
        face(t, coat.flame, coat.head);
        ice(t);
    }

    /** The pale front, which bends round to the flanks in a curve. */
    private static boolean isFront(Tex.Px p) {
        if (p.face == Face.FRONT) return !(p.box.name.equals("shoulders"));
        if (p.box.name.equals("belly") && p.face == Face.BOTTOM) return p.back < 5;
        return p.side() && p.face != Face.BACK && p.back < (p.box.name.equals("belly") ? 3 : p.box.name.equals("chest") ? 1 + p.fy / 3 : 0);
    }

    /** The dark line down each side of the breast. */
    private static boolean rim(Tex.Px p) { return p.face == Face.FRONT && (p.fx == 0 || p.fx == p.fw - 1) && p.box.name.equals("chest"); }

    private static void feet(Tex t, Ramp back) {
        t.fill("thigh_l", p -> back.at(p.tone() + 0.1 + 0.12 * Pattern.scales(p.u, p.v, 3, 2)));
        t.fill("shin_l,foot_l", p -> HORN.at(p.tone() + (p.face == Face.TOP && p.fx % 2 == 1 ? -0.2 : 0.12)));
        t.fill("claw_l_*", p -> BONE.at(p.tone() + (p.back > 1 ? -0.3 : 0.1)));
    }

    /** The flame runs from behind the eye down the side of the neck and fades out on the breast. */
    private static void throat(Tex t, Ramp light, Ramp front, boolean rare) {
        t.fill("neck:front", p -> p.fy < 2 ? Tex.KEEP : light.at(0.95 - 0.09 * p.fy + (p.fx % 2 == 0 ? 0.08 : 0)));
        t.fill("chest:front", p -> {
            double end = 3 - Math.abs(p.fx - (p.fw - 1) / 2.0) * 0.45 + (p.fx & 1);
            return p.fy < end ? (p.fy < end - 1 ? light : front).at(0.85 - 0.12 * p.fy) : Tex.KEEP;
        });
        t.fill("neck:left+right", p -> p.back < 4 - p.fy / 3 && p.fy > 0 ? light.at(0.75 - 0.08 * p.fy + (p.back % 2 == 0 ? 0.1 : 0)) : Tex.KEEP);
        t.light("neck:left+right", p -> p.back < 2 && p.fy > 0 && p.fy < 5 ? light.at(0.5 - 0.09 * p.fy) : 0);
        if (!rare) return;
        t.light("neck:front+left+right,chest:front,nape:left+right", p -> isFlame(t.base[p.v * t.w + p.u]) ? Rare.dim(t.base[p.v * t.w + p.u], 0.95) : 0);
    }

    private static boolean isFlame(int c) { return (c >> 16 & 255) - (c & 255) > 90; }

    /** Dark at the root, worn down to bare bone at the point. A coloured stripe along the lower half. */
    private static void beak(Tex t, Ramp light) {
        t.fill("beak", p -> HORN.at(p.tone() + 0.1));
        t.fill("beak_mid", p -> (p.back > 3 - (p.fy & 1) && p.side() || p.back > 3 ? HORN : BONE).at(p.tone() + 0.05));
        t.fill("beak_tip", p -> BONE.at(p.tone() + 0.2));
        t.fill("jaw", p -> p.back < 3 ? BONE.at(p.tone()) : light.at(p.tone() + 0.05));
    }

    /** Small hard eyes under a heavy brow, each in front of a burning patch. */
    private static void face(Tex t, Ramp light, Ramp head) {
        t.fill("head,nape", p -> head.at(p.tone() + 0.06 + 0.08 * Pattern.scales(p.u, p.v, 3, 3)));
        t.fill("brow_l", p -> head.at(p.tone() + 0.28));
        t.pens("k", "#05070A", "e", "#FFF3C4/#FFC247", "f", hex(light, 3) + "/" + hex(light, 2), "g", hex(light, 2) + "/" + hex(light, 1), "h", hex(light, 1) + "/" + hex(light, 0));
        t.flanks("head", 0, 1, "kkk.....", "keekgff.", ".kk.gffg", "....hgfg", "....hggh", ".....hh.");
        t.stamp("head", Face.FRONT, 0, 2, "e.....e", "k.....k");
        t.fill("nape:left+right", p -> p.back == 0 && p.fy > 0 ? light.at(0.5) : Tex.KEEP);
    }

    private static String hex(Ramp ramp, int step) { return String.format("#%06X", ramp.step(step) & 0xFFFFFF); }

    /** The spines, the lance, the crest, and the blades along the front edge of the flippers. The tips are lit. */
    private static void ice(Tex t) {
        t.fill("ice_*", p -> ICE.at(p.up > 0.5 ? 1 : 0.95 - 0.75 * p.fy / p.fh + (p.fx == 0 ? 0.2 : 0)));
        t.fill("ice_beak,ice_lance", p -> ICE.at(0.95 - 0.06 * p.back + (p.fx == 0 ? 0.15 : 0)));
        t.light("ice_*", p -> p.box.name.equals("ice_lance") ? p.back < 2 ? ICE.at(0.6) : 0 : p.box.name.equals("ice_beak") ? 0 : p.up > 0.5 || p.fy < 1 && p.side() ? ICE.at(0.6) : 0);
        // Of uneven length.
        t.fill("teeth_l:left", p -> p.back >= p.fw - 1 - 2 * Pattern.hash(p.fy / 2, 3, 8) - (p.fy % 3 == 0 ? 0 : 1) ? ICE.at(0.35 + 0.2 * (p.fw - p.back)) : 0);
    }
}
