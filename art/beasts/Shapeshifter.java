package beasts;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import kit.Ramp;
import kit.Tex;

/** A shapeshifter as itself: the figure of the Keymaster, without his keys, in white with the colour of its lands. */
public final class Shapeshifter extends Keymaster {
    private static final Ramp BONE = Ramp.of("#6A6058", "#8C8278", "#ADA398", "#CBC2B6", "#E3DCD0", "#F6F1E8");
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

    @Override public String folder() { return "shapeshifter"; }

    @Override public List<Look> looks() {
        return LANDS.keySet().stream().map(land -> new Look(land, "shapeshifter_" + land, "shapeshifter_" + land + "_glow", 1)).toList();
    }

    @Override public void paint(Tex t, Look look, int frame) { paint(t, BONE, LANDS.get(look.name())); }
}
