package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Heron the colour of rain clouds. Blue light sits in the tips of its quills, and fills them down to the neck while it calls. */
public final class Stormheron implements Creature {
    private static final Ramp SLATE = Ramp.of("#2F3D50", "#3D4F66", "#4B5F78", "#5A718C", "#6A829C", "#8199B0");
    private static final Ramp DARK = Ramp.of("#161C27", "#212A39", "#2D394B", "#3B4A5F");
    private static final Ramp PALE = Ramp.of("#8E9DAA", "#B3C1CB", "#D9E4EA", "#F1F6F8");
    private static final Ramp BEAK = Ramp.of("#8A6423", "#BB8C2C", "#E3B23C", "#F3D272");
    private static final Ramp LEG = Ramp.of("#4E4A37", "#6D6748", "#8B8359", "#A89F70");

    private static final Ramp CHAR = Ramp.of("#0C0E13", "#151920", "#20262F", "#2D3540", "#3D4753");
    private static final Ramp ASH = Ramp.of("#353B42", "#555D65", "#7A848C", "#A0AAB1");
    private static final Ramp COPPER = Ramp.of("#3F5A4C", "#5C8A73", "#A0623F", "#C98058");

    @Override public String id() { return "stormheron"; }

    @Override public List<Look> looks() {
        return List.of(new Look("stormheron", "stormheron", "stormheron_glow", 1), new Look("calling", "stormheron", "stormheron_calling_glow", 1),
            new Look("asleep", "stormheron_asleep", "stormheron_asleep_glow", 1), new Look("rare", "stormheron_rare", "stormheron_rare_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        return look.name().equals("rare") ? List.of() : List.of("rod_*", "knob_*", "quill_top", "quill_far_*");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("*", p -> p.box.plane() ? 0 : SLATE.at(p.tone() + 0.18 * Pattern.scales(p.u, p.v, 3, 3)));
        // Pale below and in front.
        t.fill("torso,breast,rump", p -> p.face == Face.BOTTOM || p.side() && p.fy >= p.fh - (p.box.name.equals("breast") ? 6 : 2) - (p.fx % 3 == 1 ? 1 : 0)
            ? PALE.at(p.tone() + 0.12 + 0.2 * Pattern.scales(p.u, p.v, 2, 3)) : Tex.KEEP);
        t.fill("breast:front", p -> p.fx % 3 == 1 && Pattern.hash(p.fx, p.fy / 2, 4) > 0.35 ? SLATE.at(0.55) : Tex.KEEP);
        t.fringe("plume:left", PALE, true, 0.75);
        wings(t);
        boolean asleep = look.name().equals("asleep");
        neckAndHead(t, asleep);
        legs(t);
        boolean rare = look.name().equals("rare");
        crest(t, rare || look.name().equals("calling"), asleep);
        t.fill("rod_*,knob_*", p -> COPPER.at(p.tone() + 0.3 * Pattern.patches(p.x, p.y, p.z, 2.5, 6)));
        if (rare) burn(t);
    }

    /**
     * A rare one has been struck by its own bolts more often than anyone can count: its feathers are charred, and the light
     * runs in branches under them.
     */
    private static void burn(Tex t) {
        t.fill("torso,rump,breast,wing_arm_l,hand_l,thigh_l,drumstick_l,tail,neck_*", p -> {
            boolean pale = p.box.name.equals("breast") || p.box.name.startsWith("neck") && p.face == Face.FRONT;
            return (pale ? ASH : CHAR).at(p.tone() + 0.06 + 0.2 * Pattern.scales(p.u, p.v, 3, 3));
        });
        t.fringe("plume:left", ASH, true, 0.5);
        t.fill("torso,rump,breast,neck_*,thigh_l,wing_arm_l", p -> branch(p) > 0 ? Ramp.hex(branch(p) > 1 ? "#D6F3FF" : "#6FC7F2") : Tex.KEEP);
        t.light("torso,rump,breast,neck_*,thigh_l,wing_arm_l", p -> branch(p) > 0 ? Ramp.hex(branch(p) > 1 ? "#A9E4FF" : "#2F7FB0") : 0);
        t.light("knob_*", p -> p.up > 0.5 && p.fx == 1 && p.fy == 1 ? Ramp.hex("#8AD6FF") : 0);
    }

    /** Whether a branch of light runs here: 2 on a stem, 1 on a twig, 0 beside them. Stems zigzag down, twigs leave them to one side. */
    private static int branch(Tex.Px p) {
        int across = p.side() ? p.back + p.fx * (p.face == Face.FRONT ? 1 : 0) : p.fx, along = p.side() ? p.fy : p.back;
        int bend = Math.abs(Math.floorMod(along, 6) - 3) - 1;
        int from = Math.floorMod(across - bend + (int) p.box.name.charAt(0), 7);
        return from == 0 ? 2 : from == 1 + Math.floorMod(along, 3) && Pattern.hash(across, along, 12) > 0.45 ? 1 : 0;
    }

    /** Slate shoulders over black flight feathers, with a pale line between them. */
    private static void wings(Tex t) {
        t.fill("wing_arm_l:top+bottom,hand_l:top+bottom", p -> p.back == p.fh - 1 && p.fx % 3 != 2 ? PALE.at(0.35) : SLATE.at(0.58 + 0.22 * Pattern.scales(p.fx, p.back, 3, 2)));
        t.fill("wing_feathers_l:left+right+top+bottom", p -> feather(p.fx, p.back, 5.2));
        t.fill("primaries_l:top+bottom", p -> p.back > 3 + p.fx * 0.5 || p.fx + p.back * 0.6 > p.fw + 1 ? 0 : feather(p.fx + p.back / 2, p.back, 7.6));
        t.fill("tail:top+bottom", p -> p.back > p.fh - 2 && p.fx % 2 == 1 ? DARK.at(0.1) : p.back > p.fh - 3 ? DARK.at(0.5) : SLATE.at(p.fx % 2 == 1 ? 0.3 : 0.6));
    }

    /** One pixel of a row of dark feathers three wide: a shaft, a vane and a gap that deepens at the end. */
    private static int feather(int across, int along, double length) {
        int x = Math.floorMod(across, 3);
        return along > length - (x == 2 ? 1 : 0) ? 0 : DARK.at((x == 0 ? 0.85 : x == 1 ? 0.55 : 0.05) - 0.04 * along);
    }

    /** Pale throat with two rows of dark dashes, a black stripe through the eye, a dagger of a beak. Asleep, a pale lid covers the eye. */
    private static void neckAndHead(Tex t, boolean asleep) {
        t.fill("neck_*", p -> {
            if (p.face == Face.FRONT) return (p.fx == 0 || p.fx == p.fw - 1) && p.v % 4 < 2 ? DARK.at(0.5) : PALE.at(0.62 + (p.fx == 1 ? 0.15 : 0));
            if ((p.face == Face.LEFT || p.face == Face.RIGHT) && p.back == 0) return PALE.at(0.4);
            return SLATE.at(p.tone() + 0.12 + 0.18 * Pattern.scales(p.u, p.v, 2, 3));
        });
        t.fill("skull", p -> p.up < -0.5 || p.side() && p.fy >= 2 ? PALE.at(p.tone() + 0.25) : PALE.at(p.tone() + 0.35));
        t.fill("cap", p -> DARK.at(p.tone()));
        t.pens("k", "#161C27", "w", "#F1F6F8", "e", asleep ? "#5A718C" : "#6FC7F2/#8AD6FF", "y", "#BB8C2C");
        t.flanks("skull", 0, 0, "kkkkkk", "ekkkkk", "yww.kk");
        t.stamp("skull", Face.FRONT, 0, 0, "kkkk", "e..e", "y..y");
        t.fill("beak,beak_base", p -> BEAK.at(p.z < -17 ? 0.1 : p.tone() + 0.42 - (p.side() && p.fy == p.fh - 1 ? 0.15 : 0)));
        t.fill("jaw", p -> BEAK.at(p.z < -16 ? 0.1 : p.tone() + 0.15));
    }

    private static void legs(Tex t) {
        t.fill("thigh_l,drumstick_l", p -> SLATE.at(p.tone() + 0.1 + 0.2 * Pattern.scales(p.u, p.v, 2, 3)));
        t.fill("knee_l,shin_l,toe_*,spur_l", p -> LEG.at(p.tone() + (p.box.name.equals("shin_l") && p.fy % 3 == 0 ? -0.25 : 0.05)));
    }

    /** Black quills with a blue tip; while calling they glow over their whole length and so do the dashes on the neck. Asleep, only the last bit of each tip is lit, and dimly. */
    private static void crest(Tex t, boolean calling, boolean asleep) {
        t.fill("quill*", p -> p.z > 0 ? Ramp.hex(asleep ? "#2F5F80" : p.z > 1 ? "#6FC7F2" : "#3F86B4") : DARK.at(0.3));
        if (asleep) {
            t.light("quill*", p -> p.z > 1 ? Ramp.hex("#1F4C69") : 0);
            return;
        }
        t.light("quill*", p -> p.z > 1 ? Ramp.hex("#6FC7F2") : p.z > 0 ? Ramp.hex("#2C6E98") : calling ? Ramp.hex("#5BB4E2") : 0);
        if (calling) t.light("neck_*:front", p -> (p.fx == 0 || p.fx == p.fw - 1) && p.v % 4 < 2 ? Ramp.hex("#4FA6D6") : 0);
    }
}
