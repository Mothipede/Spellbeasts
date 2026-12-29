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
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The shared rules about whom a power may touch. */
public final class Targets {
    /** Bosses and Binders. Wild beasts count too, without being in the tag. */
    private static final TagKey<EntityType<?>> IGNORES_CONTROL =
            TagKey.create(Registries.ENTITY_TYPE, Spellbeasts.id("ignores_control"));
    private static final int MOST_AT_ONCE = 8;
    private static final int THROW_PAUSE = 60;
    /** The game time from which a wild beast or Binder can be thrown again. */
    private static final AttachmentType<Long> NEXT_THROW = AttachmentRegistry.create(Spellbeasts.id("next_throw"));
    /** On flat ground, a creature lands about this many times the speed of {@link #toss} away. */
    public static final double THROW_LENGTH = 7;

    /**
     * Whether this mob is a threat: always hostile, or after a player or their helper right now. Never true for players, pets
     * and villagers.
     */
    public static boolean isHostile(LivingEntity entity) {
        if (!(entity instanceof Mob mob) || entity instanceof BeastEntity beast && beast.isHelper()
                || entity instanceof OwnableEntity pet && pet.getOwnerReference() != null) {
            return false;
        }
        // A beast that hasn't noticed anyone is left alone, or a power would start the fight.
        return mob instanceof Enemy && !(mob instanceof NeutralMob || mob instanceof BeastEntity)
                || mob.getTarget() instanceof Player || mob.getTarget() instanceof BeastEntity beast && beast.isHelper();
    }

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
                        entity -> entity.isAlive() && isHostile(entity) && kind.test(entity) && entity.position().distanceTo(centre) <= radius)
                .stream()
                .sorted(Comparator.comparingDouble(entity -> entity.distanceToSqr(centre)))
                .limit(MOST_AT_ONCE)
                .toList();
    }

    /**
     * Whether a power may hold, stun, slow, rob or confuse this creature. Ask before anything that takes away control.
     * Damage is always allowed.
     */
    public static boolean canControl(LivingEntity entity) {
        return !(entity instanceof Player) && !(entity instanceof BeastEntity) && !entity.is(IGNORES_CONTROL);
    }

    /** Keeps the creature on the spot, if {@link #canControl} allows it. */
    public static boolean hold(LivingEntity entity, int ticks) {
        // Slowness of this strength takes away more than all of its speed.
        return canControl(entity) && entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 9, false, false));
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

    /**
     * Throws a creature along the ground in this direction, and a little up. Wild beasts and Binders fly a third as fast,
     * bosses don't move at all.
     *
     * @param speed blocks a tick; see {@link #THROW_LENGTH}
     */
    public static void toss(LivingEntity creature, Vec3 direction, double speed) {
        double left = speed * shareOfThrow(creature);
        if (left > 0) {
            Vec3 flat = direction.multiply(1, 0, 1).normalize().scale(left);
            fling(creature, new Vec3(flat.x, Math.min(0.4, left / 2), flat.z));
        }
    }

    /**
     * Throws a creature straight up, without stopping the way it was going. For wild beasts, Binders and bosses the same
     * shares count as for {@link #toss}.
     *
     * @param height blocks, for one that gives no resistance
     */
    public static void lift(LivingEntity creature, double height) {
        double speed = speedUp(creature, height) * shareOfThrow(creature);
        if (speed > 0) {
            Vec3 motion = creature.getDeltaMovement();
            fling(creature, new Vec3(motion.x, speed, motion.z));
        }
    }

    /** The upward speed that carries this creature about this many blocks high. */
    public static double speedUp(LivingEntity creature, double height) {
        return Math.sqrt(2 * creature.getAttributeValue(Attributes.GRAVITY) * height);
    }

    /** The part of a throw that this creature doesn't resist, 0 to 1. */
    private static double shareOfThrow(LivingEntity creature) {
        double share = creature.is(ConventionalEntityTypeTags.BOSSES) ? 0
                : creature instanceof Player || canControl(creature) ? 1 : 1 / 3.0;
        return share * (1 - creature.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
    }

    private static void fling(LivingEntity creature, Vec3 motion) {
        creature.setDeltaMovement(motion);
        // Players move themselves, so they have to be told.
        creature.syncVelocity = true;
    }

    private Targets() {
    }
}
