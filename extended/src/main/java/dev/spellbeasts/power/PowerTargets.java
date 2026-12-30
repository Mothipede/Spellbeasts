package dev.spellbeasts.power;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Fighter;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The shared rules about whom a power may touch, on top of {@link Targets}. */
public final class PowerTargets {
    private static final int MOST_AT_ONCE = 8;
    private static final int THROW_PAUSE = 60;
    /** The game time from which a wild beast or Binder can be thrown again. */
    private static final AttachmentType<Long> NEXT_THROW = AttachmentRegistry.create(Spellbeasts.id("next_throw"));

    /**
     * Whether a power may do this creature any harm: not to pets, villagers, helpers from a book, friends and players that
     * the server protects. Powers don't need to ask. {@link PowerEvents} never gives them such a creature in a hook that
     * harms, and {@link PowerDamage} does nothing to it.
     */
    public static boolean mayHarm(ServerPlayer player, LivingEntity creature) {
        if (creature instanceof Player other) {
            return other != player && player.canHarmPlayer(other) && !player.isAlliedTo(other);
        }
        return !(creature instanceof AbstractVillager || creature instanceof BeastEntity beast && beast.isHelper()
                || creature instanceof OwnableEntity pet && pet.getOwnerReference() != null);
    }

    /**
     * Whether what beasts add to a hit counts only half against this creature. Players, because they fight on equal terms,
     * and bosses, because a sword full of beasts would end a phase before anyone has seen it.
     */
    static boolean takesHalf(LivingEntity creature) {
        return creature instanceof Player || creature.is(ConventionalEntityTypeTags.BOSSES);
    }

    /** The hostile mobs around a point, nearest first, at most 8. For every power that works on an area. */
    public static List<LivingEntity> hostilesNear(ServerLevel level, Vec3 centre, double radius) {
        return hostilesNear(level, centre, radius, creature -> true);
    }

    /** The same for one kind of them only, so that others who are nearer don't take their places. */
    public static List<LivingEntity> hostilesNear(ServerLevel level, Vec3 centre, double radius, Predicate<LivingEntity> kind) {
        return level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(centre, radius * 2, radius * 2, radius * 2),
                        entity -> entity.isAlive() && Targets.isHostile(entity) && kind.test(entity) && entity.position().distanceTo(centre) <= radius)
                .stream()
                .sorted(Comparator.comparingDouble(entity -> entity.distanceToSqr(centre)))
                .limit(MOST_AT_ONCE)
                .toList();
    }

    /**
     * Whether a power may throw or pull this creature now. If so, that counts as done. Wild beasts and Binders can only be
     * moved every 3 seconds, and never while they wind up: a shield must not be a way round every attack. The Razorback is
     * all about throwing, so it doesn't ask.
     */
    public static boolean tryThrow(LivingEntity creature) {
        if (creature.is(ConventionalEntityTypeTags.BOSSES)) {
            return false;
        }
        if (creature instanceof Fighter fighter) {
            long now = fighter.level().getGameTime();
            if (fighter.isWindingUp() || now < fighter.getAttachedOrElse(NEXT_THROW, 0L)) {
                return false;
            }
            fighter.setAttached(NEXT_THROW, now + THROW_PAUSE);
        }
        return true;
    }

    private PowerTargets() {
    }
}
