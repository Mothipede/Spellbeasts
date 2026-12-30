package dev.spellbeasts.beast;

import dev.spellbeasts.item.BoundBeast;
import org.jspecify.annotations.Nullable;

/** Somebody besides a beast who has a power that a hot weapon can take. */
public interface HoldsPower {
    /** What the weapon gets, or null if there is nothing to take. */
    @Nullable BoundBeast powerToTake();
}
