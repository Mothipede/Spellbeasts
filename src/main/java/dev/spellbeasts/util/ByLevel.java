package dev.spellbeasts.util;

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
}
