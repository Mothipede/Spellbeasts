package beasts;

import java.util.List;
import kit.Auras;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * The Founder, the first of the shapeshifters. Under its white plates there is no body, only a night sky full of stars. Each of the
 * six tablets behind it has the light of one of the lands in Lands.java. Its mask has six slits, one for each of its shapes.
 */
public final class Founder implements Creature {
    private static final Ramp NIGHT = Ramp.of("#05060D", "#0A0C1A", "#101328", "#181C39", "#232A4E", "#323B66");
    private static final Ramp BONE = Ramp.of("#5E5650", "#857B72", "#AEA498", "#CFC7BB", "#E8E2D7", "#FBF8F1");
    private static final Ramp STONE = Ramp.of("#1E1A22", "#2C2731", "#3C3642", "#504957", "#696172");
    private static final int SHEEN = 0x66F4EEE2;
    private static final int STAR = Ramp.hex("#FFF6D8"), DIM_STAR = Ramp.hex("#8EA0DC"), FAINT_STAR = Ramp.hex("#4A5691");
    /** The colours of the lands, in their order. Its aura has them too. */
    public static final String[] LANDS = {"#F0403A", "#F5CF4A", "#45B4E8", "#9A78FF", "#F2F2FF", "#FF7A1C"};

    /** The first rune that the tablet of each of these lands has in gate.py. */
    public static final int[] RUNES = {0, 3, 4, 2, 7, 1};

    @Override public String id() { return "founder"; }

    @Override public List<Look> looks() { return List.of(new Look("usual", "founder", "founder_glow", 1)); }

    @Override public void paint(Tex t, Look look, int frame) {
        sky(t);
        plates(t);
        mask(t);
        for (int i = 0; i < LANDS.length; i++) tablet(t, "shard_" + (i + 1), LANDS[i], Auras.rune(RUNES[i])[0]);
        t.fill("shard_tip_1", p -> STONE.at(p.tone() + 0.1));
        // The ring that holds them. It shines.
        for (boolean glows : new boolean[] {false, true}) {
            Tex.Paint gold = p -> Ramp.hex(p.side() && p.fx % 4 == 1 ? "#FFE28A" : "#F0AE2C");
            if (glows) t.light("arc_1", gold);
            else t.fill("arc_1", gold);
        }
    }

    /** Deep blue with a band of haze across it. Stars stand alone, and hardly ever two near each other. */
    private static void sky(Tex t) {
        String body = "pelvis,tail_1,tail_2,tail_3,tail_4,waist,ribs,neck,head,arm_l,fore_l,hand_l";
        t.fill(body, p -> NIGHT.at(0.3 + 0.3 * p.tone() - 0.1 + 0.2 * Pattern.patches(p.x, p.y + p.x * 0.6, p.z, 5, 3)));
        t.fill(body, p -> star(p));
        t.light(body, p -> star(p));
    }

    private static int star(Tex.Px p) {
        double chance = Pattern.hash(p.u, p.v, 11);
        return chance > 0.985 ? STAR : chance > 0.955 ? DIM_STAR : chance > 0.91 ? FAINT_STAR : Tex.KEEP;
    }

    private static void plates(Tex t) {
        String plates = "hip_l,scute_*,shoulder_l,shoulder_top_l,spur_l,spur_tip_l,horn_l,horn_mid_l,horn_end_l,bracer_l,claw_a_l,thumb_l,tail_tip,tail_point,brow,chin";
        // They shine a little themselves, or they would be grey in the dusk of the colosseum.
        t.light(plates + ",mask", p -> SHEEN);
        t.fill(plates,
            p -> BONE.at(p.tone() + 0.32 + 0.1 * Pattern.patches(p.x, p.y, p.z, 2.6, 5) - (p.side() && p.fy == p.fh - 1 && p.fh > 2 ? 0.22 : 0)));
        // Horns and claws are dark at the root.
        t.fill("horn_l", p -> p.side() && p.fy > 2 ? BONE.at(p.tone() - 0.3) : Tex.KEEP);
        t.fill("claw_a_l,thumb_l", p -> p.side() && p.fy == 0 ? BONE.at(0.1) : Tex.KEEP);
        // Bare ribs, with the sky between them.
        t.fill("cage", p -> {
            if (!p.side()) return p.face == Face.TOP && Math.abs(p.x) > 2 ? BONE.at(p.tone()) : 0;
            boolean isFront = p.face == Face.FRONT, isBack = p.face == Face.BACK;
            int out = Math.min(p.fx, p.fw - 1 - p.fx);
            if (isBack && out == 3) return BONE.at(p.tone() + (p.fy % 2 == 0 ? 0.2 : -0.1));
            if (isFront && out == 3) return p.fy < 2 || p.fy > 6 ? 0 : BONE.at(p.tone());
            return p.fy % 2 == 0 ? BONE.at(p.tone() + 0.34) : 0;
        });
        t.pens("g", "#F0AE2C/#F0AE2C", "w", "#FFFDF2/#FFFDF2");
        for (Face face : Face.values()) t.stamp("heart", face, 0, 0, "gg", "ww", "gg");
        // A crack through each of the larger plates, and what shines through it.
        t.stamp("shoulder_l", Face.FRONT, 0, 0, "..g...", "..g...", "...g..");
        t.stamp("bracer_l", Face.LEFT, 0, 0, "", ".g..", ".g..", "..g.", "..g.");
    }

    /** Smooth and white, with three slits on each side, and a crack down from the brow. */
    private static void mask(Tex t) {
        t.fill("mask", p -> BONE.at(p.tone() + 0.4 - (p.face == Face.FRONT && (p.fx == 0 || p.fx == 5) ? 0.16 : 0)));
        t.pens("k", "#0A0C1A", "w", "#FFFDF2/#FFFDF2", "y", "#FFD873/#FFD873", "g", "#F0AE2C/#F0AE2C");
        t.stamp("mask", Face.FRONT, 0, 0, "..g...", "kkg.kk", "yw..wy", "......", "yw..wy", "......", ".y..y.", "_...._");
        t.stamp("mask", Face.BACK, 0, 0, "______", "______", "______", "______", "______", "______", "______", "______");
        t.stamp("chin", Face.FRONT, 0, 0, "...", ".k.", "_._");
        t.stamp("brow", Face.FRONT, 0, 0, "_.g_", "..g.");
    }

    /** Dark stone with a light rim and the rune that the tablet of these lands has on the altar. */
    private static void tablet(Tex t, String box, String colour, String[] rune) {
        t.fill(box, p -> STONE.at(p.tone() + (p.side() ? 0.1 : p.fx == 0 || p.fy == 0 || p.fx == p.fw - 1 ? 0.35 : 0)));
        t.pens("c", colour + "/" + colour);
        t.stamp(box, Face.TOP, 0, 1, rune);
        t.stamp(box, Face.BOTTOM, 0, 1, rune);
    }
}
