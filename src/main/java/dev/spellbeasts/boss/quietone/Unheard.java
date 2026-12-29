package dev.spellbeasts.boss.quietone;

import dev.spellbeasts.boss.Elders;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;

/** The Quiet One's own power as a bound Elder: its owner makes no vibrations, and a Warden doesn't notice them. */
public final class Unheard {
    /** Whether nothing this creature does can be felt by sculk. */
    public static boolean makesNoVibrations(Entity entity) {
        return entity instanceof Player player && Elders.has(player, TheQuietOneModule.TYPE);
    }

    /** Whether this Warden neither hears nor smells the creature. Who has hit it is known to it, until its anger is gone. */
    public static boolean isUnknownTo(Warden warden, Entity entity) {
        return makesNoVibrations(entity) && warden.getLastHurtByMob() != entity && warden.getAngerManagement().getActiveAnger(entity) == 0;
    }

    private Unheard() {
    }
}
