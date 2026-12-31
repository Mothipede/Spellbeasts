package dev.spellbeasts.beast.mendingstag;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.GroundRing;
import dev.spellbeasts.boss.Show;
import dev.spellbeasts.power.Targets;
import dev.spellbeasts.util.WarningParticles;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.BinaryAnimator;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.level.gameevent.EntityPositionSource;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.PositionSource;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A stag in the rut, which takes everybody for a rival. It keeps its distance, rides three tilts through whoever faces it, and comes
 * close while it has no breath for more. Its antlers lock on a raised shield, and there it hangs; but the toss tears a
 * shield aside, and the kick comes from behind. It stamps rings into the ground and goes round in a whirl with its antlers down. A
 * rare one also roars people off their feet, and has torn a bramble hedge out with its antlers: whoever the thorns catch in the
 * whirl is dragged in front of the antlers for the toss, and brambles grow out of its tracks when it runs round people.
 *
 * <p>With {@link MendingHind hinds} it doesn't tilt until a horn or a bell has scattered them. See {@link MendingStagModule#HINDS}.
 */
public final class MendingStag extends BeastEntity implements GrazeGoal.Grazer {
    static final Attack TOSS = new Attack("antler_toss", 16, 4, 18, 3, 12);
    static final Attack VAULT = new Attack("vault_kick", 14, 14, 16, 4, 14);
    static final Attack TILT = new Attack("tilt", 20, 24, 16, 16, 13);
    static final Attack WHIRL = new Attack("whirl", 18, 8, 18, 3.6F, 11);
    static final Attack STAMP = new Attack("stamp", 18, 14, 18, 7, 9);
    // Only a rare one has these.
    static final Attack ROAR = new Attack("roar", 22, 12, 16, 9, 7);
    static final Attack BRIARS = new Attack("briars", 16, 44, 14, 10, 9);

    /** How far away its hinds may be and still run from a horn that it hears. */
    private static final double HERD_RANGE = 48;
    /** The furthest the game carries the sound of a horn or a bell to a listener for certain. */
    private static final int HEARING = 16;

    /** The vault is in the air for this long; then it lands and kicks. */
    private static final int VAULT_AIR = 11;
    private static final double VAULT_HEIGHT = 2.4;
    /** It comes down this far behind the one it jumps over, so that its hind legs reach back to them. */
    private static final double VAULT_BEYOND = 2.2;
    /** Even after someone who runs away. */
    private static final double LONGEST_VAULT = 11;

    /** In one run. At low health it rides one more. */
    private static final int TILTS = 3;
    /** After the last tilt it stands there for this long, out of breath: the chance to hit it. */
    private static final int BREATH = 44;
    /** Between any other two attacks. */
    private static final int REST = 24;
    /** So many attacks at close range come between two runs of tilts. */
    private static final int CLOSE_ATTACKS = 2;
    /** It tilts again before that only at somebody who stays this far away. */
    private static final double FAR = 8;
    private static final double TILT_SPEED = 0.7;
    /** How far a tilt bends after its target, in degrees a tick. */
    private static final float TILT_TURNS = 2.5F;
    /** A raised shield catches its antlers in a tilt and opens it for this long. */
    static final int LOCKED = 60;
    /** The toss tears a shield aside for as long as an axe does. */
    private static final float SHIELD_DOWN_SECONDS = 5;
    /** Who hears the roar from in front can hardly run for this long. */
    private static final int DAZED = 50;
    private static final float ROAR_ANGLE = 100;
    /** Whom the brambles catch lands this far from the middle of it, and is held back for so long. */
    private static final double DRAGGED_TO = 1.8;
    private static final int SNAGGED = 30;
    /** With somebody on its brambles it stops here, so soon after the whirl's last blow. */
    private static final int WHIRL_CUT_SHORT = 8;
    private static final int STAMP_INTERVAL = 120;
    /** It runs round its target this far away, not quite all the way: that leaves a way out. */
    private static final double BRIAR_CIRCLE = 5;
    private static final double BRIAR_SPEED = 0.6;
    private static final int BRIAR_EVERY = 4;
    private static final int BRIARS_STAND = 120;
    private static final int BRIARS_INTERVAL = 300;
    /** The ticks of a tilt's wind-up in which a forehoof tears the ground. The last is just before the aim locks. */
    private static final List<Integer> SCRAPES = List.of(9, 15);

    /** Off its brambles. */
    private static final BlockParticleOption LEAVES = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SWEET_BERRY_BUSH.defaultBlockState());


    private static final EntityDataAccessor<Boolean> DATA_GRAZING =
            SynchedEntityData.defineId(MendingStag.class, EntityDataSerializers.BOOLEAN);

    /** Client: how far its head has gone down to the grass. */
    public final BinaryAnimator grazing = new BinaryAnimator(GrazeGoal.HEAD_DOWN_TICKS);
    private final DynamicGameEventListener<Ears> ears = new DynamicGameEventListener<>(new Ears());

    /** Game time until which a hind that can heal is known to be near. The hinds keep pushing it on. */
    private long guardedUntil;
    private double vaultSpeed;
    /** How many tilts of this run are still to come after the current one. */
    private int tiltsLeft;
    /** Game time until which it stands still after its last tilt. */
    private long outOfBreathUntil;
    /** The hind it is running to for help, at low health. */
    private @Nullable MendingHind refuge;
    /** Whether a hind has helped it up at low health. Only once in its life. */
    private boolean wasComforted;
    /** To notice when velvet has to fall. */
    private int velvetBefore = 3;
    /** How many attacks at close range are still to come before it tilts again. */
    private int closeLeft;
    /** A rare one: whether it has just roared, and how many attacks at close range since its last whirl. */
    private boolean hasRoared;
    private final GroundRing stampRing = new GroundRing(this, STAMP);
    /** Whether it runs round to the left. */
    private boolean runsLeft;
    /** Whether its brambles have just caught somebody, whom it now tosses. */
    private boolean hasCaught;

    public MendingStag(EntityType<? extends MendingStag> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_GRAZING, false);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(5, new GrazeGoal<>(this));
        // Looks up at once when someone comes near.
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, GrazeGoal.SHY_RANGE, 0.3F));
    }

    // The herd

    @Override
    protected void onAppear(ServerLevel level) {
        for (int i = 0; i < MendingStagModule.HINDS; i++) {
            MendingHind hind = MendingStagModule.HIND.create(level, EntitySpawnReason.REINFORCEMENT);
            Vec3 place = LandRandomPos.getPos(this, 5, 3);
            Vec3 at = place == null ? position() : place;
            hind.snapTo(at.x, at.y, at.z, getRandom().nextFloat() * 360, 0);
            hind.join(this);
            level.addFreshEntity(hind);
        }
    }

    /** Its hinds within this distance, nearest first, whatever they are doing. Looks for them each time, so ask rarely. */
    private List<MendingHind> hindsWithin(double distance) {
        return level().getEntitiesOfClass(MendingHind.class, getBoundingBox().inflate(distance), hind -> hind.stag() == this)
                .stream().sorted(Comparator.comparingDouble(this::distanceToSqr)).toList();
    }

    /** Called by each hind that stands near and could heal it, once a second. */
    void guard() {
        guardedUntil = level().getGameTime() + MendingHind.HEAL_INTERVAL + 5;
    }

    /** Whether no hind is near enough to heal it. Then it fights its duel. */
    private boolean isAlone() {
        return level().getGameTime() >= guardedUntil;
    }

    /** Whether it is on its way to this hind for help, so that she should wait. */
    boolean isRunningTo(MendingHind hind) {
        return refuge == hind;
    }

    private void onHorn(Vec3 source) {
        List<MendingHind> hinds = hindsWithin(HERD_RANGE);
        hinds.forEach(hind -> hind.scatter(source));
        guardedUntil = 0;
        if (!hinds.isEmpty()) {
            playSound(MendingStagModule.BELLOW, 1.5F, 1);
            trickWorked();
        }
    }

    @Override
    public void updateDynamicGameEventListener(BiConsumer<DynamicGameEventListener<?>, ServerLevel> action) {
        if (level() instanceof ServerLevel level) {
            action.accept(ears, level);
        }
    }

    /** Hears goat horns and bells through the game's own events. */
    private final class Ears implements GameEventListener {
        private final PositionSource source = new EntityPositionSource(MendingStag.this, getEyeHeight());

        @Override
        public PositionSource getListenerSource() {
            return source;
        }

        @Override
        public int getListenerRadius() {
            return HEARING;
        }

        @Override
        public boolean handleGameEvent(ServerLevel level, Holder<GameEvent> event, GameEvent.Context context, Vec3 at) {
            // A bell has no event of its own: it says that its block changed.
            boolean heard = event.is(GameEvent.INSTRUMENT_PLAY.key()) || event.is(GameEvent.BLOCK_CHANGE.key())
                    && level.getBlockState(BlockPos.containing(at)).getBlock() instanceof BellBlock;
            if (heard && !isHelper()) {
                onHorn(at);
            }
            return heard;
        }
    }

    // Fighting

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (isHelper()) {
            // It stays with its owner to heal, and only pushes away what comes close.
            return distance < TOSS.reach() ? TOSS : null;
        }
        if (refuge != null) {
            return null;
        }
        boolean seesTarget = getSensing().hasLineOfSight(target);
        if (hasCaught) {
            hasCaught = false;
            // Whoever has torn loose by then has to deal with the vault, if there is one.
            if (seesTarget && distance < TOSS.reach() + 1) {
                return TOSS;
            }
        }
        if (tiltsLeft > 0 && seesTarget) {
            return TILT;
        }
        // Who gives it no room, or stands in a corner, gets it from up close in the end.
        double runUp = closeLeft > 0 ? FAR : closeLeft > -CLOSE_ATTACKS ? 4 : 2;
        if (isAlone() && seesTarget && distance >= runUp && distance < TILT.reach()) {
            if (isRare() && distance < BRIARS.reach() && hasRested(BRIARS, BRIARS_INTERVAL)) {
                // With thorns all round there is less room to step out of a tilt's way.
                return BRIARS;
            }
            // The roar comes once before a run, and holds people where the tilts will find them.
            hasRoared = isRare() && !hasRoared && distance < ROAR.reach();
            return hasRoared ? ROAR : TILT;
        }
        boolean canVault = onGround() && distance < 7 && seesTarget && hasRoomAbove() && !isCliffBehind(target, distance);
        if (distance >= TOSS.reach() + 0.5) {
            if (canVault) {
                closeLeft--;
                return VAULT;
            }
            return null;
        }
        closeLeft--;
        return choose()
                .add(true, TOSS, 3)
                .add(canVault, VAULT, isCrowded() ? 5 : 3)
                .add(lastAttack() != null, WHIRL, isCrowded() || isAtItsBack(target) ? 8 : 4)
                .add(onGround() && hasRested(STAMP, STAMP_INTERVAL), STAMP, 4)
                .pick();
    }

    /** Whether nothing would stop it from jumping over someone. */
    private boolean hasRoomAbove() {
        return level().noCollision(this, getBoundingBox().expandTowards(0, VAULT_HEIGHT, 0));
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == TOSS) {
            tickToss(level, tick);
        } else if (attack == VAULT) {
            tickVault(level, tick);
        } else if (attack == ROAR) {
            tickRoar(level, tick);
        } else if (attack == WHIRL) {
            tickWhirl(level, tick);
        } else if (attack == STAMP) {
            tickStamp(level, tick);
        } else if (attack == BRIARS) {
            tickBriars(level, tick);
        } else {
            tickTilt(level, tick);
        }
    }

    /** Its breath gathers at its mouth, and then the roar rolls out along the ground. Trees and walls keep it off, and so does its back. */
    private void tickRoar(ServerLevel level, int tick) {
        Vec3 mouth = getEyePosition().add(aim().scale(1.4));
        if (tick < ROAR.windUp()) {
            WarningParticles.send(level, ParticleTypes.CLOUD, mouth.x, mouth.y, mouth.z, 1, 0.15, 0.1, 0.15, 0.01);
        } else if (tick == ROAR.windUp()) {
            playSound(MendingStagModule.ROAR, 2.5F, 1);
            level.sendParticles(LEAVES, mouth.x, mouth.y + 0.4, mouth.z, 20, 0.7, 0.4, 0.7, 0);
        }
        if (ROAR.isActive(tick)) {
            // It reaches as far as it hurts, at both ends of the active part.
            double out = 1.5 + (tick - ROAR.windUp()) * (ROAR.reach() - 1.5) / ROAR.active();
            for (float side = -ROAR_ANGLE / 2; side <= ROAR_ANGLE / 2; side += 12.5F) {
                Vec3 at = position().add(aim().yRot((float) Math.toRadians(side)).scale(out));
                WarningParticles.send(level, ParticleTypes.CLOUD, at.x, at.y + 0.3, at.z, 1, 0.1, 0.1, 0.1, 0.02);
            }
            strikeInFront(ROAR, ROAR_ANGLE);
        }
    }

    /** It rears up and comes down with both forehooves. */
    private void tickStamp(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(MendingStagModule.LOWER, 1.5F, 0.7F);
        } else if (tick == STAMP.windUp()) {
            playSound(MendingStagModule.STRIKE, 1.5F, 0.6F);
            tearGround(level, position().add(aim()), 30, 0.4);
        }
        stampRing.tick(level, tick);
    }

    /** It gallops round its target, and brambles shoot up out of its tracks. They hurt whoever touches them, and one blow cuts them. */
    private void tickBriars(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        if (tick == 0) {
            runsLeft = getRandom().nextBoolean();
            playSound(MendingStagModule.BELLOW, 1.5F, 1.2F);
        }
        if (target == null || tick < BRIARS.windUp() - AIM_LOCK || tick >= BRIARS.windUp() + BRIARS.active()) {
            return;
        }
        Vec3 out = target.position().vectorTo(position()).multiply(1, 0, 1);
        double tooFar = Math.clamp((out.length() - BRIAR_CIRCLE) / 2, -1, 1);
        Vec3 round = out.normalize().yRot(runsLeft ? Mth.HALF_PI : -Mth.HALF_PI);
        turnAim(position().add(round).subtract(out.normalize().scale(tooFar)), 30);
        if (!BRIARS.isActive(tick)) {
            return;
        }
        if (horizontalCollision && tick > BRIARS.windUp() || onGround() && isCliffAt(aim().scale(1.5))) {
            stopAttack();
            return;
        }
        dash(BRIAR_SPEED);
        if (tick % BRIAR_EVERY == 0 && onGround()) {
            Vec3 track = position().subtract(aim());
            tearGround(level, track, 8, 0.2);
            level.sendParticles(LEAVES, track.x, track.y + 0.5, track.z, 8, 0.2, 0.4, 0.2, 0);
            Show.of(this, Show.Kind.SPIKE, track, getRandom().nextInt(360), BRIARS_STAND).size(1.3).wide(24)
                    .block(Blocks.MANGROVE_ROOTS.defaultBlockState()).stands(1, false)
                    .hits(victim -> strikeLate(victim, BRIARS, strikeSource())).appear();
        }
    }

    /** Its antlers go all round it, and the brambles of a rare one fly out as far as it hurts. */
    private void tickWhirl(ServerLevel level, int tick) {
        if (tick == 0) {
            hasCaught = false;
            playSound(MendingStagModule.LOWER, 1.5F, 0.8F);
        } else if (tick == WHIRL.windUp()) {
            playSound(MendingStagModule.LEAP, 1.5F, 0.8F);
        }
        if (WHIRL.isActive(tick)) {
            strikeInFront(WHIRL, 360);
            if (!isRare()) {
                return;
            }
            // Leaves come off along the way of the tips.
            Vec3 out = aim().yRot((float) Math.toRadians(360.0 * (tick - WHIRL.windUp()) / WHIRL.active())).scale(WHIRL.reach());
            for (int side = -1; side <= 1; side += 2) {
                level.sendParticles(LEAVES, getX() + side * out.x, getY(0.4), getZ() + side * out.z, 6, 0.4, 0.2, 0.4, 0);
            }
        } else if (hasCaught && tick == WHIRL.windUp() + WHIRL.active() + WHIRL_CUT_SHORT) {
            stopAttack();
        }
    }

    /** Throws up what the ground at this place is made of. */
    private void tearGround(ServerLevel level, Vec3 at, int count, double upward) {
        BlockState ground = level.getBlockState(BlockPos.containing(at.x, getY() - 0.2, at.z));
        if (!ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, getY() + 0.1, at.z, count, 0.25, upward, 0.25, 0.1);
        }
    }

    private void tickToss(ServerLevel level, int tick) {
        if (tick == 0) {
            playSound(MendingStagModule.LOWER, 1, 1);
        } else if (tick == TOSS.windUp()) {
            // The antlers were in it.
            tearGround(level, position().add(aim().scale(1.8)), 30, 0.5);
        }
        if (TOSS.isActive(tick)) {
            strikeInFront(TOSS, 100);
        }
    }

    private void tickVault(ServerLevel level, int tick) {
        LivingEntity target = getTarget();
        int inAir = tick - VAULT.windUp();
        if (tick == VAULT.windUp() - AIM_LOCK) {
            // The same moment in which the aim locks. Whoever then runs towards it ends up far behind its hooves.
            double distance = target == null ? 0 : aimedPlace(VAULT, target).distanceTo(position());
            double length = Math.min(distance + VAULT_BEYOND, LONGEST_VAULT);
            // The target may have run towards a cliff since the attack was chosen. Then it leaps on the spot.
            vaultSpeed = isCliffAt(aim().scale(length)) ? 0 : length / VAULT_AIR;
        } else if (inAir >= 0 && inAir < VAULT_AIR) {
            if (inAir == 0) {
                playSound(MendingStagModule.LEAP, 1, 1);
                tearGround(level, position().subtract(aim()), 14, 0.2);
            }
            dash(vaultSpeed);
            // A set curve instead of gravity: high enough to run under, and down in time for the kick.
            Vec3 motion = getDeltaMovement();
            setDeltaMovement(motion.x, vaultHeight(inAir + 1) - vaultHeight(inAir), motion.z);
        } else if (inAir > VAULT_AIR && VAULT.isActive(tick)) {
            if (inAir == VAULT_AIR + 1) {
                tearGround(level, position().add(aim().scale(0.5)), 14, 0.2);
            }
            strikeAround(position().subtract(aim().scale(VAULT.reach() * 0.6)), VAULT.reach() / 2, VAULT);
        }
    }

    /** How high above the ground it is, this many ticks into the leap. */
    private static double vaultHeight(int ticks) {
        double part = (double) ticks / VAULT_AIR;
        return 4 * VAULT_HEIGHT * part * (1 - part);
    }

    private void tickTilt(ServerLevel level, int tick) {
        if (tiltsLeft == 0 && tick > 0) {
            outOfBreathUntil = level.getGameTime() + BREATH;
        }
        if (tick == 0) {
            boolean first = tiltsLeft == 0;
            tiltsLeft = first ? (isWeak() ? TILTS : TILTS - 1) : tiltsLeft - 1;
            closeLeft = CLOSE_ATTACKS;
            playSound(first ? MendingStagModule.BELLOW : MendingStagModule.LOWER, 1.5F, 1);
        }
        if (SCRAPES.contains(tick)) {
            // Its left forehoof, which throws the ground out behind it.
            tearGround(level, position().add(aim().scale(0.3)).add(aim().yRot((float) Math.PI / 2).scale(0.25)), 12, 0.2);
            Vec3 nose = position().add(aim().scale(1.3)).add(0, 0.7, 0);
            level.sendParticles(ParticleTypes.CLOUD, nose.x, nose.y, nose.z, 4, 0.12, 0.05, 0.12, 0.02);
        }
        if (!TILT.isActive(tick)) {
            return;
        }
        if (horizontalCollision && tick > TILT.windUp() || onGround() && isCliffAt(aim().scale(1.5))) {
            stopAttack();
            return;
        }
        bendAfterTarget(TILT_TURNS);
        dash(TILT_SPEED);
        if (tick % 4 == 0 && onGround()) {
            tearGround(level, position().subtract(aim().scale(0.6)), 8, 0.2);
        }
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.3))) {
            strike(victim, TILT);
        }
    }

    /** Whether a vault over this target would end in a drop. */
    private boolean isCliffBehind(LivingEntity target, double distance) {
        Vec3 to = target.position().subtract(position()).multiply(1, 0, 1).normalize();
        return isCliffAt(to.scale(distance + VAULT_BEYOND));
    }

    /** Whether there is no ground this far from it, down to 4 blocks below its feet. */
    private boolean isCliffAt(Vec3 offset) {
        return level().noCollision(this, getBoundingBox().move(offset).expandTowards(0, -4, 0));
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        if (attack == TOSS) {
            Targets.lift(victim, 2.65);
        } else if (attack == VAULT) {
            Targets.lift(victim, 0.75);
        } else if (attack == ROAR) {
            toss(victim, position().vectorTo(victim.position()), 0.6);
        } else if (attack == WHIRL && !isRare()) {
            toss(victim, position().vectorTo(victim.position()), 0.8);
        } else if (attack == WHIRL) {
            Vec3 here = victim.position().vectorTo(position()).multiply(1, 0, 1);
            toss(victim, here, Math.max(0, here.length() - DRAGGED_TO) / Targets.THROW_LENGTH);
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SNAGGED, 1), this);
            hasCaught |= victim == getTarget();
        }
        if (attack == ROAR) {
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, DAZED, 2), this);
            // It is no blow, so it doesn't sound like one.
            return;
        }
        playSound(MendingStagModule.STRIKE, 1, 1);
    }

    @Override
    protected void blockedByItem(LivingEntity defender, DamageSource source, float damage, boolean fullyBlocked) {
        super.blockedByItem(defender, source, damage, fullyBlocked);
        if (currentAttack() == TILT) {
            tiltsLeft = 0;
            setDeltaMovement(aim().scale(-0.3).add(0, 0.2, 0));
            if (!open(LOCKED)) {
                // It was open a moment ago. The shield still ends the charge.
                stopAttack();
            }
        }
    }

    @Override
    public float getSecondsToDisableBlocking() {
        return currentAttack() == TOSS ? SHIELD_DOWN_SECONDS : super.getSecondsToDisableBlocking();
    }

    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return AIM_LOCK + (attack == VAULT ? VAULT_AIR : attack == TILT ? distance / TILT_SPEED : 0);
    }

    @Override
    protected int restAfter(Attack attack) {
        if (attack != TILT) {
            // Whoever is dazed has the tilt to deal with at once, and whoever hangs in the thorns the toss.
            return attack == ROAR || attack == WHIRL && hasCaught ? 1 : REST;
        }
        // Between two tilts it only turns round.
        return tiltsLeft > 0 ? 4 : BREATH;
    }

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        // Alone it waits for you at a distance, like in a duel. If it has lost sight of you it comes looking instead.
        boolean duel = isAlone() && getSensing().hasLineOfSight(target);
        if (isHelper()) {
            stayWith(owner());
        } else if (refuge != null) {
            runToRefuge(refuge);
        } else if (level().getGameTime() < outOfBreathUntil) {
            getNavigation().stop();
        } else if (duel && closeLeft <= 0 && distance < 6) {
            makeRoom(target);
        } else if (duel && closeLeft <= 0 ? distance > 10 : distance > 2.5) {
            super.moveInFight(target, distance);
        } else {
            getNavigation().stop();
        }
    }

    /** Runs off a little way, because a duel needs a run-up. */
    private void makeRoom(LivingEntity target) {
        if (getNavigation().isDone()) {
            Vec3 away = LandRandomPos.getPosAway(this, 10, 4, target.position());
            if (away != null) {
                getNavigation().moveTo(away.x, away.y, away.z, 1);
            }
        }
    }

    // Low health

    private void runToRefuge(MendingHind hind) {
        if (distanceTo(hind) > 2.5) {
            if (tickCount % 10 == 0) {
                getNavigation().moveTo(hind, 1.1);
            }
            return;
        }
        refuge = null;
        wasComforted = true;
        heal(getMaxHealth() * 0.2F);
        playSound(MendingStagModule.HEAL, 1.5F, 0.8F);
        ((ServerLevel) level()).sendParticles(ParticleTypes.HEART, getX(), getY(1), getZ(), 8, 0.6, 0.4, 0.6, 0);
    }

    /** The nearest hind that can heal and that it can get to, or null if it doesn't need one now. */
    private @Nullable MendingHind findRefuge() {
        if (!isWeak() || wasComforted || getTarget() == null || isHelper()) {
            return null;
        }
        return hindsWithin(24).stream().filter(MendingHind::canHeal).filter(this::hasPathTo).findFirst().orElse(null);
    }

    private boolean hasPathTo(MendingHind hind) {
        Path path = getNavigation().createPath(hind, 1);
        return path != null && path.canReach();
    }

    // Helping from a book

    private void stayWith(ServerPlayer owner) {
        if (tickCount % 10 == 0 && distanceTo(owner) > 4) {
            getNavigation().moveTo(owner, 1);
        }
    }

    @Override
    protected boolean canReach(LivingEntity target) {
        // A helper doesn't go after anyone, so there is nothing to give up.
        return isHelper() || super.canReach(target);
    }

    // Every tick

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level)) {
            grazing.tick(entityData.get(DATA_GRAZING));
            stampRing.show();
        } else if (tickCount % 10 == 0) {
            // While no hind can be reached, each of them costs a long search for a path, so it doesn't ask as often then.
            if (refuge != null || tickCount % 40 == 0) {
                refuge = findRefuge();
            }
            if (getTarget() == null) {
                tiltsLeft = 0;
            }
            dropVelvet(level);
        }
    }

    /** How many of the three rows of velvet on its antlers are left. They show its health; works on both sides. */
    public int velvet() {
        float part = getHealth() / getMaxHealth();
        return part > 0.75F ? 3 : part > 0.5F ? 2 : part > 0.25F ? 1 : 0;
    }

    private void dropVelvet(ServerLevel level) {
        if (velvet() < velvetBefore) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BROWN_MUSHROOM_BLOCK.defaultBlockState()),
                    getX(), getY(1.3), getZ(), 24, 0.6, 0.3, 0.6, 0);
        }
        velvetBefore = velvet();
    }

    @Override
    public void setGrazing(boolean isGrazing) {
        entityData.set(DATA_GRAZING, isGrazing);
    }

    // Sounds

    @Override
    public int getAmbientSoundInterval() {
        return 200;
    }

    // Saving

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("WasComforted", wasComforted);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        wasComforted = input.getBooleanOr("WasComforted", false);
    }
}
