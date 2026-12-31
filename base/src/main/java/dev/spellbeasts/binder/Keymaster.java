package dev.spellbeasts.binder;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.FighterSounds;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.rune.RuneItems;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Keeps the keys of the Binders. In his own hold he guards a caged beast. He stabs his great key into the floor, and a ring of
 * keys rises where his enemy will be and snaps shut. Run at him then, and it shuts on himself.
 */
public class Keymaster extends Binder {
    private static final FighterSounds SOUNDS = new FighterSounds(BinderSounds.KEYMASTER_AMBIENT, BinderSounds.KEYMASTER_HURT, BinderSounds.KEYMASTER_DEATH);
    public static final Attack KEY_FAN = new Attack("key_fan", 16, 2, 16, 16, 6);
    public static final Attack CHAIN_SWEEP = new Attack("chain_sweep", 20, 14, 18, 5, 8);
    /** He stabs the floor at {@link #STAB}, and turns the key when the ring shuts. Active for as long as a second one may take. */
    public static final Attack SHUT = new Attack("shut", 30, 14, 16, 16, 8);
    public static final List<Attack> ATTACKS = List.of(KEY_FAN, CHAIN_SWEEP, SHUT);

    static final int LEVEL = 3;
    /** Of his level he only has the size. There is nobody else to beat in his hold, so he is stronger than other Binders. */
    private static final float HEALTH = 240;
    private static final float DAMAGE = 1.5F;
    private static final int STAB = 10;
    /** Between two rings, once he is hurt enough to call two. */
    private static final int SECOND_RING = 14;
    /** Someone nearer than this gets the chain, or it would be too easy to stand beside him and let him trap himself. */
    private static final double SHUT_FROM = 4.5;
    private static final int SHUT_PAUSE = 130;
    private static final int SHUT_SLOWS = 50;
    private static final int REST = 30;
    private static final int KEYS = 5;
    /** Between two keys. From 5 blocks away there is room to stand there. */
    private static final float KEY_ANGLE = 16;
    private static final double KEY_SPEED = 1;
    private static final int SWEEP_PAUSE = 100;
    /** The chain goes round twice, but only the first round hurts, so one jump is enough. */
    private static final int SWEEP_ROUND = CHAIN_SWEEP.active() / 2;
    /** The chain passes below feet that are higher than this. */
    private static final double ANKLE = 0.4;

    protected static final int OPEN = 100;
    private static final int FORGET = 100;
    /** Reaches the corners of his hall. */
    private static final int HOME = 12;

    protected final ServerBossEvent bossBar = new ServerBossEvent(UUID.randomUUID(), getDisplayName(),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_6);
    private int untilSweep;
    private int untilShut;
    /** Whether this fan aims ahead of his enemy. */
    private boolean cutsOff;
    /** Since he last had an enemy. The boss bar shows only while there is a fight. */
    private int ticksAlone = FORGET;
    /** Everyone who has hurt him since he was last healthy. Each gets a key. */
    private final Set<UUID> fighters = new HashSet<>();

    public Keymaster(EntityType<? extends Keymaster> type, Level level) {
        super(type, level);
    }

    @Override
    public List<Attack> attacks() {
        return ATTACKS;
    }

    /** Makes him the master of a {@link HoldPiece}. */
    public void keepHold() {
        setBeastLevel(LEVEL);
    }

    @Override
    protected float maxHealthAt(int beastLevel) {
        return HEALTH;
    }

    /** What others have at this level. */
    protected final float healthOfLevel(int beastLevel) {
        return super.maxHealthAt(beastLevel);
    }

    @Override
    protected float damageOf(Attack attack) {
        return damageOfLevel(attack) * DAMAGE;
    }

    /** What this attack does at his level, before the strength he has in his hold. */
    protected final float damageOfLevel(Attack attack) {
        return super.damageOf(attack);
    }

    /** The name of the picture he wears. Works on both sides. */
    public String skin() {
        return showsSecondSkin() ? "hold_b" : "hold";
    }

    /** Whether he stands back because something else fights for him. Never so in his hold. Works on both sides. */
    public boolean isWaiting() {
        return false;
    }

    /** The numbers on his sheet are meant as they are, so his level is always III. */
    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                                  EntitySpawnReason reason, @Nullable SpawnGroupData group) {
        setBeastLevel(LEVEL);
        setPersistenceRequired();
        if (!hasHome()) {
            setHomeTo(blockPosition(), HOME);
        }
        return super.finalizeSpawn(level, difficulty, reason, group);
    }

    // Attacks

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        boolean sees = hasLineOfSight(target);
        boolean canShut = setsRings() && untilShut <= 0 && sees && distance < SHUT.reach() && (distance > SHUT_FROM || isCrowded());
        Attack next = choose()
                .add(canShut, SHUT, isKeptAway() || isCrowded() ? 6 : 4)
                .add(distance < CHAIN_SWEEP.reach() && untilSweep <= (isCrowded() ? SWEEP_PAUSE / 2 : 0), CHAIN_SWEEP, 8)
                .add(sees && distance < KEY_FAN.reach(), KEY_FAN, distance < SHUT_FROM ? 1 : 3)
                .pick();
        if (next == SHUT) {
            untilShut = SHUT_PAUSE;
        } else if (next == CHAIN_SWEEP) {
            untilSweep = SWEEP_PAUSE;
        }
        return next;
    }

    /** Whether he makes the {@link KeyTrap rings} his enemy can beat him with. */
    protected boolean setsRings() {
        return true;
    }

    @Override
    protected int restAfter(Attack attack) {
        return REST;
    }

    /** Every second fan flies to where his enemy is running, so just running on is a gamble. */
    @Override
    protected double aimsAhead(Attack attack, double distance) {
        return attack == KEY_FAN && cutsOff ? AIM_LOCK + distance / KEY_SPEED : 0;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == KEY_FAN) {
            if (tick == 0) {
                cutsOff = !cutsOff;
            } else if (tick == KEY_FAN.windUp()) {
                throwKeys(level);
            }
        } else if (attack == CHAIN_SWEEP) {
            tickSweep(level, tick);
        } else if (attack == SHUT) {
            tickShut(tick);
        }
    }

    private void throwKeys(ServerLevel level) {
        Vec3 from = getEyePosition().add(aim().scale(0.6));
        Vec3 middle = towardsTarget(from).scale(KEY_SPEED);
        for (int i = 0; i < KEYS; i++) {
            float turn = (i - KEYS / 2) * KEY_ANGLE * Mth.DEG_TO_RAD;
            new KeyShot(BinderModule.KEY_SHOT, level).shoot(this, KEY_FAN, from, middle.yRot(turn));
        }
        playSound(BinderSounds.KEYS, 1, 1);
    }

    private void tickSweep(ServerLevel level, int tick) {
        if (tick < CHAIN_SWEEP.windUp()) {
            if (tick % 6 == 0) {
                playSound(BinderSounds.WHIRL, 1, 0.7F);
            }
            return;
        }
        int round = tick - CHAIN_SWEEP.windUp();
        if (round % SWEEP_ROUND == 0 && CHAIN_SWEEP.isActive(tick)) {
            playSound(BinderSounds.SWEEP, 1, 1);
        }
        if (round < SWEEP_ROUND) {
            double reach = CHAIN_SWEEP.reach();
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach, 1, reach))) {
                double height = victim.getY() - getY();
                boolean isNear = victim.position().subtract(position()).horizontalDistance() < reach + victim.getBbWidth() / 2;
                if (isNear && height < ANKLE && height > -1.5) {
                    strike(victim, CHAIN_SWEEP);
                }
            }
        }
    }

    // The ring of keys

    /** One ring, and below half his health a second one right after it. */
    private void tickShut(int tick) {
        boolean hasTwo = getHealth() < getMaxHealth() / 2;
        if (tick == STAB || hasTwo && tick == STAB + SECOND_RING) {
            playSound(BinderSounds.STAB, 1.2F, 1);
            LivingEntity target = getTarget();
            if (target != null) {
                KeyTrap.set(this, placeForRing(target));
            }
        }
    }

    /** Where his target will be when the ring shuts. Whoever runs at him or past him leads it onto himself. */
    private Vec3 placeForRing(LivingEntity target) {
        Vec3 place = ahead(target, KeyTrap.SHUTS_AFTER);
        Vec3 way = target.position().subtract(position()).multiply(1, 0, 1);
        if (place.subtract(position()).dot(way) <= 0) {
            place = position();
        }
        // On the floor below someone who jumps.
        return level().clip(new ClipContext(place.add(0, 0.5, 0), place.add(0, -4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                .getLocation();
    }

    /** A ring shuts. It holds everyone in it for a moment, and if he is one of them, he is stuck in his own lock. */
    void shut(KeyTrap trap) {
        nextStrike();
        strikeAround(trap.position(), KeyTrap.RADIUS, SHUT);
        if (trap.holds(this)) {
            open(OPEN);
        }
    }

    @Override
    protected void onStrike(LivingEntity victim, Attack attack) {
        super.onStrike(victim, attack);
        if (attack == SHUT) {
            victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SHUT_SLOWS, 2), this);
        }
    }

    // Moving

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        // He comes a few steps out of his hall, but no further, whoever calls him.
        boolean isAtTheEdge = !isWithinHome() && !isWithinHome(target.blockPosition());
        if (isWaiting() || distance < 3 || isAtTheEdge) {
            getNavigation().stop();
        } else {
            super.moveInFight(target, distance);
        }
    }

    /** His keys fly far, but someone who shoots at him from further away only makes him go back and heal. */
    @Override
    protected boolean canReach(LivingEntity target) {
        // From the edge of his home, where he stops. He is slow, so he may not be there yet.
        double furthest = getHomeRadius() + KEY_FAN.reach() - 1;
        return isWaiting() || distanceTo(target) < KEY_FAN.reach() && hasLineOfSight(target)
                || getHomePosition().closerThan(target.blockPosition(), furthest) && super.canReach(target);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level) || !isAlive()) {
            return;
        }
        untilSweep--;
        untilShut--;
        bossBar.setProgress(getHealth() / getMaxHealth());
        bossBar.setVisible(ticksAlone < FORGET);
        ticksAlone = getTarget() == null && !isWaiting() ? ticksAlone + 1 : 0;
        if (ticksAlone > FORGET && ticksAlone % 20 == 0 && getHealth() < getMaxHealth()) {
            // Whoever comes back later starts from the beginning.
            heal(getMaxHealth() / 10);
            onRecovering();
            if (getHealth() >= getMaxHealth()) {
                fighters.clear();
            }
        }
    }

    /** Nobody has fought him for a while, and he has just got back some of his health. */
    protected void onRecovering() {
    }

    // Being beaten

    /** Like a boss: half as much again while he is open, not double. */
    @Override
    protected float damageTaken(DamageSource source, float amount) {
        return isOpen() ? amount * 1.5F : amount;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        // Before the blow, because he drops the keys during it if it kills him.
        UUID newcomer = source.getEntity() instanceof ServerPlayer player && fighters.add(player.getUUID()) ? player.getUUID() : null;
        boolean hurt = super.hurtServer(level, source, damage);
        if (!hurt && newcomer != null) {
            fighters.remove(newcomer);
        }
        return hurt;
    }

    /**
     * Only the blows of players end him. After anything else he is back in his hold, or his key would be lost and the cage shut
     * for good. A command and the void still take him.
     */
    @Override
    public void die(DamageSource source) {
        if (!(level() instanceof ServerLevel level) || winner() != null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            super.die(source);
            return;
        }
        level.sendParticles(ParticleTypes.POOF, getX(), getY(0.5), getZ(), 30, 0.4, 0.8, 0.4, 0.05);
        level.players().stream().filter(player -> player.distanceTo(this) < KEY_FAN.reach() * 2)
                .forEach(player -> player.sendSystemMessage(Component.translatable("message.spellbeasts.keymaster.unfair")));
        stopAttack();
        setTarget(null);
        clearFire();
        removeAllEffects();
        setHealth(getMaxHealth());
        onRecovering();
        fighters.clear();
        if (hasHome()) {
            BlockPos home = getHomePosition();
            teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        if (winner() == null) {
            return;
        }
        dropKey(level, Math.max(1, fighters.size()));
        for (UUID id : fighters) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
            if (player != null) {
                onBeatenBy(player);
            }
        }
    }

    /** What he guards. @param shares for how many who fought him */
    protected void dropKey(ServerLevel level, int shares) {
        // One is enough for all: there is only one cage.
        dropForGood(level, BinderModule.CAGE_KEY, 1);
        dropForGood(level, RuneItems.RUNE, SpellbeastsConfig.get().runes ? shares : 0);
    }

    /** Called for everyone who has hurt him in this fight and is still on the server. */
    protected void onBeatenBy(ServerPlayer player) {
    }

    /** Drops what one gets nowhere else around here, so it lies there until somebody takes it. */
    protected final void dropForGood(ServerLevel level, Item item, int count) {
        for (int i = 0; i < count; i++) {
            ItemEntity drop = spawnAtLocation(level, item);
            if (drop != null) {
                drop.setUnlimitedLifetime();
            }
        }
    }

    // Boss bar

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }

    // Saving

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.store("Fighters", UUIDUtil.CODEC.listOf(), List.copyOf(fighters));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        fighters.clear();
        fighters.addAll(input.read("Fighters", UUIDUtil.CODEC.listOf()).orElse(List.of()));
    }

    @Override
    protected FighterSounds sounds() {
        return SOUNDS;
    }
}
