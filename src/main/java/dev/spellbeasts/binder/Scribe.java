package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Keeps his distance and flicks ink, which can be hit back at him, or pours a stain under his enemy's feet. */
public final class Scribe extends Binder {
    public static final Attack INK_SHOT = new Attack("ink_shot", 18, 8, 14, 24, 4);
    public static final Attack BLOT = new Attack("blot", 24, 100, 14, 20, 1.5F);
    public static final List<Attack> ATTACKS = List.of(INK_SHOT, BLOT);

    /** With the attack itself, one shot every 60 ticks. */
    private static final int SHOT_REST = 20;
    private static final double SHOT_SPEED = 0.6;
    private static final int BLIND = 40;

    private static final int BLOT_PAUSE = 160;
    private static final double BLOT_RADIUS = 2.5;
    private static final int BLOT_EVERY = 20;
    private static final DustParticleOptions STAIN = new DustParticleOptions(0x17141C, 2);
    /** Hurts whoever stands in the stain. Without a push, or it would throw people out of it. */
    private static final ResourceKey<DamageType> INK = ResourceKey.create(Registries.DAMAGE_TYPE, Spellbeasts.id("ink"));

    private static final double TOO_NEAR = 10;
    private static final double TOO_FAR = 16;

    private int untilBlot;
    /** The middle of the current stain, on the ground. */
    private Vec3 stain = Vec3.ZERO;

    public Scribe(EntityType<? extends Scribe> type, Level level) {
        super(type, level);
    }

    @Override
    public List<Attack> attacks() {
        return ATTACKS;
    }

    // Attacks

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!hasLineOfSight(target)) {
            return null;
        }
        if (untilBlot <= 0 && distance < BLOT.reach() && target.onGround()) {
            return BLOT;
        }
        return distance < INK_SHOT.reach() ? INK_SHOT : null;
    }

    @Override
    protected int restAfter(Attack attack) {
        return attack == INK_SHOT ? SHOT_REST : super.restAfter(attack);
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == BLOT) {
            tickBlot(level, tick);
        } else if (tick == INK_SHOT.windUp()) {
            flick(level);
        }
    }

    private void flick(ServerLevel level) {
        Vec3 from = getEyePosition().add(aim().scale(0.6));
        new InkShot(BinderModule.INK_SHOT, level).shoot(this, INK_SHOT, from, towardsTarget(from).scale(SHOT_SPEED));
        playSound(BinderSounds.INK_SHOT, 1, 1);
    }

    private void tickBlot(ServerLevel level, int tick) {
        int settled = BLOT.windUp() - AIM_LOCK;
        if (tick <= settled) {
            // Follows him while the ink is still in the well.
            LivingEntity target = getTarget();
            stain = groundBelow(target == null ? position() : target.position());
        }
        if (tick == settled) {
            playSound(BinderSounds.BLOT, 1, 1);
        }
        if (tick > settled && tick < BLOT.windUp() + BLOT.active() && tick % 2 == 0) {
            // Spreads during the last of the wind-up, and is as wide as it looks once it hurts.
            double radius = BLOT_RADIUS * Math.min(1, (tick - settled) / (double) AIM_LOCK);
            for (int i = 0; i < 12; i++) {
                double angle = random.nextDouble() * Mth.TWO_PI;
                double out = radius * Math.sqrt(random.nextDouble());
                level.sendParticles(STAIN, stain.x + Math.cos(angle) * out, stain.y + 0.05, stain.z + Math.sin(angle) * out,
                        1, 0, 0, 0, 0);
            }
        }
        if (BLOT.isActive(tick) && (tick - BLOT.windUp()) % BLOT_EVERY == 0) {
            nextStrike();
            strikeAround(stain, BLOT_RADIUS, BLOT);
        }
    }

    /** The ground up to 5 blocks below, so that the stain of someone who jumps lies on the floor. */
    private Vec3 groundBelow(Vec3 pos) {
        HitResult hit = level().clip(new ClipContext(pos.add(0, 0.2, 0), pos.add(0, -5, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this));
        return hit.getLocation();
    }

    @Override
    protected DamageSource strikeSource() {
        return currentAttack() == BLOT ? damageSources().source(INK, this) : super.strikeSource();
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == BLOT) {
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, BLOT_EVERY + 10, 1), this);
        } else {
            victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLIND), this);
        }
    }

    // Moving

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (distance < TOO_NEAR) {
            runFrom(target, 1.2);
        } else if (distance > TOO_FAR || !hasLineOfSight(target)) {
            super.moveInFight(target, distance);
        } else {
            getNavigation().stop();
        }
    }

    /** He needs no way to someone he can see. */
    @Override
    protected boolean canReach(LivingEntity target) {
        return hasLineOfSight(target) || super.canReach(target);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        // The pause starts when the stain has dried.
        untilBlot = currentAttack() == BLOT ? BLOT_PAUSE : untilBlot - 1;
    }
}
