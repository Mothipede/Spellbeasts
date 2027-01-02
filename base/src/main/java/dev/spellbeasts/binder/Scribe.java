package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.FighterSounds;
import dev.spellbeasts.util.WarningParticles;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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

/**
 * Keeps his distance and flicks ink, which can be hit back at him, or pours a stain under his enemy's feet. Whoever gets to him
 * anyway has a burning roll of paper swung in their face.
 */
public final class Scribe extends Binder {
    public static final Attack INK_SHOT = new Attack("ink_shot", 18, 8, 14, 24, 4);
    public static final Attack BLOT = new Attack("blot", 30, 94, 14, 20, 1.5F);
    public static final Attack BURN = new Attack("burn", 17, 5, 18, 2.2F, 5);
    public static final List<Attack> ATTACKS = List.of(INK_SHOT, BLOT, BURN);

    /** With the attack itself, one shot every 60 ticks. */
    private static final int SHOT_REST = 20;
    private static final double SHOT_SPEED = 0.6;
    private static final int BLIND = 40;
    /** He flicks a second drop if the place his target runs to is at least so far off the target: the cosine of 8 degrees. */
    private static final double APART = 0.99;

    /** From the start of one stain to the next. The last one has dried by then, and there is time for two shots in between. */
    private static final int BLOT_PAUSE = 170;
    /** How long he keeps writing after the ink has been poured. The stain lies there for the whole active time, without him. */
    private static final int WRITING = 20;
    private static final double BLOT_RADIUS = 2.5;
    /**
     * So many ticks before it hurts, the stain begins to spread where his target will be by then. That is time to turn round, or to
     * walk off it from the middle.
     */
    public static final int BLOT_SPREADS = 20;
    private static final int BLOT_EVERY = 20;
    private static final DustParticleOptions STAIN = new DustParticleOptions(0x17141C, 2);
    /** Hurts whoever stands in the stain. Without a push, or it would throw people out of it. */
    private static final ResourceKey<DamageType> INK = ResourceKey.create(Registries.DAMAGE_TYPE, Spellbeasts.id("ink"));

    /** He lights the roll at his candle. Until then nothing burns. */
    private static final int LIGHTS_AT = 10;
    private static final double BURN_FROM = 3.2;
    private static final int BURN_PAUSE = 140;
    private static final double BURN_STEP = 0.2;
    private static final int BURNS_FOR = 3;

    private static final double TOO_NEAR = 10;
    private static final double TOO_FAR = 16;

    private int untilBlot;
    private int untilBurn;
    /** Whether it is the paper that hurts right now, and not the stain. */
    private boolean isSwinging;
    /** The middle of the current stain, on the ground. */
    private Vec3 stain = Vec3.ZERO;
    /** How long the stain will still be there. */
    private int stainTicks;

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
        if (distance < BURN_FROM && untilBurn <= (isCrowded() ? BURN_PAUSE / 2 : 0)) {
            untilBurn = BURN_PAUSE;
            return BURN;
        }
        // The ink on the floor is for those who have settled down somewhere.
        boolean canBlot = untilBlot <= 0 && distance < BLOT.reach() && target.onGround();
        Attack next = choose()
                .add(canBlot, BLOT, isKeptAway() ? 6 : 3)
                .add(distance < INK_SHOT.reach(), INK_SHOT, 2)
                .pick();
        if (next == BLOT) {
            untilBlot = BLOT_PAUSE;
        }
        return next;
    }

    @Override
    protected int restAfter(Attack attack) {
        return attack == INK_SHOT ? SHOT_REST : super.restAfter(attack);
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == INK_SHOT ? AIM_LOCK + distance / SHOT_SPEED : attack == BURN ? AIM_LOCK : BLOT_SPREADS;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == BLOT) {
            tickBlot(tick);
        } else if (attack == BURN) {
            tickBurn(level, tick);
        } else if (tick == INK_SHOT.windUp()) {
            flick(level);
        }
    }

    /** One drop to where his target runs, and one to where it is now, for those who turn back. Between the two is room. */
    private void flick(ServerLevel level) {
        Vec3 from = getEyePosition().add(aim().scale(0.6));
        Vec3 ahead = towardsTarget(from);
        throwInk(level, from, ahead);
        LivingEntity target = getTarget();
        if (target != null) {
            Vec3 straight = target.position().add(0, target.getBbHeight() * 0.6, 0).subtract(from).normalize();
            if (straight.dot(ahead) < APART) {
                throwInk(level, from, straight);
            }
        }
        playSound(BinderSounds.INK_SHOT, 1, 1);
    }

    private void throwInk(ServerLevel level, Vec3 from, Vec3 direction) {
        new InkShot(BinderModule.INK_SHOT, level).shoot(this, INK_SHOT, from, direction.scale(SHOT_SPEED));
    }

    private void tickBurn(ServerLevel level, int tick) {
        if (tick == LIGHTS_AT) {
            playSound(BinderSounds.LIGHT, 1, 1);
        } else if (tick == BURN.windUp()) {
            playSound(BinderSounds.BURN, 1, 1);
        }
        if (BURN.isActive(tick)) {
            isSwinging = true;
            strikeInFront(BURN, 100);
            isSwinging = false;
            dash(BURN_STEP);
            // From his right to his left, as he swings.
            float turn = 0.9F - 1.8F * (tick - BURN.windUp()) / BURN.active();
            Vec3 flames = getEyePosition().add(aim().yRot(-turn).scale(1.5)).add(0, -0.4, 0);
            level.sendParticles(ParticleTypes.FLAME, flames.x, flames.y, flames.z, 5, 0.15, 0.15, 0.15, 0.02);
        }
    }

    private void tickBlot(int tick) {
        int settled = BLOT.windUp() - BLOT_SPREADS;
        if (tick <= settled) {
            // Goes with his target while the ink is still in the well.
            LivingEntity target = getTarget();
            stain = groundBelow(target == null ? position() : aimedPlace(BLOT, target));
        }
        if (tick == settled) {
            playSound(BinderSounds.BLOT, 1, 1);
            stainTicks = BLOT_SPREADS + BLOT.active();
        } else if (tick == BLOT.windUp() + WRITING) {
            endEarly();
        }
    }

    /** The stain does the rest by itself, while he moves on and fights. */
    private void tickStain(ServerLevel level) {
        int sinceHurting = BLOT.active() - stainTicks--;
        if (stainTicks % 2 == 0) {
            // It is as wide as it looks once it hurts.
            double radius = BLOT_RADIUS * Math.min(1, 1 + sinceHurting / (double) BLOT_SPREADS);
            for (int i = 0; i < 12; i++) {
                double angle = random.nextDouble() * Mth.TWO_PI;
                double out = radius * Math.sqrt(random.nextDouble());
                WarningParticles.send(level, STAIN, stain.x + Math.cos(angle) * out, stain.y + 0.05, stain.z + Math.sin(angle) * out,
                        1, 0, 0, 0, 0);
            }
        }
        if (sinceHurting >= 0 && sinceHurting % BLOT_EVERY == 0) {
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

    /** The stain is ink. His shots have a source of their own. */
    @Override
    protected DamageSource strikeSource() {
        return isSwinging ? super.strikeSource() : damageSources().source(INK, this);
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == BLOT) {
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, BLOT_EVERY + 10, 1), this);
        } else if (attack == BURN) {
            victim.igniteForSeconds(BURNS_FOR);
        } else {
            victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLIND), this);
        }
    }

    // Moving

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (distance < TOO_NEAR) {
            runFrom(target);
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
        untilBlot--;
        untilBurn--;
        if (stainTicks > 0 && level() instanceof ServerLevel level && isAlive()) {
            tickStain(level);
        }
    }

    @Override
    protected FighterSounds sounds() {
        return BinderSounds.SCRIBE;
    }
}
