package dev.spellbeasts.beast.hornsnail;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.util.WarningParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * A snail whose shell is a ram's horn that is still growing. It is slow, but the horn is long, and when it has pulled itself in, nothing
 * hurts it and the horn whirls. Its own attack makes up for its pace: it spits a track of slime, which holds people's feet, and shoots
 * along it with the horn in front.
 *
 * <p><b>Its trick is its eyes.</b> After whirling they come out first, and everything turns before them. Whoever hits it just then knocks
 * it out of its shell.
 */
public final class HornSnail extends BeastEntity {
    static final Attack BITE = new Attack("bite", 12, 4, 14, 1.7F, 8);
    static final Attack GORE = new Attack("gore", 20, 5, 26, 2.6F, 10);
    /** In its shell, with the horn going round. */
    static final Attack WHIRL = new Attack("whirl", 18, 40, 30, 1.6F, 6);
    static final Attack SLIDE = new Attack("slide", 28, 14, 26, 0.3F, 13);

    /** It throws itself forward behind its horn by this much a tick. */
    private static final double GORE_STEP = 0.35;
    private static final double WHIRLS_WITHIN = 9;
    private static final double WHIRL_SPEED = 0.24;
    /** How far it turns after its target in a tick while it whirls, in degrees. */
    private static final float WHIRL_TURNS = 7;
    private static final int DEEPEST_DROP = 2;
    /** From this tick of {@link #SLIDE} on it pours out its slime, and so it doesn't turn any more. */
    private static final int SPITS_AT = 12;
    private static final int SPITS_FOR = 6;
    private static final double SLIDE_SPEED = 0.85;
    private static final double SLIDES_FROM = 3;
    private static final double SLIDES_WITHIN = 11;
    /** Blocks to each side of the middle of the track, and how long it holds the feet of whoever stands in it. */
    private static final double TRACK_WIDTH = 0.9;
    private static final int STICKS_FOR = 10;
    /** The horn comes round again after so many ticks. */
    private static final int ROUND = 13;
    /** Its eyes see everything twice for so many ticks after it stops. */
    private static final int DIZZY = 24;
    private static final int KNOCKED_OUT = 90;

    private boolean isInShell;
    private boolean isDizzy;

    public HornSnail(EntityType<? extends HornSnail> type, Level level) {
        super(type, level);
    }

    /** It bites whoever is right before it, gores whoever is a step away, and slides or whirls after everybody else. */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!hasLineOfSight(target)) {
            return null;
        }
        double beside = distance - getBbWidth() / 2;
        boolean isBehind = isAtItsBack(target);
        return choose()
                .add(beside < BITE.reach() && !isBehind, BITE, 3)
                .add(beside < GORE.reach() && !isBehind, GORE, 4)
                .add(distance > SLIDES_FROM && distance < SLIDES_WITHIN && hasRested(SLIDE, 120), SLIDE, isKeptAway() ? 9 : 5)
                .add(distance < WHIRLS_WITHIN && hasRested(WHIRL, 160), WHIRL, isCrowded() || isBehind || isKeptAway() ? 8 : 3)
                .pick();
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == WHIRL ? 0 : AIM_LOCK;
    }

    @Override
    protected float turnSpeed() {
        return currentAttack() == SLIDE && attackTicks() >= SPITS_AT ? 0 : super.turnSpeed();
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == WHIRL) {
            tickWhirl(tick);
            return;
        }
        if (attack == SLIDE) {
            tickSlide(level, tick);
            return;
        }
        if (tick == 0 && attack == GORE) {
            playSound(HornSnailModule.CREAK, 1.2F, 1);
        } else if (tick == attack.windUp()) {
            playSound(attack == GORE ? HornSnailModule.GORE : HornSnailModule.BITE, 1.2F, 1);
        }
        if (attack.isActive(tick)) {
            if (attack == GORE) {
                dash(GORE_STEP);
            }
            strikeInFront(attack, attack == GORE ? 45 : 80);
        }
    }

    /** Spits a track straight ahead, waits until it has grip, and shoots along it. */
    private void tickSlide(ServerLevel level, int tick) {
        if (tick == SPITS_AT) {
            playSound(HornSnailModule.SPIT, 1.3F, 1);
        } else if (tick == SLIDE.windUp()) {
            playSound(HornSnailModule.SLIDE, 1.4F, 1);
        }
        if (tick >= SPITS_AT && tick < SLIDE.windUp()) {
            layTrack(level, SLIDE_SPEED * SLIDE.active() * Math.min(1, (tick - SPITS_AT + 1.0) / SPITS_FOR));
        }
        if (!SLIDE.isActive(tick)) {
            return;
        }
        if (horizontalCollision && tick > SLIDE.windUp() + 1 || isEdgeAhead(SLIDE_SPEED, 1, DEEPEST_DROP)) {
            setDeltaMovement(0, getDeltaMovement().y, 0);
            endEarly();
            return;
        }
        dash(SLIDE_SPEED);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SLIDE.reach(), 0.2, SLIDE.reach()))) {
            strike(victim, SLIDE);
        }
    }

    /** One tick of the slime that lies there, so many blocks long. Whoever stands in it can only walk slowly. */
    private void layTrack(ServerLevel level, double length) {
        for (double far = 0.8; far <= length; far += 0.7) {
            Vec3 at = position().add(aim().scale(far));
            WarningParticles.send(level, ParticleTypes.ITEM_SLIME, at.x, at.y + 0.1, at.z, 2, TRACK_WIDTH / 2, 0.02, TRACK_WIDTH / 2, 0);
        }
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(length, 0.5, length), this::mayStrike)) {
            Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
            double along = to.dot(aim());
            if (victim.onGround() && along > 0 && along < length && to.subtract(aim().scale(along)).length() < TRACK_WIDTH) {
                victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, STICKS_FOR, 2, false, false), this);
            }
        }
    }

    private void tickWhirl(int tick) {
        int ticks = tick - WHIRL.windUp();
        if (tick == 0) {
            playSound(HornSnailModule.RETREAT, 1.2F, 1);
        }
        isInShell = WHIRL.isActive(tick);
        isDizzy = ticks >= WHIRL.active() && ticks < WHIRL.active() + DIZZY;
        if (!isInShell) {
            return;
        }
        if (ticks % ROUND == 0) {
            nextStrike();
            playSound(HornSnailModule.WHIRL, 1.2F, 1);
        }
        if (getTarget() != null) {
            turnAim(getTarget().position(), WHIRL_TURNS);
        }
        dash(isEdgeAhead(WHIRL_SPEED, 1, DEEPEST_DROP) ? 0 : WHIRL_SPEED);
        strikeAround(position(), WHIRL.reach() + getBbWidth() / 2, WHIRL);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (currentAttack() != WHIRL) {
            isInShell = false;
            isDizzy = false;
        }
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return isInShell && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (isInShell && source.getEntity() instanceof LivingEntity) {
            playSound(HornSnailModule.CLACK, 1, 1);
        }
        boolean wasDizzy = isDizzy;
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && wasDizzy && isAlive() && source.getEntity() instanceof Player) {
            if (open(KNOCKED_OUT)) {
                playSound(HornSnailModule.DAZED, 1.3F, 1);
            }
        }
        return hurt;
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack != BITE) {
            toss(victim, attack == GORE || attack == SLIDE ? aim() : victim.position().subtract(position()), 0.7);
        }
    }

    /** Nobody can catch it: all it has to give is its curse. */
    @Override
    public boolean holdsPower() {
        return false;
    }
}
