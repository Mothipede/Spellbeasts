package dev.spellbeasts.beast.riptail;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A Riptail's favourite stone while the beast doesn't have it. It skips over water and land, lies there ringed with bubbles
 * for whoever comes first, and hovers over the player who has taken it. It never sinks, so nobody has to dive for it.
 */
public final class RiptailStone extends Entity {
    static final float SIZE = 0.4F;
    static final double SPEED = 0.9;
    /** One skip, in blocks. */
    private static final double SKIP_LENGTH = 5;
    private static final double SKIP_HEIGHT = 0.8;
    /** It hits this much beside itself, or one would have to aim it like an arrow. */
    private static final double WIDE = 0.3;
    /** How far it springs back from a shield, so that its bearer has to go and get it. */
    private static final double SPRINGS_BACK = 3;
    /** From how near a player picks it up. */
    private static final double TAKEN_WITHIN = 0.6;
    /** On its way back it falls this far short of its owner. */
    private static final double FALLS_SHORT = 4;

    /** Whether it is in the air. The renderer spins it then. */
    private static final EntityDataAccessor<Boolean> DATA_FLYING = SynchedEntityData.defineId(RiptailStone.class, EntityDataSerializers.BOOLEAN);

    // Server only, all of it.
    private @Nullable Riptail thrower;
    private Vec3 aim = Vec3.ZERO;
    private double waysLeft;
    private double flown;
    /** What it skips on: ground or water. */
    private double floor;
    private boolean comesBack;
    private final Set<LivingEntity> hit = new HashSet<>();
    private int restingFor;
    private @Nullable Player taker;

    public RiptailStone(EntityType<? extends RiptailStone> type, Level level) {
        super(type, level);
    }

    /**
     * Throws it along the ground.
     *
     * @param way       how far, in blocks
     * @param comesBack whether it turns round there and flies back along the same line
     */
    static RiptailStone fling(ServerLevel level, Riptail thrower, Vec3 aim, double way, boolean comesBack) {
        RiptailStone stone = new RiptailStone(RiptailModule.STONE, level);
        stone.thrower = thrower;
        stone.aim = aim;
        stone.waysLeft = way;
        stone.comesBack = comesBack;
        stone.floor = thrower.getY();
        stone.setPos(thrower.getX(), thrower.getY() + 0.3, thrower.getZ());
        stone.entityData.set(DATA_FLYING, true);
        level.addFreshEntity(stone);
        return stone;
    }

    /** Works on both sides. */
    public boolean isFlying() {
        return entityData.get(DATA_FLYING);
    }

    /** How long it has been lying there for anyone to take, in ticks; 0 if it doesn't. */
    int restingFor() {
        return restingFor;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        if (thrower == null || !thrower.isAlive() || level.getFluidState(blockPosition()).is(FluidTags.LAVA)) {
            discard();
        } else if (taker != null) {
            if (!taker.isAlive() || taker.isRemoved() || taker.level() != level) {
                discard();
                return;
            }
            // Over the head of whoever has it, for everyone to see.
            setPos(taker.getX(), taker.getY() + taker.getBbHeight() + 0.4, taker.getZ());
        } else if (isFlying()) {
            fly(level);
        } else {
            rest(level);
        }
    }

    private void fly(ServerLevel level) {
        Vec3 next = position().add(aim.scale(SPEED));
        Vec3 ground = surfaceNear(level, new Vec3(next.x, floor, next.z));
        if (ground == null && !isFree(level, new Vec3(next.x, floor + 0.5, next.z))) {
            // Something too high to skip over.
            land(level);
            return;
        }
        // Over a drop it comes down as fast as it can without looking heavy.
        floor = ground == null ? floor - 0.5 : Math.max(ground.y, floor - 0.5);
        double before = Mth.positiveModulo(flown / SKIP_LENGTH, 1);
        flown += SPEED;
        waysLeft -= SPEED;
        double part = Mth.positiveModulo(flown / SKIP_LENGTH, 1);
        setPos(next.x, floor + 4 * SKIP_HEIGHT * part * (1 - part), next.z);
        if (part < before) {
            splash(level, 8);
            playSound(RiptailModule.SKIP, 1, 0.9F + 0.1F * Math.min((float) (flown / SKIP_LENGTH), 5));
        }
        if (hitsSomeone(level)) {
            // Off the shield and back towards the otter.
            setPos(position().subtract(aim.scale(SPRINGS_BACK)));
            land(level);
        } else if (waysLeft <= 0 && comesBack) {
            turnBack();
        } else if (waysLeft <= 0) {
            land(level);
        }
    }

    /** Hurts everyone it passes. @return whether somebody stopped it with a shield */
    private boolean hitsSomeone(ServerLevel level) {
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(WIDE, 0.6, WIDE),
                each -> each != thrower && !hit.contains(each))) {
            hit.add(victim);
            if (thrower.isStoppedBy(victim, this)) {
                return true;
            }
        }
        return false;
    }

    private void turnBack() {
        comesBack = false;
        aim = thrower.position().subtract(position()).multiply(1, 0, 1).normalize();
        waysLeft = thrower.position().subtract(position()).horizontalDistance() - FALLS_SHORT;
        hit.clear();
        thrower.stoneTurnsBack();
        playSound(RiptailModule.SKIP, 1.5F, 1.4F);
    }

    private void land(ServerLevel level) {
        Vec3 ground = surfaceNear(level, position());
        if (ground != null) {
            setPos(ground);
        }
        entityData.set(DATA_FLYING, false);
        splash(level, 12);
        playSound(RiptailModule.SKIP, 1, 0.7F);
    }

    private void rest(ServerLevel level) {
        restingFor++;
        // Where it lies on nothing, it goes on falling.
        Vec3 ground = surfaceNear(level, position());
        setPos(getX(), ground == null ? getY() - 0.5 : ground.y, getZ());
        if (getY() < level.getMinY()) {
            discard();
            return;
        }
        if (restingFor % 3 == 0) {
            // A ring that one sees from afar, on land too.
            double angle = restingFor * 0.35;
            for (int i = 0; i < 4; i++, angle += Mth.HALF_PI) {
                level.sendParticles(ParticleTypes.BUBBLE_POP, getX() + 0.6 * Math.cos(angle), getY() + 0.25, getZ() + 0.6 * Math.sin(angle),
                        1, 0.03, 0.05, 0.03, 0.01);
            }
        }
        level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(TAKEN_WITHIN), player -> player.isAlive() && !player.isSpectator())
                .stream().findFirst().filter(player -> thrower.stoneTaken(player)).ifPresent(player -> {
                    taker = player;
                    restingFor = 0;
                });
    }

    private void splash(ServerLevel level, int drops) {
        level.sendParticles(ParticleTypes.SPLASH, getX(), floor + 0.1, getZ(), drops, 0.25, 0.05, 0.25, 0.1);
    }

    /** Whether a body of its size has room there. */
    private boolean isFree(ServerLevel level, Vec3 at) {
        return level.noCollision(this, AABB.ofSize(at, SIZE, 0.1, SIZE));
    }

    /**
     * The top of the ground or of the water here, at most two blocks up and three down. Null if there is a
     * wall or a drop.
     */
    static @Nullable Vec3 surfaceNear(Level level, Vec3 at) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(at.x, at.y + 1.2, at.z).mutable();
        if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
            // Many river banks are two blocks high, and one can't be safe from the otter behind that.
            pos.move(Direction.UP);
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return null;
            }
        }
        for (int down = 0; down < 5; down++) {
            BlockState state = level.getBlockState(pos);
            VoxelShape shape = state.getCollisionShape(level, pos);
            if (state.getFluidState().is(FluidTags.WATER)) {
                return new Vec3(at.x, pos.getY() + state.getFluidState().getHeight(level, pos), at.z);
            }
            if (!shape.isEmpty()) {
                return new Vec3(at.x, pos.getY() + shape.max(Direction.Axis.Y), at.z);
            }
            pos.move(Direction.DOWN);
        }
        return null;
    }

    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_FLYING, false);
    }

    // Never saved, see RiptailModule.

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
