package dev.spellbeasts.boss.oldcinder;

import dev.spellbeasts.boss.Elders;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Old Cinder's own power as a bound Elder: fire and lava can't hurt its owner, who swims in lava as in water. */
public final class LavaSwimming {
    /** How far its owner sees through lava, in blocks. */
    public static final float SIGHT = 16;

    static void register() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) ->
                !source.is(DamageTypeTags.IS_FIRE) || !isAtHomeInLava(victim));
    }

    /** Whether lava is like water to this creature. Works on both sides. */
    public static boolean isAtHomeInLava(Entity entity) {
        return entity instanceof Player player && Elders.has(player, OldCinderModule.TYPE);
    }

    private LavaSwimming() {
    }
}
