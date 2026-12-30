package beasts;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** The three Binders. They share one texture, and each look only hides the gear of the other two. */
public final class Binder implements Creature {
    private static final Ramp COAT = Ramp.of("#201C24", "#2E2A33", "#3B3643", "#4B4454", "#60576B", "#7A7085");
    private static final Ramp TRIM = Ramp.of("#4E1A1C", "#6E2426", "#8A2F2F", "#A6453E");
    /** The second skin: tanned leather with bottle-green edges and a mask of old bronze. */
    private static final Ramp TANNED = Ramp.of("#1F1712", "#2E231B", "#403126", "#554234", "#6E5845", "#8B735C");
    private static final Ramp GREEN = Ramp.of("#14302A", "#1F473C", "#2C6251", "#418068");
    private static final Ramp BRONZE = Ramp.of("#30261A", "#4B3C26", "#665334", "#806A44", "#9C8559", "#BCA678");
    private static final Ramp IRON = Ramp.of("#2F3336", "#44494D", "#5A5F63", "#6C7074", "#848A8E", "#A3A9AD");
    private static final Ramp LEATHER = Ramp.of("#2C1E18", "#443025", "#5C4232", "#775741", "#927053");
    private static final Ramp PAPER = Ramp.of("#9C8D6C", "#BFAF8A", "#DBCDA8", "#EFE5C8");
    private static final Ramp FEATHER = Ramp.of("#BDBBB3", "#E4E2DB", "#F8F7F2", "#FFFFFF");
    private static final Ramp BOOK_RED = Ramp.of("#3D1718", "#5A2122", "#772D2B", "#93423A"), BOOK_GREEN = Ramp.of("#1F2A22", "#2E3D31", "#3F5342", "#567059");

    /** The colours of the look that is being painted. */
    private Ramp coat;
    private Ramp trim;
    private Ramp plate;
    private Ramp cover;

    @Override public String id() { return "binder"; }

    @Override public List<Look> looks() {
        return List.of(new Look("catcher", "binder", "binder_glow", 1), new Look("guard", "binder", "binder_glow", 1), new Look("scribe", "binder", "binder_glow", 1),
            new Look("burning", "binder", "binder_glow", 1), new Look("catcher b", "binder_b", "binder_b_glow", 1), new Look("guard b", "binder_b", "binder_b_glow", 1),
            new Look("scribe b", "binder_b", "binder_b_glow", 1));
    }

    /** The gear of the other two. The Scribe's roll of paper is only there while he burns it. */
    @Override public List<String> hidden(Look look) {
        boolean burning = look.name().equals("burning");
        String kind = burning ? "scribe" : look.name().split(" ")[0];
        List<String> hidden = new ArrayList<>(Stream.of("catcher", "guard", "scribe").filter(k -> !k.equals(kind)).map(k -> k + "_*").toList());
        if (!burning) hidden.addAll(List.of("scribe_torch", "scribe_blaze*"));
        return hidden;
    }

    @Override public void paint(Tex t, Look look, int frame) {
        boolean second = look.base().equals("binder_b");
        coat = second ? TANNED : COAT;
        trim = second ? GREEN : TRIM;
        plate = second ? BRONZE : IRON;
        cover = second ? GREEN : BOOK_RED;
        coat(t);
        mask(t);
        catcher(t);
        guard(t);
        scribe(t);
    }

    /** Heavy cloth in long folds: a lit ridge with a dark valley beside it, wandering a little on the way down. */
    private static double folds(Tex.Px p, int seed) {
        int x = p.fx + (Pattern.hash(p.box.name.length(), Math.floorDiv(p.fy + 2, 5), seed) > 0.6 ? 1 : 0);
        double h = Pattern.hash(x, p.face.ordinal(), seed);
        return h > 0.66 ? 0.9 : h < 0.3 ? -0.9 : 0;
    }

    /** The long coat with its red edges, chain belt, gloves and boots. */
    private void coat(Tex t) {
        t.fill("pelvis,waist,chest,mantle,tail_*,arm_l,fore_l,cuff_l", p -> coat.at(p.tone() + 0.05 + 0.01 * (p.y - 14) + (p.side() ? 0.15 * folds(p, 3) : 0)));
        t.fill("cuff_l,mantle", p -> p.side() && p.down == p.fh - 1 ? trim.at(p.tone() + (p.fx % 3 == 0 ? 0.25 : 0.1)) : Tex.KEEP);
        t.fill("cuff_l:top+bottom", p -> coat.step(0));
        t.fill("tail_front_l,tail_side_l,tail_back_l", p -> {
            if (!p.side()) return p.face == Face.BOTTOM ? 0 : coat.step(1);
            int fray = Math.floorMod((int) Math.floor(Math.abs(p.x) + Math.abs(p.z) * 0.7), 4);
            if (p.down >= p.fh - (fray == 1 ? 2 : fray == 3 ? 1 : 0)) return 0;
            boolean hem = p.down >= p.fh - (fray == 1 ? 4 : 3), edge = p.box.name.equals("tail_front_l") && p.face == Face.FRONT && p.fx == 0;
            return edge ? trim.at(p.tone() + 0.1) : hem ? coat.at(p.tone() - 0.32) : Tex.KEEP;
        });
        t.pens("t", hex(trim, 2), "T", hex(trim, 3), "d", hex(coat, 0), "b", "#848A8E", "s", "#5C4232", "S", "#443025");
        t.stamp("chest", Face.FRONT, 0, 0, "", "", "", "", "", "..t.dt.b", "...tdt.b", "...tdt..");
        t.stamp("waist", Face.FRONT, 0, 0, "..Tdt.b");
        t.stamp("mantle", Face.FRONT, 0, 0, "...tddt...", "...TddT...", "....tt....");
        // A strap over the shoulder breaks up the plain back.
        t.stamp("chest", Face.BACK, 0, 0, "", "", "Ss......", ".Ss.....", "..Sss...", "....Sss.", "......Ss", ".......S");
        t.fill("belt", p -> p.side() ? IRON.step("5514320".charAt(p.fx % 3 + p.fy * 3) - '0') : LEATHER.step(0));
        t.fill("belt_chain", p -> chain(p.fx - 1, p.fy, p.fh));
        t.fill("hand_l", p -> LEATHER.at(p.tone() - 0.02 + (p.side() && p.fy == 0 ? 0.2 : 0) - (p.side() && p.fy == 2 && p.fx == 1 ? 0.3 : 0)));
        t.fill("thigh_l,shin_l", p -> coat.at(p.tone() - 0.22));
        t.fill("boot_l,boot_top_l", p -> LEATHER.at(p.tone() - 0.12 + (p.box.name.equals("boot_top_l") && p.side() && p.fy == 0 ? 0.3 : 0) + (p.side() && p.box.name.equals("boot_l") && p.fy == 1 ? -0.3 : 0)));
    }

    /** One hanging chain on a flat sheet: links seen from the front and from the side in turn. */
    private static int chain(int x, int y, int h) {
        boolean face = y % 4 < 2;
        if (y >= h || (face ? x < 0 || x > 1 : x != 0)) return 0;
        return IRON.at(face ? (x == 0 ? 0.9 : 0.5) : 0.3);
    }

    private static String hex(Ramp r, int step) { return String.format("#%06X", r.step(step) & 0xFFFFFF); }

    /** The plate with its glowing slit. Dents and a run of rust keep it from looking like a robot's. */
    private void mask(Tex t) {
        // A cloth coif under the plate, held by two straps.
        t.fill("head", p -> p.side() && (p.fy == 2 || p.fy == 5) ? LEATHER.at(p.tone() + 0.12) : coat.at(p.tone() - (p.side() && (p.fy == 3 || p.fy == 6) ? 0.2 : 0.04)));
        t.fill("mask,mask_brow,mask_chin", p -> plate.at(p.tone() + 0.14 + 0.16 * Pattern.patches(p.x, p.y, p.z, 3, 8)));
        t.pens("k", "#17171A", "g", "#D79A3E/#D79A3E", "G", "#F2D27A/#F2D27A", "l", hex(plate, 5), "d", hex(plate, 1), "r", "#6E4A38");
        t.stamp("mask", Face.FRONT, 0, 0, "l......l", ".kkkkkk.", "kgGGGGgk", ".kkkkkk.", "...ld..r", "l..ld..r");
        t.stamp("mask_chin", Face.FRONT, 0, 0, "..ld.r", "d.ld.d", "_dddd_");
        t.stamp("mask_chin", Face.BACK, 0, 0, "......", "......", "_...._");
        t.fill("mask_chin:left+right", p -> p.fy == 2 ? 0 : Tex.KEEP);
    }

    /** Hood, the book that takes, the spare books and the throwing chain. */
    private void catcher(Tex t) {
        t.fill("catcher_hood,catcher_brow,catcher_cheek_l,catcher_tip,catcher_tail", p -> coat.at(p.tone() + 0.1 + 0.16 * Pattern.patches(p.x, p.y * 0.7, p.z, 3.2, 5)));
        t.fill("catcher_brow:front", p -> p.fy == 1 ? trim.at(0.6) : Tex.KEEP);
        t.fill("catcher_cheek_l:front", p -> trim.at(0.55 - 0.06 * p.fy));
        t.fill("catcher_brow:bottom,catcher_cheek_l:right,catcher_hood:front", p -> coat.step(0));
        book(t, "catcher_cover_*,catcher_back", cover);
        t.fill("catcher_page_*", p -> p.face == Face.FRONT ? PAPER.at(0.82 - 0.1 * (p.fx == 0 || p.fx == p.fw - 1 ? 1 : 0)) : PAPER.at(p.side() ? (p.fx & 1) * 0.3 + 0.3 : 0.4 + (p.fx & 1) * 0.2));
        // An empty cage drawn on one page, lines of writing on the other.
        t.pens("i", "#3B2E3A", "r", "#8A2F2F");
        t.stamp("catcher_page_r", Face.FRONT, 0, 0, ".....", ".iii.", "i.i.i", "i.i.i", "i.i.i", "iiiii", "", ".rr..");
        t.stamp("catcher_page_l", Face.FRONT, 0, 0, ".....", "iii..", "", "ii.i.", "", "iiii.", "", "ii...");
        book(t, "catcher_book_l", cover == GREEN ? BOOK_RED : BOOK_GREEN);
        book(t, "catcher_book_r", cover);
        // Two crossed sheets, so that the chain never vanishes edge on.
        t.fill("catcher_chain", p -> chain(p.fx - 1, p.fy + 1, 99));
        t.fill("catcher_chain_side", p -> chain(p.fx - 1, p.fy + 3, 99));
        t.fill("catcher_hook", p -> IRON.at(p.tone() + (p.side() && p.fy == 1 ? -0.25 : 0.1)));
    }

    /** Leather boards with a light edge and iron corners, and pages where a closed book shows them. */
    private static void book(Tex t, String boxes, Ramp cover) {
        t.fill(boxes, p -> {
            boolean rim = p.fx == 0 || p.fy == 0 || p.fx == p.fw - 1 || p.fy == p.fh - 1, corner = (p.fx == 0 || p.fx == p.fw - 1) && (p.fy == 0 || p.fy == p.fh - 1);
            return corner && p.fw > 3 ? IRON.at(0.75) : cover.at(p.tone() + (rim ? 0.18 : -0.04));
        });
        if (boxes.startsWith("catcher_book")) t.fill(boxes + ":top+bottom+back", p -> PAPER.at(0.35 + 0.3 * (p.fx & 1)));
    }

    /** Broad hat, breastplate and shoulder plates, a book cover for a shield and a padlock for a mace. */
    private void guard(Tex t) {
        t.fill("guard_brim,guard_slope,guard_crown,guard_ridge,guard_cuirass,guard_plate_l,guard_plate_low_l", p -> {
            boolean rim = p.side() && p.fy == p.fh - 1 && p.fh > 1;
            return IRON.at(p.tone() - 0.08 + (rim ? -0.25 : 0) + (p.side() && p.fy == 0 ? 0.15 : 0) + 0.12 * Pattern.patches(p.x, p.y, p.z, 3.5, 12));
        });
        t.pens("l", "#A3A9AD", "d", "#2F3336", "t", hex(trim, 2), "T", hex(trim, 3), "s", "#44494D");
        t.stamp("guard_cuirass", Face.FRONT, 0, 0, "l........l", "....ld....", "....ld....", "....ld....", "...l..d...", "tTttTttTtt", "ttTttTttTt", "dsdsdsdsds");
        t.stamp("guard_cuirass", Face.BACK, 0, 0, "", "....ds....", "....ds....", "....ds....", "", "tTttTttTtt", "ttTttTttTt", "dsdsdsdsds");
        t.flanks("guard_cuirass", 0, 5, "tTttTtt", "ttTttTt", "dsdsdsd");
        t.fill("guard_cover", p -> cover.at(p.tone() + 0.05 + 0.16 * Pattern.patches(p.x, p.y, 0, 4, 21)));
        t.fill("guard_cover:back", p -> PAPER.at(0.3 + 0.12 * Pattern.patches(p.x, p.y, 0, 4, 22)));
        t.fill("guard_spine", p -> p.side() && p.fy % 5 == 2 ? LEATHER.at(0.85) : cover.at(p.tone() - 0.1 - (p.side() && p.fy % 5 == 3 ? 0.2 : 0)));
        t.pens("l", "#A3A9AD", "m", "#6C7074", "d", "#44494D", "k", "#17171A", "g", "#B08D3C", "r", hex(cover, 1));
        t.stamp("guard_cover", Face.FRONT, 0, 0, "lllmmmmmmmmll", "llm........ml", "lm..........m", "m...........m", "m..rrrrrrr..m", "m..r.....r..m", "m..r.....r..m", "m..r.....r..m",
            "mmmmmmmmmmmmm", "ddddddddddddd", "m...........m", "m..r.....r..m", "m..r.....r..m", "m..r.....r..m", "m..r.....r..m", "m..rrrrrrr..m", "m...........m", "m...........m", "lm..........m", "llm........md", "dddmmmmmmmmdd");
        t.fill("guard_boss", p -> IRON.at(p.tone() + 0.1));
        t.stamp("guard_boss", Face.FRONT, 0, 0, "l.l", ".k.", ".k.", "d.d");
        t.fill("guard_shaft", p -> LEATHER.at(p.tone() + (p.fy % 4 == 1 ? 0.15 : 0)));
        t.stamp("guard_shackle", Face.FRONT, 0, 0, "_lm_", "l__m", "m__d", "m__d");
        t.fill("guard_lock", p -> IRON.at(p.tone() + (p.fx == 0 || p.fx == p.fw - 1 ? 0.12 : -0.05)));
        t.stamp("guard_lock", Face.FRONT, 0, 1, ".gkg.", ".gkg.", "..k..");
        t.stamp("guard_lock", Face.BACK, 0, 1, ".gkg.", ".gkg.", "..k..");
    }

    /** Tall cap, the desk with its page, ink and candle, the quill, and rolls of paper on his back. */
    private void scribe(Tex t) {
        t.fill("scribe_cap", p -> coat.at(p.tone() + 0.05 + 0.14 * folds(p, 9)));
        t.fill("scribe_cap_band", p -> trim.at(p.tone() + 0.05 + (p.side() && p.fx % 3 == 1 ? 0.2 : 0)));
        t.fill("scribe_board", p -> LEATHER.at(p.tone() + 0.05 + (p.side() ? -0.1 : 0) + (p.fy % 3 == 1 ? 0.12 : 0)));
        t.fill("scribe_page", p -> PAPER.at(p.face == Face.TOP ? 0.85 - (p.fx == 3 || p.fx == 4 ? 0.3 : 0) : 0.3 + 0.2 * (p.fx & 1)));
        t.pens("i", "#3B2E3A", "r", "#8A2F2F");
        t.stamp("scribe_page", Face.TOP, 0, 0, "", ".ii.....", ".....ii.", "iii..ii.", ".....r..", "ii......");
        t.fill("scribe_strap_l", p -> LEATHER.at(p.fy % 3 == 0 ? 0.3 : 0.55));
        t.fill("scribe_candle", p -> PAPER.at(p.fy == 0 ? 0.95 : 0.6));
        t.pens("y", "#F2D27A/#F2D27A", "w", "#FFF3CF/#FFF3CF", "o", "#D79A3E/#D79A3E");
        t.stamp("scribe_flame", Face.FRONT, 0, 0, "y.", "wy", "wo");
        for (Face face : new Face[] {Face.FRONT, Face.BACK}) {
            t.stamp("scribe_blaze", face, 0, 0, "__y___", "__yy__", "_oyy_y", "_ywyyo", "yywwy_", "ywwwyo", "oywwyo", "_oyyo_");
        }
        t.fill("scribe_torch", p -> p.fy < 1 ? Ramp.hex("#2B2018") : p.fy < 3 && p.side() && (p.fx + p.fy) % 2 == 0 ? Ramp.hex("#6B4A2A") : PAPER.at(p.tone() + 0.15 - 0.3 * (p.fx & 1)));
        t.fill("scribe_ink", p -> p.face == Face.TOP ? p.fx == 1 && p.fy == 1 ? Ramp.hex("#0F0E12") : IRON.at(0.5) : IRON.at(p.tone() - (p.fy == 1 ? 0.2 : 0)));
        t.fill("scribe_nib", p -> p.fy == 3 ? Ramp.hex("#0F0E12") : FEATHER.at(0.45));
        // The vane, wide in the middle, with two nicks and a tip that curls back.
        t.fill("scribe_vane:left", p -> {
            int y = p.fy, quill = y < 3 ? 2 : y < 7 ? 1 : 0, from = y < 2 ? quill : 0, to = y == 0 ? 3 : y < 3 ? 4 : y < 8 ? 3 : y < 11 ? 2 : 0;
            if (p.back < from || p.back > to || (y == 5 && p.back == 3) || (y == 9 && p.back == 2)) return 0;
            return FEATHER.at(p.back == quill ? 0.35 : p.back < quill ? 0.95 : 0.65);
        });
        t.fill("scribe_case", p -> LEATHER.at(p.tone() + (p.side() && (p.fy == 1 || p.fy == 7) ? 0.25 : -0.05)));
        t.fill("scribe_scroll_a,scribe_scroll_b", p -> p.face == Face.TOP ? PAPER.at(0.2) : PAPER.at(p.tone() + 0.15 - 0.35 * (p.fx & 1)));
    }
}
