package dev.spellbeasts.beast.rattlequill;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.power.PowerDamage;
import dev.spellbeasts.util.Abyss;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Shoots its four rows of {@link RattlequillSpine quills} one after the other. They stay in the ground, and when it has none
 * left it calls them back, through whoever is in between. Where players have pulled out at least as many as are left, nothing
 * comes: it sits there bald and open. A rare one also shoots all round, and runs at its
 * target backwards with its long quills levelled like lances.
 */
public final class Rattlequill extends BeastEntity {
    /** Turns its back and shoots two fans, the second into the gaps of the first. */
    static final Attack VOLLEY = new Attack("volley", 22, 11, 14, 12, 11);
    /** Throws a row of quills across the way of its target, and a few on top of whoever has stopped there. */
    static final Attack RAIN = new Attack("rain", 20, 32, 14, 14, 13);
    /** Runs backwards into whoever is too close. */
    static final Attack RUSH = new Attack("rush", 14, 10, 14, 6, 14);
    static final Attack RECALL = new Attack("recall", 28, 24, 16, 16, 14);

    // Only a rare one.
    /** Two rings of quills, the second into the gaps of the first. */
    static final Attack BURST = new Attack("burst", 22, 14, 14, 12, 12);
    /** Gallops backwards after its target, with its long quills ahead, but turns only a little. */
    static final Attack LANCES = new Attack("lances", 20, 32, 14, 14, 15);

    static final int ROWS = 4;
    /** All shooting attacks shoot a second time so many ticks after the first. */
    private static final int SECOND_SHOT = 10;
    private static final int SECOND_THROW = 10;

    private static final int FAN = 5;
    /** Between two quills of a fan, in degrees. At 6 blocks a player fits through. */
    private static final float FAN_GAP = 20;
    private static final double SHOT_SPEED = 0.9;
    /** A fan comes down this far behind its target, so that it flies through at the height of the body. */
    private static final double SHOT_BEYOND = 2;
    private static final double SHORTEST_SHOT = 5;

    private static final int RING = 8;
    private static final float RING_GAP = 360F / RING;

    private static final int RAIN_LEVEL = 3;
    private static final int RAIN_ROW = 7;
    private static final int RAIN_SECOND_ROW = 3;
    private static final double RAIN_GAP = 1.2;
    /** Long enough to see the marks on the ground and to stop. */
    private static final int RAIN_FLIGHT = 20;

    private static final double RUSH_RANGE = 4;
    private static final double RUSH_SPEED = RUSH.reach() / RUSH.active();
    /** Degrees a tick, enough to turn right round before the aim is fixed. */
    private static final float RUSH_TURN = 25;
    private static final double LANCES_SPEED = 0.45;
    /** Degrees a tick. Whoever steps aside late gets away. */
    private static final float LANCES_TURN = 1.5F;
    /** When its hind feet hit the ground before it runs, see the animation. */
    private static final Set<Integer> STAMPS = Set.of(5, 9, 13, 17);
    /** So far ahead of its body the long quills reach. */
    private static final double LANCES_REACH = 0.6;
    /** After a run that has hit nobody it shoots almost at once, at whoever has only just stepped aside. */
    private static final int REST_AFTER_MISS = 12;
    /** One in so many of the quills that a rare one shoots is one of its long ones. */
    private static final int LONG_EVERY = 4;
    private static final int OPEN = 80;
    /** Health points for whoever hits it in the quills by hand. */
    private static final float PRICK = 5;

    /** How many rows of quills it has on its back. */
    private static final EntityDataAccessor<Integer> DATA_ROWS = SynchedEntityData.defineId(Rattlequill.class, EntityDataSerializers.INT);

    /** What it has shot since it last had all its quills. Server only, like everything below. */
    private final List<RattlequillSpine> quills = new ArrayList<>();
    /** How many of them players have pulled out. */
    private int pulled;
    private boolean hasJustRushed;
    private boolean hasJustRun;
    /** Whether its last run with the long quills has hurt somebody. */
    private boolean lancesHit;
    /** Whether a rare one shoots all round next, and not at its target only. Drawn anew with each shot. */
    private boolean wantsBurst = true;

    public Rattlequill(EntityType<? extends Rattlequill> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ROWS, ROWS);
    }

    /** How many rows of quills it has left, 0 to {@link #ROWS}. The front ones go first. Works on both sides. */
    public int rows() {
        return entityData.get(DATA_ROWS);
    }

    // Choosing

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        boolean canShoot = distance <= VOLLEY.reach() && getSensing().hasLineOfSight(target);
        if (isHelper()) {
            return distance < RUSH_RANGE ? RUSH : canShoot ? VOLLEY : null;
        }
        if (rows() == 0) {
            quills.removeIf(quill -> !quill.isAlive());
            if (!quills.isEmpty() || pulled > 0) {
                return RECALL;
            }
            growBack();
        }
        if (distance < RUSH_RANGE && !hasJustRushed
                && !Abyss.isOnTheWay(level(), position(), target.position().subtract(position()), RUSH.reach() + 1)) {
            hasJustRushed = true;
            return RUSH;
        }
        if (!canShoot) {
            return null;
        }
        hasJustRushed = false;
        if (isRare() && !hasJustRun && distance >= RUSH_RANGE
                && !Abyss.isOnTheWay(level(), position(), target.position().subtract(position()), distance + 1)) {
            hasJustRun = true;
            return LANCES;
        }
        hasJustRun = false;
        if (isRare() && rows() > ROWS / 2 && wantsBurst) {
            return BURST;
        }
        return rows() <= ROWS / 2 && beastLevel() >= RAIN_LEVEL ? RAIN : VOLLEY;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == VOLLEY) {
            tickVolley(level, tick);
        } else if (attack == RAIN) {
            tickRain(level, tick);
        } else if (attack == RUSH) {
            tickRush(level, tick);
        } else if (attack == BURST) {
            tickBurst(level, tick);
        } else if (attack == LANCES) {
            tickLances(level, tick);
        } else {
            tickRecall(level, tick);
        }
    }

    /** When it is weak, the second half of its quills follows the first at once. */
    @Override
    protected int restAfter(Attack attack) {
        if (attack == LANCES && !lancesHit) {
            return REST_AFTER_MISS;
        }
        return (attack == VOLLEY || attack == BURST) && isWeak() && rows() > 0 && !isHelper() ? 0 : super.restAfter(attack);
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        if (distance > 9 || !getSensing().hasLineOfSight(target)) {
            super.moveInFight(target, distance);
        } else {
            getNavigation().stop();
        }
    }

    @Override
    protected boolean canReach(LivingEntity target) {
        return distanceTo(target) <= VOLLEY.reach() && hasLineOfSight(target) || super.canReach(target);
    }

    // Shooting

    private void tickVolley(ServerLevel level, int tick) {
        if (tick == 0) {
            wantsBurst = getRandom().nextBoolean();
            playSound(RattlequillModule.RATTLE, 1.5F, 1);
        } else if (tick == VOLLEY.windUp()) {
            shootFan(level, FAN);
        } else if (tick == VOLLEY.windUp() + SECOND_SHOT) {
            // One less, and so exactly between the others.
            shootFan(level, FAN - 1);
        }
    }

    private void tickBurst(ServerLevel level, int tick) {
        if (tick == 0) {
            wantsBurst = getRandom().nextBoolean();
            playSound(RattlequillModule.RATTLE, 1.5F, 0.6F);
        } else if (tick == BURST.windUp()) {
            shootAround(level, 0);
        } else if (tick == BURST.windUp() + SECOND_SHOT) {
            shootAround(level, RING_GAP / 2);
        }
    }

    /** One quill in each direction. @param turn how far the ring is turned away from its aim, in degrees */
    private void shootAround(ServerLevel level, float turn) {
        shootFan(level, BURST, RING, RING_GAP, turn);
    }

    private void shootFan(ServerLevel level, int count) {
        shootFan(level, VOLLEY, count, FAN_GAP, -(count - 1) / 2F * FAN_GAP);
    }

    /**
     * Quills that fly apart and come down behind its target.
     *
     * @param first where the first one flies, in degrees from its aim. The others follow
     */
    private void shootFan(ServerLevel level, Attack attack, int count, float gap, float first) {
        LivingEntity target = getTarget();
        double distance = target == null ? 0 : target.position().subtract(position()).horizontalDistance();
        double length = Math.clamp(distance + SHOT_BEYOND, SHORTEST_SHOT, attack.reach());
        double height = target == null ? getY() : target.getY();
        for (int i = 0; i < count; i++) {
            Vec3 way = aim().yRot((first + i * gap) * Mth.DEG_TO_RAD);
            // Those of a fan all leave from its back, those of a ring from all round it.
            Vec3 from = position().add((attack == VOLLEY ? aim() : way).scale(getBbWidth() / 2)).with(Direction.Axis.Y, getY(0.8));
            Vec3 to = position().add(way.scale(length)).with(Direction.Axis.Y, height);
            shoot(level, attack, from, to, Mth.ceil(length / SHOT_SPEED), false, isLong(i));
        }
        loseRow();
    }

    private void tickRain(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            playSound(RattlequillModule.RATTLE, 1.5F, 0.8F);
        } else if (tick == RAIN.windUp()) {
            if (target != null) {
                throwRow(level, target, ahead(target, RAIN_FLIGHT), RAIN_ROW);
            }
            loseRow();
        } else if (tick == RAIN.windUp() + SECOND_THROW) {
            if (target != null) {
                throwRow(level, target, target.position(), RAIN_SECOND_ROW);
            }
            loseRow();
        }
    }

    /** Quills that come down side by side, across the way from its target to this place. */
    private void throwRow(ServerLevel level, LivingEntity target, Vec3 middle, int count) {
        Vec3 way = middle.subtract(target.position()).multiply(1, 0, 1);
        if (way.lengthSqr() < 1) {
            // Whoever stands there sees the row from the front.
            way = aim();
        }
        Vec3 aside = way.normalize().yRot(Mth.HALF_PI);
        for (int i = 0; i < count; i++) {
            Vec3 to = groundAt(middle.add(aside.scale((i - (count - 1) / 2.0) * RAIN_GAP)));
            if (to != null) {
                shoot(level, RAIN, new Vec3(getX(), getY(0.9), getZ()), to, RAIN_FLIGHT, true, isLong(i));
            }
        }
    }

    /** Whether this quill of a fan, ring or row is one of the long ones of a rare beast. */
    private boolean isLong(int index) {
        return isRare() && index % LONG_EVERY == LONG_EVERY / 2;
    }

    /** The ground at most 3 blocks above or below this place, or null if there is none. */
    private @Nullable Vec3 groundAt(Vec3 place) {
        BlockHitResult ground = level().clip(new ClipContext(place.add(0, 3, 0), place.add(0, -3, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return ground.getType() == HitResult.Type.MISS ? null : ground.getLocation();
    }

    private void shoot(ServerLevel level, Attack attack, Vec3 from, Vec3 to, int ticks, boolean marks, boolean isLong) {
        RattlequillSpine quill = RattlequillSpine.shoot(level, this, attack, from, to, ticks, marks, isLong);
        if (!isHelper()) {
            quills.add(quill);
        }
    }

    /** It has shot one row. A helper is only here for a short time and never runs out. */
    private void loseRow() {
        playSound(RattlequillModule.SHOOT, 1.2F, 0.9F + getRandom().nextFloat() * 0.2F);
        if (!isHelper()) {
            entityData.set(DATA_ROWS, Math.max(0, rows() - 1));
        }
    }

    // Aiming

    /** Where its target will be when the quills or its back get there. The rain looks for its own places. */
    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == VOLLEY || attack == BURST ? AIM_LOCK + distance / SHOT_SPEED
                : attack == LANCES ? AIM_LOCK + distance / LANCES_SPEED : attack == RUSH ? AIM_LOCK + distance / RUSH_SPEED : 0;
    }

    /** Its weapons are on its back. */
    @Override
    protected float facing(Attack attack) {
        return attack == VOLLEY || attack == RUSH || attack == LANCES ? 180 : 0;
    }

    /** A rush leaves it little time to turn its back, and it nearly always faces its target before. */
    @Override
    protected float turnSpeed() {
        return currentAttack() == RUSH ? RUSH_TURN : super.turnSpeed();
    }

    // The rush

    private void tickRush(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(RattlequillModule.RATTLE, 1.5F, 1.3F);
        }
        if (!RUSH.isActive(tick)) {
            return;
        }
        dash(RUSH_SPEED);
        runInto(level, RUSH, tick);
    }

    /** Hurts whoever it touches, and stops at a wall. */
    private void runInto(ServerLevel level, Attack attack, int tick) {
        AABB quills = getBoundingBox().inflate(0.2);
        if (attack == LANCES) {
            quills = quills.expandTowards(aim().scale(LANCES_REACH));
        }
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, quills)) {
            lancesHit |= strike(victim, attack);
        }
        if (horizontalCollision && tick > attack.windUp()) {
            endEarly();
        }
    }

    private void tickLances(ServerLevel level, int tick) {
        if (tick == 0) {
            lancesHit = false;
            playSound(RattlequillModule.RATTLE, 1.5F, 0.8F);
        } else if (STAMPS.contains(tick)) {
            playSound(RattlequillModule.STAMP, 1, 0.9F + getRandom().nextFloat() * 0.2F);
        }
        if (!LANCES.isActive(tick)) {
            return;
        }
        if (tick % 4 == 0) {
            playSound(RattlequillModule.GALLOP, 1, 0.9F + getRandom().nextFloat() * 0.2F);
        }
        LivingEntity target = getTarget();
        // Once it is past its target it goes straight on.
        if (target != null && target.position().subtract(position()).dot(aim()) > 0) {
            turnAim(target.position(), LANCES_TURN);
        }
        // It turns, so what lay ahead of it at the start says nothing about now.
        if (Abyss.isOnTheWay(level, position(), aim(), 2)) {
            setDeltaMovement(0, getDeltaMovement().y, 0);
            endEarly();
            return;
        }
        dash(LANCES_SPEED);
        runInto(level, LANCES, tick);
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        // A helper keeps the monster near, or its player would have to run after it.
        if (attack == LANCES || attack == RUSH && !isHelper()) {
            toss(victim, aim(), 0.6);
        }
    }

    // Calling the quills back

    private void tickRecall(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(RattlequillModule.CALL, 1.5F, 1);
            quills.forEach(RattlequillSpine::tremble);
        }
        if (tick < RECALL.windUp()) {
            if (tick % 2 == 0) {
                showWaysBack(level, tick);
            }
        } else if (tick == RECALL.windUp()) {
            quills.removeIf(quill -> !quill.isAlive());
            if (pulled > 0 && pulled >= quills.size()) {
                stayBald();
            } else {
                Vec3 middle = getBoundingBox().getCenter();
                quills.forEach(quill -> quill.comeBack(RECALL, middle));
            }
        } else if (tick == RECALL.windUp() + RECALL.active()) {
            growBack();
        }
    }

    /** A spark runs from every quill to the beast, along the line on which it will fly. */
    private void showWaysBack(ServerLevel level, int tick) {
        double share = tick % 14 / 14.0;
        Vec3 middle = getBoundingBox().getCenter();
        for (RattlequillSpine quill : quills) {
            if (quill.isAlive()) {
                Vec3 spark = quill.position().lerp(middle, share);
                level.sendParticles(RattlequillSpine.DUST, spark.x, spark.y + 0.1, spark.z, 1, 0, 0, 0, 0);
            }
        }
    }

    /** Too few are left to call. */
    private void stayBald() {
        forgetQuills();
        playSound(RattlequillModule.HURT, 1.5F, 0.8F);
        if (!open(OPEN)) {
            // It was open a moment ago. The call is over all the same.
            stopAttack();
        }
    }

    private void forgetQuills() {
        quills.forEach(Entity::discard);
        quills.clear();
        pulled = 0;
    }

    private void growBack() {
        forgetQuills();
        entityData.set(DATA_ROWS, ROWS);
    }

    /** A player has pulled this one out. The more they have, the higher it sounds. */
    void quillPulled(RattlequillSpine quill) {
        if (quills.remove(quill)) {
            pulled++;
            quill.playSound(RattlequillModule.PULL, 0.8F, Math.min(2, 0.8F + pulled * 0.08F));
        }
    }

    // Who gets hurt

    /** Whether its quills may hurt this at all. */
    boolean mayPrick(Entity entity) {
        return entity instanceof LivingEntity victim && mayStrike(victim);
    }

    /** One of its quills touches someone. */
    void prick(LivingEntity victim, RattlequillSpine quill, Attack attack) {
        strike(victim, attack, isHelper() ? strikeSource() : damageSources().mobProjectile(quill, this));
    }

    /** It wears what it gives: whoever hits it by hand from behind gets pricked, as long as there are quills on its back. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean isHurt = super.hurtServer(level, source, damage);
        // Not for thorns and powers, or two of these would go on for ever.
        if (isHurt && isAlive() && rows() > 0 && source.isDirect() && source.getEntity() instanceof LivingEntity attacker
                && !source.is(DamageTypes.THORNS) && !source.is(PowerDamage.BEAST_POWER) && mayStrike(attacker)
                && attacker.position().subtract(position()).dot(Vec3.directionFromRotation(0, yBodyRot)) < 0) {
            attacker.hurtServer(level, damageSources().thorns(this), PRICK);
        }
        return isHurt;
    }

    // Every tick

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide() && rows() < ROWS && getTarget() == null && currentAttack() == null && !isOpen()) {
            // The fight is over. Nobody should have to pick up after it.
            growBack();
        }
    }

    // Sounds

    @Override
    protected SoundEvent getAmbientSound() {
        return RattlequillModule.AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return RattlequillModule.HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return RattlequillModule.DEATH;
    }
}
