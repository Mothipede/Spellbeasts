package dev.spellbeasts.lair;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/** Round rooms and winding tunnels: a {@link Room} says how far each place is from the open space, and {@link #carve} digs it. */
public final class Rooms {
    public interface Room {
        /** How many blocks this place is from the room. 0 and less is inside. */
        double away(int x, int y, int z);

        default Room and(Room other) {
            return (x, y, z) -> Math.min(away(x, y, z), other.away(x, y, z));
        }

        default boolean isOpen(int x, int y, int z) {
            return away(x, y, z) <= 0;
        }
    }

    public interface Skin {
        void build(int x, int y, int z);
    }

    /** With a flat floor, and walls that rise steeply before they close into a dome. {@code shape} 2 is a ball, 3 and more are boxier. */
    public static Room dome(double x, int floor, double z, double across, double up, double in, double shape) {
        double narrow = Math.min(up, Math.min(across, in));
        return (atX, atY, atZ) -> Math.max(floor - atY, narrow * (Math.pow(Math.pow(Math.abs(atX - x) / across, shape)
                + Math.pow(Math.abs(atZ - z) / in, shape) + Math.pow(Math.max(0, atY - floor) / up, shape), 1 / shape) - 1));
    }

    /** A round tunnel through these places: {@code {x, floor, z, radius}}. Its floor is flat across, and falls in steps. */
    public static Room tunnel(double[]... line) {
        return (x, y, z) -> {
            double nearest = Double.MAX_VALUE;
            for (int i = 1; i < line.length; i++) {
                double[] from = line[i - 1];
                double alongX = line[i][0] - from[0];
                double alongZ = line[i][2] - from[2];
                double part = Math.clamp(((x - from[0]) * alongX + (z - from[2]) * alongZ) / (alongX * alongX + alongZ * alongZ), 0, 1);
                double radius = Mth.lerp(part, from[3], line[i][3]);
                double floor = Math.round(Mth.lerp(part, from[1], line[i][1]));
                double side = Math.hypot(x - from[0] - part * alongX, z - from[2] - part * alongZ);
                nearest = Math.min(nearest, Math.max(floor - y, Math.hypot(side, y - floor - 0.5 * radius) - radius));
            }
            return nearest;
        };
    }

    /** Its walls and roof stand in by up to this much, and its floor stays flat. {@code lump} is up to 2. */
    public static Room bumpy(Room room, Room lump) {
        return (x, y, z) -> {
            double away = room.away(x, y, z);
            // Two blocks up the floor no longer counts.
            return Math.max(away, Math.min(away, room.away(x, y + 2, z)) + lump.away(x, y, z));
        };
    }

    /** Digs a room out of a box of the piece, given as from and to, and puts a skin around it that keeps out caves and water. */
    public static void carve(LairPiece piece, WorldGenLevel level, BoundingBox chunk, int[] box, Room room, double thick, BlockState inside, Skin skin) {
        for (int x = box[0]; x <= box[3]; x++) {
            for (int z = box[2]; z <= box[5]; z++) {
                if (!piece.isHere(chunk, x, z)) {
                    continue;
                }
                for (int y = box[1]; y <= box[4]; y++) {
                    double away = room.away(x, y, z);
                    if (away <= 0) {
                        piece.put(level, chunk, inside, x, y, z);
                    } else if (away <= thick) {
                        skin.build(x, y, z);
                    }
                }
            }
        }
    }

    public interface Covered {
        boolean at(int x, int y, int z);
    }

    /**
     * Rounds off the steps of a dome: upside-down stairs wherever its roof meets a side, each against the rock behind and above it.
     *
     * @param covered where something else is built below the roof. No stair counts on a neighbour there
     */
    public static void soften(LairPiece piece, WorldGenLevel level, BoundingBox chunk, int[] box, Room room, Covered covered, Block stairs) {
        soften(piece, level, chunk, box, room, covered, stairs, Half.TOP);
    }

    /** @param half BOTTOM for a dome seen from outside. The room is then everything around it, and the stairs stand on the dome */
    public static void soften(LairPiece piece, WorldGenLevel level, BoundingBox chunk, int[] box, Room room, Covered covered, Block stairs, Half half) {
        if (half == Half.BOTTOM) {
            // The same upside down.
            soften(piece, level, chunk, new int[] {box[0], -box[4], box[2], box[3], -box[1], box[5]}, (x, y, z) -> room.away(x, -y, z), (x, y, z) -> covered.at(x, -y, z), stairs, half, -1);
        } else {
            soften(piece, level, chunk, box, room, covered, stairs, half, 1);
        }
    }

    private static void soften(LairPiece piece, WorldGenLevel level, BoundingBox chunk, int[] box, Room room, Covered covered, Block stairs, Half half, int up) {
        for (int x = box[0]; x <= box[3]; x++) {
            for (int z = box[2]; z <= box[5]; z++) {
                for (int y = box[1]; y <= box[4] && piece.isHere(chunk, x, z); y++) {
                    Direction facing = softens(room, covered, x, y, z);
                    if (facing != null) {
                        piece.put(level, chunk, stairs.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, half)
                                .setValue(StairBlock.SHAPE, shape(room, covered, facing, x, y, z)), x, up * y, z);
                    }
                }
            }
        }
    }

    /** The side on which the stair at this place is high, or null if there is none. */
    private static @Nullable Direction softens(Room room, Covered covered, int x, int y, int z) {
        if (!room.isOpen(x, y, z) || room.isOpen(x, y + 1, z) || covered.at(x, y, z)) {
            return null;
        }
        Direction found = null;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (isStep(room, x, y, z, side)) {
                Direction other = corner(room, side, x, y, z);
                int besideX = x - side.getStepX();
                int besideZ = z + side.getStepZ();
                if (other == null || room.isOpen(besideX, y, besideZ) && !room.isOpen(besideX, y + 1, besideZ) && !covered.at(besideX, y, besideZ)
                        && isStep(room, besideX, y, besideZ, other)) {
                    // In a corner this is the side from which the game bends it around by itself.
                    return side;
                }
                found = side;
            }
        }
        return found;
    }

    /** The second side of a corner, left or right of the first, or null if it is none. */
    private static @Nullable Direction corner(Room room, Direction side, int x, int y, int z) {
        return isStep(room, x, y, z, side.getClockWise()) ? side.getClockWise() : isStep(room, x, y, z, side.getCounterClockWise()) ? side.getCounterClockWise() : null;
    }

    private static boolean isStep(Room room, int x, int y, int z, Direction side) {
        return isClosed(room, x, y, z, side) && !isClosed(room, x, y, z, side.getOpposite());
    }

    /** In a corner always the whole corner, or there would be a hole. Otherwise what the game makes of a stair with these neighbours. */
    private static StairsShape shape(Room room, Covered covered, Direction facing, int x, int y, int z) {
        Direction corner = corner(room, facing, x, y, z);
        if (corner != null) {
            return corner == facing.getCounterClockWise() ? StairsShape.INNER_LEFT : StairsShape.INNER_RIGHT;
        }
        Direction front = softens(room, covered, x - facing.getStepX(), y, z + facing.getStepZ());
        if (front == null || front.getAxis() == facing.getAxis() || softens(room, covered, x + front.getStepX(), y, z - front.getStepZ()) == facing) {
            return StairsShape.STRAIGHT;
        }
        return front == facing.getCounterClockWise() ? StairsShape.INNER_LEFT : StairsShape.INNER_RIGHT;
    }

    private static boolean isClosed(Room room, int x, int y, int z, Direction side) {
        return !room.isOpen(x + side.getStepX(), y, z - side.getStepZ());
    }

    private Rooms() {
    }
}
