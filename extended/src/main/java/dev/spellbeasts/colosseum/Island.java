package dev.spellbeasts.colosseum;

import dev.spellbeasts.util.ModSounds;
import java.lang.ref.SoftReference;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The islands around the colosseum. Each stands for a group of lands and for the spell boss that rules them, and lives as long as
 * the final boss's shape of that spell boss does. The order is saved with the world, so new ones come at the end.
 *
 * <p>To give an island another boss, swap the names of the bosses here. Nothing else knows about the pairs.
 */
public enum Island {
    /** For the Red Forest. */
    FOREST("mother_shell", 98, 86, 17, 19, 0x9CF08A, ForestIsland::build),
    /** For the Black Spires. */
    NETHER("cinder", 258, 86, 15, 19, 0xFF8A3C, NetherIsland::build),
    /** For the Golden Plains. */
    DRY("nine_blades", 140, 88, 21, 18, 0xFFC95C, DryIsland::build),
    /** For the Black Lakes. */
    WATER("stormheron", 213, 88, 16, 18, 0x6FE3FF, WaterIsland::build),
    /** For the White Grove. */
    MOUNTAINS("quiet_one", 294, 100, 21, 19, 0xE6F2FF, MountainIsland::build),
    CAVES("thousandshard", 66, 98, 25, 18, 0xC88CFF, CaveIsland::build);

    /** Where its beams come from and its explosion starts, below the middle of its ground. */
    private static final int HEART = 4;

    /** The id of the spell boss it belongs to. */
    public final String boss;
    /** When it blows up. It sounds like what it is made of. */
    public final SoundEvent breaks = ModSounds.register("island." + name().toLowerCase(Locale.ROOT));
    /** The middle of its ground, in the world. */
    private final BlockPos middle;
    public final int radius;
    /** Of the light that breaks out of it. */
    public final int color;
    private final Consumer<IslandShape> builder;
    private SoftReference<Map<BlockPos, BlockState>> blocks = new SoftReference<>(null);

    /** @param degrees clockwise from the north, as seen from the middle of the arena @param height above the floor of the arena */
    Island(String boss, int degrees, int distance, int height, int radius, int color, Consumer<IslandShape> builder) {
        this.boss = boss;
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
