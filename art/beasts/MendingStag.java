package beasts;

import java.util.ArrayList;
import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * A stag in the rut: a heavy dark mane, pale scars from others of its kind, and antlers as white as bone at the points. The dry velvet on
 * them hangs in rags, and the game hides it from the bottom up as it loses health. A rare one is old, and has a bramble hedge in its antlers.
 */
public final class MendingStag implements Creature {
    /** The colours of one skin. */
    private record Skin(Ramp coat, Ramp mane, Ramp pale, Ramp antler, Ramp velvet, Ramp briar, Ramp leaf, String berry, String eye) { }

    private static final Ramp PALE = Ramp.of("#54483C", "#776755", "#9A8871", "#B8A78D");
    private static final Ramp ANTLER = Ramp.of("#3E2E22", "#66503B", "#97805F", "#C8B391", "#EFE5CD");
    private static final Ramp FELT = Ramp.of("#33261C", "#4C3A2B", "#6A523D", "#876C52");
    private static final Ramp BRIAR = Ramp.of("#2A2118", "#43341F", "#5E4A2C", "#7D6540");
    private static final Ramp LEAF = Ramp.of("#1E2C16", "#2F431F", "#45602B", "#62803C");

    /** Dark peat brown. */
    private static final Skin PEAT = new Skin(Ramp.of("#1F1511", "#33231A", "#4A3325", "#644732", "#805E43"),
        Ramp.of("#14100D", "#211915", "#31251D", "#453527"), PALE, ANTLER, FELT, BRIAR, LEAF, "#1B1626", "#E4F7B8");
    /** B: the red of a red deer in summer, with a grey neck. */
    private static final Skin RED = new Skin(Ramp.of("#26150E", "#402316", "#5F3421", "#7C492E", "#97603F"),
        Ramp.of("#1C1714", "#2E2723", "#453C35", "#61564C"), Ramp.of("#6A5743", "#92795D", "#B79C7B", "#D3BC9B"),
        Ramp.of("#241A14", "#3E2E22", "#665040", "#9A8468", "#DCCDB0"), Ramp.of("#3A3128", "#564A3D", "#736554", "#90816D"), BRIAR, LEAF, "#1B1626", "#FFD98A");
    /** The rare one: grey with age, and the brambles in leaf. */
    private static final Skin OLD = new Skin(Ramp.of("#1D1B1A", "#2E2A28", "#45403B", "#615950", "#82786B"),
        Ramp.of("#121110", "#1E1C1A", "#2E2A27", "#433E38"), PALE, ANTLER, FELT, BRIAR, LEAF, "#1B1626", "#E4F7B8");
    /** Its B: almost white, dark in the face and in the antlers, with dry autumn brambles. */
    private static final Skin WHITE = new Skin(Ramp.of("#5B564D", "#857E71", "#ABA393", "#CBC4B3", "#E4DFD1"),
        Ramp.of("#3A352F", "#544D44", "#756C60", "#978D7E"), Ramp.of("#8A8272", "#B0A795", "#D0C8B6", "#EAE5D8"),
        Ramp.of("#1A1512", "#2C231D", "#463930", "#6F6050", "#B5A68E"), Ramp.of("#4B443B", "#696055", "#877D6F", "#A3998A"),
        Ramp.of("#33241A", "#523824", "#73512F", "#957044"), Ramp.of("#4A2A12", "#74451A", "#9E6824", "#C08C38"), "#1B1626", "#FFD98A");

    private static final List<String> RARE = List.of("coil_*", "stem_*", "leaf_*", "thorn_*");

    @Override public String id() { return "mending_stag"; }

    @Override public List<Look> looks() {
        return List.of(new Look("stag", "mending_stag", "mending_stag_glow", 1), new Look("half its health", "mending_stag", "mending_stag_glow", 1),
            new Look("rare", "mending_stag_rare", "mending_stag_rare_glow", 1), new Look("b", "mending_stag_b", "mending_stag_b_glow", 1),
            new Look("rare b", "mending_stag_rare_b", "mending_stag_rare_b_glow", 1), new Look("asleep", "mending_stag_asleep", null, 1));
    }

    /** The same parts that the game hides. */
    @Override public List<String> hidden(Look look) {
        List<String> boxes = new ArrayList<>(look.name().startsWith("rare") ? List.of() : RARE);
        if (look.name().equals("half its health")) boxes.addAll(List.of("velvet_low*", "velvet_mid*"));
        return boxes;
    }

    @Override public void paint(Tex t, Look look, int frame) {
        Skin skin = switch (look.name()) {
            case "rare" -> OLD;
            case "b" -> RED;
            case "rare b" -> WHITE;
            default -> PEAT;
        };
        coat(t, skin);
        face(t, skin, look.name().equals("asleep"));
        antlers(t, skin);
        brambles(t, skin);
    }

    /** Darker below, with a mane like a bull's and dried mud on its legs. */
    private static void coat(Tex t, Skin skin) {
        t.fill("chest,hump,loin,rump,neck,skull,brow,snout,bridge,jaw,ear_l,arm_l,thigh_l,shin_l,shank_l,cannon_l,pastern_l,tail", p -> {
            double tone = p.tone() + 0.12 + 0.014 * (p.y - 18) + 0.16 * Pattern.coat(p, 0.6, 4);
            if (p.box.name.equals("rump") && p.face == Face.BACK && Math.abs(p.x) < 3.5 && p.down < 7) return skin.pale.at(tone);
            if (p.box.name.equals("tail")) return skin.coat.at(tone - 0.1);
            // From the knees down it has no long hair, only skin over bone.
            if (p.box.part.name.matches("shin_l|hock_l|hoof_l") && p.y < 8) return skin.mane.at(tone + 0.1 + (Pattern.hash(p.u, p.v / 2, 5) > 0.7 ? 0.25 : 0));
            if (p.box.name.equals("thigh_l") && !p.side()) tone -= 0.2;
            return skin.coat.at(tone);
        });
        // Hooves are what it kicks with: hard, black and worn bright at the edge.
        t.fill("hoof_l,hoof_back_l", p -> Ramp.hex(p.side() && p.down == p.fh - 1 ? "#8B7F70" : p.up > 0.5 ? "#3A322C" : "#1A1512"));
        t.fill("mane", p -> skin.mane.at(p.tone() + 0.06 + 0.26 * Pattern.coat(p, 0.8, 7)));
        t.fringe("mane_front:front", skin.mane, true, 0.6);
        t.fringe("brisket:left", skin.mane, true, 0.5);
        t.fringe("shag_l:left", skin.coat, true, 0.5);
        t.fill("mane_throat:left", p -> p.back < (p.fy % 3 == 0 ? 0 : p.fy % 3 == 1 ? 1 : 2) ? 0 : skin.mane.at(0.75 - 0.03 * p.fy));
        t.fill("nape:left", p -> p.back > (p.fy % 3 == 1 ? 2 : p.fy % 3) ? 0 : skin.mane.at(0.7));
        t.fill("ridge:left", p -> p.fy < 1 + Math.floorMod(p.back * 7, 3) - (p.back > 6 ? 0 : 1) ? 0 : skin.mane.at(0.75));
        // Old scars from the antlers of others, long healed: a little lighter than the coat, two next to each other.
        t.fill("loin:left+right,rump:left+right", p -> {
            int slant = p.back - p.down / 2;
            boolean isCut = p.box.name.equals("rump") ? slant == 2 && p.down > 1 && p.down < 6 : (slant == 1 || slant == 4) && p.down > 0 && p.down < 6;
            return isCut ? skin.coat.at(0.95) : Tex.KEEP;
        });
    }

    /** The face of a deer: a dark ridge down to a wet black nose, a pale muzzle and chin, and a scowl over eyes that throw the light back. */
    private static void face(Tex t, Skin skin, boolean asleep) {
        t.fill("bridge", p -> skin.mane.at(p.tone() + 0.05));
        t.fill("snout", p -> p.z < -18.4 ? skin.pale.at(p.tone() - 0.05) : p.side() && p.down > 2 ? skin.pale.at(p.tone() - 0.2) : Tex.KEEP);
        t.fill("nose", p -> Ramp.hex(p.up > 0.5 ? "#3A3130" : p.face == Face.FRONT && (p.fx == 0 || p.fx == 3) ? "#050404" : "#1B1514"));
        t.fill("brow", p -> skin.mane.at(p.tone() + 0.15));
        t.pens("k", "#080606", "g", asleep ? "#080606" : skin.eye + "/" + skin.eye);
        t.flanks("skull", 0, 2, "kkkk", "kggk", ".kk.");
        // It has no teeth to show. Inside, the mouth is dark.
        t.fill("jaw", p -> p.up > 0.5 ? Ramp.hex("#3A2420") : skin.pale.at(p.tone() - 0.2));
        t.stamp("ear_l", Face.FRONT, 0, 1, ".k.", ".k.", ".k.", ".k.");
        // One ear has been torn in a fight.
        t.stamp("ear_l", Face.FRONT, 0, 0, "_._");
        t.stamp("ear_l", Face.BACK, 0, 0, "_._");
    }

    /** Dark and grooved at the root, polished to bone at the points, with felt where the velvet still holds. */
    private static void antlers(Tex t, Skin skin) {
        t.fill("beam_l,beam_mid_l,beam_high_l", p -> {
            double height = p.box.name.equals("beam_l") ? 0.12 : p.box.name.equals("beam_mid_l") ? 0.36 : 0.6;
            boolean isFelt = Pattern.hash(p.fx / 2, p.fy / 3, p.box.name.length()) > 0.72;
            return isFelt ? skin.velvet.at(p.tone() + 0.2) : skin.antler.at(height + 0.3 * p.tone() + (p.fx % 2 == 0 ? 0.08 : -0.08));
        });
        t.fill("brow_l,bez_l,trez_l,tine_front_l,crown_l,crown_out_l", p -> {
            double toTip = p.side() ? 1 - (double) p.down / p.fh : 1;
            return skin.antler.at(0.3 + 0.75 * toTip);
        });
        t.fill("velvet_*", p -> {
            // Rags: some threads reach further down than others.
            int length = p.fh - (int) (Pattern.hash(p.fx, p.box.name.length(), 9) * 5);
            boolean isHole = p.fy > 2 && Pattern.hash(p.fx, p.fy, 13) > 0.84;
            return p.fy >= length || isHole ? 0 : skin.velvet.at(0.95 - 0.09 * p.fy + 0.25 * (Pattern.hash(p.fx, p.fy / 2, 3) - 0.5));
        });
    }

    /** Woody stems with hooked thorns, leaves and a few ripe berries. */
    private static void brambles(Tex t, Skin skin) {
        t.fill("stem_*", p -> skin.briar.at(p.tone() + (p.fy % 3 == 0 ? 0.25 : 0)));
        // One stem wound round the antler. The box is only its frame.
        t.fill("coil_*", p -> {
            if (!p.side()) return 0;
            int around = switch (p.face) { case FRONT -> p.fx; case LEFT -> 2 + p.fx; case BACK -> 4 + p.fx; default -> 6 + p.fx; };
            int turn = Math.floorMod(p.fy * 2 - around, 8);
            return turn < 2 ? skin.briar.at(0.55 + 0.2 * turn) : turn == 2 && p.fy % 3 == 1 ? skin.leaf.at(0.7) : 0;
        });
        t.pens("l", hex(skin.leaf, 2), "L", hex(skin.leaf, 3), "d", hex(skin.leaf, 1), "t", hex(skin.briar, 3), "b", skin.berry);
        String[][] leaves = {{".Ll..", "dl...", "....t", "...lL", "...dl", "t....", ".lL.."}, {"...lL", "t..dl", ".....", "Ll..t", "dl...", "...b.", "..bb."},
            {"t.lL.", "...dl", ".Ll..", ".dl.t", "t....", "..t.."}};
        for (int i = 0; i < 3; i++) {
            t.stamp("leaf_a" + (i + 1) + "_l", Face.FRONT, 0, 0, leaves[i]);
            t.stamp("thorn_a" + (i + 1) + "_l", Face.LEFT, 0, 0, leaves[(i + 1) % 3]);
        }
    }

    private static String hex(Ramp ramp, int step) {
        return String.format("#%06X", ramp.step(step) & 0xFFFFFF);
    }
}
