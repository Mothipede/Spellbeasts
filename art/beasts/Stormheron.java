package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Heron the colour of rain clouds. Blue light sits in the tips of its quills, and fills them down to the neck while it calls.
 * The charge never sits still: beads of light run out along the quills and down the neck, and on a rare one along every burn.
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

    private static final Ramp CHAR = Ramp.of("#0C0E13", "#151920", "#20262F", "#2D3540", "#3D4753");
    private static final Ramp ASH = Ramp.of("#353B42", "#555D65", "#7A848C", "#A0AAB1");
    private static final Ramp BLEACHED = Ramp.of("#7E8186", "#9DA0A4", "#BCBEC0", "#D6D7D6", "#EBEBE8");
    private static final Ramp COPPER = Ramp.of("#3F5A4C", "#5C8A73", "#A0623F", "#C98058");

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
        return look.name().startsWith("rare") ? List.of() : List.of("rod_*", "knob_*", "quill_top", "quill_far_*");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean second = look.base().endsWith("_b"), rare = look.name().startsWith("rare"), calling = look.name().endsWith("calling");
        c = second ? GOLIATH : GREY;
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
        t.fill("rod_*,knob_*", p -> COPPER.at(p.tone() + 0.3 * Pattern.patches(p.x, p.y, p.z, 2.5, 6)));
        if (rare) burn(t, second, calling, frame);
    }

    /**
     * A rare one has been struck by its own bolts more often than anyone can count: its feathers are charred, or in the second
     * skin bleached, with burns that branch like the bolts. Its rods catch the charge when it calls, and then the light runs
     * from them through all the branches. At rest a few beads of it still run.
     */
    private static void burn(Tex t, boolean bleached, boolean calling, int frame) {
        t.fill("torso,rump,breast,wing_arm_l,hand_l,thigh_l,drumstick_l,tail,neck_*", p -> {
            boolean pale = p.box.name.equals("breast") || p.box.name.startsWith("neck") && p.face == Face.FRONT;
            return (bleached ? BLEACHED : pale ? ASH : CHAR).at(p.tone() + 0.06 + 0.2 * Pattern.scales(p.u, p.v, 3, 3));
        });
        t.fringe("plume:left", bleached ? BLEACHED : ASH, true, 0.5);
        String branches = "torso,rump,breast,neck_*,thigh_l,wing_arm_l";
        t.fill(branches, p -> branch(p) == 0 ? Tex.KEEP : bleached ? CHAR.at(branch(p) > 1 ? 0.1 : 0.7) : Ramp.hex(branch(p) > 1 ? "#4C7F9C" : "#2E4C60"));
        t.light(branches, p -> branch(p) == 0 ? 0 : branch(p) == 1 ? calling ? Ramp.hex("#2F7FB0") : 0 : switch (Math.floorMod(along(p) + p.box.name.charAt(0) - 2 * frame, 8)) {
            case 0 -> Ramp.hex("#DDF5FF");
            case 7 -> Ramp.hex("#6FC7F2");
            case 6 -> Ramp.hex("#2F7FB0");
            default -> Ramp.hex(calling ? "#A9E4FF" : "#1D4C6A");
        });
        // The charge climbs the rods, and the knobs crackle: never two of them alike.
        t.light("rod_*", p -> Math.floorMod(p.fy + frame, 4) == 0 ? Ramp.hex("#C4EDFF") : calling && p.fy % 2 == 0 ? Ramp.hex("#4FA6D6") : 0);
        t.light("knob_*", p -> {
            boolean bright = Math.floorMod(p.box.name.charAt(5) + frame, 4) < 2;
            if (calling) return Ramp.hex(bright ? "#DDF5FF" : p.up > 0.5 ? "#8AD6FF" : "#4FA6D6");
            return !bright ? 0 : p.up > 0.5 ? Ramp.hex("#C4EDFF") : p.side() && p.fy == 0 ? Ramp.hex("#4FA6D6") : 0;
        });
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
        t.pens("k", "#161C27", "w", "#F1F6F8", "e", asleep ? "#5A718C" : "#6FC7F2/#8AD6FF", "y", c == GOLIATH ? "#8B8B94" : "#BB8C2C");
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
        t.light("neck_*:front", p -> (p.fx == 0 || p.fx == p.fw - 1) && p.v % 4 < 2 ? Math.floorMod(p.v / 4 - frame, 4) == 0 ? Ramp.hex(calling ? "#DDF5FF" : "#4FA6D6") : calling ? Ramp.hex("#4FA6D6") : 0 : 0);
    }
}
