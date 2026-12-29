package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * The first beast, in any of its three shapes: a skin sewn together from every hide with gold thread, over folded paper.
 * This class paints what the shapes have in common; each shape adds its eyes and whatever only it has.
 */
abstract class Hundredhide implements Creature {
    static final Ramp PAPER = Ramp.of("#8E8672", "#B3AB96", "#CBC3AF", "#DDD6C4", "#F4F0E4");
    static final Ramp INK = Ramp.of("#0C0C11", "#14131A", "#1D1C25", "#292833", "#383744");
    static final int GOLD = Ramp.hex("#D9B95C"), POINT = Ramp.hex("#FFD96A");
    /** The hides of the eight beasts, all dulled as if ink had soaked into them. */
    static final Ramp WOLF = hide("#4A3329"), BOAR = hide("#5E3F2D"), EAGLE = hide("#6A5A33"), STORM = hide("#34445A"),
        SHELL = hide("#474E50"), MOLE = hide("#4B4338"), MOTH = hide("#5F5A6B"), STAG = hide("#4F5738");

    private final String id;

    Hundredhide(String id) { this.id = id; }

    @Override public String id() { return id; }

    /** It is one creature with one entry in the journal, so only the wolf, its first shape, gives a picture. */
    @Override public String head() { return "none"; }

    @Override public List<Look> looks() { return List.of(new Look(id, id, id + "_glow", 1)); }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("*", p -> p.box.plane() ? 0 : hair(p, INK));
        shape(t);
        t.pens("k", "#14131A", "p", "#F4F0E4", "d", "#CBC3AF", "g", "#FFD96A/#FFD96A");
        eyes(t);
    }

    /** What only this shape has: its flat sheets, beak, claws and insides. */
    abstract void shape(Tex t);

    /** The eyes, the same in every shape: a ring of ink on paper with a point of gold in it. Pens: k ink, p and d paper, g gold. */
    abstract void eyes(Tex t);

    /** Five tones of one hide colour. */
    private static Ramp hide(String middle) {
        int c = Ramp.hex(middle);
        int[] out = new int[5];
        for (int i = 0; i < 5; i++) {
            double f = 0.55 + 0.22 * i;
            out[i] = 0xFF000000 | (int) Math.min(255, (c >> 16 & 255) * f) << 16 | (int) Math.min(255, (c >> 8 & 255) * f) << 8 | (int) Math.min(255, (c & 255) * f);
        }
        return new Ramp(out);
    }

    /** One pixel of a hide with short hair, rubbed through to the paper along some upper edges. */
    static int hair(Tex.Px p, Ramp hide) {
        if (p.side() && p.fy == 0 && Pattern.field(p.x / 3, p.y / 3, p.z / 3, 77) > 0.6) return PAPER.at(p.tone());
        return hide.at(p.tone() + 0.02 + 0.16 * Pattern.coat(p, 0.7, 6));
    }

    /**
     * Sews two hides together on every box of a selection. The seam runs aslant down the sides and straight over the top, so it
     * meets itself round the corners.
     *
     * @param cut share of the box, from the front, that is made of the first hide
     */
    static void sew(Tex t, String boxes, Ramp first, Ramp second, double cut) {
        t.fill(boxes, p -> {
            int from = p.back - (p.side() ? p.fy / 3 : 0) - (int) (p.fw * cut);
            if (from == 0) return (p.side() ? p.fy : p.fx) % 3 == 0 ? INK.at(0) : GOLD;
            return hair(p, from < 0 ? first : second);
        });
    }

    /** One pixel of a written page: lines of ink words between empty ones, and a margin. */
    static int page(int across, int down, int wide, double tone) {
        boolean word = down % 2 == 1 && across > 0 && across < wide - 1 && Pattern.hash(across / 2, down, 33) > 0.3;
        return word ? INK.at(0.75) : PAPER.at(tone);
    }

    /**
     * Torn strips on a flat sheet, up to four pixels wide: most of ink-black hide, some of written paper, a few with a gold edge.
     *
     * @param across place along the root
     * @param along  distance from the root
     */
    static int strips(int across, int along, int length, int seed) {
        int strip = Math.floorDiv(across, 4), x = Math.floorMod(across, 4);
        double kind = Pattern.hash(strip, 1, seed), end = length * (0.55 + 0.45 * Pattern.hash(strip, 2, seed)) - Math.abs(x - 1.4) * 1.1;
        if (along >= end || x == 3 && along > end * 0.4) return 0;
        if (kind > 0.62) return along % 2 == 1 && x != 0 && Pattern.hash(across, along, seed) > 0.35 ? INK.at(0.8) : PAPER.at(0.85 - 0.3 * along / length);
        return kind < 0.16 && x == 0 ? GOLD : INK.at(0.95 - 0.7 * along / length + (x == 1 ? 0.15 : 0));
    }

    /** Strips that hang down or, for wings and tails seen from above, point to the back. */
    static void hang(Tex t, String boxes) {
        t.fill(boxes, p -> p.face == Face.TOP ? strips(p.fx, p.back, p.fh, p.box.name.length()) : strips(p.face == Face.LEFT ? p.back : p.fx, p.fy, p.fh, p.box.name.length()));
    }
}
