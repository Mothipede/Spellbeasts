package dev.spellbeasts.test;

import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;

/**
 * Sets buildings down on grass in an empty world and takes pictures of them, all on one {@link Sheet}. It takes a minute instead
 * of the many that a visit to real ones does, so it is what to look at while changing how they are built.
 */
public final class Gallery {
    private static final int HEIGHT = 80;
    private static final int APART = 64;

    /**
     * @param size  how long and wide it is
     * @param water how deep it stands in water, or 0
     * @param maker builds it with this corner, the one with the lowest coordinates
     * @param views from where to where, seen from that corner: six numbers each
     */
    public record Exhibit(String name, int size, int water, Function<BlockPos, StructurePiece> maker, List<int[]> views) {
    }

    /** @return whether the pictures of this gallery are asked for, with {@code -Pbeast=<name>} or only a part, {@code <name>:<part>} */
    public static boolean isAskedFor(String name) {
        return asked().split(":")[0].equals(name);
    }

    private static String asked() {
        return System.getProperty("spellbeasts.beast", "");
    }

    /** Shows those whose name begins with the part that is asked for. */
    public static void show(ClientGameTestContext context, String name, List<Exhibit> exhibits) {
        String part = asked().contains(":") ? asked().split(":")[1] : "";
        Sheet sheet = new Sheet(context, part.isEmpty() ? name : name + "_" + part, 640, 400);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            for (String command : List.of("gamerule minecraft:spawn_mobs false", "gamerule minecraft:advance_time false", "time set noon",
                    "gamemode spectator @a")) {
                world.getServer().runCommand(command);
            }
            int x = 0;
            for (Exhibit exhibit : exhibits) {
                if (!exhibit.name.startsWith(part)) {
                    continue;
                }
                BlockPos corner = new BlockPos(x + 1, HEIGHT, 1);
                x += APART;
                look(context, world, corner, exhibit.views.getFirst());
                int out = exhibit.size + 7;
                fill(world, corner, -8, -3, out, -2, "stone");
                fill(world, corner, -8, -1, out, -1, exhibit.water > 0 ? "gravel" : "grass_block");
                if (exhibit.water > 0) {
                    fill(world, corner, -8, 0, out, exhibit.water - 1, "water");
                }
                world.getServer().runOnServer(server -> {
                    StructurePiece piece = exhibit.maker.apply(corner);
                    // Everything at once, as if the world were a single chunk.
                    piece.postProcess(server.overworld(), null, null, RandomSource.create(1), BoundingBox.infinite(), ChunkPos.containing(corner), corner);
                });
                for (int[] view : exhibit.views) {
                    look(context, world, corner, view);
                    sheet.shoot(exhibit.name);
                }
            }
        }
        sheet.save();
    }

    private static void fill(TestSingleplayerContext world, BlockPos corner, int from, int low, int to, int high, String block) {
        world.getServer().runCommand("fill %d %d %d %d %d %d minecraft:%s".formatted(corner.getX() + from, corner.getY() + low, corner.getZ() + from,
                corner.getX() + to, corner.getY() + high, corner.getZ() + to, block));
    }

    private static void look(ClientGameTestContext context, TestSingleplayerContext world, BlockPos corner, int[] view) {
        world.getServer().runCommand("tp @p %d %d %d facing %d %d %d".formatted(corner.getX() + view[0], corner.getY() + view[1], corner.getZ() + view[2],
                corner.getX() + view[3], corner.getY() + view[4], corner.getZ() + view[5]));
        context.waitTicks(5);
        world.getConnection().waitForChunksRender();
        context.waitTicks(5);
    }

    private Gallery() {
    }
}
