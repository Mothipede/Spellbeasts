package dev.spellbeasts.beast;

import dev.spellbeasts.config.ExtendedConfig;
import dev.spellbeasts.curse.DeathCurse;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerPlayer;

/**
 * Every blow of a curse beast adds to its curse on that player, and dying to one adds more. Nothing ends the curse before its time is
 * up, unless the settings say that a win does.
 */
public final class CursingBlows {
    public static void register() {
        DeathCurse.kinCurseTicks = () -> ExtendedConfig.get().winLiftsCurses ? -1 : ticks(ExtendedConfig.get().curseMinutesPerDeath);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, dealt, taken, blocked) -> {
            if (victim instanceof ServerPlayer player && taken > 0 && source.getEntity() instanceof BeastEntity beast
                    && BeastTraits.of(beast.beastType()).curse() && !beast.isBorrowed()) {
                DeathCurse.prolong(player, beast.beastType(), ticks(ExtendedConfig.get().curseMinutesPerBlow));
            }
        });
    }

    private static int ticks(double minutes) {
        return (int) Math.round(minutes * 60 * 20);
    }

    private CursingBlows() {
    }
}
