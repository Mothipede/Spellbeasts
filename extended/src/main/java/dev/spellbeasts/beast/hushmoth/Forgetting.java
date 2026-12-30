package dev.spellbeasts.beast.hushmoth;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.power.Targets;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.warden.Warden;

/** Mobs that have forgotten a player for a moment. Until then, or until that player strikes them, they can't attack them. */
public final class Forgetting {
    /** Not saved: after a restart every mob remembers. */
    private static final AttachmentType<Forgotten> TYPE = AttachmentRegistry.create(Spellbeasts.id("forgotten"));

    /** Whom a mob has forgotten, and the game time at which that ends. */
    private record Forgotten(UUID player, long until) {
    }

    public static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, dealt, taken, blocked) -> {
            Forgotten forgotten = victim.getAttached(TYPE);
            // What a beast does on its own is no blow: a Razorback in the same shield would undo the forgetting at once.
            if (forgotten != null && !source.is(PowerDamage.BEAST_POWER) && source.getEntity() != null && source.getEntity().getUUID().equals(forgotten.player)) {
                victim.removeAttached(TYPE);
            }
        });
    }

    /** The Warden is left out because it goes by its anger, not by the rules that all other mobs share. */
    static boolean canForget(Mob mob) {
        return Targets.canControl(mob) && !(mob instanceof Warden);
    }

    /** Returns false if this creature can't be made to forget. */
    static boolean forget(Mob mob, ServerPlayer player, int ticks) {
        if (!canForget(mob) || !(mob.level() instanceof ServerLevel level)) {
            return false;
        }
        mob.setAttached(TYPE, new Forgotten(player.getUUID(), level.getGameTime() + ticks));
        if (mob.getTargetUnchecked() == player) {
            // Otherwise it would go on as if nothing had happened once the time is over.
            mob.setTarget(null);
        }
        level.sendParticles(ParticleTypes.WHITE_ASH, mob.getX(), mob.getEyeY(), mob.getZ(), 12, 0.3, 0.2, 0.3, 0);
        return true;
    }

    /** Asked by the game whenever a mob looks for someone to attack or checks the target it has. */
    public static boolean hasForgotten(LivingEntity mob, LivingEntity target) {
        Forgotten forgotten = mob.getAttached(TYPE);
        return forgotten != null && forgotten.player.equals(target.getUUID()) && mob.level().getGameTime() < forgotten.until;
    }

    private Forgetting() {
    }
}
