package beasts;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import kit.Creature;
import kit.Model.Face;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** A shapeshifter as itself: a white robe with the colour of its lands and red runes, and an empty hood. {@link Founder} is another. */
public class Shapeshifter implements Creature {
    private static final Ramp CLOTH = Ramp.of("#6A6058", "#8C8278", "#B4AA9E", "#D2CABD", "#EAE4D9", "#FBF8F1");
    private static final Ramp LINING = Ramp.of("#1E0608", "#3A0C10", "#62141A", "#8C1E22", "#B52C2C");
    private static final Ramp SKIN = Ramp.of("#17151C", "#25222C", "#37333F", "#4A4553");
    private static final int SHEEN = 0x50F4EEE2;
    private static final String CLOTHES = "skirt,robe_*,body,cowl,arm_l,sleeve_l,hood,hood_tip,hood_end,rim_*:left+right+top+back";
    /** What only The Founder has. */
    static final List<String> BOSSES = List.of("tail_*", "leg_*", "plume_*", "flame_*", "wing_*", "sword_*", "shell_*");
    private static final List<String> RING = List.of("arc_*", "shard_*");
    /** Trim and glow for each of the lands in Lands.java. */
    private static final Map<String, String[]> LANDS = new LinkedHashMap<>();

    static {
        LANDS.put("red_forest", new String[] {"#4E0E0E", "#861818", "#D62828", "#F0645A", "#D62828", "#FFB4A8"});
        LANDS.put("golden_plains", new String[] {"#6A4E10", "#9C7A1E", "#E8C547", "#FFE48A", "#E8C547", "#FFF6C8"});
        LANDS.put("black_lakes", new String[] {"#17415A", "#236A8E", "#3FA7D6", "#7FD0F0", "#3FA7D6", "#CFF3FF"});
        LANDS.put("caves", new String[] {"#2C2463", "#463C96", "#6A5ACD", "#998CEB", "#6A5ACD", "#E6DAFF"});
        LANDS.put("white_grove", new String[] {"#4E4E5C", "#74748A", "#A9A9B8", "#D4D4E2", "#A9A9C8", "#FFFFFF"});
        LANDS.put("black_spires", new String[] {"#1A1518", "#3A2A28", "#C24E16", "#FF9A4A", "#FF7A1C", "#FFE08A"});
    }

    @Override public String id() { return "shapeshifter"; }

    @Override public List<Look> looks() {
        return LANDS.keySet().stream().map(land -> new Look(land, "shapeshifter_" + land, "shapeshifter_" + land + "_glow", 1)).toList();
    }

    @Override public List<String> hidden(Look look) { return Stream.concat(BOSSES.stream(), RING.stream()).toList(); }

    @Override public void paint(Tex t, Look look, int frame) {
        String[] c = LANDS.get(look.name());
        shapeshifter(t, Ramp.blend(10, c[0], c[1], c[2], c[3]), c[4], c[0]);
    }

    /** @param glow of its eyes, and {@code dim} the rim of it */
    static void shapeshifter(Tex t, Ramp trim, String glow, String dim) {
        robe(t, trim, glow);
        hood(t, trim, glow, dim);
        // What is white of it shines a little, or it would be grey in the dusk of the colosseum.
        t.light(CLOTHES, p -> {
            int at = p.v * t.w + p.u, red = t.base[at] >> 16 & 0xFF, blue = t.base[at] & 0xFF;
            return t.glow[at] == 0 && Math.min(red, blue) > 0x80 && red > blue && t.base[at] >>> 24 != 0 ? SHEEN : Tex.KEEP;
        });
    }

    /** White cloth in long folds, with a hem in its colour and red runes down the front. */
    private static void robe(Tex t, Ramp trim, String glow) {
        t.fill("skirt,robe_*,body,cowl,arm_l,sleeve_l,stole_l", p -> CLOTH.at(p.tone() + 0.22 + (p.side() ? 0.14 * fold(p) : 0)));
        t.fill("robe_front,robe_back,robe_l", p -> {
            if (!p.side()) return p.face == Face.BOTTOM ? 0 : Tex.KEEP;
            int cut = Math.floorMod((int) Math.floor(p.x * 0.9 + p.z * 1.3), 5), end = p.fh - (cut == 1 ? 4 : cut == 2 ? 2 : cut == 4 ? 1 : 0);
            return p.down >= end ? 0 : p.down == end - 1 ? trim.at(p.tone() + 0.1) : p.down == p.fh - 7 ? braid(p, trim) : Tex.KEEP;
        });
        t.fill("sleeve_l", p -> p.face == Face.BOTTOM ? LINING.at(0.3) : p.side() && p.fy > 5 ? braid(p, trim) : Tex.KEEP);
        t.fill("cowl", p -> p.side() && p.fy == 3 ? braid(p, trim) : Tex.KEEP);
        t.fill("sash", p -> braid(p, trim));
        t.fill("stole_l", p -> LINING.at(p.tone() + 0.1));
        t.fill("fore_l,hand_l,fingers_l", p -> SKIN.at(p.tone() + 0.1));
        t.pens("r", "#EE4431/#EE4431", "g", glow + "/" + glow);
        t.stamp("stole_l", Face.FRONT, 0, 0, "", "r.", "rr", ".r", "", "rr", "r.", "rr");
        t.stamp("robe_front", Face.FRONT, 0, 0, "", ".rrrrr.", ".r.....", ".r.rrr.", ".r.r.r.", ".r...r.", ".rrrrr.");
        t.stamp("cowl", Face.FRONT, 0, 0, "", "....gg", "....gg");
    }

    /** Straight heavy folds that run the whole length of the cloth. */
    private static double fold(Tex.Px p) {
        double h = Pattern.hash(p.fx, p.face.ordinal(), p.box.name.length());
        return h > 0.62 ? 1 : h < 0.3 ? -1 : 0;
    }

    /** A band of heavy thread: worn unevenly, with a light stitch now and then. */
    private static int braid(Tex.Px p, Ramp trim) {
        double worn = Pattern.hash(p.fx, p.fy, p.face.ordinal() + p.box.name.length());
        return trim.at(p.tone() + 0.16 * (worn - 0.5) + (Math.floorMod(p.fx + 2 * p.fy, 5) == 0 ? 0.24 : 0));
    }

    /** Nothing in it but dark, and two eyes. */
    private static void hood(Tex t, Ramp trim, String glow, String dim) {
        t.fill("hood,hood_tip,hood_end", p -> CLOTH.at(Math.max(p.tone(), 0.42) + 0.24 + (p.side() ? 0.1 * fold(p) : 0)));
        t.fill("hood:front", p -> Ramp.hex("#050407"));
        // The cloth folds over at the opening. Only what faces forward of that fold is sewn with the colour, and its inside is in the dark.
        t.fill("rim_*", p -> p.face == Face.FRONT ? braid(p, trim) : CLOTH.at(p.tone() + 0.24));
        t.fill("rim_l:right,rim_top:bottom,rim_corner_l:right+bottom", p -> trim.at(0));
        t.pens("w", "#FFFDF2/#FFFDF2", "y", glow + "/" + glow, "d", dim + "/" + dim);
        t.stamp("hood", Face.FRONT, 0, 0, "", "", "", "", "dyw..wyd", ".dy..yd.");
    }
}
