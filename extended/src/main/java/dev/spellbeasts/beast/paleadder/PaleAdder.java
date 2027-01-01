package dev.spellbeasts.beast.paleadder;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.spit.Spit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A fat viper with a head too big for it. It strikes farther than one thinks, and whoever it bites heals badly from then on. Its own
 * attack goes through the ground: it rams its teeth in, and they come out in front of somebody, far bigger, and stab.
 *
 * <p><b>Its trick is its own reach.</b> A strike that finds nobody leaves it stretched out with its head flat on the ground, and
 * its teeth stick in the ground for a while. Whoever jumps on the head then pins it down.
 */
public final class PaleAdder extends BeastEntity {
    static final Attack STRIKE = new Attack("strike", 16, 5, 30, 2.8F, 10);
    /** A fan of venom. */
    static final Attack SPIT = new Attack("spit", 16, 4, 18, 12, 9);
    /** Bites into the ground, and {@link GroundFangs} stab its target. The reach is how far away that may be. */
    static final Attack FANGS = new Attack("fangs", 20, 18, 30, 8, 13);
    /** Shoots along the ground at whoever keeps away. */
    static final Attack DART = new Attack("dart", 18, 14, 22, 0.4F, 9);

    private static final double DARTS_FROM = 4.5;
    private static final double DARTS_WITHIN = 11;
    private static final double DART_SPEED = 0.75;
    private static final int DEEPEST_DROP = 3;

    private static final int DROPS = 5;
    /** Degrees between two drops. From three blocks away one fits through. */
    private static final float BETWEEN_DROPS = 20;
    private static final double SPIT_SPEED = 0.8;
    /** Blocks above its feet that the drops fly. */
    private static final double SPIT_HEIGHT = 0.9;

    private static final double SPITS_FROM = 2.8;

    private static final double FANGS_FROM = 3.5;
    /** Ticks until the dust has run from its teeth to its target. */
    private static final int DUST_RUNS_FOR = 5;
    /** Ticks from the blow into the ground until it has its teeth out again. */
    private static final int TEETH_STUCK_FOR = 36;

    /** From its middle to its head while it lies stretched out, and how near one has to land, in blocks. */
    private static final double TO_HEAD = 2.3;
    private static final double HEAD_SIZE = 0.8;
    private static final double HEAD_HEIGHT = 1.5;
    private static final int PINNED = 80;

    /** What its teeth have become on the other side, while it bites into the ground. */
    private @Nullable GroundFangs sentFangs;
    /** Whether its last strike has found somebody. */
    private boolean hasBitten;

    public PaleAdder(EntityType<? extends PaleAdder> type, Level level) {
        super(type, level);
    }

    /** It strikes at whoever is in front of it, and spits, darts or sends its teeth through the ground at whoever keeps away. */
    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (!hasLineOfSight(target)) {
            return null;
        }
        double beside = distance - getBbWidth() / 2;
        // Who is just running past is less worth its best attack.
        boolean willBeNear = position().distanceTo(ahead(target, STRIKE.windUp())) < STRIKE.reach() + 1;
        return choose()
                .add(beside < STRIKE.reach(), STRIKE, willBeNear ? 5 : 3)
                .add(distance > FANGS_FROM && distance < FANGS.reach() && target.onGround() && hasRested(FANGS, 140), FANGS, 5)
                .add(distance > SPITS_FROM && distance < SPIT.reach() - 2 && hasRested(SPIT, 100), SPIT, isKeptAway() ? 5 : 4)
                .add(distance > DARTS_FROM && distance < DARTS_WITHIN, DART, isKeptAway() ? 6 : 3)
                .pick();
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == STRIKE ? AIM_LOCK + 1 : attack == SPIT ? AIM_LOCK + distance / SPIT_SPEED : attack == DART ? AIM_LOCK + distance / DART_SPEED
                : attack == FANGS ? AIM_LOCK + GroundFangs.STABS_AT : 0;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == STRIKE) {
            tickStrike(level, tick);
        } else if (attack == SPIT) {
            tickSpit(level, tick);
        } else if (attack == FANGS) {
            tickFangs(level, tick);
        } else {
            tickDart(level, tick);
        }
    }

    /** Draws back, and is stretched out straight a moment later. If it has missed, its head lies there for a while. */
    private void tickStrike(ServerLevel level, int tick) {
        if (tick == 0) {
            hasBitten = false;
            playSound(PaleAdderModule.HISS, 1.2F, 1);
        } else if (tick == STRIKE.windUp()) {
            playSound(PaleAdderModule.STRIKE, 1.2F, 1);
        }
        if (STRIKE.isActive(tick)) {
            strikeInFront(STRIKE, 50);
        } else if (tick >= STRIKE.windUp() + STRIKE.active() && !hasBitten && isHeadJumpedOn(level)) {
            pinHead();
        }
    }

    /** Whether a player is just coming down on its head. */
    private boolean isHeadJumpedOn(ServerLevel level) {
        Vec3 head = position().add(aim().scale(TO_HEAD * getScale()));
        AABB above = new AABB(head.x, head.y, head.z, head.x, head.y + HEAD_HEIGHT, head.z).inflate(HEAD_SIZE, 0, HEAD_SIZE);
        return !level.getEntitiesOfClass(Player.class, above,
                player -> !player.isSpectator() && !player.onGround() && player.fallDistance > 0).isEmpty();
    }

    private void tickSpit(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(PaleAdderModule.HISS, 1.2F, 1.3F);
        } else if (tick == SPIT.windUp()) {
            playSound(PaleAdderModule.SPIT, 1.2F, 1);
            Vec3 mouth = position().add(aim().scale(0.9 * getScale())).add(0, SPIT_HEIGHT, 0);
            for (int i = 0; i < DROPS; i++) {
                Vec3 way = aim().yRot((i - (DROPS - 1) / 2F) * BETWEEN_DROPS * Mth.DEG_TO_RAD);
                Spit.send(level, this, Spit.Kind.VENOM, mouth, way, SPIT_SPEED, SPIT.reach(), (victim, source) -> strike(victim, SPIT, source));
            }
        }
    }

    /**
     * Rams its teeth into the ground. Two lines of dust run from there to the left and right in front of its target, where the
     * same teeth come out again, far bigger, and stab at its stomach. Until it gets its teeth out again its head can be jumped on.
     */
    private void tickFangs(ServerLevel level, int tick) {
        int ticks = tick - FANGS.windUp();
        if (tick == 0) {
            sentFangs = null;
            playSound(PaleAdderModule.HISS, 1.3F, 0.6F);
        } else if (ticks == 0) {
            playSound(PaleAdderModule.TEETH_IN, 1.3F, 1);
            LivingEntity target = getTarget();
            Vec3 place = target == null ? position().add(aim().scale(FANGS_FROM)) : aheadRoundIt(target, GroundFangs.STABS_AT);
            sentFangs = GroundFangs.place(level, this, place);
        }
        if (sentFangs == null || ticks < 0) {
            return;
        }
        if (ticks <= DUST_RUNS_FOR) {
            sentFangs.showDust(level, teeth(), ticks / (double) DUST_RUNS_FOR);
        } else if (ticks < GroundFangs.STABS_AT) {
            sentFangs.showDust(level, teeth(), 1);
        } else if (ticks == GroundFangs.STABS_AT) {
            sentFangs.playSound(PaleAdderModule.FANGS, 1.3F, 1);
            sentFangs.pierced(level).forEach(victim -> strike(victim, FANGS));
        } else if (ticks < TEETH_STUCK_FOR && isHeadJumpedOn(level)) {
            pinHead();
        }
    }

    /** Where its target will be if it just keeps going. Who runs more to the side than away is taken to run in a circle round the adder. */
    private Vec3 aheadRoundIt(LivingEntity target, int ticks) {
        Vec3 now = target.position().subtract(position()).multiply(1, 0, 1);
        Vec3 then = ahead(target, ticks).subtract(position());
        Vec3 flat = then.multiply(1, 0, 1);
        double away = flat.subtract(now).dot(now.normalize());
        if (Math.abs(away) > flat.subtract(now).length() * 0.7) {
            return position().add(then);
        }
        // As far along the circle as they would get straight on.
        Vec3 way = flat.subtract(now);
        double angle = way.length() / now.length() * Math.signum(now.z * way.x - now.x * way.z);
        return position().add(now.yRot((float) angle)).add(0, then.y, 0);
    }

    private Vec3 teeth() {
        return position().add(aim().scale(TO_HEAD * getScale()));
    }

    private void pinHead() {
        if (open(PINNED)) {
            playSound(PaleAdderModule.PINNED, 1.3F, 1);
        }
    }

    private void tickDart(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(PaleAdderModule.HISS, 1.2F, 0.8F);
        } else if (tick == DART.windUp()) {
            playSound(PaleAdderModule.SLITHER, 1.2F, 1);
        }
        if (!DART.isActive(tick)) {
            return;
        }
        if (horizontalCollision && tick > DART.windUp() + 1 || isEdgeAhead(DART_SPEED, 1, DEEPEST_DROP)) {
            setDeltaMovement(0, getDeltaMovement().y, 0);
            endEarly();
            return;
        }
        dash(DART_SPEED);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(DART.reach(), 0.2, DART.reach()))) {
            strike(victim, DART);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == STRIKE) {
            hasBitten = true;
            playSound(PaleAdderModule.BITE, 1, 1);
        }
    }

    /** Nobody can catch it: all it has to give is its curse. */
    @Override
    public boolean holdsPower() {
        return false;
    }
}
