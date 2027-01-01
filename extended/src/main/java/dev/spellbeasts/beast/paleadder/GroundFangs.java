package dev.spellbeasts.beast.paleadder;

import dev.spellbeasts.util.Fleeting;
import dev.spellbeasts.util.WarningParticles;
import java.util.List;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Two straight fangs, as long as a player is tall, that a Pale Adder sends up diagonally in front of somebody. First dust shows both
 * places, then the points, and then they stab at the stomach of whoever still stands where they are aimed.
 */
public final class GroundFangs extends Fleeting {
    /** Ticks until they stab. */
    public static final int STABS_AT = 14;
    private static final int STAYS_FOR = 34;
    /** From the middle to where each of them comes out, to the side and as far towards the adder, in blocks. */
    private static final double TO_SIDE = 1.125;
    /** How high their points are in the end. */
    private static final double STOMACH = 0.95;
    /** How near the middle of somebody's feet has to be to where the two meet, not counting half their width. */
    private static final double NEAR = 0.65;
    private static final double THICK = 0.15;
    private static final double FINDS_GROUND_WITHIN = 4;

    /** Null on the client. */
    private @Nullable PaleAdder owner;

    public GroundFangs(EntityType<? extends GroundFangs> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Puts them where they will come up, on the side of the adder. */
    static GroundFangs place(ServerLevel level, PaleAdder owner, Vec3 middle) {
        GroundFangs fangs = new GroundFangs(PaleAdderModule.GROUND_FANGS, level);
        fangs.owner = owner;
        Vec3 ground = level.clip(new ClipContext(middle.add(0, 1, 0), middle.subtract(0, FINDS_GROUND_WITHIN, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner)).getLocation();
        Vec3 way = middle.subtract(owner.position());
        fangs.snapTo(ground.x, ground.y, ground.z, (float) Math.toDegrees(Mth.atan2(-way.x, way.z)), 0);
        level.addFreshEntity(fangs);
        return fangs;
    }

    /** Where they come out of the ground. */
    private List<Vec3> roots() {
        Vec3 along = Vec3.directionFromRotation(0, getYRot());
        Vec3 side = along.yRot(Mth.HALF_PI);
        return List.of(position().add(side.subtract(along).scale(TO_SIDE)), position().subtract(side.add(along).scale(TO_SIDE)));
    }

    /**
     * Dust on the way from the adder's teeth to both places.
     *
     * @param far how much of the way it has come, from 0 to 1. Then it stays at the end of it.
     */
    void showDust(ServerLevel level, Vec3 teeth, double far) {
        BlockState ground = level.getBlockState(getOnPos());
        if (ground.isAir()) {
            return;
        }
        for (Vec3 place : roots()) {
            Vec3 at = teeth.lerp(place, far);
            WarningParticles.send(level, new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, place.y + 0.15, at.z, far < 1 ? 10 : 5, 0.2, 0.1, 0.2, 0.1);
        }
    }

    /** Everybody where their points meet, or in the way of one of them. */
    List<LivingEntity> pierced(ServerLevel level) {
        Vec3 points = position().add(0, STOMACH, 0);
        return level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(TO_SIDE, 0, TO_SIDE), victim -> {
            AABB body = victim.getBoundingBox();
            boolean isAtPoints = points.y > body.minY && points.y < body.maxY
                    && victim.position().subtract(points).horizontalDistance() < NEAR + victim.getBbWidth() / 2;
            return victim != owner && victim.isAlive()
                    && (isAtPoints || roots().stream().anyMatch(root -> body.inflate(THICK).clip(root, points).isPresent()));
        });
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && (tickCount > STAYS_FOR || owner == null || !owner.isAlive())) {
            discard();
        }
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return isSeenAcrossArena(distance);
    }
}
