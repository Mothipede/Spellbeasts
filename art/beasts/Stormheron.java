package beasts;

import java.util.List;
import kit.Ramp;
import kit.Tex;

/**
 * The Storm Heron has the shape and the colours of the first one, Long Thunder: ragged wings that hang behind it like a coat, and
 * seven long quills on its nape. The second skin is black as night. A rare one is white as a flash, with black flight feathers, and
 * the lightning that has struck it never went out: its burns and quills glow gold all the time.
 */
public final class Stormheron extends LongThunder {
    private static final Colours NIGHT = new Colours(Ramp.blend(7, "#07080B", "#14171D", "#2F3540"), Ramp.blend(4, "#050608", "#1B1F27"),
        Ramp.blend(5, "#1B1F27", "#343B47", "#566070"), Ramp.of("#26262C", "#3A3A42", "#50505A", "#6A6A75"), Ramp.of("#17171B", "#26262C", "#34343C", "#45454E"));
    private static final Colours FLASH = new Colours(Ramp.of("#A9A5A6", "#C6C3C2", "#DBD8D5", "#EAE8E4", "#F4F2EE", "#FBFAF7", "#FFFFFF"),
        Ramp.of("#0C0B10", "#1A181F", "#2A2731", "#3D3946"), Ramp.of("#C9AE72", "#E3D2A6", "#F3EACF", "#FCF8EA", "#FFFFFF"),
        Ramp.of("#1A1416", "#2C2226", "#43343A", "#5E4A50"), Ramp.of("#1A1618", "#2A2428", "#3B3338", "#51464C"),
        Ramp.of("#7A4300", "#C27A08", "#FFC02E", "#FFE48A", "#FFFBE6"), true);

    @Override public String id() { return "stormheron"; }

    @Override public List<Look> looks() {
        return List.of(new Look("stormheron", "stormheron", "stormheron_glow", 4), new Look("calling", "stormheron", "stormheron_calling_glow", 4),
            new Look("asleep", "stormheron_asleep", "stormheron_asleep_glow", 1),
            new Look("b", "stormheron_b", "stormheron_b_glow", 4), new Look("b_calling", "stormheron_b", "stormheron_b_calling_glow", 4),
            new Look("b_asleep", "stormheron_b_asleep", "stormheron_b_asleep_glow", 1),
            new Look("rare", "stormheron_rare", "stormheron_rare_glow", 4), new Look("rare_calling", "stormheron_rare", "stormheron_rare_calling_glow", 4),
            new Look("rare_asleep", "stormheron_rare_asleep", "stormheron_rare_asleep_glow", 1));
    }

    @Override public void paint(Tex t, Look look, int frame) {
        Colours colours = look.name().startsWith("b") ? NIGHT : look.name().startsWith("rare") ? FLASH : STORM;
        paint(t, colours, look.name().endsWith("calling"), look.name().endsWith("asleep"), frame);
    }
}
