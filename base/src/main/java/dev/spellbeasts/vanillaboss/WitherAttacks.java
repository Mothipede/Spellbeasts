package dev.spellbeasts.vanillaboss;

import dev.spellbeasts.beast.DifficultyScale;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.WarningParticles;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What the Wither does besides its vanilla fight: a dash through its target, a fan of skulls to slip between, and, once its
 * armour is up at half health, a trail of graves that open underfoot. At that moment it also calls three wither skeletons, and
 * three more each time it has been without them for a while.
 */
public final class WitherAttacks {
    /** One of its new attacks. */
    public enum Kind { DASH, FAN, GRAVES }

    private static final int PAUSE = 110;
    private static final int PAUSE_WHEN_POWERED = 80;
    private static final double SIGHT = 30;

    private static final int DASH_WIND_UP = 26;
    /** The aim is fixed this long before it goes. */
    private static final int AIM_FIXED = 6;
    private static final int DASH_TICKS = 16;
    private static final double DASH_SPEED = 1.3;
    private static final float DASH_DAMAGE = 11;

    private static final int FAN_WIND_UP = 20;
    private static final int BETWEEN_FANS = 14;
    private static final int SKULLS = 5;
    private static final float DEGREES_BETWEEN = 16;

    private static final int GRAVES = 4;
    private static final int GRAVE_WIND_UP = 26;
    private static final int BETWEEN_GRAVES = 14;
    private static final float GRAVE_RADIUS = 1.8F;
    private static final float GRAVE_DAMAGE = 5;
    /** On Hard. Shorter on the easier difficulties. */
    private static final int GRAVE_WITHER_TICKS = 100;

    private static final int SKELETONS = 3;
    /** Between the end of the last skeleton and the next call. */
    private static final int CALL_PAUSE = 600;
    private static final int LOOKS_EVERY = 20;
    /** A skeleton further away is lost. It no longer keeps the Wither from calling new ones. */
    private static final double LOST = 40;

    private final WitherBoss wither;
    private final GroundMarks graves = new GroundMarks(GRAVE_RADIUS, ParticleTypes.SOUL_FIRE_FLAME);
    private final Set<LivingEntity> struck = new HashSet<>();
    private @Nullable Kind current;
    private int tick;
    private int pause = PAUSE;
    private Vec3 aim = Vec3.ZERO;

    WitherAttacks(WitherBoss wither) {
        this.wither = wither;
    }

    /** Begins this attack now. It needs a target. */
    public void start(Kind kind) {
        current = kind;
        tick = 0;
        struck.clear();
        switch (kind) {
            case DASH -> sound(SoundEvents.WITHER_AMBIENT, 0.5F);
            case FAN -> sound(SoundEvents.WITHER_AMBIENT, 1.5F);
            case GRAVES -> sound(SoundEvents.SOUL_ESCAPE.value(), 0.6F);
        }
    }

    /** Called every tick, also while it is still growing. */
    void tick(ServerLevel level) {
        if (wither.getInvulnerableTicks() > 0) {
            if (wither.getInvulnerableTicks() == 1) {
                // Vanilla heals it by the amount that its normal health needs.
                wither.setHealth(wither.getMaxHealth());
            }
            return;
        }
        LivingEntity target = wither.getTarget();
        if (wither.isPowered() && wither.tickCount % LOOKS_EVERY == 0) {
            thinkOfSkeletons(level, target);
        }
        if (current == null) {
            if (--pause <= 0 && target != null && wither.distanceTo(target) < SIGHT) {
                int kinds = wither.isPowered() ? 3 : 2;
                start(Kind.values()[wither.getRandom().nextInt(kinds)]);
            }
            return;
        }
        tick++;
        boolean goesOn = switch (current) {
            case DASH -> dash(level, target);
            case FAN -> fan(level, target);
            case GRAVES -> graves(level, target);
        };
        if (!goesOn) {
            current = null;
            pause = wither.isPowered() ? PAUSE_WHEN_POWERED : PAUSE;
        }
    }

    private boolean dash(ServerLevel level, @Nullable LivingEntity target) {
        if (tick <= DASH_WIND_UP) {
            wither.setDeltaMovement(Vec3.ZERO);
            if (tick <= DASH_WIND_UP - AIM_FIXED) {
                if (target == null) {
                    return false;
                }
                aim = target.position().subtract(wither.position()).normalize();
            }
            if (tick % 2 == 0) {
                // The whole way it will go, so that everyone sees where not to stand.
                for (double way = 1; way < DASH_TICKS * DASH_SPEED; way += 0.75) {
                    Vec3 at = wither.position().add(aim.scale(way));
                    WarningParticles.send(level, ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.3, at.z, 1, 0.1, 0.1, 0.1, 0);
                }
            }
            if (tick == DASH_WIND_UP) {
                sound(SoundEvents.WITHER_SHOOT, 0.5F);
            }
            return true;
        }
        wither.setDeltaMovement(aim.scale(DASH_SPEED));
        breakBlocks(level);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, wither.getBoundingBox().inflate(0.6), this::isPrey)) {
            if (struck.add(victim) && victim.hurtServer(level, wither.damageSources().mobAttack(wither), DASH_DAMAGE)) {
                Targets.tossSafely(victim, aim, 0.8);
            }
        }
        return tick < DASH_WIND_UP + DASH_TICKS;
    }

    /** What stands in its way goes, as when it is hurt. A wall is no shelter from a dash. */
    private void breakBlocks(ServerLevel level) {
        if (level.getGameRules().get(GameRules.MOB_GRIEFING)) {
            // One block ahead, because it moves after this. Not the floor that it skims over.
            var box = wither.getBoundingBox().expandTowards(aim.scale(DASH_SPEED)).deflate(0, 0.3, 0);
            for (BlockPos pos : BlockPos.betweenClosed(box)) {
                if (WitherBoss.canDestroy(level.getBlockState(pos))) {
                    level.destroyBlock(pos, true, wither);
                }
            }
        }
    }

    /** When it is powered a second fan follows, whose skulls fly through the gaps of the first. */
    private boolean fan(ServerLevel level, @Nullable LivingEntity target) {
        if (target == null) {
            return false;
        }
        Vec3 mouth = wither.position().add(0, 3 * wither.getScale(), 0);
        if (tick < FAN_WIND_UP) {
            WarningParticles.send(level, ParticleTypes.SOUL_FIRE_FLAME, mouth.x, mouth.y, mouth.z, 3, 0.8, 0.3, 0.8, 0.02);
        } else if (tick == FAN_WIND_UP) {
            shootFan(level, mouth, target, SKULLS);
        } else if (tick == FAN_WIND_UP + BETWEEN_FANS && wither.isPowered()) {
            shootFan(level, mouth, target, SKULLS - 1);
        }
        return tick < FAN_WIND_UP + BETWEEN_FANS;
    }

    /** An odd number has one skull in the middle, an even one has a gap there. */
    private void shootFan(ServerLevel level, Vec3 mouth, LivingEntity target, int skulls) {
        sound(SoundEvents.WITHER_SHOOT, 0.8F);
        Vec3 straight = target.getEyePosition().add(0, -0.5, 0).subtract(mouth).normalize();
        for (int i = 0; i < skulls; i++) {
            Vec3 direction = straight.yRot((float) Math.toRadians((i - (skulls - 1) / 2.0) * DEGREES_BETWEEN));
            WitherSkull skull = new WitherSkull(level, wither, direction);
            // Apart from the start, so that they don't touch each other.
            skull.setPos(mouth.add(direction.scale(2)));
            level.addFreshEntity(skull);
        }
    }

    private boolean graves(ServerLevel level, @Nullable LivingEntity target) {
        int grave = (tick - 1) / BETWEEN_GRAVES;
        if ((tick - 1) % BETWEEN_GRAVES == 0 && grave < GRAVES) {
            // Its target may be a golem, but every player near it gets one too.
            List<LivingEntity> prey = level.getEntitiesOfClass(LivingEntity.class, wither.getBoundingBox().inflate(SIGHT),
                    entity -> isPrey(entity) && (entity == target || entity instanceof Player));
            for (LivingEntity victim : prey) {
                Vec3 ground = GroundMarks.ground(level, victim.position());
                if (ground != null) {
                    graves.add(ground, GRAVE_WIND_UP);
                }
            }
        }
        int witherTicks = Math.round(GRAVE_WITHER_TICKS * DifficultyScale.of(level.getDifficulty()));
        graves.tick(level, at -> {
            level.sendParticles(ParticleTypes.SOUL, true, false, at.x, at.y + 0.8, at.z, 25, 0.6, 0.6, 0.6, 0.06);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, true, false, at.x, at.y + 0.5, at.z, 25, 0.7, 0.4, 0.7, 0.02);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.WITHER_SKELETON_HURT, SoundSource.HOSTILE, 1.5F, 0.5F);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, wither.getBoundingBox().inflate(SIGHT * 2),
                    entity -> isPrey(entity) && VanillaBosses.isInside(entity, at, GRAVE_RADIUS))) {
                if (victim.hurtServer(level, wither.damageSources().indirectMagic(wither, wither), GRAVE_DAMAGE)) {
                    victim.addEffect(new MobEffectInstance(MobEffects.WITHER, witherTicks, 1), wither);
                }
            }
        });
        return grave < GRAVES || !graves.isEmpty();
    }

    /** The pause only runs while none of its skeletons is left. The first call needs no pause. */
    private void thinkOfSkeletons(ServerLevel level, @Nullable LivingEntity target) {
        int left = wither.getAttachedOrElse(VanillaBossModule.NEXT_CALL, 0);
        if (hasSkeletons(level)) {
            left = CALL_PAUSE;
        } else if (left > 0) {
            left -= LOOKS_EVERY;
        } else if (target != null) {
            callSkeletons(level);
            left = CALL_PAUSE;
        }
        wither.setAttached(VanillaBossModule.NEXT_CALL, left);
    }

    private boolean hasSkeletons(ServerLevel level) {
        return !level.getEntitiesOfClass(WitherSkeleton.class, wither.getBoundingBox().inflate(LOST),
                skeleton -> skeleton.isAlive() && wither.getUUID().equals(skeleton.getAttached(VanillaBossModule.CALLED_BY))).isEmpty();
    }

    private void callSkeletons(ServerLevel level) {
        sound(SoundEvents.WITHER_SPAWN, 1.3F);
        for (int i = 0; i < SKELETONS; i++) {
            Vec3 at = GroundMarks.onCircle(wither.position(), 3, i / (double) SKELETONS);
            Vec3 ground = GroundMarks.ground(level, at);
            // In a tunnel there may be a wall, and high up no ground. Then it comes out of the Wither itself.
            BlockPos pos = BlockPos.containing(ground == null || !level.noCollision(EntityTypes.WITHER_SKELETON.getDimensions()
                    .makeBoundingBox(ground)) ? wither.position() : ground);
            var skeleton = EntityTypes.WITHER_SKELETON.spawn(level, pos, EntitySpawnReason.MOB_SUMMONED);
            if (skeleton != null) {
                skeleton.setAttached(VanillaBossModule.CALLED_BY, wither.getUUID());
                skeleton.setTarget(wither.getTarget());
                level.sendParticles(ParticleTypes.LARGE_SMOKE, skeleton.getX(), skeleton.getY() + 1, skeleton.getZ(), 30, 0.4, 0.8, 0.4, 0.02);
            }
        }
    }

    private boolean isPrey(LivingEntity entity) {
        return entity != wither && entity.isAlive() && entity.attackable() && !entity.is(EntityTypeTags.WITHER_FRIENDS)
                && !(entity instanceof Player player && !player.canBeSeenAsEnemy());
    }

    private void sound(SoundEvent sound, float pitch) {
        wither.level().playSound(null, wither.getX(), wither.getY(), wither.getZ(), sound, SoundSource.HOSTILE, 3, pitch);
    }
}
