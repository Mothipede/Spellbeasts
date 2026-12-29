package beasts;

import java.util.List;
import kit.Creature;
import kit.Pattern;
import kit.Ramp;
import kit.Tex;

/** A boulder out of the Ink Fen, as weathered as the shell it was thrown from. */
public final class RollingStone implements Creature {
    private static final Ramp STONE = Ramp.of("#33342F", "#46483F", "#5B5D52", "#727467", "#8B8C7E"), MOSS = Ramp.of("#2E3A20", "#40502B", "#55683A", "#6E7F45");

    @Override public String id() { return "rolling_stone"; }

    @Override public List<Look> looks() { return List.of(new Look("stone", "rolling_stone", null, 1)); }

    @Override public void paint(Tex t, Look look, int frame) {
        t.fill("*", p -> {
            // It turns over, so every side gets the same light: only rubbed edges and the notches between them differ.
            boolean edge = p.fx == 0 || p.fy == 0 || p.fx == p.fw - 1 || p.fy == p.fh - 1;
            double tone = 0.62 - 0.5 * p.shade + (edge ? 0.14 : 0) + 0.22 * Pattern.patches(p.x, p.y, p.z, 3.4, 12);
            // Moss grew over the end that lay in the shade, thinner towards the middle.
            double moss = Pattern.field(p.x / 4, p.y / 4, p.z / 4, 8) + 0.07 * p.x;
            return moss > 0.85 ? MOSS.at(tone) : STONE.at(tone);
        });
    }
}