package beasts;

import java.util.List;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/**
 * Death's-head moth whose wings stare, with a skull in the hair of its back, ash grey or bark brown. The rings round
 * its eye spots glimmer, so in a dark cave a face hangs behind you, and blaze when it strikes. The rare one has flown
 * into too many flames: black or pale ash, and the hems of its wings still smoulder. They flare up when it beats them.
 */
public final class Hushmoth implements Creature {
    /**
     * The colours of one skin.
     *
     * @param coat  body and upper wings
     * @param under lower wings and the bands between the dark ones on its abdomen
     * @param ring  round the eye spot, and dimmer in the dark
     * @param shine the glint in its eyes
     */
    private record Skin(Ramp coat, Ramp under, int ring, int dim, int shine, int bone) { }

    private static final Ramp ASH = Ramp.of("#2C2833", "#433D4C", "#5C5566", "#787182", "#9790A1", "#BBB4C3");
    private static final Skin GREY = new Skin(ASH, ASH, Ramp.hex("#A79BC9"), Ramp.hex("#7D70A0"), Ramp.hex("#DCD3F5"), Ramp.hex("#D6CFC0"));
    /** What a real death's-head wears: bark above, ochre below. */
    private static final Skin BARK = new Skin(Ramp.of("#1D1512", "#30231C", "#4A372A", "#66503B", "#867054", "#AD9877"),
        Ramp.of("#3B2410", "#65401A", "#936026", "#B98233", "#D6A24A", "#E9C27A"),
        Ramp.hex("#D9A441"), Ramp.hex("#A07028"), Ramp.hex("#F7E3AE"), Ramp.hex("#E0CC9A"));
    private static final Ramp SOOT = Ramp.of("#0E0B0C", "#1A1516", "#292122", "#3B3030", "#51433F", "#6E5C54");
    private static final Skin SINGED = new Skin(SOOT, SOOT, Ramp.hex("#FF8A30"), Ramp.hex("#E0641C"), Ramp.hex("#FFD9A0"), Ramp.hex("#CDBFA6"));
    /** Burnt out to pale ash, like the end of a log. */
    private static final Skin BURNT = new Skin(Ramp.of("#4A4441", "#6B635E", "#8E857D", "#ADA398", "#C9BFB2", "#E2DACD"),
        Ramp.of("#221D1C", "#332C2A", "#4A403C", "#655853", "#83746C", "#A39389"),
        Ramp.hex("#FFB43C"), Ramp.hex("#E8902A"), Ramp.hex("#FFE7B0"), Ramp.hex("#2B2423"));
    private static final Ramp HOOK = Ramp.of("#120F16", "#251F2C", "#473E50", "#8F8698", "#C9C2CC");
    private static final Ramp EMBER = Ramp.of("#6B220A", "#B0400F", "#E8701C", "#FFB04A");
    private static final int SPOT = Ramp.hex("#2A2438"), DEEP = Ramp.hex("#0F0C17"), CHAR = Ramp.hex("#0C090A");

    // Of the look that is being painted.
    private Skin skin;
    private boolean rare, shut, flares;

    @Override public String id() { return "hushmoth"; }

    /** In the journal it lies spread out like a pinned moth, because the face people remember is the one on its wings. */
    @Override public String head() { return "body"; }

    @Override public double[] headTurn() { return new double[] {180, 90}; }

    /**
     * The false moths are told by their shut eye spots, which don't glow. Each "flare" is what lies over a skin while it strikes;
     * its base is the same picture once more.
     */
    @Override public List<Look> looks() {
        return List.of(new Look("usual", "hushmoth", "hushmoth_glow", 1), new Look("b", "hushmoth_b", "hushmoth_b_glow", 1),
            new Look("rare", "hushmoth_rare", "hushmoth_rare_glow", 1), new Look("rare_b", "hushmoth_rare_b", "hushmoth_rare_b_glow", 1),
            new Look("false", "hushmoth_false", null, 1), new Look("b_false", "hushmoth_b_false", null, 1),
            new Look("rare_false", "hushmoth_rare_false", null, 1), new Look("rare_b_false", "hushmoth_rare_b_false", null, 1),
            new Look("flare", "hushmoth", "hushmoth_flare", 1), new Look("b_flare", "hushmoth_b", "hushmoth_b_flare", 1),
            new Look("rare_flare", "hushmoth_rare", "hushmoth_rare_flare", 1),
            new Look("rare_b_flare", "hushmoth_rare_b", "hushmoth_rare_b_flare", 1));
    }

    @Override public List<String> hidden(Look look) {
        return look.name().startsWith("rare") ? List.of() : List.of("streamer_*");
    }

    @Override public void paint(Tex t, Look look, int frame) {
        shut = look.name().endsWith("false");
        rare = look.name().startsWith("rare");
        flares = look.name().endsWith("flare");
        boolean second = look.base().contains("_b");
        skin = rare ? second ? BURNT : SINGED : second ? BARK : GREY;
        body(t);
        face(t);
        t.fill("wing_l:top", p -> upper(p.fx, p.back));
        t.fill("wingtip_l:top", p -> upper(p.fx + 8, p.back));
        t.fill("lower_l:top", p -> lower(p.fx, p.back));
        t.fill("streamer_l:top", p -> rag(p.fx, p.back, p.fw, p.fh));
        skull(t);
        if (shut) return;
        t.light("wing_l:top", p -> lit(p.fx, p.back, upper(p.fx, p.back)));
        t.light("wingtip_l:top", p -> lit(p.fx + 8, p.back, upper(p.fx + 8, p.back)));
        t.light("lower_l:top", p -> smoulders(lower(p.fx, p.back)));
        t.light("streamer_l:top", p -> smoulders(rag(p.fx, p.back, p.fw, p.fh)));
        t.light("eye_l", p -> glint(p) ? flares || rare ? skin.shine : skin.dim : 0);
    }

    /** Soft hair on thorax and ruff, dark bands on the abdomen, and the two hooks it holds its prey with. */
    private void body(Tex t) {
        t.fill("thorax,ruff,head", p -> skin.coat.at(p.tone() + 0.06 + 0.16 * Pattern.coat(p, 0.75, 5)));
        t.fill("abdomen,abdomen_tip", p -> {
            boolean end = p.face == Face.FRONT || p.face == Face.BACK;
            return !end && p.back % 3 == 2 ? skin.coat.at(p.tone() - 0.3) : skin.under.at(p.tone() - 0.02);
        });
        t.fill("rib_l", p -> skin.coat.at(p.tone() - 0.1));
        // A bib that is longest in the middle.
        t.fill("collar:front", p -> p.fy > 3.4 - Math.abs(p.fx - 4) * 0.6 - p.fx % 2 * 0.5 ? 0 : skin.coat.at(0.72 - 0.14 * p.fy));
        t.fill("ruff_front:left", p -> hair(p.fx, p.fh - 1 - p.fy, p.fh));
        t.fill("ruff_side_l:top,tuft:left", p -> hair(p.fy, p.fx, p.fw));
        t.fill("tongue:left", p -> p.back == 2 - p.fy / 3 ? Ramp.hex(p.fy > 3 ? "#D9CFE0" : "#3A3246") : 0);
        t.fill("legs_l:left", p -> p.back % 2 == 0 && p.fy < 4 - p.back / 4 ? skin.coat.at(0.25 - 0.05 * p.fy) : 0);
        // Worn pale towards the points, so that they can be seen coming.
        t.fill("hook_l,sickle_l", p -> HOOK.at(p.tone() + (p.box.name.startsWith("sickle") ? 0.09 * p.down : -0.1)));
        t.fill("thorns_l:left", p -> p.fy % 2 == 0 && p.back == 1 || p.fy % 4 == 0 ? HOOK.at(0.75) : 0);
        // Widest where it begins to bend, like the claw of a mantis.
        t.fill("barb_l:left", p -> p.fy > 2 && p.back >= 5 - p.fy || p.fy % 2 == 0 && p.back == 1 ? HOOK.at(0.45 + 0.1 * p.fy) : 0);
        // A feather: a dark shaft with teeth on both sides, shorter towards the end.
        t.fill("antenna_l:top", p -> p.fx == 2 ? skin.coat.at(0.45) : p.back % 2 == 1 && Math.abs(p.fx - 2) <= (p.back < 3 ? 1 : 2) ? skin.coat.at(0.8) : 0);
    }

    /** A dark mask, and big black eyes under a brow of hair that slants inwards. */
    private void face(Tex t) {
        t.fill("head:front", p -> skin.coat.at(p.fx == 2 ? 0.5 - 0.06 * p.fy : 0.22 - 0.03 * p.fy));
        t.fill("eye_l", p -> glint(p) ? skin.shine : brow(p) ? skin.coat.at(0.62 + 0.1 * p.up) : p.up > 0.3 ? SPOT : DEEP);
    }

    private static boolean brow(Tex.Px p) {
        return p.face == Face.TOP || p.face == Face.FRONT && p.fy < 3 - Math.floor(Math.abs(p.x) - 1.3) - 1
            || p.side() && p.face != Face.FRONT && p.fy == 0 && p.back > 0;
    }

    private static boolean glint(Tex.Px p) {
        return p.face == Face.FRONT && p.fy == 1 && Math.abs(p.x) > 3.2 || p.side() && p.face != Face.FRONT && p.back == 0 && p.fy == 1;
    }

    /** The death's head: a pale skull across the hair of its back, eyes and teeth dark. It is what you see as it dives at you. */
    private void skull(Tex t) {
        int hollow = rare && skin == BURNT ? skin.coat.at(0.95) : DEEP;
        t.fill("thorax:top", p -> {
            String[] rows = {".ssss.", "skssks", "skssks", ".skks.", ".s.ss."};
            char c = rows[Math.clamp(p.back, 0, 4)].charAt(p.fx);
            return c == 's' ? skin.bone : c == 'k' ? hollow : Tex.KEEP;
        });
    }

    /** The tail of a singed lower wing: a torn strip, thinner towards its end, where it still smoulders. */
    private int rag(int across, int along, int wide, int length) {
        double half = wide / 2.0 * (1 - 0.7 * along / length);
        if (Math.abs(across - (wide - 1) / 2.0 - Math.sin(along * 0.7)) > half || Pattern.hash(across, along, 31) > 0.93) return 0;
        boolean edge = Math.abs(across - (wide - 1) / 2.0 - Math.sin(along * 0.7)) > half - 1;
        return along > length - 4 || edge && Pattern.hash(across, along / 2, 12) > 0.55 ? EMBER.at(Pattern.hash(across, along, 5))
            : along > length - 7 || edge ? CHAR : skin.under.at(0.62 - 0.35 * along / length);
    }

    /** One pixel of a ragged fringe, pale at the root. */
    private int hair(int across, int along, int length) {
        return along >= length - (across % 2 == 0 ? 0 : 1) ? 0 : skin.coat.at(0.92 - 0.12 * along);
    }

    /** The hem of a singed wing: embers, and burnt black behind them. */
    private int singe(int a, int b, boolean hem) {
        return hem && Pattern.hash(a, b, 17) > 0.08 ? EMBER.at(0.25 + 0.75 * Pattern.hash(a, b, 5)) : CHAR;
    }

    /** Distance from the middle of the eye spot. */
    private static double spot(int a, int b) { return Math.hypot(a - 11.5, b - 5.5); }

    /**
     * The upper wing: a hooked tip, a hollow outer edge, fine veins, a dark band and the eye spot.
     *
     * @param a pixels from the root outwards
     * @param b pixels from the leading edge backwards
     */
    private int upper(int a, int b) {
        double front = 4.5 * Math.pow(1 - a / 17.0, 1.4), out = b < 7 ? 16.5 - 0.09 * b * b : 12 + 0.55 * (b - 7), hem = 8.6 + 2.8 * Math.min(1, a / 9.0);
        if (b < Math.floor(front) || a > out || b > hem) return 0;
        double r = spot(a, b);
        // Bites out of the hem, and more of them where it has burnt.
        if (r > 3.6 && (a == 5 || a == 15 || rare && (a == 8 || a == 2)) && b > hem - 2) return 0;
        if (r < 3.2) {
            if (shut) return b == 6 && r < 3 ? SPOT : skin.coat.at(b > 6 ? 0.42 : 0.62);
            return r < 1 ? DEEP : r < 2.3 ? (a == 10 && b == 4 ? skin.shine : SPOT) : skin.ring;
        }
        boolean edge = a > out - 1.3 || b > hem - 1;
        if (rare && (edge || b > hem - 2 && Pattern.hash(a, 3, 8) > 0.4)) return singe(a, b, edge);
        double tone = 0.72 - 0.02 * (b - front);
        if (edge) tone -= 0.3;
        else if (Math.abs(a - 5.5 - Math.sin(b * 0.9)) < 0.8) tone -= 0.26;
        else if ((a * 2 + b * 3) % 9 == 0) tone -= 0.12;
        return skin.coat.at(tone);
    }

    /** What shines on the upper wing: the ring and the glint of the open eye, and embers. In a flare the whole eye opens wide. */
    private int lit(int a, int b, int paint) {
        double r = spot(a, b);
        if (a == 10 && b == 4) return skin.shine;
        if (r >= 2.3 && r < 3.2) return flares ? skin.ring : skin.dim;
        if (flares && r >= 1.5 && r < 2.3) return skin.dim;
        return smoulders(paint);
    }

    /** Embers shine by themselves. In a flare even the darkest are bright. */
    private int smoulders(int paint) {
        if (!rare) return 0;
        for (int i = 0; i < 4; i++) if (paint == EMBER.step(i)) return EMBER.step(flares ? i + 2 : i);
        return 0;
    }

    /** The lower wing: a round fan with a scalloped hem and dark bands. */
    private int lower(int a, int b) {
        double r = Math.hypot(a, b * 1.15), edge = 11.6 - (int) (Math.atan2(b, a + 0.5) * 7) % 2;
        if (r > edge || b < 1 - a) return 0;
        if (rare && r > edge - (Pattern.hash(a, b, 9) > 0.5 ? 2.2 : 1.2)) return singe(a, b, r > edge - 1.2);
        return skin.under.at(0.62 - (r > edge - 1.2 ? 0.4 : r > 6.5 && r < 8 ? 0.34 : 0) - ((a * 3 + b * 2) % 7 == 0 ? 0.1 : 0));
    }
}
