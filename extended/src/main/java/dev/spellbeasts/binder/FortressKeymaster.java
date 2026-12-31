package dev.spellbeasts.binder;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.beast.LostBeasts;
import dev.spellbeasts.gate.GateModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.journal.Deed;
import dev.spellbeasts.util.ExtendedSounds;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Keymaster as Extended has him. In his own hold he fights like any other. In a fortress he guards the key to an Elder's
 * arena instead of a cage, has no ring of keys, and at three points of the fight he pulls the strongest beast out of the item in
 * his enemy's hand and lets it fight for him, and can't be hurt until it is beaten.
 *
 * <p>From the moment he pulls the beast, {@link LostBeasts} owes it to the player, until it is back in its item. So whatever
 * ends the fight, a server that stops included, it comes back at least as a book.
 */
public final class FortressKeymaster extends Keymaster {
    public static final Attack TURNKEY = new Attack("turnkey", 50, 20, 0, 24, 0);
    public static final List<Attack> ATTACKS = List.of(KEY_FAN, CHAIN_SWEEP, TURNKEY, SHUT);

    /** Turnkey comes at three quarters, half and one quarter of his health. */
    private static final int TURNKEYS = 3;
    private static final float PULLED_HEALTH = 0.6F;
    /** If the player is further away than this from him, the beast gives up. */
    private static final double DUEL_RANGE = 40;

    /** Which {@link Fortress} he serves, or {@link #HOLD}. */
    private static final EntityDataAccessor<Integer> DATA_FORTRESS =
            SynchedEntityData.defineId(FortressKeymaster.class, EntityDataSerializers.INT);
    /** Whether something fights for him right now. */
    private static final EntityDataAccessor<Boolean> DATA_WAITING =
            SynchedEntityData.defineId(FortressKeymaster.class, EntityDataSerializers.BOOLEAN);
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

    /** 0 until he is spawned or loaded, because the game sets his health before that. */
    private int turnkeysLeft;
    private @Nullable Duel duel;

    public FortressKeymaster(EntityType<? extends Keymaster> type, Level level) {
        super(type, level);
        if (!level.isClientSide()) {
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

    @Override
    public void keepHold() {
        entityData.set(DATA_FORTRESS, HOLD);
        turnkeysLeft = 0;
        super.keepHold();
    }

    public void setFortress(Fortress fortress) {
        entityData.set(DATA_FORTRESS, fortress.ordinal());
        bossBar.setColor(fortress.barColor);
    }

    /** In a fortress he has the health and the strength of his level. */
    @Override
    protected float maxHealthAt(int beastLevel) {
        return fortress() == null ? super.maxHealthAt(beastLevel) : healthOfLevel(beastLevel);
    }

    @Override
    protected float damageOf(Attack attack) {
        return fortress() == null ? super.damageOf(attack) : damageOfLevel(attack);
    }

    @Override
    public String skin() {
        return fortress() == null ? super.skin() : fortress().id();
    }

    @Override
    public boolean isWaiting() {
        return entityData.get(DATA_WAITING);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                                  EntitySpawnReason reason, @Nullable SpawnGroupData group) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, group);
        turnkeysLeft = turnkeys();
        return result;
    }

    // Attacks

    @Override
    protected boolean setsRings() {
        return fortress() == null;
    }

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        return duel == null ? super.pickAttack(target, distance) : null;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
        if (attack == TURNKEY) {
            tickTurnkey(level, tick);
        } else {
            super.tickAttack(level, attack, tick);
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
            ExtendedBeast.of(pulled).pullOut(beast, mark);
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
        playSound(ExtendedSounds.PULL, 1, 1);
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
                playSound(ExtendedSounds.RETURN, 1, 1);
            } else {
                LostBeasts.giveBackLent(level.getServer(), ended.player, ended.beast);
            }
        }
    }

    // Every tick

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level) || !isAlive()) {
            return;
        }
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
    }

    @Override
    protected void onRecovering() {
        turnkeysLeft = Math.min(turnkeys(), (int) (getHealth() / getMaxHealth() * (TURNKEYS + 1)));
    }

    // Being beaten

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            // The void or a command: this is no fight, so his health doesn't stop anywhere.
            turnkeysLeft = 0;
            endDuel(level, false);
        }
        return super.hurtServer(level, source, damage);
    }

    @Override
    protected void dropKey(ServerLevel level, int shares) {
        if (fortress() == null) {
            super.dropKey(level, shares);
            // One of four that the first portal to the Bookwild takes.
            dropForGood(level, GateModule.GATE_KEY, 1);
        } else {
            dropForGood(level, fortress().key(), shares);
        }
    }

    @Override
    protected void onBeatenBy(ServerPlayer player) {
        Deed.KEYMASTER_BEATEN.done(player);
    }

    /** Whatever takes him out of the world, unloading included, gives the beast back. */
    @Override
    public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        if (level() instanceof ServerLevel level) {
            endDuel(level, false);
        }
    }

    // Saving

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("Fortress", fortress() == null ? "" : fortress().id());
        output.putInt("TurnkeysLeft", turnkeysLeft);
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
    }
}
