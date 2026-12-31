package dev.spellbeasts.power;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.util.Abyss;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.minecraft.core.registries.Registries;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The shared rules about who can be held and thrown, and how far. */
public final class Targets {
    /** Bosses and Binders. Wild beasts count too, without being in the tag. */
    private static final TagKey<EntityType<?>> IGNORES_CONTROL =
            TagKey.create(Registries.ENTITY_TYPE, Spellbeasts.id("ignores_control"));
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
        // A beast that hasn't noticed anyone is left alone, or something meant for enemies would start the fight.
        return mob instanceof Enemy && !(mob instanceof NeutralMob || mob instanceof BeastEntity)
                || mob.getTarget() instanceof Player || mob.getTarget() instanceof BeastEntity beast && beast.isHelper();
    }

    /**
     * Whether anything may hold, stun, slow, rob or confuse this creature. Ask before anything that takes away control.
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

    /** Like {@link #toss}, but never a player who could fall into lava or the void on the way. The blow itself has to do then. */
    public static void tossSafely(LivingEntity creature, Vec3 direction, double speed) {
        if (!(creature instanceof Player && Abyss.isOnTheWay(creature.level(), creature.position(), direction, speed * THROW_LENGTH))) {
            toss(creature, direction, speed);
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

    /** Draws a creature towards this place, every tick a little. It can still walk against it. */
    public static void draw(LivingEntity creature, Vec3 to, double speed) {
        Vec3 way = to.subtract(creature.position()).multiply(1, 0, 1);
        double share = shareOfThrow(creature);
        if (share <= 0 || way.length() < 0.5 || creature instanceof Player player && player.getAbilities().flying) {
            return;
        }
        Vec3 motion = creature.getDeltaMovement();
        if (creature instanceof Player player) {
            // Only its own game knows the speed of a player, so this is what is left of its last step. The numbers are the game's.
            Vec3 step = player.getKnownMovement();
            double slides = player.onGround() ? 0.546 : 0.91;
            motion = new Vec3(step.x * slides, player.onGround() ? 0 : (step.y - 0.08) * 0.98, step.z * slides);
        }
        fling(creature, motion.add(way.normalize().scale(speed * share)));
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
