package beasts;

import java.util.List;
import kit.Ramp;
import kit.Tex;

/**
 * A rare Stormheron has the shape and the colours of the first one, Long Thunder: ragged wings that hang behind it like a coat, and
 * seven long quills on its nape. The second skin is black as night. The game draws it in place of the usual model.
 */
public final class StormheronRare extends LongThunder {
    private static final Colours NIGHT = new Colours(Ramp.blend(7, "#07080B", "#14171D", "#2F3540"), Ramp.blend(4, "#050608", "#1B1F27"),
        Ramp.blend(5, "#1B1F27", "#343B47", "#566070"), Ramp.of("#26262C", "#3A3A42", "#50505A", "#6A6A75"), Ramp.of("#17171B", "#26262C", "#34343C", "#45454E"));

    @Override public String id() { return "stormheron_rare"; }

    @Override public String folder() { return "stormheron"; }

    @Override public List<Look> looks() {
        return List.of(new Look("rare", "stormheron_rare", "stormheron_rare_glow", 4), new Look("rare_calling", "stormheron_rare", "stormheron_rare_calling_glow", 4),
            new Look("rare_asleep", "stormheron_rare_asleep", "stormheron_rare_asleep_glow", 1),
            new Look("rare_b", "stormheron_rare_b", "stormheron_rare_b_glow", 4), new Look("rare_b_calling", "stormheron_rare_b", "stormheron_rare_b_calling_glow", 4),
            new Look("rare_b_asleep", "stormheron_rare_b_asleep", "stormheron_rare_b_asleep_glow", 1));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        paint(t, look.name().startsWith("rare_b") ? NIGHT : STORM, look.name().endsWith("calling"), look.name().endsWith("asleep"), frame);
    }
}
