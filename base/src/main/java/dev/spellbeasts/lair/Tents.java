package dev.spellbeasts.lair;

import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Round tents of cloth or hides. Their roofs hang between the pole and the rim, in half blocks, so that the slope is smooth. */
public final class Tents {
    /**
     * @param radius of its walls
     * @param wall   how high they are, or 0 for a tent whose roof comes down to the ground
     * @param peak   the height at the pole
     * @param sag    1 for a straight roof, and more the deeper it hangs
     * @param door   the way it opens, in radians from ahead to the right, or NaN for a roof without walls
     */
    public record Shape(double radius, int wall, double peak, double sag, double door) {
        private double roof(double out) {
            return wall + (peak - wall) * Math.pow(Math.max(0, 1 - out / (radius + 1)), sag);
        }

        private boolean isDoor(double across, double along, int up) {
            // A slit, in a big tent wider below.
            double off = Math.abs(across * Math.cos(door) - along * Math.sin(door));
            return across * Math.sin(door) + along * Math.cos(door) > 0 && up < 3 && off < (up < 2 && radius >= 4 ? 1.6 : 0.9);
        }
    }

    public interface Cloth {
        /** @param out from 0 at the pole to 1 at the rim */
        DyeColor at(double out, double angle, int x, int up, int z);
    }

    public static void build(LairPiece piece, WorldGenLevel level, BoundingBox chunk, int x, int y, int z, Shape shape, Cloth cloth) {
        int reach = Mth.ceil(shape.radius + 1);
        for (int atX = x - reach; atX <= x + reach; atX++) {
            for (int atZ = z - reach; atZ <= z + reach; atZ++) {
                double out = Math.hypot(atX - x, atZ - z);
                if (out > shape.radius + 0.9 || !piece.isHere(chunk, atX, atZ)) {
                    continue;
                }
                double angle = Math.atan2(atX - x, atZ - z);
                int halves = Math.max(1, (int) Math.round(2 * shape.roof(out)));
                int top = halves / 2;
                boolean isWall = shape.wall > 0 && !Double.isNaN(shape.door) && Math.abs(out - shape.radius + 0.1) <= 0.5;
                // Down to where the next ring begins, or one could look through between them.
                int low = isWall ? 0 : Math.min(top - (halves % 2 == 0 ? 1 : 0), (int) shape.roof(out + 1));
                for (int up = low; up < top + halves % 2; up++) {
                    if (!Double.isNaN(shape.door) && out > 1.5 && shape.isDoor(atX - x, atZ - z, up)) {
                        continue;
                    }
                    DyeColor color = cloth.at(Math.min(1, out / shape.radius), angle, atX, up, atZ);
                    piece.put(level, chunk, up == top ? Blocks.WOOL_SLAB.pick(color).defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM)
                            : Blocks.WOOL.pick(color).defaultBlockState(), atX, y + up, atZ);
                }
            }
        }
    }

    private Tents() {
    }
}
