package dev.spellbeasts.colosseum;

import java.lang.ref.SoftReference;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The islands around the colosseum. Each stands for a group of lands and for the shape of the boss that rules them, and lives as
 * long as that shape does. The order is saved with the world, so new ones come at the end.
 */
public enum Island {
    FOREST(90, 86, 17, 19, 0x9CF08A, ForestIsland::build),
    NETHER(270, 86, 15, 19, 0xFF8A3C, NetherIsland::build);

    /** Where its beams come from and its explosion starts, below the middle of its ground. */
    private static final int HEART = 4;

    /** The middle of its ground, in the world. */
    private final BlockPos middle;
    public final int radius;
    /** Of the light that breaks out of it. */
    public final int color;
    private final Consumer<IslandShape> builder;
    private SoftReference<Map<BlockPos, BlockState>> blocks = new SoftReference<>(null);

    /** @param degrees clockwise from the north, as seen from the middle of the arena @param height above the floor of the arena */
    Island(int degrees, int distance, int height, int radius, int color, Consumer<IslandShape> builder) {
        double angle = degrees * Mth.DEG_TO_RAD;
        middle = new BlockPos((int) Math.round(Math.sin(angle) * distance), ColosseumModule.FLOOR + height, (int) Math.round(-Math.cos(angle) * distance));
        this.radius = radius;
        this.color = color;
        this.builder = builder;
    }

    public Vec3 heart() {
        return Vec3.atCenterOf(middle.below(HEART));
    }

    /** All its blocks, by their places in the world. */
    public synchronized Map<BlockPos, BlockState> blocks() {
        Map<BlockPos, BlockState> known = blocks.get();
        if (known == null) {
            IslandShape shape = new IslandShape(middle, radius, ordinal());
            builder.accept(shape);
            known = shape.blocks();
            blocks = new SoftReference<>(known);
        }
        return known;
    }
}
