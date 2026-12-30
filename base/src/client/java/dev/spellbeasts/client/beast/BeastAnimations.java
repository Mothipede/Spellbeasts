package dev.spellbeasts.client.beast;

import java.util.Map;
import net.minecraft.client.animation.AnimationDefinition;
import org.jspecify.annotations.Nullable;

/**
 * The movements of one beast.
 *
 * @param run     used instead of walking at high speed, or null
 * @param open    loops while it is open
 * @param death   20 ticks; replaces the vanilla fall on its side
 * @param attacks one for each attack, by its name; others in it are never played as an attack
 * @param eat     loops while it eats its bait; null if it has none
 * @param sleep   loops while it sleeps; null if it never does
 */
public record BeastAnimations(AnimationDefinition idle, Gait walk, @Nullable Gait run, AnimationDefinition open,
                              AnimationDefinition death, Map<String, AnimationDefinition> attacks,
                              @Nullable AnimationDefinition eat, @Nullable AnimationDefinition sleep) {
    /** For Binders, bosses and others that never eat or sleep. */
    public BeastAnimations(AnimationDefinition idle, Gait walk, @Nullable Gait run, AnimationDefinition open,
                           AnimationDefinition death, Map<String, AnimationDefinition> attacks) {
        this(idle, walk, run, open, death, attacks, null, null);
    }

    /** For the usual case: each movement has its usual name in the model file, and each attack its own name. */
    public static BeastAnimations of(Map<String, AnimationDefinition> all, Gait walk, @Nullable Gait run) {
        return new BeastAnimations(all.get("idle"), walk, run, all.get("open"), all.get("death"), all, all.get("eat"), all.get("sleep"));
    }

    /** The same, for one that never runs. */
    public static BeastAnimations of(Map<String, AnimationDefinition> all, Gait walk) {
        return of(all, walk, null);
    }

    /**
     * A way of walking, with the numbers from the {@code step} lines of the model file.
     *
     * @param stride how far a foot moves while it is on the ground, in pixels
     * @param duty   the part of the cycle that a foot is on the ground
     */
    public record Gait(AnimationDefinition cycle, float stride, float duty) {
        /** How many blocks one cycle carries it. */
        float blocks() {
            return stride / duty / 16;
        }
    }
}
