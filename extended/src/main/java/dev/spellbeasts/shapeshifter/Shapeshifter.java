package dev.spellbeasts.shapeshifter;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.beast.Rank;
import dev.spellbeasts.beast.SpellBoss;
import dev.spellbeasts.bestiary.LorePageItem;
import dev.spellbeasts.bestiary.WildFinds;
import dev.spellbeasts.boss.Burst;
import dev.spellbeasts.util.ExtendedSounds;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Util;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Somebody who turns into beasts. It waits in the middle of its arena until a player comes near. Then real beasts fight in its
 * place, one after another, while it can't be seen or hurt itself.
 *
 * <p>One in an open arena of the Bookwild turns into the beasts of its {@link Lands}. Each beaten shape costs it a part of its
 * health, and leaves it dazed for a moment: hit it then, and the fight is over sooner. {@link Founder} does it differently.
 */
public class Shapeshifter extends SpellBoss {
    // How hard the fight is: 3.5 on the ladder of docs/FIGHTS.md, with about four shapes.
    /** How much health the beasts have that it turns into, compared with wild ones, and how hard they hit. */
    private static final float SHAPE_HEALTH = 1.2F;
    private static final float SHAPE_DAMAGE = 1.6F;
    /** How many of the beasts of its lands are rare ones, rounded: 1 of 3 or 4, 2 of 5 or 6. */
    private static final float RARE_SHARE = 0.3F;
    /** A beaten shape costs it one of so many parts of its health. So after this many shapes it has hardly any left. */
    private static final int PARTS = 5;
    private static final int DAZED_FOR = 100;

    /** Its runes rise round each of its shapes as well, so wide. */
    private static final float SHAPE_AURA = 2.2F;

    private static final double WAKES_WITHIN = 20;
    /** Whoever still stands on the steps above the arena only looks. */
    private static final double SAME_FLOOR = 2.5;

    /** Ticks between two shapes, while the old one is gone and the new one isn't there yet. */
    private static final int CHANGES_FOR = 30;
    /** Ticks until most of the dust of a change is gone. */
    private static final int DUST_LASTS = 30;
    /** So long after the last player has died or left, it goes back to its place and is unhurt again. */
    private static final int GIVES_UP_AFTER = 100;

    private static final EntityDataAccessor<Integer> DATA_LANDS = SynchedEntityData.defineId(Shapeshifter.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STATE = SynchedEntityData.defineId(Shapeshifter.class, EntityDataSerializers.INT);
    private static final int NO_LANDS = -1;

    /** What it does right now. Clients are sent the number. */
    protected enum State {
        /** Nobody has come yet. */
        WAITING,
        /** Between two shapes, about to turn into the next one. */
        CHANGING,
        /** A beast fights in its place. */
        SHAPED,
        /** It lies open, as itself. */
        DAZED,
        /** It fights as itself. Only the boss of the bosses does. */
        ITSELF
    }

    /** Where it waits, and the middle of the place that it fights in. */
    private @Nullable Vec3 middle;
    private @Nullable BeastEntity shape;
    private List<BeastType<?>> shapes = List.of();
    /** How many shapes have been beaten in this fight. */
    private int beaten;
    private int inState;
    /** Client: ticks until its runes rise again, below 0 once they do. */
    private int runesRestFor = Integer.MIN_VALUE / 2;
    private int aloneFor;

    protected Shapeshifter(EntityType<? extends Shapeshifter> type, Level level) {
        super(type, level);
        setNoAi(true);
        setPersistenceRequired();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LANDS, NO_LANDS);
        builder.define(DATA_STATE, State.WAITING.ordinal());
    }

    /** Its lands, or null before it has looked around for the first time. Works on both sides. */
    public final @Nullable Lands lands() {
        int number = entityData.get(DATA_LANDS);
        return number == NO_LANDS ? null : Lands.values()[number];
    }

    public final void setLands(Lands lands) {
        entityData.set(DATA_LANDS, lands.ordinal());
    }

    /** Each of the six has a name of its own, for the bar over the fight and for death messages. */
    @Override
    protected Component getTypeName() {
        return lands() == null ? super.getTypeName() : lands().shifterName();
    }

    protected final State state() {
        return State.values()[entityData.get(DATA_STATE)];
    }

    /** Whether nobody has woken it yet. Works on both sides. */
    public final boolean isWaiting() {
        return state() == State.WAITING;
    }

    protected final void enter(State state) {
        entityData.set(DATA_STATE, state.ordinal());
        inState = 0;
        setInvisible(state == State.SHAPED || state == State.CHANGING && !isSeenChanging());
        setNoAi(state != State.ITSELF);
    }

    /** The beast that fights in its place right now, or null. */
    public final @Nullable BeastEntity shape() {
        return shape;
    }

    /** For how many ticks it has been doing what it does now. */
    protected final int inState() {
        return inState;
    }

    // What is different for the boss of the bosses

    /** Somebody has come, and the fight begins. */
    protected void onWake(ServerLevel level) {
        shapes = new ArrayList<>(lands().beasts());
        Collections.shuffle(shapes, new java.util.Random(random.nextLong()));
        change(level);
    }

    /** What it turns into next. All of its lands in a row, and then again from the beginning. */
    protected BeastType<?> nextShape() {
        return shapes.get(beaten % shapes.size());
    }

    /** The health that the next shape still has, from 0 to 1. */
    protected float nextHealth() {
        return 1;
    }

    /** Where it turns into the next shape. */
    protected Vec3 changesAt() {
        return middle;
    }

    /** Asked by {@link ExtendedBeast} for the beast in its place. */
    public float shapeHealth() {
        return SHAPE_HEALTH * lands().shapeStrength();
    }

    public float shapeDamage() {
        return SHAPE_DAMAGE * lands().shapeStrength();
    }

    protected boolean isNextShapeRare() {
        return rareShapes().contains(nextShape());
    }

    /** Which of its beasts are rare ones. By chance, but always the same for this one Shifter, because its id decides. */
    final List<BeastType<?>> rareShapes() {
        List<BeastType<?>> all = new ArrayList<>(lands().beasts());
        Collections.shuffle(all, new java.util.Random(getUUID().hashCode()));
        return all.subList(0, Math.round(all.size() * RARE_SHARE));
    }

    @Override
    public float auraWidth() {
        return isInvisible() ? SHAPE_AURA : getBbWidth();
    }

    @Override
    public int auraFlecks() {
        return 6;
    }

    @Override
    public float auraRisesFor(float partialTicks) {
        return partialTicks - runesRestFor;
    }

    /** Client: no runes while the dust of a change flies about. */
    private void restRunes() {
        if (state() == State.CHANGING || inState++ == 0 && (state() == State.SHAPED || state() == State.DAZED)) {
            runesRestFor = DUST_LASTS;
        } else if (runesRestFor > Integer.MIN_VALUE / 2) {
            runesRestFor--;
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (DATA_STATE.equals(data) && level().isClientSide()) {
            inState = 0;
        }
    }

    @Override
    protected @Nullable Rank rank() {
        return Rank.SHAPESHIFTER;
    }

    /** What it says when somebody has come. */
    protected SoundEvent wakingVoice() {
        return ShapeshifterModule.WAKES;
    }

    /** What it says while it turns into the next shape. */
    protected SoundEvent changingVoice() {
        return ShapeshifterModule.INCANTS;
    }

    /** Only while it stands there and waits. In the fight it speaks at certain moments. */
    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return isWaiting() ? super.getAmbientSound() : null;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 160;
    }

    /** Each of the lands has a voice that is a little higher than the one before. */
    @Override
    public float getVoicePitch() {
        int number = lands() == null ? 0 : lands().ordinal();
        return 0.9F + 0.04F * number + (random.nextFloat() - 0.5F) * 0.06F;
    }

    protected double wakesWithin() {
        return WAKES_WITHIN;
    }

    /** It is whole again at once when everyone is gone, and its own health counts its shapes. */
    @Override
    protected boolean recoversAfterFight() {
        return false;
    }

    /** How far from the middle a player still belongs to the fight, and how far a shape may go. */
    protected double fightsWithin() {
        return 40;
    }

    protected double shapesStayWithin() {
        return 30;
    }

    protected int changesFor() {
        return CHANGES_FOR;
    }

    /** Whether it stands there while it changes. */
    protected boolean isSeenChanging() {
        return false;
    }

    /** While it waits, about twice a second. */
    protected void lookAround(ServerLevel level) {
        if (lands() == null) {
            Lands here = Lands.of(level.getBiome(blockPosition()));
            // Only a command puts one anywhere else.
            setLands(here == null ? Util.getRandom(Lands.values(), random) : here);
        }
    }

    /** The health that is left to the shape, 1 to 0. Every tick, and once more when it is beaten. */
    protected void onShapeHealth(ServerLevel level, BeastEntity shape, float left) {
    }

    /** The fight is off, and it waits for the next one. */
    protected void onReset(ServerLevel level) {
    }

    /** A shape is gone: beaten, or it has left it. */
    protected void afterShape(ServerLevel level) {
        setHealth(Math.max(1, getHealth() - getMaxHealth() / PARTS));
        enter(State.DAZED);
        loseFooting(DAZED_FOR);
        playSound(ShapeshifterModule.GASPS, 2, getVoicePitch());
    }

    /** It fights as this beast from now on. */
    protected void onNewShape(BeastType<?> shape, List<ServerPlayer> fighters) {
        fighters.forEach(player -> WildFinds.sawShape(player, lands(), shape));
    }

    /** It has been beaten itself. */
    protected void onWin(ServerLevel level, List<ServerPlayer> winners) {
        winners.forEach(player -> WildFinds.wonPiece(player, lands()));
        ItemEntity piece = spawnAtLocation(level, new ItemStack(lands().piece()));
        if (piece != null) {
            piece.setGlowingTag(true);
            piece.setUnlimitedLifetime();
        }
        spawnAtLocation(level, LorePageItem.of(LorePageItem.oneFor(winners, List.of(WildFinds.ARENAS_PAGE, WildFinds.THOSE_IN_WHITE), getRandom())));
    }

    // The fight

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) {
            restRunes();
        }
        if (!(level() instanceof ServerLevel level) || !isAlive()) {
            return;
        }
        if (middle == null) {
            middle = position();
        }
        inState++;
        if (isWaiting()) {
            // Saved in the middle of a fight, it stands where its shape was.
            if (!position().equals(middle)) {
                setPos(middle);
            }
            if (tickCount % 10 == 0) {
                lookAround(level);
                if (level.getDifficulty() != Difficulty.PEACEFUL && lands() != null && fighters(level).stream().anyMatch(this::wakesFor)) {
                    wake(level);
                }
            }
            return;
        }
        List<ServerPlayer> fighters = fighters(level);
        aloneFor = fighters.isEmpty() ? aloneFor + 1 : 0;
        if (aloneFor > GIVES_UP_AFTER || level.getDifficulty() == Difficulty.PEACEFUL) {
            reset(level);
            return;
        }
        switch (state()) {
            case CHANGING -> {
                glitter(level, 6);
                if (inState >= changesFor()) {
                    takeShape(level, fighters);
                }
            }
            case SHAPED -> tickShaped(level, fighters);
            case DAZED -> {
                if (inState >= DAZED_FOR) {
                    change(level);
                }
            }
            default -> {
                if (position().distanceTo(middle) > shapesStayWithin()) {
                    teleportTo(middle.x, middle.y, middle.z);
                }
            }
        }
    }

    private boolean wakesFor(ServerPlayer player) {
        return player.position().subtract(middle).horizontalDistance() < wakesWithin() && Math.abs(player.getY() - middle.y) < SAME_FLOOR;
    }

    /** Everyone who can fight here. */
    protected final List<ServerPlayer> fighters(ServerLevel level) {
        return level.getPlayers(player -> player.isAlive() && !player.isSpectator() && !player.isCreative() && player.position().distanceTo(middle) < fightsWithin());
    }

    private void wake(ServerLevel level) {
        // The last fight may have ended without it, for example with the server.
        onReset(level);
        beaten = 0;
        aloneFor = 0;
        playSound(wakingVoice(), 3, getVoicePitch());
        onWake(level);
    }

    /** It folds away, and the next shape comes. */
    protected final void change(ServerLevel level) {
        close();
        enter(State.CHANGING);
        setPos(changesAt());
        LivingEntity watcher = nearest(fighters(level), this);
        if (watcher != null) {
            lookAt(EntityAnchorArgument.Anchor.EYES, watcher.getEyePosition());
            setYBodyRot(getYRot());
        }
        glitter(level, 80);
        playSound(ExtendedSounds.RETURN, 2, 0.7F);
        playSound(changingVoice(), 2, getVoicePitch());
    }

    private void takeShape(ServerLevel level, List<ServerPlayer> fighters) {
        BeastEntity next = nextShape().entity().create(level, EntitySpawnReason.MOB_SUMMONED);
        // First of all, because its health and its strength depend on it.
        ExtendedBeast.of(next).standFor(this);
        next.setBeastLevel(WILD_LEVEL);
        next.setRare(isNextShapeRare());
        next.setSecondSkin(random.nextBoolean());
        next.setHealth(next.getMaxHealth() * nextHealth());
        next.snapTo(position(), getYRot(), 0);
        next.setHomeTo(BlockPos.containing(middle), (int) shapesStayWithin());
        shape = next;
        enter(State.SHAPED);
        level.addFreshEntity(next);
        next.setTarget(nearest(fighters, next));
        onNewShape(next.beastType(), fighters);
        glitter(level, 120);
        Burst.show(this, position(), 3);
        playSound(ExtendedSounds.PULL, 2, 0.7F);
    }

    private static @Nullable LivingEntity nearest(List<ServerPlayer> fighters, BeastEntity to) {
        return fighters.stream().min(java.util.Comparator.comparingDouble(to::distanceToSqr)).orElse(null);
    }

    private void tickShaped(ServerLevel level, List<ServerPlayer> fighters) {
        if (shape == null || shape.isRemoved()) {
            // Something else than a player took it out of the world. Then the same one comes again.
            shape = null;
            change(level);
            return;
        }
        Vec3 out = shape.position().subtract(middle);
        if (out.horizontalDistance() > shapesStayWithin() || out.y < -12) {
            glitter(level, 40);
            shape.teleportTo(middle.x, middle.y, middle.z);
            shape.setDeltaMovement(Vec3.ZERO);
        }
        setPos(shape.position());
        if (shape.getTarget() == null && !fighters.isEmpty()) {
            shape.setTarget(nearest(fighters, shape));
        }
        // Its name stays over the fight as long as it has somebody to fight.
        setTarget(shape.getTarget());
        onShapeHealth(level, shape, shape.getHealth() / shape.getMaxHealth());
    }

    /** Told by {@link ExtendedBeast} when the beast in its place has lost all its health. It is taken out of the world after this. */
    public final void onShapeBeaten(BeastEntity which) {
        if (which != shape || !(level() instanceof ServerLevel level) || !isAlive()) {
            return;
        }
        shape = null;
        beaten++;
        onShapeHealth(level, which, 0);
        comeBack(level, which);
    }

    /** It is itself again, although its shape hasn't been beaten. */
    protected final void leaveShape(ServerLevel level) {
        BeastEntity left = shape;
        dropShape();
        comeBack(level, left);
    }

    private void comeBack(ServerLevel level, BeastEntity from) {
        Vec3 floor = floor(from.position());
        // Never in the air or in a wall.
        boolean canStand = !from.isInWall() && (from.onGround() || !floor.equals(from.position()));
        setPos(canStand ? floor : middle);
        glitter(level, 120);
        afterShape(level);
    }

    private void reset(ServerLevel level) {
        dropShape();
        close();
        stopAttack();
        setTarget(null);
        setPos(middle);
        forgetCrowd();
        enter(State.WAITING);
        onReset(level);
    }

    private void dropShape() {
        if (shape != null) {
            BeastEntity gone = shape;
            shape = null;
            gone.discard();
        }
    }

    /** What flies about while it changes, in the colour of its lands. Its runes stop for as long. */
    protected void glitter(ServerLevel level, int count) {
        double y = getY() + 1.2;
        level.sendParticles(ParticleTypes.ENCHANT, getX(), y, getZ(), count, 0.8, 1, 0.8, 1);
        level.sendParticles(new DustParticleOptions(lands().color(), 1.6F), getX(), y, getZ(), count / 2, 0.6, 0.8, 0.6, 0);
    }

    // It fights through others

    @Override
    protected @Nullable Attack pickAttack(LivingEntity target, double distance) {
        return null;
    }

    @Override
    protected void tickAttack(ServerLevel level, Attack attack, int tick) {
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        boolean isSafe = state() != State.DAZED && state() != State.ITSELF;
        return super.isInvulnerableTo(level, source) || isSafe && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    /** So that blows and arrows go through it to the beast in its place. */
    @Override
    public boolean isPickable() {
        return !isInvisible() && super.isPickable();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /** It gives no enchantment. What it leaves is in {@link #onWin}. */
    @Override
    public boolean holdsPower() {
        return false;
    }

    /** It never leaves its arena, in Peaceful either. */
    @Override
    public void checkDespawn() {
    }

    @Override
    public void die(DamageSource source) {
        if (level() instanceof ServerLevel level && !dead && !isRemoved()) {
            dropShape();
            setInvisible(false);
            if (middle != null && !isWaiting()) {
                onWin(level, fighters(level));
            }
        }
        super.die(source);
    }

    @Override
    public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        if (!level().isClientSide()) {
            dropShape();
        }
    }

    // Saving. A fight that is left is over, so only where it waits and for which lands matters.

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Lands", Lands.CODEC, lands());
        output.storeNullable("Middle", Vec3.CODEC, middle);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        input.read("Lands", Lands.CODEC).ifPresent(this::setLands);
        middle = input.read("Middle", Vec3.CODEC).orElse(null);
        enter(State.WAITING);
        forgetCrowd();
    }
}
