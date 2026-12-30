package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Heron the colour of rain clouds. Blue light sits in the tips of its quills, and fills them down to the neck while it calls.
 * The charge never sits still: a bead of light runs out along the quills. A rare one has a whole comb of them, as Long Thunder has.
 * The second skin has the chestnut neck of a goliath heron.
 */
public final class Stormheron implements Creature {
    /** The colours of one skin: feathers, flight feathers, neck, throat and belly, beak and legs. */
    private record Colours(Ramp slate, Ramp dark, Ramp neck, Ramp pale, Ramp beak, Ramp leg) { }

    private static final Ramp DARK = Ramp.of("#161C27", "#212A39", "#2D394B", "#3B4A5F");
    private static final Ramp SLATE = Ramp.of("#2F3D50", "#3D4F66", "#4B5F78", "#5A718C", "#6A829C", "#8199B0");
    private static final Colours GREY = new Colours(SLATE, DARK, SLATE,
        Ramp.of("#8E9DAA", "#B3C1CB", "#D9E4EA", "#F1F6F8"), Ramp.of("#8A6423", "#BB8C2C", "#E3B23C", "#F3D272"), Ramp.of("#4E4A37", "#6D6748", "#8B8359", "#A89F70"));
    private static final Colours GOLIATH = new Colours(Ramp.of("#2C3340", "#3A4352", "#4A5464", "#5B6677", "#6E798A", "#858F9E"), DARK,
        Ramp.of("#4A2114", "#66301C", "#824127", "#9C5535", "#B46B47"), Ramp.of("#A08C7C", "#C4B3A2", "#E2D7C8", "#F5EFE4"),
        Ramp.of("#33323A", "#4B4B55", "#686872", "#8B8B94"), Ramp.of("#26262C", "#37373F", "#4A4A54", "#5F5F6A"));

    private static final Ramp STORM_DARK = Ramp.of("#10141D", "#19202D", "#232C3D", "#2E3A4F");
    private static final Ramp SPARK = Ramp.of("#1F4E6E", "#2F7BA8", "#6FC7F2", "#B4E6FF", "#F2FCFF");
    /** The rare ones: the storm colours of Long Thunder, and a night-black one. */
    private static final Colours STORM = new Colours(Ramp.of("#1F2837", "#2E3A4F", "#3A495F", "#465872", "#587089", "#6B82A0"), STORM_DARK, Ramp.of("#1F2837", "#2E3A4F", "#3A495F", "#465872", "#587089"),
        Ramp.of("#71808F", "#94A5B3", "#B0C1CD", "#C9D8E2", "#E6EFF4"), Ramp.of("#6E5020", "#A67B28", "#D9A62E", "#EFCB69"), Ramp.of("#2F2E2A", "#45433A", "#5E5B4C", "#7B7761"));
    private static final Colours NIGHT = new Colours(Ramp.blend(6, "#07080B", "#14171D", "#2B313B"), Ramp.blend(4, "#050608", "#1B1F27"), Ramp.blend(6, "#07080B", "#14171D", "#2B313B"),
        Ramp.blend(5, "#1B1F27", "#343B47", "#566070"), Ramp.of("#26262C", "#3A3A42", "#50505A", "#6A6A75"), Ramp.of("#17171B", "#26262C", "#34343C", "#45454E"));

    /** Set at the start of each painting. */
    private Colours c;

    @Override public String id() { return "stormheron"; }

    @Override public List<Look> looks() {
        return List.of(new Look("stormheron", "stormheron", "stormheron_glow", 4), new Look("calling", "stormheron", "stormheron_calling_glow", 4),
            new Look("asleep", "stormheron_asleep", "stormheron_asleep_glow", 1),
            new Look("b", "stormheron_b", "stormheron_b_glow", 4), new Look("b calling", "stormheron_b", "stormheron_b_calling_glow", 4),
            new Look("rare", "stormheron_rare", "stormheron_rare_glow", 4), new Look("rare calling", "stormheron_rare", "stormheron_rare_calling_glow", 4),
            new Look("rare b", "stormheron_rare_b", "stormheron_rare_b_glow", 4), new Look("rare b calling", "stormheron_rare_b", "stormheron_rare_b_calling_glow", 4));
    }

    @Override public List<String> hidden(Look look) {
        return look.name().startsWith("rare") ? List.of() : List.of("comb_*", "mane");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean second = look.base().endsWith("_b"), rare = look.name().startsWith("rare"), calling = look.name().endsWith("calling");
        c = rare ? second ? NIGHT : STORM : second ? GOLIATH : GREY;
        t.fill("*", p -> p.box.plane() ? 0 : c.slate.at(p.tone() + 0.18 * Pattern.scales(p.u, p.v, 3, 3)));
        // Pale below and in front.
        t.fill("torso,breast,rump", p -> p.face == Face.BOTTOM || p.side() && p.fy >= p.fh - (p.box.name.equals("breast") ? 6 : 2) - (p.fx % 3 == 1 ? 1 : 0)
            ? c.pale.at(p.tone() + 0.12 + 0.2 * Pattern.scales(p.u, p.v, 2, 3)) : Tex.KEEP);
        t.fill("breast:front", p -> p.fx % 3 == 1 && Pattern.hash(p.fx, p.fy / 2, 4) > 0.35 ? c.neck.at(0.55) : Tex.KEEP);
        t.fringe("plume:left", c.pale, true, 0.75);
        wings(t);
        boolean asleep = look.name().equals("asleep");
        neckAndHead(t, asleep);
        legs(t);
        crest(t, calling, asleep, frame);
        if (rare) comb(t, calling, frame);
        t.fringe("mane:left", c.neck, true, 0.6);
    }

    /**
     * The comb of a rare one is Long Thunder's: at rest the tips glow and sparks climb the quills, each in its own time. While it
     * calls every quill is lit and crackles, and the light runs down its back and wings.
     */
    private static void comb(Tex t, boolean calling, int frame) {
        t.fill("comb_*", p -> p.back > p.box.d - 3 ? SPARK.at(p.back > p.box.d - 2 ? 0.6 : 0.3) : STORM_DARK.at(p.back % 4 == 3 ? 0.2 : 0.55));
        t.light("comb_*", p -> {
            int number = Integer.parseInt(p.box.name.substring(5)), length = p.box.d;
            boolean hot = Pattern.hash(p.back / 2, number, 50 + frame) > 0.72;
            if (calling) return SPARK.at(hot ? 1 : 0.4 + 0.25 * p.back / length);
            if (p.back > length - 3) return SPARK.at(Pattern.hash(number, frame, 51) > 0.7 ? 1 : 0.5);
            return Math.floorMod(number * 3 + frame, 4) < 2 && p.back / 2 == Math.floorMod(number + 2 * frame, 4) + 1 ? SPARK.at(0.8) : 0;
        });
        if (calling) t.light("torso,rump,wing_arm_l", p -> branch(p) < 2 ? 0 : SPARK.at(Math.floorMod(along(p) + p.box.name.charAt(0) - 2 * frame, 8) < 2 ? 0.9 : 0.35));
    }

    private static int along(Tex.Px p) { return p.side() ? p.fy : p.back; }

    /** Whether a branch of light runs here: 2 on a stem, 1 on a twig, 0 beside them. Stems zigzag down, twigs leave them to one side. */
    private static int branch(Tex.Px p) {
        int across = p.side() ? p.back + p.fx * (p.face == Face.FRONT ? 1 : 0) : p.fx, along = along(p);
        int bend = Math.abs(Math.floorMod(along, 6) - 3) - 1;
        int from = Math.floorMod(across - bend + (int) p.box.name.charAt(0), 7);
        return from == 0 ? 2 : from == 1 + Math.floorMod(along, 3) && Pattern.hash(across, along, 12) > 0.45 ? 1 : 0;
    }

    /** Slate shoulders over black flight feathers, with a pale line between them. */
    private void wings(Tex t) {
        t.fill("wing_arm_l:top+bottom,hand_l:top+bottom", p -> p.back == p.fh - 1 && p.fx % 3 != 2 ? c.pale.at(0.35) : c.slate.at(0.58 + 0.22 * Pattern.scales(p.fx, p.back, 3, 2)));
        t.fill("wing_feathers_l:left+right+top+bottom", p -> feather(p.fx, p.back, 5.2));
        t.fill("primaries_l:top+bottom", p -> p.back > 3 + p.fx * 0.5 || p.fx + p.back * 0.6 > p.fw + 1 ? 0 : feather(p.fx + p.back / 2, p.back, 7.6));
        t.fill("tail:top+bottom", p -> p.back > p.fh - 2 && p.fx % 2 == 1 ? c.dark.at(0.1) : p.back > p.fh - 3 ? c.dark.at(0.5) : c.slate.at(p.fx % 2 == 1 ? 0.3 : 0.6));
    }

    /** One pixel of a row of dark feathers three wide: a shaft, a vane and a gap that deepens at the end. */
    private int feather(int across, int along, double length) {
        int x = Math.floorMod(across, 3);
        return along > length - (x == 2 ? 1 : 0) ? 0 : c.dark.at((x == 0 ? 0.85 : x == 1 ? 0.55 : 0.05) - 0.04 * along);
    }

    /** Pale throat with two rows of dark dashes, a black stripe through the eye, a dagger of a beak. Asleep, a pale lid covers the eye. */
    private void neckAndHead(Tex t, boolean asleep) {
        t.fill("neck_*", p -> {
            if (p.face == Face.FRONT) return (p.fx == 0 || p.fx == p.fw - 1) && p.v % 4 < 2 ? c.dark.at(0.5) : c.pale.at(0.62 + (p.fx == 1 ? 0.15 : 0));
            if ((p.face == Face.LEFT || p.face == Face.RIGHT) && p.back == 0) return c.pale.at(0.4);
            return c.neck.at(p.tone() + 0.12 + 0.18 * Pattern.scales(p.u, p.v, 2, 3));
        });
        t.fill("skull", p -> p.up < -0.5 || p.side() && p.fy >= 2 ? c.pale.at(p.tone() + 0.25) : c.pale.at(p.tone() + 0.35));
        t.fill("cap", p -> c.dark.at(p.tone()));
        t.pens("k", "#161C27", "w", "#F1F6F8", "e", asleep ? "#5A718C" : "#6FC7F2/#8AD6FF", "y", c == GOLIATH || c == NIGHT ? "#8B8B94" : "#BB8C2C");
        t.flanks("skull", 0, 0, "kkkkkk", "ekkkkk", "yww.kk");
        t.stamp("skull", Face.FRONT, 0, 0, "kkkk", "e..e", "y..y");
        t.fill("beak,beak_base", p -> c.beak.at(p.z < -17 ? 0.1 : p.tone() + 0.42 - (p.side() && p.fy == p.fh - 1 ? 0.15 : 0)));
        t.fill("jaw", p -> c.beak.at(p.z < -16 ? 0.1 : p.tone() + 0.15));
    }

    private void legs(Tex t) {
        t.fill("thigh_l,drumstick_l", p -> c.slate.at(p.tone() + 0.1 + 0.2 * Pattern.scales(p.u, p.v, 2, 3)));
        t.fill("knee_l,shin_l,toe_*,spur_l", p -> c.leg.at(p.tone() + (p.box.name.equals("shin_l") && p.fy % 3 == 0 ? -0.25 : 0.05)));
    }

    /** Black quills with a blue tip; while calling they glow over their whole length and so do the dashes on the neck. Asleep, only the last bit of each tip is lit, and dimly. */
    private void crest(Tex t, boolean calling, boolean asleep, int frame) {
        t.fill("quill*", p -> p.z > 0 ? Ramp.hex(asleep ? "#2F5F80" : p.z > 1 ? "#6FC7F2" : "#3F86B4") : c.dark.at(0.3));
        if (asleep) {
            t.light("quill*", p -> p.z > 1 ? Ramp.hex("#1F4C69") : 0);
            return;
        }
        t.light("quill*", p -> Math.floorMod((int) Math.floor(p.z) - frame, 4) == 0 ? Ramp.hex("#DDF5FF") : p.z > 1 ? Ramp.hex("#6FC7F2") : p.z > 0 ? Ramp.hex("#2C6E98") : calling ? Ramp.hex("#5BB4E2") : 0);
        t.light("neck_*:front", p -> (p.fx == 0 || p.fx == p.fw - 1) && p.v % 4 < 2 ? Math.floorMod(p.v / 4 - frame, 4) == 0 ? calling ? Ramp.hex("#DDF5FF") : 0 : calling ? Ramp.hex("#4FA6D6") : 0 : 0);
    }
}
