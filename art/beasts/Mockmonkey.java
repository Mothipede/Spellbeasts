package beasts;

import java.util.ArrayList;
import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Nearly black mandrill with a mask like a skull, blood red down the nose. Its mane lights up while it copies you. The rare one
 * has gone grey, and wears the skulls of those whose arrows stick in its back.
 */
public final class Mockmonkey implements Creature {
    private static final Ramp FUR = Ramp.of("#0F0C0D", "#1B1617", "#292122", "#3A2E2C", "#51403A", "#6B564B");
    private static final Ramp GREY = Ramp.of("#1E1D21", "#34333A", "#54535C", "#7B7A83", "#A5A4AA", "#CDCBCB");
    private static final Ramp MASK = Ramp.of("#5B5148", "#8C7F70", "#B9AC98", "#DDD2BD", "#F1EADA");
    private static final Ramp BLOOD = Ramp.of("#4A0F12", "#7C1A1B", "#AE2B25", "#CF4A35");
    private static final Ramp HAND = Ramp.of("#0C0A0B", "#171314", "#262022", "#3A3133");
    private static final Ramp BONE = Ramp.of("#6E6350", "#A2957A", "#CFC3A5", "#EDE4CC");
    private static final Ramp STONE = Ramp.of("#3E4142", "#585C5C", "#757A78", "#949A95");
    private static final Ramp MOSS = Ramp.of("#33421F", "#4C5F2B", "#6A7F3B");
    private static final Ramp WOOD = Ramp.of("#4A3320", "#6E4E30", "#8F6A43");

    @Override public String id() { return "mockmonkey"; }

    @Override public List<Look> looks() {
        return List.of(new Look("mockmonkey", "mockmonkey", "mockmonkey_glow", 1), new Look("copying", "mockmonkey", "mockmonkey_copying_glow", 1),
            new Look("throwing", "mockmonkey", "mockmonkey_glow", 1), new Look("rare", "mockmonkey_rare", "mockmonkey_rare_glow", 1));
    }

    @Override public List<String> hidden(Look look) {
        List<String> hidden = new ArrayList<>();
        if (!look.name().equals("throwing")) hidden.add("stone_*");
        if (!look.name().equals("rare")) hidden.addAll(List.of("arrow_*", "vane_*", "string", "skull_*"));
        return hidden;
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = look.name().equals("rare");
        Ramp mane = rare ? GREY : FUR;
        t.fill("*", p -> p.box.plane() ? 0 : FUR.at(p.tone() + 0.1 + 0.2 * Pattern.coat(p, 0.6, 11)));
        t.fill("belly", p -> FUR.at(p.tone() - 0.1 + (p.fy % 2 == 0 ? 0.16 : 0)));
        // Long hair in strands, darker along the spine.
        t.fill("cape", p -> mane.at(p.tone() + 0.1 + (Math.abs(p.x) < 1 ? -0.18 : 0.04) + 0.34 * Pattern.coat(p, 0.7, 13)));
        t.fringe("cape_side_l:left", mane, true, 0.5);
        t.fringe("crest:left", mane, false, 0.45);
        t.fringe("tuft:left", mane, false, 0.6);
        t.fringe("whisker_l:left", mane, true, 0.85);
        t.fringe("beard:left", rare ? GREY : MASK, true, 0.6);
        t.fringe("cuff_l:left", mane, true, 0.5);
        t.fill("hand_l,foot_l", p -> HAND.at(p.tone() + 0.15 + (p.face == Face.FRONT && p.fx % 2 == 1 ? -0.3 : 0)));
        // Three claws with gaps between them.
        t.fill("claw_l,toe_l", p -> p.face == Face.TOP || p.face == Face.BOTTOM ? p.fx % 2 == 1 ? 0 : BONE.at(0.75)
            : p.face == Face.FRONT ? p.fx % 2 == 1 ? 0 : BONE.at(0.95 - 0.3 * p.fy) : p.face == Face.BACK ? 0 : BONE.at(0.6 - 0.25 * p.fy));
        t.fill("tail_3,tail_4", p -> mane.at(p.tone() + (Math.floorMod((int) Math.floor(p.z), 3) == 0 ? -0.2 : 0.2)));
        t.fill("stone_l", p -> p.up > 0.5 || Pattern.hash(p.fx, p.fy, 5) > 0.82 ? MOSS.at(p.tone() + 0.1 + 0.4 * Pattern.hash(p.fx, p.fy, 9))
            : STONE.at(p.tone() + 0.35 * Pattern.hash(p.fx, p.fy, 3)));
        if (rare) t.fill("head,brow", p -> GREY.at(p.tone() - 0.1 + 0.2 * Pattern.coat(p, 0.6, 11)));
        face(t, rare);
        trophies(t);
        if (look.name().equals("copying")) t.light("cape,cape_side_l,arm_l,crest", p -> glow(t, p));
    }

    /** A bone-coloured mask with sunken eyes, the red stripe of a mandrill, and long yellow teeth. */
    private static void face(Tex t, boolean rare) {
        if (!rare) t.fill("brow", p -> FUR.at(p.tone() - 0.05));
        t.pens("a", "#DDD2BD", "b", "#B9AC98", "k", "#0B0808", "e", rare ? "#E9E3D2/#FFF3D0" : "#E8542A/#FF6A2E", "r", "#AE2B25", "d", "#7C1A1B", "f", "#1B1617",
            "w", rare ? "#8F8A84" : "#E8542A/#FF6A2E", "s", rare ? "#7C1A1B" : "#B9AC98");
        t.stamp("head", Face.FRONT, 0, 0, "ffffff", "ekffkw", "kekkwk", "akrrks", "bbrrbs", "fbaabf");
        t.fill("muzzle:top", p -> p.fx == 1 || p.fx == 2 ? BLOOD.at(0.75 - 0.1 * (p.fy % 2)) : MASK.at(0.6));
        t.fill("muzzle:left+right", p -> p.fy == p.fh - 1 ? BONE.at(p.back % 2 == 0 ? 0.95 : 0.2) : MASK.at(p.tone() + 0.05 - (p.back % 2 == 0 ? 0.25 : 0)));
        t.fill("muzzle:bottom", p -> Ramp.hex("#3A1214"));
        t.stamp("muzzle", Face.FRONT, 0, 0, "drrd", "krrk", "akka");
        t.fill("ridge_l", p -> MASK.at(p.tone() + (p.back % 2 == 0 ? 0.3 : -0.05)));
        t.fill("fang_l,tooth_l", p -> BONE.at(1 - 0.15 * p.fy));
        t.fill("jaw", p -> p.up > 0.5 ? Ramp.hex("#5E1A1C") : MASK.at(p.tone() - 0.2));
        t.fill("ear_l", p -> p.face == Face.FRONT && p.fx == 0 && p.fy == 1 ? BLOOD.at(0.3) : FUR.at(p.tone() + 0.3));
    }

    /** What a rare one carries: arrows with grey feathers, and three small skulls on a cord. */
    private static void trophies(Tex t) {
        t.fill("arrow_1", p -> WOOD.at(p.tone() + 0.2));
        t.fill("vane_1:left", p -> p.fy == 1 ? WOOD.at(0.4) : (p.back + p.fy) % 4 == 3 ? 0 : MASK.at(p.fy == 0 ? 0.8 : 0.5));
        t.fill("string", p -> WOOD.at(p.tone()));
        t.fill("skull_1", p -> BONE.at(p.tone() + 0.25));
        t.pens("k", "#171013");
        t.stamp("skull_1", Face.FRONT, 0, 0, "...", "k.k", ".k.");
    }

    /** Lights single locks of the mane and the top of the arms, denser towards the shoulders. */
    private static int glow(Tex t, Tex.Px p) {
        boolean arm = p.box.name.startsWith("arm");
        if (t.base[p.v * t.w + p.u] >>> 24 == 0 || arm && (p.side() ? p.fy > 1 : p.up < 0)) return 0;
        double lock = Pattern.hash(p.side() ? p.fx : p.fx / 2, p.side() ? p.fy / 2 : p.fy, 13) + (Math.abs(p.x) > 2 ? 0.1 : -0.1);
        return lock < 0.6 ? 0 : Ramp.hex(lock < 0.85 ? "#8E2A17" : "#F0602C");
    }
}
