package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** The first Anvilback, so old that her iron has turned to stone. Moss, books and a glowing crack tell her from her children. */
public final class GrandmotherShell implements Creature {
    private static final Ramp STONE = Ramp.of("#2F3331", "#3D4240", "#4A4F4C", "#575D5A", "#636A64", "#727A70", "#7F8878", "#9AA18D");
    private static final Ramp MOSS = Ramp.of("#3B4627", "#4C5A31", "#5E6D3B", "#6E7F45", "#839353", "#9BA968");
    private static final Ramp SKIN = Ramp.of("#3A3326", "#4C4332", "#5D533D", "#6E6248", "#827558", "#9A8C6C");
    private static final Ramp BELLY = Ramp.of("#6B5A3C", "#8A754F", "#A78F63", "#C2AA7B");
    private static final Ramp HORN = Ramp.of("#26221B", "#3D372C", "#584F3F", "#776C57");
    private static final Ramp EMBER = Ramp.of("#8E2F1C", "#C24A2B", "#E0653F", "#F28E5C", "#FFC58A");
    private static final Ramp PAGES = Ramp.of("#8F8262", "#B5A67F", "#D3C59C");
    /** Book covers, one for each book: faded red, blue, green, brown and purple. */
    private static final String[][] COVERS = {{"#4A211C", "#6E3228", "#8C4636"}, {"#23303F", "#34485C", "#4A6178"}, {"#26382B", "#38513D", "#4D6B50"},
        {"#3E2C1B", "#5C4329", "#7A5C3A"}, {"#33263C", "#4A3957", "#645073"}};

    @Override public String id() { return "grandmother_shell"; }

    /** Seen more from the side in the journal, where the beak doesn't hide the eye and the mouth. */
    @Override public double[] headTurn() { return new double[] {-62, 8}; }

    @Override public List<Look> looks() { return List.of(new Look("grandmother_shell", "grandmother_shell", "grandmother_shell_glow", 1)); }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("*", p -> p.box.plane() ? 0 : SKIN.at(p.tone() + 0.12 * Pattern.scales(p.u, p.v, 4, 3)));
        shell(t);
        moss(t);
        crack(t);
        for (int i = 0; i < COVERS.length; i++) book(t, "book_" + (i + 1) + "*", Ramp.of(COVERS[i]), i);
        legs(t);
        head(t);
    }

    /** Stone plates with growth rings, weathered in patches and chipped along the lower edges. */
    private static void shell(Tex t) {
        t.fill("core,ember", p -> STONE.at(0.05 + 0.25 * p.tone()));
        t.fill("belly", p -> BELLY.at(p.tone() + 0.2 + 0.4 * (Pattern.plate(p.fx, p.fy, p.fw / 2, 11) - 0.45)));
        t.fill("plate_*,skirt_*,crown_*", p -> {
            boolean top = p.box.name.startsWith("crown") && p.up > 0.5;
            // The wide pieces at the front and back are drawn as two plates side by side.
            int wide = p.fw > 20 ? p.fw / 2 : p.fw;
            double ring = Pattern.plate(p.fx, p.fy, wide, p.fh), worn = 0.13 * Pattern.patches(p.x, p.y, p.z, 5, 51);
            return STONE.at((top ? 0.5 : 0.2) + 0.32 * p.tone() + (top ? 0.3 : 0.55) * (ring - 0.3) + worn + 0.06 * Pattern.hash(p.u, p.v, 5));
        });
    }

    /** Moss lies thick on the upper edges, runs down the seams and hangs from the rim in long beards. */
    private static void moss(Tex t) {
        t.fill("plate_*,skirt_*,crown_*", p -> {
            double grown = Pattern.field(p.x / 8, p.y / 11, p.z / 8, 61) + (p.up > 0.9 ? -0.06 : 0.12 - 0.02 * p.fy);
            if (p.up < -0.5 || grown < 0.54) return Tex.KEEP;
            return MOSS.at(grown < 0.58 ? 0.12 : 0.42 + 0.3 * p.up + 0.2 * Pattern.scales(p.u, p.v, 3, 2) + 0.12 * Pattern.patches(p.x, p.y, p.z, 4, 62));
        });
        t.fill("hang_l:left,hang_front:front,hang_back:front", p -> {
            int across = p.face == Face.LEFT ? p.back : p.fx;
            double end = p.fh * (0.25 + 0.75 * Pattern.field(across / 5.0, 0, 0, 63)) + (across % 3 == 1 ? 1.5 : across % 3 == 2 ? -0.5 : 0);
            return p.fy > end ? 0 : MOSS.at(0.6 - 0.09 * p.fy + (across % 3 == 1 ? 0.15 : 0));
        });
        t.fill("tuft_1:front,tuft_1b:left,tuft_2:front,tuft_2b:left", p -> {
            int across = p.face == Face.LEFT ? p.back : p.fx;
            return p.fy < 3 * Pattern.hash(across, 5, p.fw) ? 0 : MOSS.at(0.95 - 0.16 * p.fy);
        });
    }

    /** The crack glows from its floor up its walls, and runs out in thin lines over the plates in front and behind. */
    private static void crack(Tex t) {
        t.light("ember:top", p -> EMBER.at(0.62 + 0.35 * Pattern.patches(p.x, 0, p.z, 2.4, 71)));
        t.fill("ember:top", p -> EMBER.at(0.7));
        t.light("crown_1_l:right,crown_2_l:right,crown_3_l:right,crown_4_l:right,crown_1_r:left,crown_2_r:left,crown_3_r:left,crown_4_r:left",
            p -> p.fy < 1 ? 0 : EMBER.at(0.25 + 0.14 * p.fy));
        // Its edges are rubbed pale where the stone broke, and fine cracks branch off it.
        t.fill("crown_*:top", p -> fromCrack(p) == 0 ? STONE.at(0.98) : branch(p) ? EMBER.at(0.4) : Tex.KEEP);
        t.light("crown_*:top", p -> branch(p) ? EMBER.at(0.7 - 0.1 * fromCrack(p)) : 0);
        t.pens("a", "#C24A2B/#C24A2B", "o", "#E0653F/#E0653F", "y", "#F28E5C/#F28E5C", "k", "#262927");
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
    private static void book(Tex t, String box, Ramp cover, int seed) {
        t.fill(box, p -> {
            // The two broad faces are the covers; the narrow face that looks out of the shell is the spine.
            int thin = Math.min(p.box.w, Math.min(p.box.h, p.box.d));
            boolean broad = p.fw != thin && p.fh != thin, spine = !broad && (p.face == Face.LEFT || p.face == Face.RIGHT || p.face == Face.BACK);
            if (Pattern.field(p.x / 3, p.y / 3, p.z / 3, 80 + seed) > 0.66) return MOSS.at(0.5 + 0.2 * p.up);
            if (!broad && !spine) return PAGES.at((p.fx + p.fy) % 2 == 0 ? 0.35 : 0.75);
            int along = p.fh > p.fw ? p.fy : p.fx, length = Math.max(p.fw, p.fh);
            boolean band = spine && (along == 1 || along == length - 2);
            return band ? Ramp.hex("#A88B4A") : cover.at(p.tone() + 0.05 + 0.15 * Pattern.patches(p.x, p.y, p.z, 2, seed));
        });
    }

    /** Pillars of folded hide with heavy scales on the outside. */
    private static void legs(Tex t) {
        t.fill("arm_l,haunch_l,fore_l,shank_l", p -> SKIN.at(p.tone() - 0.02 + (p.side() && p.fy % 4 == 3 ? -0.16 : 0) + 0.12 * Pattern.patches(p.x, p.y, p.z, 3, 95)));
        t.fill("foot_l,heel_l", p -> SKIN.at(p.tone() - 0.1 + 0.14 * Pattern.scales(p.u, p.v, 4, 2)));
        t.fill("claws_l,nails_l", p -> p.fw > 5 && p.fx % 3 == 2 ? 0 : HORN.at(p.up > 0.5 ? 0.95 : 0.7 - 0.3 * p.fy));
    }

    /** A wrinkled old face: hooded eyes with bags under them, a chipped beak, and a beard of moss. */
    private static void head(Tex t) {
        t.fill("neck", p -> SKIN.at(p.tone() - 0.05 + (p.back % 3 == 0 ? -0.18 : p.back % 3 == 1 ? 0.1 : 0)));
        t.fringe("wattle:left", SKIN, true, 0.45);
        t.fill("brow,nape", p -> SKIN.at(p.tone() + 0.14 + 0.2 * Pattern.scales(p.fx, p.fy, 4, 3)));
        t.fill("brow:top,nape:top", p -> Pattern.field(p.x / 4, 0, p.z / 5, 90) > 0.5 ? MOSS.at(0.6 + 0.2 * Pattern.scales(p.fx, p.fy, 3, 2)) : Tex.KEEP);
        t.fill("beak,hook", p -> HORN.at(p.tone() + 0.32 + 0.12 * Pattern.patches(p.x, p.y, p.z, 2, 91)));
        t.fill("jaw", p -> p.side() && p.fy == 0 ? Ramp.hex("#1E1A13") : SKIN.at(p.tone() + 0.05 + 0.1 * Pattern.scales(p.u, p.v, 4, 3)));
        t.fill("beard:front,beard_mid:front,beard_side_l:left,beard_side_r:left", p -> {
            int across = p.face == Face.LEFT ? p.back : p.fx;
            // Longest in the middle of the chin, in strands of three pixels.
            double end = p.fh - 0.9 * Math.abs(across - p.fw / 2.0 + 0.5) - 2.5 * Pattern.hash(across / 2, p.fh, 92) - (across % 3 == 2 ? 1 : 0);
            return p.fy > end ? 0 : MOSS.at(0.75 - 0.07 * p.fy + (across % 3 == 1 ? 0.15 : across % 3 == 2 ? -0.18 : 0));
        });
        t.pens("k", "#1D1912", "e", "#E0653F/#E0653F", "y", "#FFC58A/#FFC58A", "l", "#827558", "b", "#3A3326", "n", "#15120D");
        t.flanks("skull", 0, 1, "kkkkk", "lllll", "eyek.", "kkkb.", ".bb..");
        t.stamp("skull", Face.FRONT, 0, 1, "kkk........kkk", "lll........lll", "eek........kee", "kkb........bkk", "bb..........bb");
        t.flanks("beak", 1, 1, "nn");
    }
}
