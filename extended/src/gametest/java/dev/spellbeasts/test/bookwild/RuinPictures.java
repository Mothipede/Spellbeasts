package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.places.BuiltPiece;
import java.util.Objects;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** A ruin with its dungeon, and an open arena, as the generator puts them into the Bookwild. Only with "-Pbeast=ruins". */
public class RuinPictures implements FabricClientGameTest {
    /** Where the camera stands and what it looks at, in the coordinates of the piece. */
    private record Shot(String name, double[] eye, double[] at) {
    }

    private static final Shot[] RUIN = {
        new Shot("front", new double[] {33, 2.2, -3}, new double[] {30, 9, 12}),
        new Shot("struck_side", new double[] {64, 12, 8}, new double[] {31, 9, 29}),
        new Shot("above", new double[] {60, 34, 6}, new double[] {31, 6, 30}),
        new Shot("inside", new double[] {28, 1.7, 11}, new double[] {31, 6, 36}),
        new Shot("hatch", new double[] {28.8, 3.2, 38.5}, new double[] {30.6, -1, 43}),
        new Shot("guard_room", new double[] {33.5, -14.2, 36.6}, new double[] {29, -15.5, 43}),
        new Shot("stairs", new double[] {30, -14.6, 39.5}, new double[] {30, -19.5, 24}),
        new Shot("archive", new double[] {32, -18.5, 29.5}, new double[] {29.6, -17, 19}),
        new Shot("archive_back", new double[] {25.5, -19.8, 10.5}, new double[] {31.5, -16.8, 21}),
        new Shot("beds", new double[] {15.5, -20, 19}, new double[] {5, -20.8, 19}),
        new Shot("vault", new double[] {44.5, -20, 19}, new double[] {55, -20.8, 19}),
    };
    private static final Shot[] ARENA = {
        new Shot("front", new double[] {38, 4, -8}, new double[] {43, 7, 20}),
        new Shot("gate", new double[] {43, 1.7, 5}, new double[] {43, -3, 30}),
        new Shot("above", new double[] {-6, 38, 0}, new double[] {43, -5, 43}),
        new Shot("floor", new double[] {30, -5.3, 33}, new double[] {56, 1, 56}),
        new Shot("seats", new double[] {17, 1.7, 47}, new double[] {52, -3, 40}),
    };

    private static final Shot[] FROM_ABOVE = {
        new Shot("above", new double[] {60, 34, 6}, new double[] {31, 6, 30}),
        new Shot("front", new double[] {33, 2.2, -3}, new double[] {30, 9, 12}),
    };

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("ruins")) {
            return;
        }
        context.runOnClient(client -> {
            client.options.renderDistance().set(BookwildPictures.RENDER_DISTANCE);
            client.options.simulationDistance().set(5);
            client.options.vignette().set(false);
            client.gui.hud.toggle();
        });
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(state -> {
            state.setSeed("paper");
            state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        }).create()) {
            world.getServer().runCommand("gamerule send_command_feedback false");
            shoot(context, world, "archivist_ruin", BookwildModule.GOLDEN_PLAINS, "ruin", RUIN);
            shoot(context, world, "archivist_ruin", BookwildModule.PAPER_FOREST, "ruin_in_forest", FROM_ABOVE);
            shoot(context, world, "open_arena", BookwildModule.GOLDEN_PLAINS, "arena", ARENA);
        }
    }

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, String structure, ResourceKey<Biome> biome, String name, Shot[] shots) {
        double[][] views = world.getServer().computeOnServer(server -> {
            ServerLevel level = server.getLevel(BookwildModule.DIMENSION);
            BuiltPiece piece = find(level, structure, biome);
            double[][] all = new double[shots.length][];
            for (int i = 0; i < shots.length; i++) {
                Vec3 eye = inWorld(piece, shots[i].eye);
                if (shots[i].eye[2] < 0) {
                    // The land outside may be higher than the place.
                    BlockPos under = BlockPos.containing(eye);
                    level.getChunk(under);
                    eye = new Vec3(eye.x, Math.max(eye.y, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, under.getX(), under.getZ()) + 2), eye.z);
                }
                Vec3 way = inWorld(piece, shots[i].at).subtract(eye);
                all[i] = new double[] {eye.x, eye.y - 1.62, eye.z, Math.toDegrees(Mth.atan2(-way.x, way.z)), -Math.toDegrees(Mth.atan2(way.y, way.horizontalDistance()))};
            }
            return all;
        });
        for (int i = 0; i < shots.length; i++) {
            BookwildPictures.look(world, views[i][0], views[i][1], views[i][2], (float) views[i][3], (float) views[i][4]);
            BookwildPictures.shoot(context, world, name + "_" + shots[i].name);
        }
    }

    /** The nearest one that stands in this biome. */
    private static BuiltPiece find(ServerLevel level, String name, ResourceKey<Biome> biome) {
        var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, Spellbeasts.id(name)));
        for (int i = 0; i < 40; i++) {
            BlockPos from = new BlockPos((i % 7 - 3) * 500, 0, (i / 7 - 3) * 500);
            BlockPos at = level.findNearestMapStructure(HolderSet.direct(structure), from, 20, false);
            if (at != null) {
                var start = Objects.requireNonNull(level.getChunk(at.getX() >> 4, at.getZ() >> 4, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(structure.value()));
                if (level.getBiome(start.getBoundingBox().getCenter()).is(biome)) {
                    System.out.println("RUINS " + name + " " + start.getBoundingBox());
                    return (BuiltPiece) start.getPieces().getFirst();
                }
            }
        }
        throw new AssertionError("No " + name + " in " + biome.identifier());
    }

    private static Vec3 inWorld(BuiltPiece piece, double[] at) {
        Vec3 corner = Vec3.atBottomCenterOf(piece.world(0, 0, 0));
        Vec3 right = Vec3.atBottomCenterOf(piece.world(1, 0, 0)).subtract(corner);
        Vec3 ahead = Vec3.atBottomCenterOf(piece.world(0, 0, 1)).subtract(corner);
        return corner.add(right.scale(at[0])).add(ahead.scale(at[2])).add(0, at[1], 0);
    }
}
