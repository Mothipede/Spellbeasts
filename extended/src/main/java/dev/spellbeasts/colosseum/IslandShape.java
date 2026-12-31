package dev.spellbeasts.colosseum;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Collects the blocks of one island. Counts from the middle of its ground, where the first block above the ground is at height 0. */
final class IslandShape {
    /** Which block belongs here. @param down how far below the ground, from 1 @param inland how far from the edge */
    interface Ground {
        Block at(int x, int down, int z, double inland);
    }

    /** A place on the ground where something may grow. @param top the first height above it */
    interface Spot {
        void visit(int x, int top, int z, BlockState ground);
    }

    private final Map<BlockPos, BlockState> blocks = new HashMap<>();
    private final BlockPos middle;
    private final int radius;
    private final int salt;

    IslandShape(BlockPos middle, int radius, int salt) {
        this.middle = middle;
        this.radius = radius;
        this.salt = 100 + salt * 20;
    }

    Map<BlockPos, BlockState> blocks() {
        return Collections.unmodifiableMap(blocks);
    }

    void set(int x, int y, int z, BlockState state) {
        blocks.put(middle.offset(x, y, z), state);
    }

    void set(int x, int y, int z, Block block) {
        set(x, y, z, block.defaultBlockState());
    }

    void remove(int x, int y, int z) {
        blocks.remove(middle.offset(x, y, z));
    }

    void setIfFree(int x, int y, int z, BlockState state) {
        blocks.putIfAbsent(middle.offset(x, y, z), state);
    }

    @Nullable BlockState at(int x, int y, int z) {
        return blocks.get(middle.offset(x, y, z));
    }

    double noise(double x, double y, double z, double size, int layer) {
        return Noise.at(x, y, z, size, salt + layer);
    }

    double chance(int x, int y, int z, int layer) {
        return Noise.chance(x, y, z, salt + layer);
    }

    /** How far from the ragged edge, or below 0 outside. */
    double inland(int x, int z) {
        return radius - Math.sqrt(x * x + z * z) + 3 * noise(x, 0, z, 7, 0) + noise(x, 0, z, 2.5, 1);
    }

    /** The height of the ground, where 0 is level with the middle. */
    int top(int x, int z, double hills) {
        double inland = Math.min(1, inland(x, z) / 6);
        return (int) Math.round(hills * noise(x, 0, z, 9, 2) * inland - 2.5 * (1 - inland));
    }

    /** The rock itself: hilly above, and pointed with a few hanging tips below. */
    void rock(double hills, double depth, Ground ground) {
        for (int x = -radius - 4; x <= radius + 4; x++) {
            for (int z = -radius - 4; z <= radius + 4; z++) {
                double inland = inland(x, z);
                if (inland < 0) {
                    continue;
                }
                int top = top(x, z, hills);
                double deep = Math.min(2 + inland * 1.9, depth * (0.35 + 0.65 * Math.min(1, inland / radius)))
                    + 7 * Math.max(0, noise(x, 0, z, 4, 3) - 0.2) * Math.min(1, inland / 4) + 1.5 * noise(x, 0, z, 2, 4);
                for (int down = 1; down <= Math.max(2, deep); down++) {
                    set(x, top - down, z, ground.at(x, down, z, inland));
                }
            }
        }
    }

    /** Everywhere the ground of {@link #rock} is still there. */
    void eachGround(double hills, Spot spot) {
        for (int x = -radius - 4; x <= radius + 4; x++) {
            for (int z = -radius - 4; z <= radius + 4; z++) {
                int top = top(x, z, hills);
                BlockState ground = inland(x, z) < 0 ? null : at(x, top - 1, z);
                if (ground != null) {
                    spot.visit(x, top, z, ground);
                }
            }
        }
    }

    /** A trunk or a branch, as a line from one point to another. */
    void log(Block log, Vec3 from, Vec3 to, double thick) {
        Vec3 way = to.subtract(from);
        Direction.Axis axis = Direction.getApproximateNearest(way).getAxis();
        int steps = (int) Math.ceil(way.length() * 3);
        for (int i = 0; i <= steps; i++) {
            Vec3 at = from.add(way.scale((double) i / steps));
            double half = thick * (1 - 0.4 * i / steps);
            for (int x = (int) Math.floor(at.x - half + 0.5); x <= Math.floor(at.x + half); x++) {
                for (int z = (int) Math.floor(at.z - half + 0.5); z <= Math.floor(at.z + half); z++) {
                    set(x, (int) Math.floor(at.y), z, log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis));
                }
            }
        }
    }

    /** A cloud of leaves, flatter below, that never replaces wood. */
    void leaves(Block leaves, Vec3 at, double wide, double high) {
        int reach = (int) Math.ceil(wide) + 1;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                for (int dy = -reach; dy <= reach; dy++) {
                    double up = dy / (dy < 0 ? high * 0.6 : high);
                    int x = (int) Math.floor(at.x) + dx, y = (int) Math.floor(at.y) + dy, z = (int) Math.floor(at.z) + dz;
                    if ((dx * dx + dz * dz) / (wide * wide) + up * up < 1 + 0.35 * noise(x, y, z, 2, 5)) {
                        BlockState state = leaves.defaultBlockState();
                        setIfFree(x, y, z, state.hasProperty(LeavesBlock.PERSISTENT) ? state.setValue(LeavesBlock.PERSISTENT, true) : state);
                    }
                }
            }
        }
    }
}
