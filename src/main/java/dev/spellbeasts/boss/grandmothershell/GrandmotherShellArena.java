package dev.spellbeasts.boss.grandmothershell;

import dev.spellbeasts.boss.ArenaPlan;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** A round sandstone hall, 29 across and 8 high, with three bronze plates in the floor. Each has a kerb round it to climb from. */
final class GrandmotherShellArena extends ArenaPlan {
    /** The middles of the plates, 8 from the middle of the hall. The place where she wakes, opposite the door, is free. */
    static final List<BlockPos> PLATES = List.of(new BlockPos(0, 0, 8), new BlockPos(7, 0, -4), new BlockPos(-7, 0, -4));

    private static final int RADIUS = 14;
    private static final int HEIGHT = 8;
    private static final int PILLARS = 16;

    GrandmotherShellArena() {
        super(RADIUS, HEIGHT);
    }

    @Override
    protected boolean covers(double x, double z) {
        return x * x + z * z <= (RADIUS + 0.5) * (RADIUS + 0.5);
    }

    @Override
    protected @Nullable BlockState blockAt(int x, int y, int z) {
        double distance = Math.sqrt(x * x + z * z);
        // The ground around the round wall is none of our business.
        if (y < 0 || distance > RADIUS + 2.5) {
            return null;
        }
        return block(x, y, z, distance).defaultBlockState();
    }

    private Block block(int x, int y, int z, double distance) {
        if (y > HEIGHT) {
            boolean isLamp = (Math.abs(x) == 5 || Math.abs(x) == 10) && Math.abs(z) == 5 || Math.abs(x) == 5 && Math.abs(z) == 10;
            return isLamp ? Blocks.OCHRE_FROGLIGHT : Blocks.SMOOTH_SANDSTONE;
        }
        if (!covers(x, z)) {
            return y == 0 ? Blocks.SANDSTONE : wall(x, y, z);
        }
        int toPlate = PLATES.stream().mapToInt(plate -> Math.max(Math.abs(x - plate.getX()), Math.abs(z - plate.getZ()))).min().orElseThrow();
        if (y == 0) {
            return toPlate <= 2 ? GrandmotherShellModule.PLATE : floor(x, z, distance);
        }
        return y == 1 && toPlate == 3 ? Blocks.CUT_SANDSTONE : Blocks.AIR;
    }

    /** Rings of smooth stone round the middle, with moss in the joints. */
    private static Block floor(int x, int z, double distance) {
        if (Math.floorMod(x * 31 + z * 17 + x * z * 7, 11) == 0) {
            return Blocks.MOSS_BLOCK;
        }
        return Math.round(distance) % 4 == 0 ? Blocks.SMOOTH_SANDSTONE : Blocks.SANDSTONE;
    }

    private static Block wall(int x, int y, int z) {
        double turn = Math.atan2(z, x) / Math.TAU * PILLARS;
        boolean isPillar = Math.abs(turn - Math.round(turn)) < 0.17;
        if (y == 5 && isPillar) {
            return Blocks.OCHRE_FROGLIGHT;
        }
        return y == 1 || isPillar ? Blocks.CHISELED_SANDSTONE : Blocks.CUT_SANDSTONE;
    }
}
