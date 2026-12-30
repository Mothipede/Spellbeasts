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
import net.minecraft.world.phys.AABB;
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
    /** Where the target can't dodge, for example at the end of a tunnel, it comes out farther away than it can leap. */
    private static final double FARTHEST_IN_DEAD_END = 6.5;
    /** Looks along this many random lines. In a tunnel about every 7th finds a spot, in the corner of a small room every 28th. */
    private static final int LINES = 40;
    /** More when it may be anywhere around: at the end of a tunnel only the few blocks farthest away will do. */
    private static final int LINES_ALL_AROUND = 200;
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
     * Looks into the surroundings from where the target's eyes will be when the mole breaks out. Whatever {@link #fits} is
     * a place that the target can see already.
     *
     * @param target who runs on until then, see {@link Quarrymole#meets}
     * @param inView whether to look only where the target is looking
     * @param taken  spots to keep away from
     */
    static @Nullable BurstSpot find(Quarrymole mole, LivingEntity target, boolean inView, List<BurstSpot> taken) {
        RandomSource random = mole.getRandom();
        Vec3 eye = mole.meets(target).add(0, target.getEyeHeight(), 0);
        for (int i = 0; i < (inView ? LINES : LINES_ALL_AROUND); i++) {
            Vec3 line = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            if (inView) {
                line = target.getLookAngle().add(line.scale(SPREAD * random.nextDouble())).normalize();
            }
            BlockHitResult hit = clip(target, eye, eye.add(line.scale(FARTHEST_IN_DEAD_END + 1)), ClipContext.Fluid.NONE);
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
        // The cheapest question first: where nothing can be dug, up to 200 places are asked twice a second.
        return isDiggable(level, rock) && isDiggable(level, rock.relative(face.getOpposite()))
                && isFair(mole, target)
                && (!inView || isInView(target))
                && hasRoom(mole)
                && isSeenFrom(target)
                && hasGroundAlongLeap(mole, target);
    }

    /**
     * Whether the target has an answer to the leap: a step to one side or back out of its reach. If it hasn't, the only
     * fair place is one from which the leap falls short.
     */
    private boolean isFair(Quarrymole mole, LivingEntity target) {
        Vec3 place = mole.meets(target);
        double distance = place.distanceTo(exit());
        Vec3 way = place.subtract(exit()).multiply(1, 0, 1);
        AABB body = target.getBoundingBox().move(place.subtract(target.position()));
        Vec3 ahead = way.normalize();
        double touching = (mole.getBbWidth() + target.getBbWidth()) / 2 + Quarrymole.TOUCH;
        double reach = Quarrymole.LEAP + touching;
        Vec3 aside = new Vec3(-ahead.z, 0, ahead.x).scale(touching);
        boolean canDodge = canMove(target, body, aside) || canMove(target, body, aside.reverse())
                || canMove(target, body, ahead.scale(Math.max(1, reach - way.length())));
        return distance >= NEAREST
                && (canDodge ? distance <= FARTHEST : way.length() > reach && distance <= FARTHEST_IN_DEAD_END);
    }

    /** Whether nothing is in the way of the target if it walks this far from where its body is by then. */
    private static boolean canMove(LivingEntity target, AABB body, Vec3 way) {
        return target.level().noCollision(target, body.deflate(0.01).expandTowards(way));
    }

    /** Looks at every block of the leap and one beyond, because it flies on past its target and then slides a little. */
    private boolean hasGroundAlongLeap(Quarrymole mole, LivingEntity target) {
        Vec3 way = mole.meets(target).subtract(exit());
        double length = Math.max(1, way.horizontalDistance());
        for (int i = 0; i <= Quarrymole.LEAP + 1; i++) {
            // It comes down to the height of its target and stays there.
            Vec3 at = exit().add(way.x / length * i, way.y * Math.min(1, i / length), way.z / length * i);
            if (!hasGround(mole, at)) {
                return false;
            }
        }
        return true;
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
