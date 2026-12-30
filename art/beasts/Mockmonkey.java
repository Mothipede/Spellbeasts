package beasts;

import java.util.ArrayList;
import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Rare;
import kit.Tex;

/**
 * A mandrill. Skin A is painted like a real one: olive brown, with a red nose between blue ridges and a golden beard. Skin B is
 * nearly black, with a pale mask of a face. The mane lights up while it copies you. A rare one has gone grey, and the
 * arrows that stick in its back are what it throws.
 */
public final class Mockmonkey implements Creature {
    private static final Ramp HAND = Ramp.of("#0C0A0B", "#171314", "#262022", "#3A3133");
    private static final Ramp BONE = Ramp.of("#6E6350", "#A2957A", "#CFC3A5", "#EDE4CC");
    private static final Ramp STONE = Ramp.of("#3E4142", "#585C5C", "#757A78", "#949A95");
    private static final Ramp MOSS = Ramp.of("#33421F", "#4C5F2B", "#6A7F3B");
    private static final Ramp WOOD = Ramp.of("#4A3320", "#6E4E30", "#8F6A43");
    private static final Ramp FEATHER = Ramp.of("#6B6459", "#A39B8B", "#DAD2C0");
    private static final Ramp LIANA = Ramp.of("#2F3A1A", "#4A5526", "#6B6B34", "#8C7F45");
    private static final Ramp RED = Ramp.of("#4A0F12", "#7C1A1B", "#AE2B25", "#CF4A35");

    /**
     * The colours of one skin.
     *
     * @param mane  also the tail and the brows
     * @param face  the skin round the eyes and along the muzzle
     * @param ridge the swollen ridges on both sides of the nose
     * @param eye   base and glow, as a pen
     */
    private record Skin(Ramp fur, Ramp mane, Ramp face, Ramp ridge, Ramp beard, String eye) { }

    private static final Ramp OLIVE = Ramp.blend(6, "#231F12", "#494229", "#776C48");
    private static final Ramp DARK = Ramp.blend(6, "#1A170D", "#38321F", "#5C533A");
    private static final Ramp SOOT = Ramp.blend(6, "#17110F", "#342825", "#5B4840");
    private static final Ramp SKIN = Ramp.of("#1D191A", "#312B2B", "#4B4341", "#6A5F5A", "#8A7D75");
    private static final Ramp BLUE = Ramp.of("#1D3357", "#2F5487", "#4A7DB8", "#7FAAD6", "#A9C8E6");
    private static final Ramp BLACK = Ramp.blend(6, "#08080A", "#151519", "#2C2D34"), MANTLE = Ramp.blend(6, "#22252C", "#4A505B", "#7C8490"),
        GLARE = Ramp.blend(5, "#1748A8", "#2E7BE8", "#6FC0FF");
    private static final Skin A = new Skin(OLIVE, DARK, SKIN, BLUE, DARK, "#F2A93B/#F2A93B");
    private static final Skin A_RARE = new Skin(BLACK, BLACK, SKIN, GLARE, BLACK, "#6FC0FF/#6FC0FF");
    private static final Skin B = new Skin(SOOT, SOOT, SKIN, BLUE, SOOT, "#F2A93B/#F2A93B");
    private static final Skin B_RARE = new Skin(BLACK, MANTLE, SKIN, GLARE, BLACK, "#6FC0FF/#6FC0FF");

    @Override public String id() { return "mockmonkey"; }

    @Override public List<Look> looks() {
        return List.of(new Look("mockmonkey", "mockmonkey", "mockmonkey_glow", 1), new Look("copying", "mockmonkey", "mockmonkey_copying_glow", 1),
            new Look("throwing", "mockmonkey", "mockmonkey_glow", 1), new Look("swinging", "mockmonkey", "mockmonkey_glow", 1),
            new Look("rare", "mockmonkey_rare", "mockmonkey_grey_glow", 1), new Look("rare copying", "mockmonkey_rare", "mockmonkey_grey_copying_glow", 1),
            new Look("spears", "mockmonkey_rare", "mockmonkey_grey_glow", 1),
            new Look("B", "mockmonkey_b", "mockmonkey_b_glow", 1), new Look("B copying", "mockmonkey_b", "mockmonkey_b_copying_glow", 1),
            new Look("B rare", "mockmonkey_rare_b", "mockmonkey_grey_b_glow", 1),
            new Look("B rare copying", "mockmonkey_rare_b", "mockmonkey_grey_b_copying_glow", 1));
    }

    private static boolean isRare(Look look) { return look.name().contains("rare") || look.name().equals("spears"); }

    @Override public List<String> hidden(Look look) {
        List<String> hidden = new ArrayList<>();
        if (!look.name().equals("throwing")) hidden.add("stone_*");
        if (!look.name().equals("swinging")) hidden.add("vine_*");
        if (!look.name().equals("spears")) hidden.add("spear_*");
        if (!isRare(look)) hidden.addAll(List.of("arrow_*", "vane_*"));
        return hidden;
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean rare = isRare(look);
        Skin skin = look.name().startsWith("B") ? rare ? B_RARE : B : rare ? A_RARE : A;
        t.fill("*", p -> p.box.plane() ? 0 : skin.fur.at(p.tone() + 0.1 + 0.2 * Pattern.coat(p, 0.6, 11)));
        t.fill("belly", p -> skin.fur.at(p.tone() - 0.1 + (p.fy % 2 == 0 ? 0.16 : 0)));
        // Long hair in strands, darker along the spine.
        t.fill("cape", p -> skin.mane.at(p.tone() + 0.1 + (Math.abs(p.x) < 1 ? -0.18 : 0.04) + 0.18 * Pattern.coat(p, 0.5, 13)));
        t.fringe("cape_side_l:left", skin.mane, true, 0.5);
        t.fringe("crest:left", skin.mane, false, 0.45);
        t.fringe("tuft:left", skin.mane, false, 0.6);
        t.fringe("whisker_l:left", skin.mane, true, 0.85);
        t.fringe("beard:left", skin.beard, true, 0.75);
        t.fringe("cuff_l:left", skin.mane, true, 0.5);
        t.fill("hand_l,foot_l", p -> HAND.at(p.tone() + 0.15 + (p.face == Face.FRONT && p.fx % 2 == 1 ? -0.3 : 0)));
        // Three claws with gaps between them.
        t.fill("claw_l,toe_l", p -> p.face == Face.TOP || p.face == Face.BOTTOM ? p.fx % 2 == 1 ? 0 : BONE.at(0.6)
            : p.face == Face.FRONT ? p.fx % 2 == 1 ? 0 : BONE.at(0.8 - 0.3 * p.fy) : p.face == Face.BACK ? 0 : BONE.at(0.5 - 0.25 * p.fy));
        t.fill("tail_3,tail_4", p -> skin.mane.at(p.tone() + (Math.floorMod((int) Math.floor(p.z), 3) == 0 ? -0.2 : 0.2)));
        face(t, skin);
        things(t);
        if (rare) {
            // The colours of its face burn.
            t.light("ridge_l", p -> t.base[p.v * t.w + p.u]);
            t.light("muzzle:front+top", p -> t.base[p.v * t.w + p.u] == Ramp.hex("#AE2B25") ? Ramp.hex("#D8342A") : 0);
            Rare.gashes(t, "torso", 2, 1, 6, Ramp.hex("#2E7BE8"), Ramp.hex("#2560B8"));
        }
        if (look.name().endsWith("copying")) t.light("cape,cape_side_l,arm_l,crest", p -> glow(t, p));
    }

    /** Sunken eyes under a heavy brow, the red stripe of a mandrill between its ridges, and real canines. */
    private static void face(Tex t, Skin skin) {
        t.fill("brow", p -> skin.mane.at(p.tone() - 0.05));
        t.pens("a", hex(skin.face, 0.75), "b", hex(skin.face, 0.5), "k", "#0B0808", "e", skin.eye, "r", "#AE2B25", "f", hex(skin.fur, 0.25), "g", hex(skin.beard, 0.6));
        t.stamp("head", Face.FRONT, 0, 0, "ffffff", "ekffke", "kekkek", "akrrka", "bbrrbb", "ggaagg");
        t.fill("muzzle:top", p -> p.fx == 1 || p.fx == 2 ? RED.at(0.75 - 0.1 * (p.fy % 2)) : skin.face.at(0.6));
        t.fill("muzzle:left+right", p -> p.fy == p.fh - 1 ? BONE.at(p.back % 2 == 0 ? 0.85 : 0.25) : skin.face.at(p.tone() + 0.05));
        t.fill("muzzle:bottom", p -> Ramp.hex("#3A1214"));
        t.pens("r", "#AE2B25", "d", "#7C1A1B", "k", "#0B0808", "a", hex(skin.face, 0.7));
        t.stamp("muzzle", Face.FRONT, 0, 0, "drrd", "krrk", "akka");
        // Swollen folds, one behind the other.
        t.fill("ridge_l", p -> skin.ridge.at(p.tone() + (p.back % 2 == 0 ? 0.3 : -0.1)));
        t.fill("fang_l,tooth_l", p -> BONE.at(0.95 - 0.2 * p.fy));
        t.fill("jaw", p -> p.up > 0.5 ? Ramp.hex("#5E1A1C") : skin.face.at(p.tone() - 0.1));
        t.fill("ear_l", p -> skin.face.at(p.tone() + (p.face == Face.FRONT ? -0.1 : 0.2)));
    }

    private static String hex(Ramp ramp, double tone) {
        return String.format("#%06X", ramp.at(tone) & 0xFFFFFF);
    }

    /** What it uses: stones with moss on them, lianas, and the arrows in the back of a rare one. */
    private static void things(Tex t) {
        t.fill("stone_l", p -> p.up > 0.5 || Pattern.hash(p.fx, p.fy, 5) > 0.82 ? MOSS.at(p.tone() + 0.1 + 0.4 * Pattern.hash(p.fx, p.fy, 9))
            : STONE.at(p.tone() + 0.35 * Pattern.hash(p.fx, p.fy, 3)));
        // Two twisted strands, and a leaf here and there.
        t.fill("vine_a:front+back", p -> {
            int strand = Math.floorMod(p.fy / 2, 4);
            boolean leaf = p.fx != 1 && Pattern.hash(p.fx, p.fy, 21) > 0.72;
            return p.fx == 1 ? LIANA.at(strand < 2 ? 0.75 : 0.45) : leaf ? MOSS.at(0.4 + 0.6 * Pattern.hash(p.fx, p.fy, 22)) : (p.fx == 0) == (strand == 1) && strand % 2 == 1 ? LIANA.at(0.3) : 0;
        });
        t.fill("spear_l", p -> WOOD.at(p.tone() + 0.2));
        t.fill("spear_vane_l:left", p -> p.fy == 1 ? WOOD.at(0.4) : (p.back + p.fy) % 4 == 3 ? 0 : FEATHER.at(p.fy == 0 ? 0.8 : 0.5));
    }

    /** Lights single locks of the mane and the top of the arms, denser towards the shoulders. */
    private static int glow(Tex t, Tex.Px p) {
        boolean arm = p.box.name.startsWith("arm");
        if (t.base[p.v * t.w + p.u] >>> 24 == 0 || arm && (p.side() ? p.fy > 1 : p.up < 0)) return 0;
        double lock = Pattern.hash(p.side() ? p.fx : p.fx / 2, p.side() ? p.fy / 2 : p.fy, 13) + (Math.abs(p.x) > 2 ? 0.1 : -0.1);
        return lock < 0.7 ? 0 : Ramp.hex(lock < 0.85 ? "#1D4FA6" : "#4A9BF0");
    }
}
