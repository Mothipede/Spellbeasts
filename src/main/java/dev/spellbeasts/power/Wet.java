package dev.spellbeasts.power;

import dev.spellbeasts.Spellbeasts;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.LivingEntity;

/**
 * Who is wet: whoever is in water or rain, and for a while whoever a wave has hit. The powers of water and ice ask this, so
 * that it means the same for both.
 */
public final class Wet {
    /** The game time until which a creature drips after a wave. Not saved: it dries in seconds. */
    private static final AttachmentType<Long> DRIPS_UNTIL = AttachmentRegistry.create(Spellbeasts.id("drips_until"));

    public static boolean isWet(LivingEntity creature) {
        return creature.isInWaterOrRain() || creature.level().getGameTime() < creature.getAttachedOrElse(DRIPS_UNTIL, 0L);
    }

    /** Makes a creature wet for this many ticks, which also puts out a fire on it. */
    public static void soak(LivingEntity creature, int ticks) {
        creature.setAttached(DRIPS_UNTIL, creature.level().getGameTime() + ticks);
        creature.clearFire();
    }

    private Wet() {
    }
}
