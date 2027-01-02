package dev.spellbeasts.beast;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerPlayer;

/** Whoever dies in a fight finds the beast fully healed again three minutes later. The healing itself is in {@link Fighter}. */
public final class Recovery {
    public static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> {
            if (dead instanceof ServerPlayer player) {
                Fighter.onDeathOf(player);
            }
        });
    }

    private Recovery() {
    }
}
