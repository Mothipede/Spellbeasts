package dev.spellbeasts.binder;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.LostBeasts;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.journal.Deed;
import dev.spellbeasts.rune.RuneItems;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
 *
 * <p>In a fortress he guards the key to an Elder's arena instead. At three points of that fight he pulls the strongest beast out
 * of the item in his enemy's hand and lets it fight for him, and can't be hurt until it is beaten. From the moment he pulls the beast, {@link LostBeasts} owes it to the player, until it is back in its item. So whatever
 * ends the fight, a server that stops included, it comes back at least as a book.
 */
public final class Keymaster extends Binder {
    public static final Attack KEY_FAN = new Attack("key_fan", 16, 2, 16, 16, 6);
    public static final Attack CHAIN_SWEEP = new Attack("chain_sweep", 20, 14, 18, 5, 8);
    public static final Attack TURNKEY = new Attack("turnkey", 50, 20, 0, 24, 0);
    /** He stabs the floor at {@link #STAB}, and turns the key when the ring shuts. Active for as long as a second one may take. */
    public static final Attack SHUT = new Attack("shut", 30, 14, 16, 16, 8);
    public static final List<Attack> ATTACKS = List.of(KEY_FAN, CHAIN_SWEEP, TURNKEY, SHUT);

    static final int LEVEL = 3;
    /** In his hold there is nobody else to beat, so he has more of both there than in a fortress. */
    private static final float HOLD_HEALTH = 240;
    private static final float HOLD_DAMAGE = 1.5F;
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

    /** Turnkey comes at three quarters, half and one quarter of his health. */
    private static final int TURNKEYS = 3;
    private static final float PULLED_HEALTH = 0.6F;
    private static final int OPEN = 100;
    /** If the player is further away than this from him, the beast gives up. */
    private static final double DUEL_RANGE = 40;
    private static final int FORGET = 100;
    /** Reaches the corners of his hall. */
    private static final int HOME = 12;

    /** Which {@link Fortress} he serves, or {@link #HOLD}. */
    private static final EntityDataAccessor<Integer> DATA_FORTRESS =
            SynchedEntityData.defineId(Keymaster.class, EntityDataSerializers.INT);
    /** Whether something fights for him right now. */
    private static final EntityDataAccessor<Boolean> DATA_WAITING =
            SynchedEntityData.defineId(Keymaster.class, EntityDataSerializers.BOOLEAN);

    private static final int HOLD = -1;

    /**
     * What fights for him, and against whom.
     *
     * @param beast what he took, or null if he had to send a wolf
     * @param mark  on the item it came from
     */
    private record Duel(Mob champion, UUID player, @Nullable BoundBeast beast, long mark) {
    }

    /** What he sends if there is no beast to pull. Only there for the duel: it is never saved, tamed, or gone through a portal. */
    private static final class SentWolf extends Wolf {
        private SentWolf(Level level) {
            super(EntityTypes.WOLF, level);
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(30);
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(5);
            setHealth(getMaxHealth());
        }

        @Override
        public boolean shouldBeSaved() {
            return false;
        }

        @Override
        public InteractionResult mobInteract(Player player, InteractionHand hand) {
            return InteractionResult.PASS;
        }

        @Override
        public boolean canUsePortal(boolean ignorePassenger) {
            return false;
        }
    }

    private final ServerBossEvent bossBar = new ServerBossEvent(UUID.randomUUID(), getDisplayName(),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_6);
    /** 0 until he is spawned or loaded, because the game sets his health before that. */
    private int turnkeysLeft;
    private @Nullable Duel duel;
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
        if (SpellbeastsConfig.isExtended() && !level.isClientSide()) {
            entityData.set(DATA_FORTRESS, Fortress.OLD_CINDER.ordinal());
        }
    }

    @Override
    public List<Attack> attacks() {
        return ATTACKS;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_FORTRESS, HOLD);
        builder.define(DATA_WAITING, false);
    }

    /** Which key he has, and what colour he wears. Null in his own hold. */
    public @Nullable Fortress fortress() {
        int number = entityData.get(DATA_FORTRESS);
        return number == HOLD ? null : Fortress.values()[number];
    }

    /** Makes him the master of a {@link HoldPiece}. */
    public void keepHold() {
        entityData.set(DATA_FORTRESS, HOLD);
        turnkeysLeft = 0;
        setBeastLevel(LEVEL);
    }

    @Override
    protected float maxHealthAt(int beastLevel) {
        return fortress() == null ? HOLD_HEALTH : super.maxHealthAt(beastLevel);
    }

    @Override
    protected float damageOf(Attack attack) {
        return super.damageOf(attack) * (fortress() == null ? HOLD_DAMAGE : 1);
    }

    public void setFortress(Fortress fortress) {
        entityData.set(DATA_FORTRESS, fortress.ordinal());
        bossBar.setColor(fortress.barColor);
    }

    /** Whether he stands back because something fights for him. Works on both sides. */
    public boolean isWaiting() {
        return entityData.get(DATA_WAITING);
    }

    /** The numbers on his sheet are meant as they are, so his level is always III. */
    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                                  EntitySpawnReason reason, @Nullable SpawnGroupData group) {
        setBeastLevel(LEVEL);
        turnkeysLeft = turnkeys();
        setPersistenceRequired();
        if (!hasHome()) {
            setHomeTo(blockPosition(), HOME);
        }
        return super.finalizeSpawn(level, difficulty, reason, group);
    }

    // Attacks

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        if (duel != null) {
            return null;
        }
        if (fortress() == null && untilShut <= 0 && distance > SHUT_FROM && distance < SHUT.reach() && hasLineOfSight(target)) {
            untilShut = SHUT_PAUSE;
            return SHUT;
        }
        if (untilSweep <= 0 && distance < CHAIN_SWEEP.reach()) {
            untilSweep = SWEEP_PAUSE;
            return CHAIN_SWEEP;
        }
        return distance < KEY_FAN.reach() && hasLineOfSight(target) ? KEY_FAN : null;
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
        } else {
            tickTurnkey(level, tick);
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

    // Turnkey

    /** How many there are in a whole fight. Only in a fortress, because it takes a beast in one's item. */
    private int turnkeys() {
        return fortress() == null ? 0 : TURNKEYS;
    }

    private float turnkeyHealth() {
        return getMaxHealth() * turnkeysLeft / (TURNKEYS + 1);
    }

    /** His health stops at the next Turnkey, so no blow, however hard, skips one. In Peaceful there is none to wait for. */
    @Override
    public void setHealth(float health) {
        boolean stops = turnkeysLeft > 0 && level().getDifficulty() != Difficulty.PEACEFUL;
        // Not above what he has, or a blow would heal one who was beaten below the line in Peaceful.
        super.setHealth(stops ? Math.max(health, Math.min(getHealth(), turnkeyHealth())) : health);
    }

    /** Whom to pull a beast from: his target, or if that is a beast or a pet, the nearest player he may attack. */
    private @Nullable Player turnkeyVictim(ServerLevel level) {
        if (getTarget() instanceof Player player && distanceTo(player) < TURNKEY.reach()) {
            return player;
        }
        return level.getNearestPlayer(getX(), getY(), getZ(), TURNKEY.reach(),
                entity -> asValidTarget((Player) entity) != null);
    }

    /** Nothing gets through while he turns the key or something fights for him, except {@code /kill} and the void. */
    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        boolean isSafe = duel != null || currentAttack() == TURNKEY;
        return super.isInvulnerableTo(level, source) || isSafe && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    private void tickTurnkey(ServerLevel level, int tick) {
        // The great key clicks three times, see the animation.
        if (tick == 21 || tick == 35 || tick == 49) {
            playSound(BinderSounds.CLICK, 1, 0.6F + tick * 0.01F);
        }
        if (getTarget() instanceof ServerPlayer player) {
            if (tick < TURNKEY.windUp() && tick % 5 == 0) {
                // Shows what he is after: the hand, not the player.
                Vec3 hand = player.getEyePosition().add(0, -0.5, 0).add(player.getLookAngle().scale(0.5));
                level.sendParticles(ParticleTypes.ENCHANT, hand.x, hand.y, hand.z, 8, 0.2, 0.2, 0.2, 0.3);
            }
            // Whoever got away in time has to face it again as soon as he can.
            if (tick == TURNKEY.windUp() && distanceTo(player) < DUEL_RANGE) {
                pull(level, player);
            }
        }
    }

    /** Takes the strongest beast out of the item in this player's hand. Sends a wolf if there is none. */
    private void pull(ServerLevel level, ServerPlayer player) {
        turnkeysLeft--;
        ItemStack held = player.getMainHandItem();
        BoundBeast beast = BeastItems.canHold(held) ? BeastItems.strongest(held, true) : null;
        Mob champion;
        long mark = 0;
        if (beast == null) {
            champion = new SentWolf(level);
        } else {
            BeastItems.remove(held, beast.type());
            LostBeasts.lend(level.getServer(), player.getUUID(), beast);
            mark = BeastItems.mark(held);
            BeastEntity pulled = beast.resolve().entity().create(level, EntitySpawnReason.MOB_SUMMONED);
            pulled.pullOut(beast, mark);
            champion = pulled;
            player.sendOverlayMessage(Component.translatable("spellbeasts.keymaster.pulled", beast.displayName(), held.getHoverName()));
        }
        // Between the two, a step in front of him.
        Vec3 at = position().add(aim().scale(1.5));
        champion.snapTo(at.x, at.y, at.z, getYRot(), 0);
        if (!level.noCollision(champion)) {
            // There is a pillar. Where he stands himself is room.
            at = position();
            champion.snapTo(at.x, at.y, at.z, getYRot(), 0);
        }
        level.addFreshEntity(champion);
        champion.setTarget(player);
        if (beast != null) {
            // After it has a target, because that gives it more health if there are several players.
            champion.setHealth(champion.getMaxHealth() * PULLED_HEALTH);
        }
        level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.5, at.z, 20, 0.4, 0.4, 0.4, 0.05);
        playSound(BinderSounds.PULL, 1, 1);
        duel = new Duel(champion, player.getUUID(), beast, mark);
        entityData.set(DATA_WAITING, true);
    }

    /** Ends the duel once the champion is beaten, or the player isn't there any more. */
    private void tickDuel(ServerLevel level) {
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(duel.player);
        if (!duel.champion.isAlive()) {
            endDuel(level, true);
            open(OPEN);
        } else if (level.getDifficulty() == Difficulty.PEACEFUL) {
            // Nothing fights any more, so the player simply has it back.
            endDuel(level, true);
        } else if (player == null || !player.isAlive() || player.level() != level || player.distanceTo(this) > DUEL_RANGE) {
            endDuel(level, false);
        } else if (duel.champion.getTarget() == null) {
            duel.champion.setTarget(player);
        }
    }

    /**
     * Gives the beast back. Safe to call at any time, and more than once.
     *
     * @param intoItem whether it jumps back into its item if it can. Otherwise it comes as a book
     */
    private void endDuel(ServerLevel level, boolean intoItem) {
        if (duel == null) {
            return;
        }
        Duel ended = duel;
        duel = null;
        entityData.set(DATA_WAITING, false);
        ended.champion.discard();
        if (ended.beast != null) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(ended.player);
            ItemStack item = player == null ? null : BeastItems.takeMark(level, player, ended.mark);
            boolean fits = intoItem && player != null && player.isAlive() && item != null
                    && BeastItems.freePlaces(item) > 0 && BeastItems.get(item, ended.beast.type()) == null;
            if (fits) {
                LostBeasts.repay(level.getServer(), ended.player, ended.beast);
                BeastItems.put(item, ended.beast);
                player.sendOverlayMessage(Component.translatable("spellbeasts.keymaster.returned", ended.beast.displayName(), item.getHoverName()));
                playSound(BinderSounds.RETURN, 1, 1);
            } else {
                LostBeasts.giveBackLent(level.getServer(), ended.player, ended.beast);
            }
        }
    }

    // Moving

    @Override
    protected void moveInFight(LivingEntity target, double distance) {
        // He comes a few steps out of his hall, but no further, whoever calls him.
        boolean isAtTheEdge = !isWithinHome() && !isWithinHome(target.blockPosition());
        if (duel != null || distance < 3 || isAtTheEdge) {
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
        return duel != null || distanceTo(target) < KEY_FAN.reach() && hasLineOfSight(target)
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
        if (duel != null) {
            tickDuel(level);
        } else if (turnkeysLeft > 0 && getHealth() <= turnkeyHealth() && !isOpen() && getTarget() != null
                && currentAttack() != TURNKEY) {
            Player victim = turnkeyVictim(level);
            if (victim != null) {
                setTarget(victim);
                startAttack(TURNKEY);
            }
        }
        ticksAlone = getTarget() == null && duel == null ? ticksAlone + 1 : 0;
        if (ticksAlone > FORGET && ticksAlone % 20 == 0 && getHealth() < getMaxHealth()) {
            // Whoever comes back later starts from the beginning.
            heal(getMaxHealth() / 10);
            turnkeysLeft = Math.min(turnkeys(), (int) (getHealth() / getMaxHealth() * (TURNKEYS + 1)));
            if (getHealth() >= getMaxHealth()) {
                fighters.clear();
            }
        }
    }

    // Being beaten

    /** Like a boss: half as much again while he is open, not double. */
    @Override
    protected float damageTaken(DamageSource source, float amount) {
        return isOpen() ? amount * 1.5F : amount;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            // The void or a command: this is no fight, so his health doesn't stop anywhere.
            turnkeysLeft = 0;
            endDuel(level, false);
        }
        // Before the blow, because he drops the keys during it if it kills him.
        UUID newcomer = source.getEntity() instanceof ServerPlayer player && fighters.add(player.getUUID()) ? player.getUUID() : null;
        boolean hurt = super.hurtServer(level, source, damage);
        if (!hurt && newcomer != null) {
            fighters.remove(newcomer);
        }
        return hurt;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        int shares = Math.max(1, fighters.size());
        if (fortress() != null) {
            dropForGood(level, fortress().key(), shares);
        } else {
            // One is enough for all: there is only one cage.
            dropForGood(level, BinderModule.CAGE_KEY, 1);
            dropForGood(level, RuneItems.RUNE, SpellbeastsConfig.get().runes ? shares : 0);
        }
        for (UUID id : fighters) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
            if (player != null) {
                Deed.KEYMASTER_BEATEN.done(player);
            }
        }
    }

    /** Drops what one gets nowhere else around here, so it lies there until somebody takes it. */
    private void dropForGood(ServerLevel level, Item item, int count) {
        for (int i = 0; i < count; i++) {
            ItemEntity drop = spawnAtLocation(level, item);
            if (drop != null) {
                drop.setUnlimitedLifetime();
            }
        }
    }

    /** Whatever takes him out of the world, unloading included, gives the beast back. */
    @Override
    public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        if (level() instanceof ServerLevel level) {
            endDuel(level, false);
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

    // Sounds

    @Override
    protected SoundEvent getAmbientSound() {
        return BinderSounds.KEYMASTER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return BinderSounds.KEYMASTER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return BinderSounds.KEYMASTER_DEATH;
    }

    // Saving

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("Fortress", fortress() == null ? "" : fortress().id());
        output.putInt("TurnkeysLeft", turnkeysLeft);
        output.store("Fighters", UUIDUtil.CODEC.listOf(), List.copyOf(fighters));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        String fortress = input.getStringOr("Fortress", "");
        if (fortress.isEmpty()) {
            entityData.set(DATA_FORTRESS, HOLD);
        } else {
            setFortress(Fortress.byId(fortress));
        }
        turnkeysLeft = input.getIntOr("TurnkeysLeft", 0);
        fighters.clear();
        fighters.addAll(input.read("Fighters", UUIDUtil.CODEC.listOf()).orElse(List.of()));
    }
}
