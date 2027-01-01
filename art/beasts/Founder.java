package beasts;

import java.util.ArrayList;
import java.util.List;
import kit.Auras;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * The Founder, the shapeshifter that turns into bosses: the same white robe with red runes as the others, but it crumbles away from its
 * right side, and its eyes are drawn together in pain.
 */
public final class Founder extends Shapeshifter {
    private static final Ramp TRIM = Ramp.blend(10, "#5A0E10", "#8E1C1A", "#C23228", "#EE6A58");
    /** What there is less and less of towards the right. */
    private static final String CRUMBLES = "skirt,robe_*,body,cowl,hood,hood_tip,hood_end,arm_r";
    /** The first rune that the tablet of each of the lands in Lands.java has in gate.py. */
    private static final int[] RUNES = {0, 3, 4, 2, 7, 1};
    /** From whole to gone: so many skins follow each other when it flies to pieces, founder_gone_1 and so on. FounderRenderer counts them too. */
    private static final int GONE = 6;

    @Override public String id() { return "founder"; }

    @Override public List<Look> looks() {
        List<Look> looks = new ArrayList<>(List.of(new Look("usual", "founder", "founder_glow", 1)));
        for (int i = 1; i <= GONE; i++) looks.add(new Look("gone " + i, "founder_gone_" + i, "founder_gone_" + i + "_glow", 1));
        return looks;
    }

    @Override public List<String> hidden(Look look) {
        return List.of("rune_1", "rune_2", "rune_3", "rune_4", "rune_5", "rune_6");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("*", p -> p.face == Face.BOTTOM && p.box.name.startsWith("robe_") ? 0 : cloth(p));
        t.fill("robe_*", p -> {
            int end = p.fh - (int) (Pattern.hash((int) Math.floor((p.x + p.z) / 2), 5, 3) * 4) - (int) (Pattern.hash((int) Math.floor(p.x + p.z), 6, 3) * 2);
            return !p.side() ? Tex.KEEP : p.down >= end ? 0 : p.down == p.fh - 7 ? braid(p, TRIM) : Tex.KEEP;
        });
        t.fill("sash,cuff_l,cowl_hem", p -> p.side() ? braid(p, TRIM) : Tex.KEEP);
        t.fill("rim_top:front,rim_l:front,rim_corner_l:front", p -> braid(p, TRIM));
        t.fill("rim_l:right,rim_top:bottom,rim_corner_l:right+bottom", p -> TRIM.at(0));
        t.fill("fore_l,hand_l,fingers_l", p -> SKIN.at(p.tone() + 0.1));
        t.fill("inside,face", p -> Ramp.hex("#050407"));
        t.pens("r", "#EE4431/#EE4431", "w", "#FFF4EC/#FFF4EC", "d", "#8A3A30");
        t.fill("stole_l", p -> LINING.at(p.tone() + 0.1));
        t.stamp("stole_l", Face.FRONT, 0, 0, "", ".r.", ".rr", "..r", "", "rr.", "r..", "rr.", "", ".rr");
        // Drawn up in the middle.
        t.stamp("face", Face.FRONT, 0, 0, "", "", "", "", "", "..w..w..", ".w....w.", "d......d");
        t.fill("rune_*", p -> 0);
        rune(t, "rune_own", "rrrrrrr", "r......", "r.rrrrr", "r.r...r", "r.r.r.r", "r.rrr.r", "r.....r", "rrrrrrr");
        for (int i = 0; i < RUNES.length; i++) rune(t, "rune_" + (i + 1), Auras.rune(RUNES[i])[1]);
        int gone = look.name().equals("usual") ? 0 : Integer.parseInt(look.name().substring(5));
        t.fill(CRUMBLES, p -> crumbled(p, p.x < 0 ? -p.x / 15 : p.x / 30, gone));
        if (gone > 0) {
            t.fill("arm_l,sleeve_l,cuff_l,fore_l,hand_l,fingers_l,sash,cowl_hem,rim_*,stole_l,inside,face,rune_*", p -> crumbled(p, 0, gone));
            t.light("*", p -> t.base[p.v * t.w + p.u] >>> 24 == 0 ? 0 : Tex.KEEP);
        }
        shine(t, CRUMBLES + ",arm_l,sleeve_l,cuff_l,cowl_hem,rim_*,scrap_*");
    }

    private static int cloth(Tex.Px p) { return CLOTH.at(p.tone() + 0.22 + (p.side() ? 0.14 * fold(p) : 0)); }

    private static void rune(Tex t, String box, String... rows) {
        String[] red = List.of(rows).stream().map(row -> row.replaceAll("[a-c]", "r")).toArray(String[]::new);
        t.stamp(box, Face.FRONT, 0, 0, red);
    }

    /** Holes with a dark edge, more of them the larger {@code most} is, from 0 to 1. */
    private static int crumbled(Tex.Px p, double most, int gone) {
        double holes = gone == 0 ? most + (p.y > 24 ? 0.1 : -0.12) : most * 0.6 + (double) gone / GONE * 0.85;
        double at = 0.75 * Pattern.field(p.x / 2.6, p.y / 2.6, p.z / 2.6, 21) + 0.25 * Pattern.hash((int) Math.floor(p.x + 50), (int) Math.floor(p.y * 3 + p.z * 7), 4);
        return at < holes ? 0 : at < holes + 0.07 ? Ramp.hex("#4A4444") : Tex.KEEP;
    }
}
