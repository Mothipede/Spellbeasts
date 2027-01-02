package dev.spellbeasts.util;

import java.math.BigDecimal;

/** A number for each beast level, I to VII, written the way the tables in {@code docs/POWERS.md} are. */
public record ByLevel(float... values) {
    public ByLevel {
        if (values.length != 7) {
            throw new IllegalArgumentException("Expected 7 numbers, one for each level, but got " + values.length);
        }
    }

    public float at(int level) {
        return values[level - 1];
    }

    /** The number for a tooltip: "3" or "2.5", never "3.0". */
    public String text(int level) {
        return new BigDecimal(Float.toString(at(level))).stripTrailingZeros().toPlainString();
    }

    /** The number for a tooltip that shows this part of a whole in percent: 24 for 0.24. */
    public int percent(int level) {
        return Math.round(at(level) * 100);
    }
}
