package dev.spellbeasts.boss;

import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The room of a boss at one place in a world.
 *
 * <p>To put one into the world, take it from {@link #behind} and call {@link #build}. Its doorway is 3 wide and 4 high,
 * in the middle of the wall on the door's side, with its floor one below the lectern.
 *
 * @param lectern the middle of the room, on the floor
 * @param door    the side with the doorway
 */
public record Arena(BossType<?> boss, BlockPos lectern, Direction door) {
    /** Neighbours don't react, so the blocks stay exactly as planned. */
    private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final double TO_THE_BARS = 0.2;

    /**
     * The arena whose doorway one walks into from here.
     *
     * @param front the lowest free block right in front of the middle of the doorway
     * @param ahead the way into the arena
     */
    public static Arena behind(BossType<?> boss, BlockPos front, Direction ahead) {
        return new Arena(boss, front.relative(ahead, boss.arena().radius + 2), ahead.getOpposite());
    }

    /** Everything it consists of, walls included. */
    public BoundingBox bounds() {
        int wall = boss.arena().radius + 1;
        return new BoundingBox(lectern.getX() - wall, lectern.getY() - 2, lectern.getZ() - wall,
                lectern.getX() + wall, lectern.getY() + boss.arena().height, lectern.getZ() + wall);
    }

    /** Whether this point is within the walls. The doorway isn't. */
    public boolean contains(Vec3 point) {
        // Someone pressed against a wall, or against the bars in the middle of the doorway, stands a little past the last cell.
        double x = Math.max(Math.abs(point.x - lectern.getX() - 0.5) - TO_THE_BARS, 0);
        double y = point.y - lectern.getY();
        double z = Math.max(Math.abs(point.z - lectern.getZ() - 0.5) - TO_THE_BARS, 0);
        // Every room is the same from all four sides, so there is no need to turn the point.
        return y >= -0.5 && y <= boss.arena().height && boss.arena().covers(x, z);
    }

    /** Whether this place is part of it: inside, in its walls or in its doorway. The corners outside a round room aren't. */
    boolean owns(BlockPos pos) {
        if (!bounds().isInside(pos)) {
            return false;
        }
        // The outline is the same from all four sides, so there is no need to turn it. In a doorway there is a wall on the others.
        BlockPos place = pos.subtract(lectern);
        return planned(place.getX(), place.getY() + 1, place.getZ()) != null;
    }

    /** From the plan's coordinates to the world's. */
    public BlockPos at(int x, int y, int z) {
        return lectern.offset(new BlockPos(x, y - 1, z).rotate(rotation()));
    }

    /** The middle of the bottom of this block, where something can stand. */
    public Vec3 standAt(int x, int y, int z) {
        return Vec3.atBottomCenterOf(at(x, y, z));
    }

    private Rotation rotation() {
        return switch (door) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** What belongs here while the boss sleeps, or null to leave alone what is there. In the plan's coordinates. */
    private @Nullable BlockState planned(int x, int y, int z) {
        ArenaPlan plan = boss.arena();
        if (x == 0 && y == 1 && z == 0) {
            return boss.lectern().defaultBlockState().setValue(LecternBlock.FACING, door);
        }
        boolean isDoorway = z == plan.radius + 1 && Math.abs(x) <= ArenaPlan.DOOR_HALF_WIDTH && y >= 1 && y <= ArenaPlan.DOOR_HEIGHT;
        BlockState state = isDoorway ? Blocks.AIR.defaultBlockState() : plan.blockAt(x, y, z);
        return state == null ? null : state.rotate(rotation());
    }

    /** Does something with every place that the plan has a say in, and what belongs there. */
    private void eachPlanned(BiConsumer<BlockPos, BlockState> action) {
        ArenaPlan plan = boss.arena();
        int wall = plan.radius + 1;
        for (int y = -1; y <= plan.height + 1; y++) {
            for (int x = -wall; x <= wall; x++) {
                for (int z = -wall; z <= wall; z++) {
                    BlockState state = planned(x, y, z);
                    if (state != null) {
                        action.accept(at(x, y, z), state);
                    }
                }
            }
        }
    }

    /**
     * Builds the part of the arena that lies in this box, without touching a block outside it. So a structure piece can call
     * it once for each chunk while the world is generated.
     */
    public void build(LevelAccessor level, BoundingBox within) {
        eachPlanned((pos, state) -> {
            if (within.isInside(pos)) {
                level.setBlock(pos, state, QUIETLY);
            }
        });
    }

    /** Puts back whatever is missing or doesn't belong, before a fight. What players left inside drops as items. */
    void mend(ServerLevel level) {
        // On a pile of boats one could stand where the boss can't reach.
        level.getEntitiesOfClass(VehicleEntity.class, AABB.of(bounds()), vehicle -> owns(vehicle.blockPosition()))
                .forEach(vehicle -> vehicle.hurtServer(level, level.damageSources().genericKill(), 1000));
        eachPlanned((pos, state) -> {
            BlockState now = level.getBlockState(pos);
            if (now != state) {
                if (!now.isAir() && !now.is(state.getBlock())) {
                    level.destroyBlock(pos, true);
                }
                level.setBlock(pos, state, QUIETLY);
            }
        });
    }

    /** Fills the doorway with bars, so that friends outside can still watch, or takes them away and nothing else. */
    void setDoor(ServerLevel level, boolean shut) {
        BlockState bars = Blocks.IRON_BARS.defaultBlockState().setValue(IronBarsBlock.EAST, true).setValue(IronBarsBlock.WEST, true);
        BlockState state = shut ? bars.rotate(rotation()) : Blocks.AIR.defaultBlockState();
        for (int x = -ArenaPlan.DOOR_HALF_WIDTH; x <= ArenaPlan.DOOR_HALF_WIDTH; x++) {
            for (int y = 1; y <= ArenaPlan.DOOR_HEIGHT; y++) {
                BlockPos pos = at(x, y, boss.arena().radius + 1);
                if (shut || level.getBlockState(pos).is(Blocks.IRON_BARS)) {
                    level.setBlock(pos, state, QUIETLY);
                }
            }
        }
    }
}
