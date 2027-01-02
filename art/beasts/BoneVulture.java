package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** Black feathers, a raw red neck, and a head picked clean to the bone. */
public final class BoneVulture implements Creature {
    private record Skin(Ramp feather, Ramp down, Ramp flesh, Ramp bone, Ramp horn, String eye) { }
    private static final Skin USUAL = new Skin(Ramp.blend(6, "#0E0B0D", "#241D21", "#463A40"), Ramp.blend(5, "#6E6058", "#A89A8C", "#D9CDBC"),
        Ramp.blend(5, "#4A1014", "#8E2624", "#C4574A"), Ramp.blend(5, "#857560", "#C4B699", "#F0E6CE"), Ramp.blend(4, "#17120F", "#3A302C", "#6A5C54"), "#FF4A38");
    private static final Skin SECOND = new Skin(Ramp.blend(6, "#4A3A30", "#806A58", "#BBA48C"), Ramp.blend(5, "#1A1416", "#352A2E", "#5A4950"),
        Ramp.blend(5, "#2A2024", "#54424A", "#84707A"), Ramp.blend(5, "#857560", "#C4B699", "#F0E6CE"), Ramp.blend(4, "#17120F", "#3A302C", "#6A5C54"), "#FFC23A");
    @Override public String id() { return "bone_vulture"; }
    @Override public List<Look> looks() {
        return List.of(new Look("usual", "bone_vulture", "bone_vulture_glow", 1), new Look("b", "bone_vulture_b", "bone_vulture_b_glow", 1));
    }
    @Override public void paint(Tex t, Look look, int frame) {
        Skin s = look.name().equals("b") ? SECOND : USUAL;
        t.fill("torso,breast,rump,thigh_l,wing_arm_l,wing_cover_l,hand_l", p -> s.feather.at(p.tone() + 0.05 + 0.3 * Pattern.scales(p.fx, p.fy, 3, 4)));
        t.fill("wing_cover_l", p -> s.feather.at(p.tone() + 0.15 + 0.3 * Pattern.scales(p.fx, p.fy, 3, 3)));
        t.fill("tail_mid,tail_l", p -> s.feather.at(p.fx % 2 == 0 ? 0.15 : p.tone() + 0.1));
        // Every flight feather is a piece of its own, with a pale shaft and a dark tip.
        t.fill("second_*", p -> s.feather.at(p.tone() * 0.45 + (p.fx == 1 && !p.side() ? 0.34 : 0.14) - (p.z > 6 ? 0.1 : 0)));
        t.fill("prim_*", p -> s.feather.at(p.tone() * 0.4 + 0.12 + (p.side() ? 0 : p.fy == 0 ? 0.16 : 0)));
        t.fill("vent", p -> p.down > 7 - 3 * Pattern.hash(p.back, 2, 4) ? 0 : s.feather.at(0.3));
        t.fill("ruff,ruff_low", p -> s.down.at(p.tone() + 0.1 + 0.4 * Pattern.fur(p.fx, p.fy, 0.6, 7) - (p.side() && p.down == p.fh - 1 ? 0.25 : 0)));
        t.fill("neck,neck_up", p -> s.flesh.at(p.tone() + 0.12 - (p.side() && p.back % 3 == 2 ? 0.2 : 0)));
        t.fill("spine_a", p -> s.flesh.at(0.95));
        t.fill("skull,cheek", p -> s.bone.at(p.tone() + 0.15 - (Pattern.hash(p.fx, p.fy, 6) > 0.86 ? 0.2 : 0)));
        t.fill("skull:back", p -> s.flesh.at(0.5));
        t.fill("beak,hook,jaw", p -> s.horn.at(p.tone() + 0.2));
        t.fill("beak", p -> p.back < 2 && p.side() || p.face == Face.TOP && p.back < 2 ? s.bone.at(p.tone() + 0.05) : s.horn.at(p.tone() + 0.2));
        t.pens("k", "#0A0707", "e", s.eye + "/" + s.eye, "r", "#4A1014");
        t.flanks("skull", 0, 0, ".....", ".kkk.", ".kek.", ".kkk.", "..k.r");
        t.stamp("skull", Face.FRONT, 0, 0, ".....", "k...k");
        t.flanks("beak", 0, 1, ".kk.");
        t.fill("cheek", p -> p.side() && p.fx % 2 == 0 ? Ramp.hex("#0A0707") : Tex.KEEP);
        t.fill("shin_l,toe_*,spur_l", p -> s.horn.at(p.tone() + 0.35));
        t.fill("talon_*", p -> Ramp.hex("#0C0A09"));
        bone(t);
    }

    /** The bone in its claws, and the one it has let fall: old, with a few dark cracks. */
    static void bone(Tex t) {
        t.fill("bone_*", p -> USUAL.bone.at(p.tone() + 0.25 - (p.box.name.equals("bone_shaft") && Pattern.hash(p.fx / 2, p.fy, 4) > 0.8 ? 0.3 : 0)));
    }
}
