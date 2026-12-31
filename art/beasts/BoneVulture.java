package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * A bearded vulture: slate-black wings, a breast dyed rust red by the dust it bathes in, a white head with a black mask and
 * beard, and red rings round its eyes. The second skin is black with a pale gold breast.
 */
public final class BoneVulture implements Creature {
    /** The colours of one skin: wings and back, the pale shafts on them, breast and legs, and the head. */
    private record Skin(Ramp black, Ramp shaft, Ramp breast, Ramp head) { }

    private static final Ramp HORN = Ramp.of("#1C1819", "#322C2C", "#514848", "#7A6E69");
    private static final Ramp BONE = Ramp.of("#8A7A62", "#B8A88B", "#DCCFB3", "#F4ECD8");
    private static final String RED = "#F0281E";
    private static final Skin RUST = new Skin(Ramp.blend(5, "#121011", "#221E20", "#3D3638"), Ramp.blend(3, "#4A4242", "#7D726D"),
        Ramp.blend(5, "#4E140F", "#8E2A1C", "#C95A34"), Ramp.blend(5, "#8E8376", "#CFC5B5", "#F6F0E4"));
    private static final Skin GOLD = new Skin(Ramp.blend(5, "#0B090A", "#171314", "#2C2627"), Ramp.blend(3, "#5C3F1A", "#9A7028"),
        Ramp.blend(5, "#7A5A22", "#B98F3E", "#E8CB7C"), Ramp.blend(5, "#2A2223", "#453A39", "#6A5B57"));

    @Override public String id() { return "bone_vulture"; }

    @Override public List<Look> looks() {
        return List.of(new Look("usual", "bone_vulture", "bone_vulture_glow", 1), new Look("b", "bone_vulture_b", "bone_vulture_b_glow", 1));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        Skin skin = look.name().equals("b") ? GOLD : RUST;
        plumage(t, skin);
        wings(t, skin);
        head(t, skin);
        t.fill("shin_l,toe_*,spur_l", p -> HORN.at(p.tone() + (p.side() && p.fy % 2 == 0 ? 0.12 : -0.05)));
        t.fill("talon_*", p -> HORN.at(0.3 + 0.3 * (p.side() ? p.fy : 0) + (p.up > 0.5 ? 0.15 : 0)));
        bone(t);
    }

    /** The bone in its claws, and the one it has let fall: old, with a few dark cracks. */
    static void bone(Tex t) {
        t.fill("bone_*", p -> BONE.at(p.tone() + 0.1 - (p.box.name.equals("bone_shaft") && Pattern.hash(p.fx / 2, p.fy, 4) > 0.8 ? 0.3 : 0)));
    }

    private static void plumage(Tex t, Skin skin) {
        t.fill("torso,rump", p -> {
            boolean belly = p.face == Face.BOTTOM || p.face == Face.FRONT || p.side() && p.down > p.fh / 2 + (p.fx % 3 == 1 ? 1 : 0);
            return belly ? skin.breast.at(p.tone() + 0.2 + 0.24 * Pattern.scales(p.u, p.v, 3, 3)) : skin.black.at(p.tone() + 0.05 + 0.16 * Pattern.scales(p.u, p.v, 3, 3));
        });
        t.fill("breast,thigh_l", p -> skin.breast.at(p.tone() + 0.16 + 0.24 * Pattern.scales(p.u, p.v, 3, 3)));
        // The ruff goes from white at the throat to rust at the shoulders.
        t.fill("ruff", p -> Pattern.hash(p.fx, 2, 8) * 3 + p.down > 4 ? skin.breast.at(p.tone() + 0.3) : skin.head.at(p.tone() + 0.12 + 0.2 * Pattern.scales(p.u, p.v, 3, 2)));
        t.fringe("ruff_front:left", skin.breast, true, 0.8);
        t.fringe("vent:left", skin.breast, true, 0.6);
    }

    /** Long dark feathers, each with a pale shaft, and fingers that stand apart at the end of the wing. */
    private static void wings(Tex t, Skin skin) {
        t.fill("wing_arm_l,hand_l", p -> skin.black.at(p.tone() + 0.1 + 0.22 * Pattern.scales(p.fx, p.fy, 3, 2)));
        t.fill("wing_cover_l", p -> p.fx % 3 == 1 && p.fy % 3 == 0 ? skin.shaft.at(0.6) : skin.black.at(p.tone() + 0.16));
        t.fill("wing_feathers_l:top", p -> feather(skin, p.fx, p.back, 6.4 + 2.4 * p.fx / p.fw));
        t.fill("primaries_l:top", p -> {
            if (p.back > Math.min(8, 6 + p.fx * 0.3) || p.fx > p.fw - 2 && p.back > 2) return 0;
            // The outer half comes apart into fingers.
            if (p.fx > 8 && p.back > 1 && Math.floorMod(p.back, 3) == 2) return 0;
            return p.fx > 8 ? Math.floorMod(p.back, 3) == 0 ? skin.shaft.at(0.4) : skin.black.at(0.4) : feather(skin, p.fx + p.back / 2, p.back, 9);
        });
        t.fill("tail_mid,tail_l", p -> {
            boolean flat = p.face == Face.TOP || p.face == Face.BOTTOM, shaft = flat && p.fx == p.fw / 2;
            // Wedge-shaped, as only this vulture's tail is.
            if (p.box.name.equals("tail_mid") && flat && p.back > p.fh - 4 && (p.fx == 0 || p.fx == p.fw - 1)) return 0;
            return shaft ? skin.shaft.at(0.5) : skin.black.at(flat ? 0.55 - 0.02 * p.back : 0.2);
        });
    }

    private static int feather(Skin skin, int across, int along, double length) {
        int x = Math.floorMod(across, 3);
        if (along > length - (x == 2 ? 1.2 : 0)) return 0;
        return x == 2 ? skin.black.step(0) : x == 0 && along % 4 < 3 ? skin.shaft.at(0.3) : skin.black.at(0.7 - 0.05 * along);
    }

    /** A black mask that runs through the eye into the beard, and a red ring round a pale eye. */
    private static void head(Tex t, Skin skin) {
        t.fill("neck,skull,crest", p -> skin.head.at(p.tone() + 0.18 + 0.18 * Pattern.scales(p.u, p.v, 3, 2)));
        t.pens("k", "#0C090A", "r", RED + "/" + RED, "w", "#FFE9C0/#FFE9C0");
        t.flanks("skull", 0, 0, ".kkk", "krrk", "krwk", ".kkk", "kk");
        t.stamp("skull", Face.FRONT, 0, 0, "......", "k.kk.k", "k.kk.k", "kkkkkk", "kkkkkk");
        t.fill("beak,jaw", p -> HORN.at(p.tone() + 0.25));
        t.fill("hook", p -> HORN.at(p.side() ? 0.9 - 0.2 * p.down : 0.8));
        t.fill("beard_front:front", p -> p.fy > 2 && p.fx != 1 || p.fy > 4 ? 0 : Ramp.hex("#0C090A"));
        t.fill("beard_side:left", p -> p.fy > 4 - p.back ? 0 : Ramp.hex(p.back == 1 ? "#241D1E" : "#0C090A"));
    }
}
