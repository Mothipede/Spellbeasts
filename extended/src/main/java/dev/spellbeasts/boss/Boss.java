package dev.spellbeasts.boss;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Capture;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.FighterSounds;
import dev.spellbeasts.beast.HoldsPower;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.item.Essence;
import dev.spellbeasts.power.Weapon;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What all bosses share: three phases, the boss bar and music, a body that nothing moves, and an end that leaves its power.
 * Everything about waking and sleeping belongs to {@link ArenaLecternBlockEntity}.
 *
 * <p>A boss overrides {@link #options}, {@link #tickAttack} and {@link #share}.
 */
public abstract class Boss extends Fighter implements HoldsPower {
    /** The last phase. They are counted from 1; while it wakes, it is in phase 0. */
    protected static final int LAST_PHASE = 3;
    /** How long it stays open once its trick is solved. */
    protected static final int OPEN = 100;
    /** Shown when it wakes and between two phases. Nothing gets hurt meanwhile, neither it nor by it. */
    public static final Attack PHASE_CHANGE = new Attack("phase", 60, 0, 0, 0, 0);
    /** When in the change the new phase begins to show; the animation has its peak there. */
    private static final int CHANGES_AT = 34;

    private static final int LEVEL = 3;
    private static final int EXPERIENCE = 200;
    private static final int ESSENCE = 16;
    private static final int LOOKS_FOR_SOMEONE_ELSE_EVERY = 100;
    private static final int DEATH_TICKS = 40;
    /** In seconds. */
    private static final float SHIELD_DOWN_FOR = 5;

    private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(Boss.class, EntityDataSerializers.INT);

    private final ServerBossEvent bar;
    /** Null for one that isn't in an arena, which only happens in tests. */
    private @Nullable ArenaLecternBlockEntity lectern;
    private @Nullable Attack last;
    private @Nullable Attack beforeLast;

    protected Boss(EntityType<? extends Boss> entityType, Level level) {
        super(entityType, level);
        bar = new ServerBossEvent(Mth.createInsecureUUID(random), getDisplayName(), type().barColor(), BossEvent.BossBarOverlay.NOTCHED_6);
        // The numbers on the sheets are those of level III.
        setBeastLevel(LEVEL);
        xpReward = EXPERIENCE;
    }

    /** What every boss starts from. The health may be more than the 1024 that the game allows, see {@link #partOfItsHealth}. */
    public static AttributeSupplier.Builder attributes(double health, double blocksPerSecond) {
        return baseAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.MOVEMENT_SPEED, walkingSpeed(blocksPerSecond))
                .add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1);
    }

    public final BossType<?> type() {
        return BossType.of(getType());
    }

    @Override
    protected final FighterSounds sounds() {
        return type().sounds();
    }

    @Override
    public final List<Attack> attacks() {
        return type().attacks();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, 1);
    }

    /** 1 to {@link #LAST_PHASE}, or 0 while it wakes. Works on both sides. */
    public final int phase() {
        return entityData.get(DATA_PHASE);
    }

    // In its arena

    /** Puts it at the far end of its arena, just waking up. Called once, before it is added to the world. */
    final void wakeIn(ArenaLecternBlockEntity lectern) {
        this.lectern = lectern;
        Arena arena = lectern.arena();
        Vec3 place = arena.standAt(0, 1, 3 - type().arena().radius);
        snapTo(place.x, place.y, place.z, arena.door().toYRot(), 0);
        yBodyRot = yHeadRot = getYRot();
        entityData.set(DATA_PHASE, 0);
        startAttack(PHASE_CHANGE);
    }

    /** Where it fights, or null in a test. */
    protected final @Nullable Arena arena() {
        return lectern == null ? null : lectern.arena();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level) || !isAlive()) {
            return;
        }
        bar.setProgress(getHealth() / getMaxHealth());
        if (lectern == null) {
            return;
        }
        if (lectern.isRemoved() || lectern.boss() != this) {
            // The lectern's chunk was unloaded, or the fight is over. Without it, this one belongs to nobody.
            discard();
            return;
        }
        Arena arena = lectern.arena();
        if (!arena.contains(position()) || tickCount % 20 == 0 && isInWall()) {
            // Nothing in a whole arena can do this to it. But a boss that is stuck would spoil the fight.
            Vec3 middle = arena.standAt(0, 1, -3);
            teleportTo(middle.x, middle.y, middle.z);
            setDeltaMovement(Vec3.ZERO);
        }
        if (tickCount % 10 == 0) {
            updateAudience(level, arena);
        }
    }

    // Boss bar and music

    /** Everyone in the arena sees its health and hears its music, also those who died or only watch. */
    private void updateAudience(ServerLevel level, Arena arena) {
        List<ServerPlayer> inside = level.getPlayers(player -> arena.contains(player.position()));
        for (ServerPlayer player : List.copyOf(bar.getPlayers())) {
            if (!inside.contains(player)) {
                leaveAudience(player);
            }
        }
        for (ServerPlayer player : inside) {
            if (!bar.getPlayers().contains(player)) {
                bar.addPlayer(player);
                player.connection.send(new ClientboundStopSoundPacket(null, SoundSource.MUSIC));
                player.connection.send(new ClientboundSoundEntityPacket(type().music(), SoundSource.MUSIC, player, 1, 1, random.nextLong()));
            }
        }
    }

    private void leaveAudience(ServerPlayer player) {
        bar.removePlayer(player);
        player.connection.send(new ClientboundStopSoundPacket(type().music().value().location(), SoundSource.MUSIC));
    }

    @Override
    public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        List.copyOf(bar.getPlayers()).forEach(this::leaveAudience);
    }

    // Phases

    /** Whether it is waking or going from one phase to the next. */
    private boolean isChanging() {
        return currentAttack() == PHASE_CHANGE;
    }

    /** The health at which this phase ends. */
    private float endOfPhase() {
        return phase() == 0 || phase() == LAST_PHASE ? 0 : getMaxHealth() * (LAST_PHASE - phase()) / LAST_PHASE;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        boolean hurt = super.hurtServer(level, source, damage);
        // The sum may be a hair off the line.
        if (isAlive() && !isChanging() && phase() < LAST_PHASE && getHealth() <= endOfPhase() + 0.01F) {
            close();
            startAttack(PHASE_CHANGE);
        }
        return hurt;
    }

    /** A new phase has begun, from 1 on. */
    protected void onPhase(ServerLevel level, int phase) {
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == PHASE_CHANGE && tick == CHANGES_AT) {
            entityData.set(DATA_PHASE, phase() + 1);
            onPhase(level, phase());
        }
    }

    // Attacks

    /** What it could do right now. One of these is picked, but not the same three times in a row if there is another. */
    protected abstract List<Attack> options(LivingEntity target, double distance);

    @Override
    protected final @Nullable Attack pickAttack(LivingEntity target, double distance) {
        List<Attack> options = new ArrayList<>(options(target, distance));
        // The howl, for one, stands alone, and has to come even if it was interrupted twice.
        if (options.size() > 1 && last == beforeLast) {
            options.remove(last);
        }
        if (options.isEmpty()) {
            return null;
        }
        beforeLast = last;
        last = options.get(random.nextInt(options.size()));
        return last;
    }

    /** Its fights are timed by its phases. */
    @Override
    protected boolean isImpatient() {
        return false;
    }

    /** It rests less with every phase. */
    @Override
    protected int restAfter(Attack attack) {
        return attack == PHASE_CHANGE ? 20 : 50 - 10 * phase();
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        LivingEntity target = getTarget();
        boolean lostTarget = target == null || !target.isAlive() || target instanceof ServerPlayer player && !isFightingWith(player);
        if (currentAttack() == null && (lostTarget || tickCount % LOOKS_FOR_SOMEONE_ELSE_EVERY == 0)) {
            // Any of them, so that nobody can stand at the back for the whole fight.
            List<ServerPlayer> players = level.getPlayers(this::isFightingWith);
            setTarget(players.isEmpty() ? null : players.get(random.nextInt(players.size())));
        }
    }

    /** Walks straight on where the game finds no path. It finds none for a wide mob in a corner, and it would stand there for good. */
    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        super.moveInFight(target, distance);
        if (getNavigation().isDone()) {
            getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1);
        }
    }

    private boolean isFightingWith(ServerPlayer player) {
        return canAttack(player) && !player.isSpectator() && !player.isCreative()
                && (lectern == null ? distanceTo(player) < 32 : lectern.arena().contains(player.position()));
    }

    @Override
    protected final boolean canReach(LivingEntity target) {
        // Nobody can hide in an arena, and a boss never backs off to heal.
        return true;
    }

    @Override
    protected final boolean canStrike(LivingEntity victim) {
        // Its own kin fights on its side.
        return !(victim instanceof Boss) && (!(victim instanceof BeastEntity beast) || beast.isHelper());
    }

    /** As with a Warden, a shield stops one blow and is down for a while. Otherwise it would answer every attack. */
    @Override
    public final float getSecondsToDisableBlocking() {
        return SHIELD_DOWN_FOR;
    }

    /** Not those who only watch through the bars. */
    @Override
    protected final boolean isPartOfCrowd(Player player) {
        return player instanceof ServerPlayer fighter && isFightingWith(fighter);
    }

    @Override
    protected final float healthPerExtraPlayer() {
        return 0.5F;
    }

    // Being hurt

    /** How much of this damage gets through right now: 1 for all of it. */
    protected abstract float share(DamageSource source);

    @Override
    protected final float damageTaken(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return amount;
        }
        // Never past the end of a phase, however hard the blow.
        return Math.min(amount * share(source) * partOfItsHealth(), getHealth() - endOfPhase());
    }

    /**
     * The game cuts off the health of any creature at 1024. A boss that should have more, by itself or because of several
     * players, takes that much less damage instead. This is the part of its health that it really has.
     */
    protected final float partOfItsHealth() {
        AttributeInstance health = getAttribute(Attributes.MAX_HEALTH);
        AttributeModifier crowd = health.getModifier(MANY_PLAYERS);
        double wanted = health.getBaseValue() * (crowd == null ? 1 : 1 + crowd.amount());
        return (float) (getMaxHealth() / wanted);
    }

    /** Only players hurt it, and the helpers from their books, whose blows count as theirs. No golem wins the fight for them. */
    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return super.isInvulnerableTo(level, source) || source.is(DamageTypes.IN_WALL)
                || !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && (isChanging() || isFromOutside(source.getEntity()))
                || source.getEntity() != null && !(source.getEntity() instanceof Player);
    }

    /** Nobody can wear it down from a wall or through the bars, where it can't fight back. */
    private boolean isFromOutside(@Nullable Entity attacker) {
        return lectern != null && attacker != null && !lectern.arena().contains(attacker.position());
    }

    @Override
    public boolean open(int ticks) {
        return !isChanging() && super.open(ticks);
    }

    // Nothing but its trick moves, slows or stops it

    @Override
    public boolean addEffect(MobEffectInstance effect, @Nullable Entity source) {
        return false;
    }

    @Override
    public final boolean isPushable() {
        return false;
    }

    @Override
    public final boolean isPushedByFluid() {
        return false;
    }

    @Override
    public final void push(double x, double y, double z) {
    }

    @Override
    protected final boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public final boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    /** Its lectern decides when it goes, also in Peaceful. */
    @Override
    public final void checkDespawn() {
    }

    // The end

    /** The Elder, if it is one. */
    @Override
    public final @Nullable BoundBeast powerToTake() {
        return type().beast() == null ? null : new BoundBeast(type().beast().id(), BoundBeast.MAX_LEVEL, true);
    }

    @Override
    public void die(DamageSource source) {
        boolean isFirstTime = !dead && !isRemoved();
        super.die(source);
        if (!isFirstTime || !(level() instanceof ServerLevel level)) {
            return;
        }
        bar.setProgress(0);
        Weapon weapon = Capture.lastWeapon(level, this, source);
        if (weapon != null) {
            Capture.bind(level, this, weapon);
        }
        if (lectern != null) {
            lectern.onBeaten(level);
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        if (type().beast() != null) {
            spawnAtLocation(level, Essence.of(type().beast(), ESSENCE));
        }
    }

    /** As in the game, but twice as long, because its death animation is. */
    @Override
    protected void tickDeath() {
        deathTime++;
        if (deathTime >= DEATH_TICKS && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }
}
