package dev.spellbeasts.beast.quarrymole;

import dev.spellbeasts.Spellbeasts;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A place where a Quarrymole can break out of the rock. Choosing it well is what makes the fight fair, so all the rules
 * for that are here.
 *
 * @param rock the block that cracks
 * @param face the side of it that the mole comes out of
 */
record BurstSpot(BlockPos rock, Direction face) {
    /** Natural stone and earth, the only thing a wild mole digs through. */
    private static final TagKey<Block> DIGGABLE = TagKey.create(Registries.BLOCK, Spellbeasts.id("quarrymole_digs"));

    private static final double NEAREST = 2;
    private static final double FARTHEST = 5;
    /** Looks along this many random lines. Most tunnels and caves have a spot on every third one. */
    private static final int LINES = 40;
    /** How far those lines may turn away from where the player looks; 0.8 is up to 53 degrees. */
    private static final double SPREAD = 0.8;
    /** The cosine of 60 degrees: what a player surely has on the screen. */
    private static final double IN_VIEW = 0.5;
    /** How deep the ground may lie below it, so that it doesn't jump into a chasm. */
    private static final double DEEPEST_FALL = 6;
    /** Cracks of one attack are at least this far apart. */
    private static final double APART = 2;

    /** The feet of the mole when it has just come out. */
    Vec3 exit() {
        return Vec3.atBottomCenterOf(rock.relative(face));
    }

    /** The middle of the cracked side. */
    Vec3 surface() {
        return Vec3.atCenterOf(rock).add(face.getUnitVec3().scale(0.5));
    }

    /**
     * Looks from the target's eyes into the surroundings, so whatever it finds is a place the target can see.
     *
     * @param inView whether to look only where the target is looking
     * @param taken  spots to keep away from
     */
    static @Nullable BurstSpot find(Quarrymole mole, LivingEntity target, boolean inView, List<BurstSpot> taken) {
        RandomSource random = mole.getRandom();
        Vec3 eye = target.getEyePosition();
        for (int i = 0; i < LINES; i++) {
            Vec3 line = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            if (inView) {
                line = target.getLookAngle().add(line.scale(SPREAD * random.nextDouble())).normalize();
            }
            BlockHitResult hit = clip(target, eye, eye.add(line.scale(FARTHEST + 1)), ClipContext.Fluid.NONE);
            if (hit.getType() == HitResult.Type.BLOCK) {
                BurstSpot spot = new BurstSpot(hit.getBlockPos(), hit.getDirection());
                if (spot.fits(mole, target, inView)
                        && taken.stream().allMatch(other -> other.surface().distanceTo(spot.surface()) >= APART)) {
                    return spot;
                }
            }
        }
        return null;
    }

    /** The ground below a creature, for a mole that helps from a book. Its owner sees it anyway, and any ground will do. */
    static @Nullable BurstSpot under(Quarrymole mole, LivingEntity target) {
        Vec3 feet = target.position().add(0, 0.1, 0);
        BlockHitResult hit = clip(target, feet, feet.add(0, -3, 0), ClipContext.Fluid.NONE);
        BurstSpot spot = new BurstSpot(hit.getBlockPos(), Direction.UP);
        return hit.getType() == HitResult.Type.BLOCK && spot.hasRoom(mole) ? spot : null;
    }

    /** Whether it can still be used against this target. The target moves, and players build. */
    boolean fits(Quarrymole mole, LivingEntity target, boolean inView) {
        ServerLevel level = (ServerLevel) mole.level();
        double distance = target.position().distanceTo(exit());
        return distance >= NEAREST && distance <= FARTHEST
                && isDiggable(level, rock) && isDiggable(level, rock.relative(face.getOpposite()))
                && (!inView || isInView(target))
                && hasRoom(mole)
                && isSeenFrom(target)
                && hasGround(mole, exit()) && hasGround(mole, exit().lerp(target.position(), 0.5));
    }

    /** Whether the mole can stand in front of the rock without touching anything. */
    boolean hasRoom(Quarrymole mole) {
        return mole.level().getFluidState(rock.relative(face)).isEmpty()
                && mole.level().noCollision(mole, mole.getDimensions(mole.getPose()).makeBoundingBox(exit()));
    }

    /** Whether the target has the cracks on its screen. */
    private boolean isInView(LivingEntity target) {
        return surface().subtract(target.getEyePosition()).normalize().dot(target.getLookAngle()) > IN_VIEW;
    }

    /** Whether nothing solid is between the target's eyes and the air in front of the rock. */
    private boolean isSeenFrom(LivingEntity target) {
        Vec3 inFront = surface().add(face.getUnitVec3().scale(0.2));
        return clip(target, target.getEyePosition(), inFront, ClipContext.Fluid.NONE).getType() == HitResult.Type.MISS;
    }

    /** Whether something other than lava catches a fall from here. */
    private static boolean hasGround(Quarrymole mole, Vec3 from) {
        Vec3 start = from.add(0, 0.5, 0);
        BlockHitResult hit = clip(mole, start, start.add(0, -DEEPEST_FALL, 0), ClipContext.Fluid.ANY);
        return hit.getType() == HitResult.Type.BLOCK && !mole.level().getFluidState(hit.getBlockPos()).is(FluidTags.LAVA);
    }

    /** The first thing a straight line from here to there runs into, by collision. */
    private static BlockHitResult clip(Entity viewer, Vec3 from, Vec3 to, ClipContext.Fluid fluid) {
        return viewer.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, fluid, viewer));
    }

    /** Whether a wild mole can hide in this block. */
    static boolean isDiggable(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(DIGGABLE) && state.isCollisionShapeFullBlock(level, pos);
    }

    /** The diggable block below someone standing here, at most one step up or down, or null. For the way of a mound. */
    static @Nullable BlockPos groundNear(ServerLevel level, Vec3 feet) {
        BlockPos below = BlockPos.containing(feet.x, Mth.floor(feet.y + 0.1) - 1, feet.z);
        for (int up = 1; up >= -1; up--) {
            BlockPos ground = below.above(up);
            BlockPos above = ground.above();
            if (isDiggable(level, ground) && level.getBlockState(above).getCollisionShape(level, above).isEmpty()) {
                return ground;
            }
        }
        return null;
    }
}
