package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * A giant penguin, soot and old ivory, with a flame behind each eye that glows. The rare one is scarred, wears a mane of ice, and
 * carries what came too near it: a harpoon in its back and a helmet on its beak.
 */
public final class Penguin implements Creature {
    private static final Ramp BACK = Ramp.of("#0A0D13", "#131922", "#1F2833", "#2D3947", "#41505F");
    private static final Ramp FRONT = Ramp.of("#77736A", "#A39D8E", "#C9C2AF", "#E2DBC8", "#F1ECDD");
    private static final Ramp FLAME = Ramp.of("#8A3E0C", "#C8641A", "#F09A2C", "#FFC247", "#FFE08A");
    private static final Ramp BLOOD = Ramp.of("#5E1410", "#8F2016", "#C93A22", "#F0603A", "#FF9A6A");
    private static final Ramp HORN = Ramp.of("#17181C", "#282A30", "#3E4148", "#5B5E63");
    private static final Ramp BONE = Ramp.of("#7D7466", "#A89D89", "#CFC4AC", "#EAE2CE");
    private static final Ramp ICE = Ramp.of("#3F7FA6", "#5FA6CC", "#86CBE8", "#B4E6F7", "#E8FAFF");
    private static final Ramp IRON = Ramp.of("#34373C", "#50555B", "#737A80", "#9AA1A6", "#C3C9CC");
    private static final Ramp WOOD = Ramp.of("#3A2A1C", "#553E28", "#735536", "#8E6C46");
    /** All that only the rare one has. */
    private static final String RARE = "ice_*,teeth_l,harpoon*,helm*";

    @Override public String id() { return "penguin"; }

    @Override public List<Look> looks() {
        return List.of(new Look("penguin", "penguin", "penguin_glow", 1), new Look("rare", "penguin_rare", "penguin_rare_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        return look.name().equals("rare") ? List.of() : List.of("ice_*", "teeth_*", "harpoon*", "helm*");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().equals("rare");
        t.fill("*", p -> p.box.plane() ? 0 : BACK.at(p.tone() + 0.06 + 0.14 * Pattern.scales(p.u, p.v, 3, 3)));
        t.fill("belly,chest,shoulders", p -> isFront(p) ? FRONT.at(p.tone() + 0.32 + 0.14 * Pattern.scales(p.u, p.v, 3, 3) - (rim(p) ? 0.3 : 0)) : Tex.KEEP);
        // A dirty hem where it lies on the ice.
        t.fill("belly:front", p -> p.fy > p.fh - 3 && Pattern.hash(p.fx, p.fy, 4) > 0.35 ? FRONT.at(0.3) : Tex.KEEP);
        t.fringe("quills_*:left", BACK, false, 0.9);
        t.fringe("crest:left", BACK, false, 0.95);
        // The inner side of a flipper is pale, its front edge as sharp and bright as a blade.
        t.fill("flipper_l:right,hand_l:right,hand_tip_l:right", p -> FRONT.at(p.tone() + 0.1));
        t.fill("flipper_l:front,hand_l:front,hand_tip_l:front", p -> BONE.at(p.tone() + 0.25));
        t.fill("flipper_l:left,hand_l:left", p -> p.back == 0 ? BONE.at(0.6) : Tex.KEEP);
        feet(t);
        Ramp light = rare ? BLOOD : FLAME;
        throat(t, light);
        beak(t, light);
        face(t, light, rare);
        if (rare) {
            scars(t);
            trophies(t);
        } else {
            t.fill(RARE, p -> 0);
        }
    }

    /** The pale front, which bends round to the flanks in a curve. */
    private static boolean isFront(Tex.Px p) {
        if (p.face == Face.FRONT) return !(p.box.name.equals("shoulders"));
        if (p.box.name.equals("belly") && p.face == Face.BOTTOM) return p.back < 5;
        return p.side() && p.face != Face.BACK && p.back < (p.box.name.equals("belly") ? 3 : p.box.name.equals("chest") ? 1 + p.fy / 3 : 0);
    }

    /** The dark line down each side of the breast. */
    private static boolean rim(Tex.Px p) { return p.face == Face.FRONT && (p.fx == 0 || p.fx == p.fw - 1) && p.box.name.equals("chest"); }

    private static void feet(Tex t) {
        t.fill("thigh_l", p -> BACK.at(p.tone() + 0.1 + 0.12 * Pattern.scales(p.u, p.v, 3, 2)));
        t.fill("shin_l,foot_l", p -> HORN.at(p.tone() + (p.face == Face.TOP && p.fx % 2 == 1 ? -0.2 : 0.12)));
        t.fill("claw_l_*", p -> BONE.at(p.tone() + (p.back > 1 ? -0.3 : 0.1)));
    }

    /** The flame runs from behind the eye down the side of the neck and fades out on the breast. */
    private static void throat(Tex t, Ramp light) {
        t.fill("neck:front", p -> p.fy < 2 ? Tex.KEEP : light.at(0.95 - 0.09 * p.fy + (p.fx % 2 == 0 ? 0.08 : 0)));
        t.fill("chest:front", p -> {
            double end = 3 - Math.abs(p.fx - (p.fw - 1) / 2.0) * 0.45 + (p.fx & 1);
            return p.fy < end ? (p.fy < end - 1 ? light : FRONT).at(0.85 - 0.12 * p.fy) : Tex.KEEP;
        });
        t.fill("neck:left+right", p -> p.back < 4 - p.fy / 3 && p.fy > 0 ? light.at(0.75 - 0.08 * p.fy + (p.back % 2 == 0 ? 0.1 : 0)) : Tex.KEEP);
        t.light("neck:left+right", p -> p.back < 2 && p.fy > 0 && p.fy < 5 ? light.at(0.5 - 0.09 * p.fy) : 0);
    }

    /** Dark at the root, worn down to bare bone at the point. A coloured stripe along the lower half. */
    private static void beak(Tex t, Ramp light) {
        t.fill("beak", p -> HORN.at(p.tone() + 0.1));
        t.fill("beak_mid", p -> (p.back > 3 - (p.fy & 1) && p.side() || p.back > 3 ? HORN : BONE).at(p.tone() + 0.05));
        t.fill("beak_tip", p -> BONE.at(p.tone() + 0.2));
        t.fill("jaw", p -> p.back < 3 ? BONE.at(p.tone()) : light.at(p.tone() + 0.05));
    }

    /** Small hard eyes under a heavy brow, each in front of a burning patch. */
    private static void face(Tex t, Ramp light, boolean rare) {
        t.fill("brow_l", p -> BACK.at(p.tone() + 0.28));
        String eye = rare ? "#FFD9C2/#FF5A34" : "#FFF3C4/#FFC247";
        t.pens("k", "#05070A", "e", eye, "f", hex(light, 3) + "/" + hex(light, 2), "g", hex(light, 2) + "/" + hex(light, 1), "h", hex(light, 1) + "/" + hex(light, 0));
        t.flanks("head", 0, 1, "kkk.....", "keekgff.", ".kk.gffg", "....hgfg", "....hggh", ".....hh.");
        t.stamp("head", Face.FRONT, 0, 2, "e.....e", "k.....k");
        t.fill("nape:left+right", p -> p.back == 0 && p.fy > 0 ? light.at(0.5) : Tex.KEEP);
    }

    private static String hex(Ramp ramp, int step) { return String.format("#%06X", ramp.step(step) & 0xFFFFFF); }

    /** Old wounds that never grew feathers again, and what dripped on its breast. */
    private static void scars(Tex t) {
        t.pens("s", "#C08A7C", "d", "#7E3B32", "r", "#8E2A1E", "q", "#B5553F");
        t.stamp("chest", Face.FRONT, 1, 2, "s........", ".ds......", "..ds...r.", "...dds.r.", ".....dsq.", "........");
        t.stamp("belly", Face.FRONT, 1, 1, ".r...s..", ".q..ds..", "...ds...", "..ds..r.", ".ds...q.", ".s......");
        t.flanks("chest", 5, 1, "s.s..", ".s.s.", ".d.s.", "..d.d");
        t.fill("beak_tip,jaw:front", p -> Pattern.hash(p.fx + p.back, p.fy, 9) > 0.45 ? BLOOD.at(0.15 + 0.2 * p.tone()) : Tex.KEEP);
    }

    private static void trophies(Tex t) {
        t.fill("ice_*", p -> ICE.at(p.up > 0.5 ? 1 : 0.95 - 0.75 * p.fy / p.fh + (p.fx == 0 ? 0.2 : 0)));
        t.light("ice_*", p -> p.fy < 2 && p.side() ? Ramp.hex("#2F6E8C") : 0);
        // Icicles of uneven length, all along the front edge of the flipper.
        t.fill("teeth_l:left", p -> p.back >= p.fw - 1 - 2 * Pattern.hash(p.fy / 2, 3, 8) - (p.fy % 3 == 0 ? 0 : 1) ? ICE.at(0.35 + 0.2 * (p.fw - p.back)) : 0);
        t.fill("harpoon", p -> WOOD.at(p.tone() + 0.1 + 0.15 * Pattern.bristle(p.fx, p.fy, 3)));
        t.fill("harpoon_ring", p -> IRON.at(p.tone()));
        t.fill("harpoon_rope:left", p -> Math.abs(p.fw - 1 - p.back - Math.round(1.5 + 1.5 * Math.sin(p.fy))) < 1 ? Ramp.hex(p.fy % 2 == 0 ? "#A08A62" : "#7D6A48") : 0);
        t.fill("helm,helm_nose,helm_rim", p -> IRON.at(p.tone() + 0.2 * Pattern.patches(p.x, p.y, p.z, 2.5, 5) - (p.box.name.equals("helm_rim") ? 0.12 : 0)));
        t.fill("helm,helm_rim", p -> Pattern.patches(p.x + 9, p.y, p.z, 2, 12) > 0 ? Ramp.hex("#6E4630") : Tex.KEEP);
        // The eye holes: whoever wore it isn't in there any more.
        t.pens("k", "#0B0C0E");
        t.stamp("helm", Face.FRONT, 0, 3, ".kk.kk", ".kk.kk");
    }
}
