package dev.spellbeasts.beast.gluttonhound;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import java.util.List;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** All mouth: it bites, breathes its prey in, drops its belly on it and whirls its chain. */
public final class GluttonHound extends BeastEntity {
    static final Attack GULP = new Attack("gulp", 16, 5, 16, 2.4F, 10);
    static final Attack BELLY_FLOP = new Attack("belly_flop", 20, 9, 26, 2.5F, 14);
    static final Attack INHALE = new Attack("inhale", 20, 40, 20, 7, 11);
    /** Round one and a half times, with all of its broken chain flying. For whoever got behind it. */
    static final Attack WHIRL = new Attack("whirl", 14, 8, 22, 2.4F, 9);

    /** It bites from this near. The jaws themselves don't reach so far, but it lunges with them. */
    private static final double GULP_FROM = 3.5;
    /** Blocks a tick that it lunges with a bite, because nobody stands still in front of its jaws. */
    private static final double GULP_STEP = 0.5;
    /** Its jaws fall shut this many ticks into the lunge. */
    private static final int JAWS_SHUT = 2;
    private static final double WHIRL_FROM = 3.2;
    private static final int WHIRL_EVERY = 100;
    /** Degrees, clockwise from its nose: where the chain lies when the whirl begins, and how far it flies. See the animation. */
    private static final double CHAIN_FROM = 142;
    private static final double CHAIN_FLIES = 510;
    /** What the chain sweeps over in one tick, and a little more. */
    private static final float CHAIN_WIDTH = 110;
    /** It hops at the end of the wind-up. So the aim is fixed 12 ticks before it lands, which is time to get out from under it. */
    private static final int LANDS_AT = 26;
    private static final double HOP = 5;
    private static final int INHALE_EVERY = 240;
    /** Half the angle of the cone that it breathes in from, as a cosine: 35 degrees to each side. */
    private static final double CONE = 0.82;
    private static final double AT_THE_MOUTH = 1.4;
    /** It turns its mouth after its prey by so many degrees a tick. Someone who walks round it is still faster. */
    private static final float INHALE_TURN = 1.5F;
    /** Faster than a player who stands still, slower than one who walks away. */
    private static final double PULL = 0.055;

    /** While its prey is far away. The game squares this, which makes it about as fast as a sprinting player. */
    private static final double GALLOP = 1.25;

    private int inhaleWait;
    private int whirlWait;

    public GluttonHound(EntityType<? extends GluttonHound> type, Level level) {
        super(type, level);
    }

    // Fighting

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        inhaleWait--;
        whirlWait--;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide() && shownAttack() == INHALE && INHALE.isActive(attackTicks())) {
            showInhale();
        }
    }

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (distance > INHALE.reach() || !hasLineOfSight(target)) {
            return null;
        }
        if (canWhirlAt(target)) {
            whirlWait = WHIRL_EVERY;
            return WHIRL;
        }
        if (inhaleWait <= 0) {
            inhaleWait = INHALE_EVERY;
            return INHALE;
        }
        return distance < GULP_FROM ? GULP : BELLY_FLOP;
    }

    /** Whether this one stands close behind it. To run round it is the answer to its breath, but nobody should stay there. */
    private boolean canWhirlAt(LivingEntity target) {
        Vec3 to = target.position().subtract(position()).multiply(1, 0, 1);
        return whirlWait <= 0 && distanceTo(target) < WHIRL_FROM
                && to.normalize().dot(Vec3.directionFromRotation(0, yBodyRot)) < -0.2;
    }

    /** It doesn't turn to the one behind it first. */
    @Override
    protected float turnSpeed() {
        return currentAttack() == WHIRL ? 0 : super.turnSpeed();
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (tickCount % 10 == 0) {
            getNavigation().moveTo(target, distance > INHALE.reach() ? GALLOP : 1);
        }
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == BELLY_FLOP ? AIM_LOCK + LANDS_AT - BELLY_FLOP.windUp() : attack == GULP ? AIM_LOCK : 0;
    }

    @Override
    protected int restAfter(Attack attack) {
        if ((attack == INHALE || attack == BELLY_FLOP) && getTarget() != null && canWhirlAt(getTarget())) {
            // At once, before it has turned round.
            return 0;
        }
        return super.restAfter(attack);
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == GULP) {
            if (attack.isActive(tick)) {
                dash(GULP_STEP);
                if (tick == attack.windUp() + JAWS_SHUT) {
                    playSound(GluttonHoundModule.BITE, 1, 1);
                }
                if (tick >= attack.windUp() + JAWS_SHUT) {
                    strikeInFront(attack, 60);
                }
            }
        } else if (attack == INHALE) {
            tickInhale(level, tick);
        } else if (attack == WHIRL) {
            tickWhirl(tick);
        } else {
            tickBellyFlop(level, tick);
        }
    }

    private void tickWhirl(int tick) {
        if (tick < WHIRL.windUp() ? tick % 5 == 0 : tick == WHIRL.windUp()) {
            playSound(GluttonHoundModule.CHAIN, tick == WHIRL.windUp() ? 1.4F : 0.8F, tick == WHIRL.windUp() ? 0.7F : 1.1F);
        }
        if (WHIRL.isActive(tick)) {
            // Only where the chain is right now, so whoever sees it coming still has a moment.
            double flown = (tick - WHIRL.windUp() + 0.5) / WHIRL.active();
            strikeToward(aim().yRot((float) -Math.toRadians(CHAIN_FROM + CHAIN_FLIES * flown)), WHIRL, CHAIN_WIDTH);
        }
    }

    private void tickBellyFlop(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(GluttonHoundModule.BELLY, 1, 1.2F);
        } else if (tick == BELLY_FLOP.windUp()) {
            setDeltaMovement(getDeltaMovement().add(0, 0.25, 0));
        }
        if (BELLY_FLOP.isActive(tick) && tick < LANDS_AT) {
            // Always the same distance, so whoever stands close can also dodge by staying close.
            dash(HOP / (LANDS_AT - BELLY_FLOP.windUp()));
        } else if (tick == LANDS_AT) {
            setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
            playSound(GluttonHoundModule.FLOP, 1, 1);
            BlockState ground = getBlockStateOn();
            if (!ground.isAir()) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(), 60, 1.2, 0.1, 1.2, 0.1);
            }
        }
        if (tick >= LANDS_AT && BELLY_FLOP.isActive(tick)) {
            strikeAround(position(), BELLY_FLOP.reach(), BELLY_FLOP);
        }
    }

    // Breathing in

    private Vec3 mouth() {
        return position().add(Vec3.directionFromRotation(0, yBodyRot).scale(0.9 * getScale())).add(0, 0.7 * getScale(), 0);
    }

    /** Whether its breath gets to this: in front of the mouth, near enough, and nothing in between. */
    private boolean reaches(Entity entity) {
        Vec3 mouth = mouth();
        Vec3 middle = entity.getBoundingBox().getCenter();
        Vec3 to = middle.subtract(position()).multiply(1, 0, 1);
        return to.length() < INHALE.reach() + 1 && Math.abs(middle.y - mouth.y) < 3
                && to.normalize().dot(Vec3.directionFromRotation(0, yBodyRot)) > CONE
                && level().clip(new ClipContext(mouth, middle, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                        .getType() == HitResult.Type.MISS;
    }

    private void pull(Entity entity) {
        Vec3 to = mouth().subtract(entity.position()).multiply(1, 0, 1);
        if (to.lengthSqr() > 0.1) {
            entity.setDeltaMovement(entity.getDeltaMovement().add(to.normalize().scale(PULL)));
        }
    }

    private void tickInhale(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(GluttonHoundModule.BELLY, 1, 0.8F);
        } else if (tick == INHALE.windUp()) {
            playSound(GluttonHoundModule.INHALE, 1.5F, 1);
        }
        if (!INHALE.isActive(tick)) {
            return;
        }
        if (getTarget() != null) {
            turnAim(getTarget().position(), INHALE_TURN);
        }
        List<LivingEntity> caught = level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(INHALE.reach()),
                living -> living != this && canStrike(living) && canAttack(living) && reaches(living));
        for (LivingEntity victim : caught) {
            if (victim.getBoundingBox().distanceToSqr(mouth()) < AT_THE_MOUTH * AT_THE_MOUTH) {
                strike(victim, INHALE);
            } else if (!(victim instanceof Player)) {
                // Players move themselves, see showInhale.
                pull(victim);
            }
        }
    }

    /**
     * Client: pulls the player who sits at this computer, who can then walk against it without a delay, and shows the air
     * that streams in.
     */
    private void showInhale() {
        for (Player player : level().players()) {
            if (player.isLocalPlayer() && canAttack(player) && !player.getAbilities().flying && reaches(player)) {
                pull(player);
            }
        }
        Vec3 mouth = mouth();
        for (int i = 0; i < 2; i++) {
            // Low and small: it must not cover the picture of a player whom it streams past.
            Vec3 out = Vec3.directionFromRotation(random.nextFloat() * -10, yBodyRot + (random.nextFloat() - 0.5F) * 70)
                    .scale(2 + random.nextDouble() * (INHALE.reach() - 2));
            Vec3 speed = out.scale(-0.09);
            level().addParticle(ParticleTypes.POOF, mouth.x + out.x, mouth.y + out.y, mouth.z + out.z, speed.x, speed.y, speed.z);
        }
    }
}
