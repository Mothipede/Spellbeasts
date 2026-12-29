package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * The Inkhook: slate blue like deep water, bone hooks, and one light: the sour green of its eyes and of a line along each arm.
 * The rare one has gone black with its own ink, burns red, and carries the harpoons, the chain and the anchor of its hunters.
 */
public final class Squid implements Creature {
    private static final Look USUAL = new Look("squid", "squid", "squid_glow", 1), RARE = new Look("squid_rare", "squid_rare", "squid_rare_glow", 1);
    private static final Ramp BONE = Ramp.of("#5E5644", "#8C8168", "#B8AC8C", "#DCD2B4", "#F2EBD6");
    private static final Ramp HORN = Ramp.of("#0C0B10", "#17151C", "#26232C", "#3D3843", "#5E5660");
    private static final Ramp INK = Ramp.of("#0B0C14", "#12141F", "#1B1F2D", "#272D3D");
    private static final Ramp WOOD = Ramp.of("#33241A", "#4A3423", "#634830", "#7D5F41");
    private static final Ramp IRON = Ramp.of("#2A211E", "#43342D", "#5F4638", "#7E5A40", "#8F8A84");

    /** The colours of one look. */
    private record Colours(Ramp skin, Ramp pale, String light, String edge, String pupil) {
        int lightAt() { return Ramp.hex(light); }
        int edgeAt() { return Ramp.hex(edge); }
    }

    private static final Colours SLATE = new Colours(
        Ramp.of("#131B2B", "#1C283C", "#27374F", "#354A64", "#48617B", "#648095", "#8AA3AE"),
        Ramp.of("#4C5A62", "#74858A", "#9CABA9", "#C0CBC2", "#DDE2D2"), "#D6F04A", "#6F8A24", "#0B0D12");
    private static final Colours BLACK = new Colours(
        Ramp.of("#08080D", "#0F0F17", "#171722", "#21212E", "#2E2C3B", "#413C4C", "#5C5563"),
        Ramp.of("#2B2730", "#443D45", "#625860", "#82767A", "#A2958F"), "#FF4A32", "#8A1E1C", "#120406");

    @Override public String id() { return "squid"; }

    /** The whole hood: a head alone would be a box with eyes. */
    @Override public String head() { return "body"; }

    @Override public double[] headTurn() { return new double[] {-40, 8}; }

    @Override public List<Look> looks() { return List.of(USUAL, RARE); }

    @Override public List<String> hidden(Look look) { return look == RARE ? List.of() : List.of("rare_*"); }

    @Override public void paint(Tex t, Look look, int frame) {
        Colours c = look == RARE ? BLACK : SLATE;
        t.fill("*", p -> c.skin.at(p.tone() + 0.02 + 0.1 * Pattern.patches(p.x, p.y, p.z, 3.5, 121) + spots(p)));
        // Pale underneath, with a soft ragged border.
        t.fill("mantle_*,collar,head", p -> p.up < -0.5 || p.side() && p.face != Face.BACK && p.fy > p.fh - 2 - 2 * Pattern.hash(p.fx / 2, 3, 128)
            ? c.pale.at((p.up < -0.5 ? 0.55 : 0.34 + p.tone()) + 0.12 * Pattern.patches(p.x, p.y, p.z, 3, 122)) : Tex.KEEP);
        hood(t, c, look == RARE);
        face(t, c);
        arms(t, c);
        clubs(t, c);
        trophies(t);
    }

    /** Colour cells: small clusters two pixels wide, thicker towards the top. */
    private static double spots(Tex.Px p) {
        return Pattern.hash(p.u / 2, p.v / 2, 131) < (p.up > 0.5 ? 0.3 : 0.16) ? -0.15 : Pattern.hash(p.u / 3, p.v / 2, 132) < 0.08 ? 0.14 : 0;
    }

    /** Dark bars across the back, old scars, and ink that has run down from the tip. */
    private static void hood(Tex t, Colours c, boolean isRare) {
        t.fill("mantle_1:top+left+right,mantle_2:top+left+right,mantle_3:top+left+right", p -> {
            int along = p.back + (p.side() ? p.fy / 3 : Math.abs(p.fx - p.fw / 2) / 2);
            return along % 5 == 1 && !(p.side() && p.fy > p.fh / 2 + Pattern.hash(along / 5, 7, 133) * 3) ? c.skin.at(p.tone() - 0.3) : Tex.KEEP;
        });
        t.fill("mantle_4,spike,mantle_3,fin_l,fin_edge_l", p -> {
            double stained = (p.y - 26) / 14 + 0.6 * (Pattern.field(p.x / 3, p.y / 3, p.z / 4, 141) - 0.5);
            return p.up > -0.5 && stained > (isRare ? 0.3 : 0.55) ? INK.at(p.tone() + 0.15 + spots(p)) : Tex.KEEP;
        });
        t.fill("collar", p -> p.face == Face.FRONT || p.back == 0 ? c.skin.at(0.05 + 0.15 * p.tone()) : Tex.KEEP);
        t.fill("fin_l:top+bottom,fin_edge_l:top+bottom", p -> p.fy % 4 == 1 ? c.skin.at(0.2) : Tex.KEEP);
        // Marks of teeth, healed pale: it has fought bigger things.
        t.fill("mantle_2:top", p -> Math.abs(p.fx - p.fy - 2) < 1 && p.fy > 0 && p.fy < 7 || Math.abs(p.fx - p.fy - 5) < 1 && p.fy > 1 ? c.pale.at(0.3) : Tex.KEEP);
        // One line of lights along each side of the mantle.
        String flanks = "mantle_1:left+right,mantle_2:left+right,mantle_3:left+right";
        t.fill(flanks, p -> p.fy == 5 && p.back % 4 != 3 ? p.back % 4 == 1 ? c.lightAt() : c.edgeAt() : Tex.KEEP);
        t.light(flanks, p -> p.fy == 5 && p.back % 4 != 3 ? p.back % 4 == 1 ? c.lightAt() : c.edgeAt() : 0);
    }

    /** Slit eyes under a heavy frown, a black parrot's beak, and the dark mouth of the siphon. */
    private static void face(Tex t, Colours c) {
        t.pens("r", "#0D1018", "g", c.edge + "/" + c.edge, "G", c.light + "/" + c.light, "k", c.pupil);
        t.fill("eye_l", p -> INK.at(0.2 + 0.3 * p.tone()));
        t.stamp("eye_l", Face.LEFT, 0, 0, "rrrrr", "rGGGg", "GGkkG", "gGGGr", "rgggr");
        t.stamp("eye_l", Face.FRONT, 0, 0, "rr", "rG", "kG", "rG", "rg");
        t.fill("brow_l", p -> c.skin.at(p.tone() - 0.08 + 0.1 * Pattern.patches(p.x, p.y, p.z, 3, 161)));
        t.fill("head:front", p -> p.fx > 2 && p.fx < 7 && p.fy > 3 ? HORN.at(0.12) : Tex.KEEP);
        t.fill("beak_top,beak_tip,beak_low", p -> HORN.at(p.tone() + 0.12 + (p.up > 0.5 ? 0.2 : 0)));
        t.fill("siphon", p -> c.pale.at(p.tone() - 0.12 + spots(p)));
        t.fill("siphon:front", p -> p.fx == 1 && p.fy == 1 ? INK.at(0) : c.pale.at(0.2));
    }

    /** Pale suckers in two rows below, a bone claw at the end of every arm, and a thread of light down the outside. */
    private static void arms(Tex t, Colours c) {
        t.fill("arm_1_l:bottom,fore_1_l:bottom,hand_1_l:bottom", p -> p.fx != p.fw / 2 && p.fy % 3 != 2 ? c.pale.at(p.fy % 3 == 0 ? 0.95 : 0.6) : c.pale.at(0.1));
        t.fill("hand_1_l:top+left+right", p -> p.back < 3 + 2 * Pattern.hash(p.fx, p.fy, 151) ? INK.at(p.tone() + 0.2) : Tex.KEEP);
        t.fill("tip_1_l", p -> INK.at(p.tone() + 0.2));
        t.fill("claw_1_l", p -> BONE.at(p.tone() + 0.25 - 0.06 * p.back));
        t.fill("arm_1_l:left+right,fore_1_l:left+right", p -> p.fy == 1 && p.back % 4 < 2 ? p.back % 4 == 0 ? c.lightAt() : c.edgeAt() : Tex.KEEP);
        t.light("arm_1_l:left+right,fore_1_l:left+right", p -> p.fy == 1 && p.back % 4 < 2 ? p.back % 4 == 0 ? c.lightAt() : c.edgeAt() : 0);
    }

    /** The tentacles are bare pale muscle. The club has hooks to both sides, and a light in its palm: that is where it hurts. */
    private static void clubs(Tex t, Colours c) {
        t.fill("tent_1_l,tent_2_l", p -> c.pale.at(p.tone() - 0.08 + spots(p)));
        t.fill("club_l", p -> p.up < -0.5 ? c.pale.at(p.fy % 2 == 0 ? 0.8 : 0.35) : c.skin.at(p.tone() + 0.05 + spots(p)));
        t.fill("club_l:top", p -> (p.fx == 1 || p.fx == 2) && p.fy > 1 && p.fy < 6 ? p.fy == 2 || p.fy == 5 ? c.edgeAt() : c.lightAt() : Tex.KEEP);
        t.light("club_l:top", p -> (p.fx == 1 || p.fx == 2) && p.fy > 1 && p.fy < 6 ? p.fy == 2 || p.fy == 5 ? c.edgeAt() : c.lightAt() : 0);
        t.fill("club_tip_l", p -> BONE.at(p.tone() + 0.1));
        // Three hooks to each side, bent backwards.
        t.fill("barbs_l", p -> 0);
        t.pens("a", "#5E5644", "b", "#B8AC8C", "c", "#F2EBD6");
        t.stamp("barbs_l", Face.TOP, 0, 0, "........", "b......b", "cb....bc", ".a....a.", "b......b", "cb....bc", ".a....a.", "bb....bb", ".a....a.");
    }

    /** What its hunters have left in it. Rust, wet wood, and bare iron only where it rubs. */
    private static void trophies(Tex t) {
        t.fill("rare_shaft_1,rare_shaft_2", p -> p.back % 6 == 3 ? WOOD.at(0.05) : WOOD.at(p.tone() + 0.1 * Pattern.bristle(p.fx + p.fy, p.back, 171)));
        t.fill("rare_iron_1,rare_ring,rare_shank,rare_stock,rare_arms,rare_fluke_1", p -> IRON.at(p.tone() + 0.05 + 0.16 * Pattern.patches(p.x, p.y, p.z, 2, 172)));
        // Links with holes between them; the hood shows through.
        t.fill("rare_chain:front+back", p -> 0);
        t.fill("rare_chain:left+right", p -> chain(p, p.fy, p.fx));
        t.fill("rare_chain:top+bottom", p -> chain(p, p.fx, p.fy));
    }

    private static int chain(Tex.Px p, int along, int across) {
        return along % 4 == 3 ? across == 0 ? IRON.at(0.3) : 0 : IRON.at(p.tone() + (along % 4 == 0 ? 0.3 : 0.05));
    }
}
