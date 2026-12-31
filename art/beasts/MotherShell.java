package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * The first Anvilback, so old that her iron has turned to stone. Moss, books and a glowing crack tell her from her children. The
 * second skin is of red sandstone with dry grass and a crack like shallow water. A super rare one is white and gold on black feet.
 */
public final class MotherShell implements Creature {
    /** The colours of one skin. */
    private record Colours(Ramp stone, Ramp moss, Ramp skin, Ramp belly, Ramp horn, Ramp beak, Ramp ember, Ramp pages) { }

    private static final Ramp WHITE = Ramp.of("#8F8A88", "#B4AEAB", "#CCC7C3", "#DFDBD7", "#ECE9E5", "#F6F4F1", "#FFFFFF"), GOLD = Ramp.of("#7A4300", "#B87008", "#E0980F", "#F7B733", "#FFD25E", "#FFF0B8"),
        BLACK = Ramp.of("#0C0B10", "#16141B", "#221F28", "#322E39", "#443F4C", "#5E5868");
    private static final Colours USUAL = new Colours(Ramp.of("#15181C", "#22272C", "#31383D", "#434C50", "#59645F", "#7C877B", "#A5AE9C"), Ramp.of("#3B4627", "#4C5A31", "#5E6D3B", "#6E7F45", "#839353", "#9BA968"),
        Ramp.of("#1E1B16", "#2E2A20", "#40392B", "#544B38", "#6C6149", "#8A7D60"), Ramp.of("#6B5A3C", "#8A754F", "#A78F63", "#C2AA7B"), Ramp.of("#26221B", "#3D372C", "#584F3F", "#776C57"),
        Ramp.of("#17140F", "#3B3225", "#7A6B4E", "#B3A27B", "#DCCDA5"), Ramp.of("#8E2F1C", "#C24A2B", "#E0653F", "#F28E5C", "#FFC58A"), Ramp.of("#8F8262", "#B5A67F", "#D3C59C"));
    private static final Colours RED = new Colours(Ramp.of("#2A1410", "#43211A", "#5F3024", "#7E4230", "#9C5A3E", "#BD7C56", "#DDA878"), Ramp.of("#5E4C22", "#7C662E", "#9A823C", "#B49C4E", "#CBB568", "#DECC8A"),
        Ramp.of("#1C1512", "#2C211B", "#3F3027", "#544134", "#6D5746", "#8C735E"), Ramp.of("#6B5A3C", "#8A754F", "#A78F63", "#C2AA7B"), Ramp.of("#2A211A", "#46382A", "#685540", "#8C765A"),
        Ramp.of("#17140F", "#3B3225", "#7A6B4E", "#B3A27B", "#DCCDA5"), Ramp.of("#0E5A5E", "#178E8C", "#2FC4B2", "#7CEBD2", "#DCFFF2"), Ramp.of("#8F8262", "#B5A67F", "#D3C59C"));
    private static final Colours GODLY = new Colours(WHITE, GOLD, BLACK, GOLD, BLACK, WHITE, GOLD, WHITE);
    /** Book covers, one for each book: faded red, blue, green, brown and purple. */
    private static final Ramp[] COVERS = {Ramp.of("#4A211C", "#6E3228", "#8C4636"), Ramp.of("#23303F", "#34485C", "#4A6178"), Ramp.of("#26382B", "#38513D", "#4D6B50"),
        Ramp.of("#3E2C1B", "#5C4329", "#7A5C3A"), Ramp.of("#33263C", "#4A3957", "#645073")};

    /** Set at the start of each painting. */
    private Colours c;

    @Override public String id() { return "mother_shell"; }

    /** Seen more from the side in the journal, where the beak doesn't hide the eye and the mouth. */
    @Override public double[] headTurn() { return new double[] {-62, 8}; }

    @Override public List<Look> looks() {
        return List.of(new Look("mother_shell", "mother_shell", "mother_shell_glow", 1), new Look("b", "mother_shell_b", "mother_shell_b_glow", 1), new Look("rare", "mother_shell_rare", "mother_shell_rare_glow", 1));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        c = look.name().equals("b") ? RED : look.name().equals("rare") ? GODLY : USUAL;
        t.fill("*", p -> p.box.plane() ? 0 : c.skin.at(p.tone() + 0.12 * Pattern.scales(p.u, p.v, 4, 3)));
        shell(t);
        moss(t);
        crack(t);
        // The teeth of her back: broken stone, pale at the edges, with the fire of the crack in their roots.
        t.fill("fang_*,thorn_*,club*", p -> c.stone.at(0.2 + 0.5 * p.tone() + (p.fx == 0 ? 0.2 : 0) + (p.box.name.endsWith("_c") ? 0.22 : p.box.name.endsWith("_b") ? 0.1 : 0) + 0.15 * Pattern.patches(p.x, p.y, p.z, 3, 13)));
        t.fill("fang_*,thorn_*,club", p -> p.box.name.endsWith("_a") && Pattern.field(p.x / 5, p.y / 5, p.z / 5, 14) > 0.6 ? c.moss.at(0.4 + 0.3 * p.up) : Tex.KEEP);
        t.light("fang_*:sides,thorn_*:sides,club:sides", p -> {
            int line = Math.floorMod(p.fx + new int[] {0, 1, 1, 0, 2, 1, 0}[p.fy % 7], 6);
            return line == 2 && (p.box.name.endsWith("_a") || p.box.name.equals("club")) ? c.ember.at(0.15 + 0.75 * p.fy / p.fh) : 0;
        });
        t.fill("browhorn_l,browtip_l,cheekhorn_l,cheektip_l,tusk_l", p -> c.horn.at(0.55 + 0.4 * p.tone() + (p.fy % 3 == 2 ? -0.2 : 0.05)));
        for (int i = 0; i < COVERS.length; i++) book(t, "book_" + (i + 1) + "*", c != GODLY ? COVERS[i] : i % 2 == 0 ? GOLD : BLACK, i);
        legs(t);
        head(t);
    }

    private String pen(int step) {
        String colour = String.format("#%06X", c.ember.step(step) & 0xFFFFFF);
        return colour + "/" + colour;
    }

    /** Stone plates with growth rings, weathered in patches and chipped along the lower edges. */
    private void shell(Tex t) {
        t.fill("core,ember", p -> c.stone.at(0.05 + 0.25 * p.tone()));
        t.fill("belly", p -> c.belly.at(p.tone() + 0.2 + 0.4 * (Pattern.plate(p.fx, p.fy, p.fw / 2, 11) - 0.45)));
        t.fill("plate_*,skirt_*,crown_*", p -> {
            boolean top = p.box.name.startsWith("crown") && p.up > 0.5;
            // The wide pieces at the front and back are drawn as two plates side by side.
            int wide = p.fw > 20 ? p.fw / 2 : p.fw;
            double ring = Pattern.plate(p.fx, p.fy, wide, p.fh), worn = 0.13 * Pattern.patches(p.x, p.y, p.z, 5, 51);
            return c.stone.at((top ? 0.5 : 0.2) + 0.32 * p.tone() + (top ? 0.3 : 0.55) * (ring - 0.3) + worn + 0.06 * Pattern.hash(p.u, p.v, 5));
        });
    }

    /** Moss lies thick on the upper edges, runs down the seams and hangs from the rim in long beards. */
    private void moss(Tex t) {
        t.fill("plate_*,skirt_*,crown_*", p -> {
            double grown = Pattern.field(p.x / 8, p.y / 11, p.z / 8, 61) + (p.up > 0.9 ? -0.06 : 0.12 - 0.02 * p.fy);
            if (p.up < -0.5 || grown < 0.54) return Tex.KEEP;
            return c.moss.at(grown < 0.58 ? 0.12 : 0.42 + 0.3 * p.up + 0.2 * Pattern.scales(p.u, p.v, 3, 2) + 0.12 * Pattern.patches(p.x, p.y, p.z, 4, 62));
        });
        t.fill("hang_l:left,hang_front:front,hang_back:front", p -> {
            int across = p.face == Face.LEFT ? p.back : p.fx;
            double end = p.fh * (0.25 + 0.75 * Pattern.field(across / 5.0, 0, 0, 63)) + (across % 3 == 1 ? 1.5 : across % 3 == 2 ? -0.5 : 0);
            return p.fy > end ? 0 : c.moss.at(0.6 - 0.09 * p.fy + (across % 3 == 1 ? 0.15 : 0));
        });
    }

    /** The crack glows from its floor up its walls, and runs out in thin lines over the plates in front and behind. */
    private void crack(Tex t) {
        t.light("ember:top", p -> c.ember.at(0.62 + 0.35 * Pattern.patches(p.x, 0, p.z, 2.4, 71)));
        t.fill("ember:top", p -> c.ember.at(0.7));
        t.light("crown_1_l:right,crown_2_l:right,crown_3_l:right,crown_4_l:right,crown_1_r:left,crown_2_r:left,crown_3_r:left,crown_4_r:left",
            p -> p.fy < 1 ? 0 : c.ember.at(0.25 + 0.14 * p.fy));
        // Its edges are rubbed pale where the stone broke, and fine cracks branch off it.
        t.fill("crown_*:top", p -> fromCrack(p) == 0 ? c.stone.at(0.98) : branch(p) ? c.ember.at(0.4) : Tex.KEEP);
        t.light("crown_*:top", p -> branch(p) ? c.ember.at(0.7 - 0.1 * fromCrack(p)) : 0);
        t.pens("a", pen(1), "o", pen(2), "y", pen(3), "k", "#262927");
        String[] line = {"...ky.....", "...kyk....", "..koyk....", "..kok.....", "..kook....", "...kook...", "....kok...", "....kako..", ".....kkak.", "....kakk..", "...kak....", "....k....."};
        t.stamp("plate_front", Face.FRONT, 10, 0, line);
        t.stamp("plate_back", Face.BACK, 9, 0, line);
    }

    /** Pixels between the crack and a place on the top of the crown. */
    private static int fromCrack(Tex.Px p) { return p.box.name.endsWith("_l") ? p.fx : p.fw - 1 - p.fx; }

    /** Whether a place on the crown lies on one of the short cracks that branch off, one on each side of each block. */
    private static boolean branch(Tex.Px p) {
        int away = fromCrack(p), at = p.fh / 2 + (p.fw % 3 - 1) * 2;
        return away < 7 && p.fy == at + (away > 1 ? 1 : 0) + (away > 4 ? 1 : 0);
    }

    /** A book: worn cover with a paler spine and two bands, pages at the other edges, moss creeping over a corner. */
    private void book(Tex t, String box, Ramp cover, int seed) {
        t.fill(box, p -> {
            // The two broad faces are the covers; the narrow face that looks out of the shell is the spine.
            int thin = Math.min(p.box.w, Math.min(p.box.h, p.box.d));
            boolean broad = p.fw != thin && p.fh != thin, spine = !broad && (p.face == Face.LEFT || p.face == Face.RIGHT || p.face == Face.BACK);
            if (Pattern.field(p.x / 3, p.y / 3, p.z / 3, 80 + seed) > 0.66) return c.moss.at(0.5 + 0.2 * p.up);
            if (!broad && !spine) return c.pages.at((p.fx + p.fy) % 2 == 0 ? 0.35 : 0.75);
            int along = p.fh > p.fw ? p.fy : p.fx, length = Math.max(p.fw, p.fh);
            boolean band = spine && (along == 1 || along == length - 2);
            return band ? Ramp.hex("#A88B4A") : cover.at(p.tone() + 0.05 + 0.15 * Pattern.patches(p.x, p.y, p.z, 2, seed));
        });
    }

    /** Pillars of folded hide with heavy scales on the outside. */
    private void legs(Tex t) {
        t.fill("arm_l,haunch_l,fore_l,shank_l", p -> c.skin.at(p.tone() - 0.02 + (p.side() && p.fy % 4 == 3 ? -0.16 : 0) + 0.12 * Pattern.patches(p.x, p.y, p.z, 3, 95)));
        t.fill("foot_l,heel_l", p -> c.skin.at(p.tone() - 0.1 + 0.14 * Pattern.scales(p.u, p.v, 4, 2)));
        t.fill("tail,tail_mid", p -> c.skin.at(p.tone() + 0.2 * Pattern.scales(p.u, p.v, 4, 3)));
        t.fill("claws_l,nails_l", p -> p.fw > 5 && p.fx % 3 == 2 ? 0 : c.horn.at(p.up > 0.5 ? 0.95 : 0.7 - 0.3 * p.fy));
    }

    /** A wrinkled old face: hooded eyes with bags under them, a chipped beak, and a beard of moss. */
    private void head(Tex t) {
        t.fill("neck", p -> c.skin.at(p.tone() - 0.05 + (p.back % 3 == 0 ? -0.18 : p.back % 3 == 1 ? 0.1 : 0)));
        t.fill("brow", p -> c.skin.at(p.tone() + 0.14 + 0.2 * Pattern.scales(p.fx, p.fy, 4, 3)));
        t.fill("brow:top", p -> Pattern.field(p.x / 4, 0, p.z / 5, 90) > 0.5 ? c.moss.at(0.6 + 0.2 * Pattern.scales(p.fx, p.fy, 3, 2)) : Tex.KEEP);
        t.fill("beak,ridge,hook_*", p -> c.horn.at(p.tone() + 0.68 + (p.fy == 0 ? 0.2 : 0) - (p.fy == p.fh - 1 ? 0.35 : 0) + 0.18 * Pattern.patches(p.x, p.y, p.z, 2, 91) - (Pattern.hash(p.u, p.v / 3, 5) > 0.88 ? 0.4 : 0)));
        t.fill("eye_l", p -> c.ember.at(0.6));
        t.pens("k", "#15110C", "e", pen(2), "y", pen(4));
        t.stamp("eye_l", Face.FRONT, 0, 0, "kk", "ye", "ek");
        t.stamp("eye_l", Face.LEFT, 0, 0, "kkk", "eyk", "eek");
        t.stamp("eye_l", Face.TOP, 0, 0, "kk", "kk", "kk");
        t.fill("jaw", p -> p.side() && p.fy == 0 ? Ramp.hex("#1E1A13") : c.skin.at(p.tone() + 0.05 + 0.1 * Pattern.scales(p.u, p.v, 4, 3)));
        t.pens("n", "#15120D");
        t.fill("ridge", p -> c.horn.at(p.tone() + 0.68 + (p.fy == 0 ? 0.2 : 0)));
        t.stamp("beak", Face.FRONT, 0, 2, ".nn....nn.");
        t.fill("tusk_l", p -> c.beak.at(1 - 0.06 * p.fy));
        t.fill("skull:sides", p -> c.skin.at(p.tone() + 0.1 + 0.14 * Pattern.scales(p.fx, p.fy, 4, 3)));
    }
}
