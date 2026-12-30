package beasts;

import java.util.List;
import java.util.stream.Stream;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Rare;
import kit.Tex;

/**
 * The Inkhook: slate blue like deep water, bone hooks, and the lights of a deep sea squid in lines along its arms and hood. At
 * rest they are out. They light up on whatever it is about to strike with. The rare one has gone black with its own ink, and its
 * lights are those of a glow squid. The second skin is the red of a Humboldt squid, and its rare one a giant gone pale with age.
 */
public final class Squid implements Creature {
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

    private static final Colours SLATE = new Colours(Ramp.blend(7, "#101C30", "#23395A", "#476488"), Ramp.blend(5, "#3A4E68", "#64798F", "#94A5B2"), "#D6F04A", "#6F8A24", "#0B0D12");
    private static final Colours RED = new Colours(Ramp.blend(7, "#0E2226", "#20434A", "#457078"), Ramp.blend(5, "#36545A", "#5E7F84", "#8FA9AA"), "#D6F04A", "#6F8A24", "#0B0D12");
    private static final Colours BLACK = new Colours(Ramp.blend(7, "#06070B", "#10121A", "#262A38"), Ramp.blend(5, "#141722", "#262B3A", "#3E4558"), "#E2FF52", "#8FB02A", "#0B0D12");
    private static final Colours PALE = new Colours(Ramp.blend(7, "#120407", "#2C0B11", "#551A24"), Ramp.blend(5, "#2A0C12", "#4C1A22", "#76323A"), "#E2FF52", "#8FB02A", "#0B0D12");

    /** What lights up in which attacks; see {@code SquidRenderer}. */
    private static final List<String> FLARES = List.of("", "_club", "_arms", "_hood");

    @Override public String id() { return "squid"; }

    /** The whole hood: a head alone would be a box with eyes. */
    @Override public String head() { return "body"; }

    @Override public double[] headTurn() { return new double[] {-40, 8}; }

    @Override public List<Look> looks() {
        return Stream.of("squid", "squid_b", "squid_rare", "squid_rare_b")
            .flatMap(skin -> FLARES.stream().map(flare -> new Look(skin + flare, skin, skin + flare + "_glow", 1))).toList();
    }

    @Override public List<String> hidden(Look look) { return look.base().contains("rare") ? List.of() : List.of("anchor_*", "spine_*", "fin_wing_*", "fin_hook_*"); }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.base().contains("rare"), second = look.base().endsWith("_b");
        Colours c = rare ? second ? PALE : BLACK : second ? RED : SLATE;
        String flare = look.name().substring(look.base().length());
        t.fill("*", p -> c.skin.at(p.tone() + 0.02 + 0.1 * Pattern.patches(p.x, p.y, p.z, 3.5, 121) + spots(p)));
        // Pale underneath, with a soft ragged border.
        t.fill("mantle_*,collar,head", p -> p.up < -0.5 || p.side() && p.face != Face.BACK && p.fy > p.fh - 2 - 2 * Pattern.hash(p.fx / 2, 3, 128)
            ? c.pale.at((p.up < -0.5 ? 0.55 : 0.34 + p.tone()) + 0.12 * Pattern.patches(p.x, p.y, p.z, 3, 122)) : Tex.KEEP);
        hood(t, c, rare, rare || flare.equals("_hood"));
        face(t, c);
        arms(t, c, rare || flare.equals("_arms"));
        clubs(t, c, rare || flare.equals("_club"));
        anchor(t);
        t.fill("spine_*,fin_hook_l", p -> BONE.at(p.tone() + 0.2 + (p.side() && p.fy < 2 ? 0.2 : 0)));
        t.fill("fin_wing_l", p -> p.fx == p.fw - 1 || p.fy % 4 == 1 ? c.skin.at(0.12) : c.skin.at(p.tone() + 0.05));
        if (rare) {
            // Light runs along the edge of its fins and up the spines.
            t.fill("fin_wing_l:top", p -> p.fx == p.fw - 2 || p.fy == p.fh - 1 ? c.lightAt() : p.fy % 4 == 3 ? c.edgeAt() : Tex.KEEP);
            t.light("fin_wing_l:top", p -> p.fx == p.fw - 2 || p.fy == p.fh - 1 ? c.lightAt() : p.fy % 4 == 3 ? c.edgeAt() : 0);
            t.light("spine_*", p -> p.side() && p.fy > 4 ? c.edgeAt() : 0);
        }
    }

    /** Colour cells: small clusters two pixels wide, thicker towards the top. */
    private static double spots(Tex.Px p) {
        return Pattern.hash(p.u / 2, p.v / 2, 131) < (p.up > 0.5 ? 0.3 : 0.16) ? -0.06 : Pattern.hash(p.u / 3, p.v / 2, 132) < 0.05 ? 0.07 : 0;
    }

    /** Dark bars across the back, old scars, and ink that has run down from the tip. */
    private static void hood(Tex t, Colours c, boolean isRare, boolean lit) {
        t.fill("mantle_1:top+left+right,mantle_2:top+left+right,mantle_3:top+left+right", p -> {
            int along = p.back + (p.side() ? p.fy / 3 : Math.abs(p.fx - p.fw / 2) / 2);
            return along % 5 == 1 && !(p.side() && p.fy > p.fh / 2 + Pattern.hash(along / 5, 7, 133) * 3) ? c.skin.at(p.tone() - 0.12) : Tex.KEEP;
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
        t.fill(flanks, p -> p.fy == 5 && p.back % 4 != 3 ? p.back % 4 == 1 ? c.edgeAt() : c.skin.at(0.75) : Tex.KEEP);
        if (lit) t.light(flanks, p -> p.fy == 5 && p.back % 4 != 3 ? p.back % 4 == 1 ? c.lightAt() : c.edgeAt() : 0);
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
    private static void arms(Tex t, Colours c, boolean lit) {
        t.fill("arm_1_l:bottom,fore_1_l:bottom,hand_1_l:bottom", p -> p.fx != p.fw / 2 && p.fy % 3 != 2 ? c.pale.at(p.fy % 3 == 0 ? 0.95 : 0.6) : c.pale.at(0.1));
        t.fill("hand_1_l:top+left+right", p -> p.back < 3 + 2 * Pattern.hash(p.fx, p.fy, 151) ? INK.at(p.tone() + 0.2) : Tex.KEEP);
        t.fill("tip_1_l", p -> INK.at(p.tone() + 0.2));
        t.fill("claw_1_l", p -> BONE.at(p.tone() + 0.25 - 0.06 * p.back));
        t.fill("arm_1_l:left+right,fore_1_l:left+right", p -> p.fy == 1 && p.back % 4 < 2 ? p.back % 4 == 0 ? c.edgeAt() : c.skin.at(0.75) : Tex.KEEP);
        if (lit) t.light("arm_1_l:left+right,fore_1_l:left+right", p -> p.fy == 1 && p.back % 4 < 2 ? p.back % 4 == 0 ? c.lightAt() : c.edgeAt() : 0);
    }

    /** The tentacles are bare pale muscle. The club has hooks to both sides, and a light in its palm: that is where it hurts. */
    private static void clubs(Tex t, Colours c, boolean lit) {
        t.fill("tent_1_l,tent_2_l", p -> c.pale.at(p.tone() - 0.08 + spots(p)));
        t.fill("club_l", p -> p.up < -0.5 ? c.pale.at(p.fy % 2 == 0 ? 0.8 : 0.35) : c.skin.at(p.tone() + 0.05 + spots(p)));
        t.fill("club_l:top", p -> (p.fx == 1 || p.fx == 2) && p.fy > 1 && p.fy < 6 ? p.fy == 2 || p.fy == 5 ? c.edgeAt() : c.lightAt() : Tex.KEEP);
        t.light("club_l:top", p -> (p.fx == 1 || p.fx == 2) && p.fy > 1 && p.fy < 6 ? !lit && (p.fy == 2 || p.fy == 5) ? 0 : lit && p.fy > 2 && p.fy < 5 ? c.lightAt() : c.edgeAt() : 0);
        t.fill("club_tip_l", p -> BONE.at(p.tone() + 0.1));
        // Three hooks to each side, bent backwards.
        t.fill("barbs_l", p -> 0);
        t.pens("a", "#5E5644", "b", "#B8AC8C", "c", "#F2EBD6");
        t.stamp("barbs_l", Face.TOP, 0, 0, "........", "b......b", "cb....bc", ".a....a.", "b......b", "cb....bc", ".a....a.", "bb....bb", ".a....a.");
    }

    /** A ship's anchor: rust, and bare iron on the flukes, where it strikes. The stock is wood. */
    private static void anchor(Tex t) {
        t.fill("anchor_*", p -> IRON.at(p.tone() + 0.05 + 0.16 * Pattern.patches(p.x, p.y, p.z, 2, 172)));
        t.fill("anchor_stock", p -> WOOD.at(p.tone() + 0.1));
        t.fill("anchor_fluke_1", p -> IRON.at(p.back < 2 ? 0.95 : 0.4 + p.tone()));
        t.fill("anchor_ring", p -> p.up != 0 && p.fx > 0 && p.fx < 3 && p.fy > 0 && p.fy < 3 ? 0 : IRON.at(p.tone() + 0.1));
    }
}
