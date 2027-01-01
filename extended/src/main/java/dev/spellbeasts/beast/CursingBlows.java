package dev.spellbeasts.beast;

import dev.spellbeasts.config.ExtendedConfig;
import dev.spellbeasts.curse.DeathCurse;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerPlayer;

/** Every blow of a curse beast adds to its curse on that player. Whoever dies of one keeps the curse until they win. */
public final class CursingBlows {
    public static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, dealt, taken, blocked) -> {
            if (victim instanceof ServerPlayer player && taken > 0 && source.getEntity() instanceof BeastEntity beast
                    && BeastTraits.of(beast.beastType()).curse() && !beast.isBorrowed()) {
                DeathCurse.prolong(player, beast.beastType(), (int) Math.round(ExtendedConfig.get().curseMinutesPerBlow * 60 * 20));
            }
        });
    }

    private CursingBlows() {
    }
}
