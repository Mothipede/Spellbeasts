package dev.spellbeasts.beast;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

/**
 * The attacks that make sense right now, each with a weight: how much better it fits than the others. One of them is chosen by
 * chance, the better ones more often, and hardly ever one that has just been used. So a creature does what the moment asks
 * for, and still nobody can count its attacks along.
 *
 * <p>{@link Fighter#choose} begins one.
 */
public final class Choice {
    /** What is left of the weight of its last attack, and of the one before that. */
    private static final double JUST_USED = 0.15;
    private static final double USED_BEFORE = 0.6;
    /** What it has not shown yet in this fight comes sooner, so that even a short one has all of it. */
    private static final double NEW = 2;

    private final RandomSource random;
    private final @Nullable Attack last;
    private final @Nullable Attack beforeLast;
    private final Set<Attack> shown;
    private final List<Attack> attacks = new ArrayList<>();
    private final List<Double> weights = new ArrayList<>();
    private double sum;

    Choice(RandomSource random, @Nullable Attack last, @Nullable Attack beforeLast, Set<Attack> shown) {
        this.random = random;
        this.last = last;
        this.beforeLast = beforeLast;
        this.shown = shown;
    }

    /** Adds an attack if it fits. */
    public Choice add(boolean fits, Attack attack, double weight) {
        if (fits) {
            double left = weight * (attack == last ? JUST_USED : attack == beforeLast ? USED_BEFORE : shown.contains(attack) ? 1 : NEW);
            attacks.add(attack);
            weights.add(left);
            sum += left;
        }
        return this;
    }

    /** One of them, or null if none fits. */
    public @Nullable Attack pick() {
        double left = random.nextDouble() * sum;
        for (int i = 0; i < attacks.size(); i++) {
            left -= weights.get(i);
            if (left < 0) {
                return attacks.get(i);
            }
        }
        return null;
    }
}
