package dev.spellbeasts.boss;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.util.Fleeting;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * One big thing that a spell boss does to the room: a wave of the floor's own blocks, a stone that shoots up, a chain that whirls
 * round. It is drawn from the game's own blocks, and only drawn: no block in the world changes. The server sends it once, and
 * every client works out the rest from its age. Some of them also hurt whoever they reach.
 */
public final class Show extends Fleeting {
    /** What it looks like, and what its numbers mean. */
    public enum Kind {
        /** The floor rises and falls again, further and further out: {@code size} blocks far, {@code wide} degrees to each side. */
        WAVE,
        /** Shoots up out of the ground, {@code size} blocks high, leaning {@code wide} degrees the way it looks, and sinks in the end. */
        SPIKE,
        /** As a spike, but one great old blade, point first. */
        BLADE,
        /** Flies in a bow from {@code from} and arrives at the end of its life, {@code size} blocks large. */
        FALL,
        /** Hangs in the air, {@code size} blocks large, after it has come up out of the ground {@code from} there. */
        HOVER,
        /** Whirls once round its place, {@code size} blocks long, through {@code wide} degrees. */
        CHAIN,
        /** A whirlwind, {@code size} blocks far the way it looks, {@code wide} blocks wide. */
        TWISTER,
        /** A crescent of steel, {@code size} blocks far the way it looks, {@code wide} blocks to each side. */
        SLASH,
        /** A likeness of its owner that goes {@code size} blocks the way it looks. */
        ECHO,
        /** Small moths, {@code size} of them, that fly here from {@code from}. */
        SWARM,
        /** An eye, {@code size} blocks wide, that is open after {@code wide} ticks. */
        EYE,
        /** What an eye shoots from {@code from} at this place, {@code wide} blocks thick. It hits whoever is less than {@code size} blocks away. */
        BEAM
    }

    /** As in {@link dev.spellbeasts.beast.GroundRing}: a wave hits so many ticks after it has passed under someone who didn't jump. */
    private static final int GRACE = 3;
    /** Of one that stands. A little less than a block, so that five in a row look like a wall and one can slip past the end. */
    private static final float WIDTH = 0.95F;

    private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(Show.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LIFE = SynchedEntityData.defineId(Show.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_OWNER = SynchedEntityData.defineId(Show.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LOOKS_AT = SynchedEntityData.defineId(Show.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData.defineId(Show.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_WIDE = SynchedEntityData.defineId(Show.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<BlockState> DATA_BLOCK = SynchedEntityData.defineId(Show.class, EntityDataSerializers.BLOCK_STATE);
    /** Whether players can hit it, and whether they have to go round it. */
    private static final EntityDataAccessor<Boolean> DATA_STANDS = SynchedEntityData.defineId(Show.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_SOLID = SynchedEntityData.defineId(Show.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Vector3fc> DATA_FROM = SynchedEntityData.defineId(Show.class, EntityDataSerializers.VECTOR3);

    private @Nullable Fighter owner;
    private @Nullable Consumer<LivingEntity> onHit;
    private final Set<Entity> isDone = new HashSet<>();
    private @Nullable BeastEntity likeness;
    private int blowAt;
    /** Blows it still takes, if it stands. */
    private int holds;

    Show(EntityType<? extends Show> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** @param life in ticks */
    public static Show of(Fighter owner, Kind kind, Vec3 at, float yaw, int life) {
        Show show = new Show(FloorMarks.SHOW, owner.level());
        show.owner = owner;
        show.entityData.set(DATA_KIND, kind.ordinal());
        show.entityData.set(DATA_LIFE, life);
        show.entityData.set(DATA_OWNER, owner.getId());
        show.snapTo(at, yaw, 0);
        return show;
    }

    public Show size(double size) {
        entityData.set(DATA_SIZE, (float) size);
        return this;
    }

    public Show wide(double wide) {
        entityData.set(DATA_WIDE, (float) wide);
        return this;
    }

    /** What it is made of. A wave without one is made of the floor. */
    public Show block(BlockState block) {
        entityData.set(DATA_BLOCK, block);
        return this;
    }

    /** @param from seen from its place */
    public Show from(Vec3 from) {
        entityData.set(DATA_FROM, new Vector3f((float) from.x, (float) from.y, (float) from.z));
        return this;
    }

    /** For an eye: it turns to whoever this is, wherever they go. */
    public Show looksAt(Entity target) {
        entityData.set(DATA_LOOKS_AT, target.getId());
        return this;
    }

    /** Called once for everyone it reaches. With null it only looks like it. A wave doesn't reach whoever jumps. */
    public Show hits(@Nullable Consumer<LivingEntity> onHit) {
        this.onHit = onHit;
        return this;
    }

    /**
     * For a spike: it stands there until a player has hit it this often, and it falls when its owner does.
     *
     * @param isSolid whether players have to go round it. Beasts never do.
     */
    public Show stands(int blows, boolean isSolid) {
        holds = blows;
        entityData.set(DATA_SOLID, isSolid);
        entityData.set(DATA_STANDS, true);
        refreshDimensions();
        return this;
    }

    public Show appear() {
        level().addFreshEntity(this);
        return this;
    }

    public Kind kind() {
        return Kind.values()[entityData.get(DATA_KIND)];
    }

    public int life() {
        return entityData.get(DATA_LIFE);
    }

    public float size() {
        return entityData.get(DATA_SIZE);
    }

    public float wide() {
        return entityData.get(DATA_WIDE);
    }

    public BlockState block() {
        return entityData.get(DATA_BLOCK);
    }

    public Vector3fc from() {
        return entityData.get(DATA_FROM);
    }

    /** Works on the client, too. Null if it is gone. */
    public @Nullable Entity owner() {
        return level().getEntity(entityData.get(DATA_OWNER));
    }

    /** Whom an eye looks at. Works on the client, too. Null if they are gone. */
    public @Nullable Entity looksAt() {
        return level().getEntity(entityData.get(DATA_LOOKS_AT));
    }

    /** For an echo, on the client: a figure that looks like the owner, in the blow of the attack that the owner is in. */
    public @Nullable BeastEntity likeness() {
        if (likeness == null && owner() instanceof BeastEntity original && original.shownAttack() != null) {
            likeness = (BeastEntity) original.getType().create(level(), EntitySpawnReason.LOAD);
            likeness.setId(-getId());
            likeness.setRare(original.isRare());
            likeness.setSecondSkin(original.showsSecondSkin());
            likeness.showAttack(original.shownAttack());
            blowAt = original.shownAttack().windUp();
        }
        if (likeness != null) {
            likeness.tickCount = blowAt + tickCount;
            likeness.setYRot(getYRot());
            likeness.setYBodyRot(getYRot());
            likeness.yBodyRotO = getYRot();
            likeness.setYHeadRot(getYRot());
            likeness.yHeadRotO = getYRot();
        }
        return likeness;
    }

    /** Of a spike. Small ones are thinner. */
    public float thickness() {
        return Math.min(1, size() * size() / 4);
    }

    /** Which way it goes or looks. */
    public Vec3 way() {
        return Vec3.directionFromRotation(0, getYRot());
    }

    /** Which way a chain points at this age. It speeds up, and never stops before the end. */
    public float chainYaw(float age) {
        float done = Math.clamp(age / life(), 0, 1);
        return getYRot() + wide() * done * (0.6F + 0.4F * done);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            return;
        }
        if (tickCount >= life() + (kind() == Kind.WAVE ? GRACE : 0)) {
            discard();
        } else if (entityData.get(DATA_STANDS) && (owner == null || !owner.isAlive())) {
            crumble();
        } else if (onHit != null && owner != null && owner.isAlive()) {
            hit(onHit);
        }
    }

    /** Breaks one that stands. */
    public void crumble() {
        if (level() instanceof ServerLevel level && !isRemoved()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, block()), getX(), getY() + size() / 2, getZ(), 40, 0.35, size() / 4, 0.35, 0.1);
            block().getSounds(level).breakSound().ifPresent(sound -> playSound(sound, 1.2F, 0.8F));
            discard();
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (!entityData.get(DATA_STANDS) || isRemoved() || !(source.getEntity() instanceof Player)) {
            return false;
        }
        if (--holds <= 0) {
            crumble();
        } else {
            block().getSounds(level).hitSound().ifPresent(sound -> playSound(sound, 1, 0.8F));
        }
        return true;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved() && entityData.get(DATA_STANDS);
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return entityData.get(DATA_SOLID) && other instanceof Player;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return entityData.get(DATA_STANDS) ? EntityDimensions.scalable(WIDTH, size()) : super.getDimensions(pose);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_STANDS.equals(accessor) || DATA_SIZE.equals(accessor)) {
            refreshDimensions();
        }
    }

    private void hit(Consumer<LivingEntity> onHit) {
        double reach = size() + 2;
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach, 2.5, reach), LivingEntity::isAlive)) {
            if (victim != owner && !isDone.contains(victim) && reaches(victim)) {
                isDone.add(victim);
                onHit.accept(victim);
            }
        }
    }

    private boolean reaches(LivingEntity victim) {
        Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
        Entity feet = victim.getRootVehicle();
        switch (kind()) {
            case WAVE -> {
                double run = size() * tickCount / life();
                if (to.length() > size() || to.length() > run || Math.abs(feet.getY() - getY()) >= 2 || !isInside(to, getYRot(), wide())) {
                    return false;
                }
                if (!feet.onGround()) {
                    // Jumped over it.
                    isDone.add(victim);
                }
                return feet.onGround() && to.length() <= size() * (tickCount - GRACE) / life();
            }
            case CHAIN -> {
                // It drags along the floor, so one can jump over it as well.
                float before = chainYaw(tickCount - 1);
                float now = chainYaw(tickCount);
                return feet.onGround() && to.length() < size() + 0.6 && isInside(to, (before + now) / 2, Math.abs(now - before) / 2 + 6);
            }
            case TWISTER, SLASH, ECHO -> {
                Vec3 middle = way().scale(size() * tickCount / life());
                return to.distanceTo(middle) < wide() + victim.getBbWidth() / 2 && Math.abs(victim.getY() - getY()) < 2;
            }
            case SPIKE -> {
                return to.length() < WIDTH * thickness() / 2 + victim.getBbWidth() / 2 && victim.getY() < getY() + size() && victim.getY(1) > getY();
            }
            case BEAM -> {
                return to.length() < size() + victim.getBbWidth() / 2 && Math.abs(victim.getY() - getY()) < 2;
            }
            default -> {
                return false;
            }
        }
    }

    private static boolean isInside(Vec3 to, float yaw, float degrees) {
        float there = (float) Math.toDegrees(Mth.atan2(-to.x, to.z));
        return degrees >= 180 || to.lengthSqr() < 1 || Math.abs(Mth.wrapDegrees(there - yaw)) <= degrees;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return isSeenAcrossArena(distance);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_KIND, 0);
        builder.define(DATA_LIFE, 20);
        builder.define(DATA_OWNER, 0);
        builder.define(DATA_LOOKS_AT, 0);
        builder.define(DATA_SIZE, 1F);
        builder.define(DATA_WIDE, 180F);
        builder.define(DATA_BLOCK, Blocks.AIR.defaultBlockState());
        builder.define(DATA_STANDS, false);
        builder.define(DATA_SOLID, false);
        builder.define(DATA_FROM, new Vector3f());
    }
}
