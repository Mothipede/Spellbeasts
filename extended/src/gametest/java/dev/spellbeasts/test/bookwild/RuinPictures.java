package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.places.BuiltPiece;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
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
    private static final Shot[] OBSERVATORY = {
        new Shot("front", new double[] {24, 3, -5}, new double[] {30, 13, 20}),
        new Shot("struck_side", new double[] {66, 17, 2}, new double[] {31, 10, 29}),
        new Shot("above", new double[] {58, 42, 2}, new double[] {30, 6, 30}),
        new Shot("inside", new double[] {28.5, 2, 17}, new double[] {33, 11, 34}),
        new Shot("hatch", new double[] {26, 4.5, 35}, new double[] {31, -1, 38.5}),
        new Shot("shaft", new double[] {33, -4.3, 34.3}, new double[] {28, -20, 27}),
        new Shot("way_down", new double[] {24.5, -8, 27}, new double[] {36, -14, 32}),
        new Shot("shaft_from_below", new double[] {27, -20, 32}, new double[] {33, -10, 26}),
        new Shot("cell", new double[] {33, -10.5, 25}, new double[] {40, -14.5, 21}),
        new Shot("wardens", new double[] {30, -19.5, 18}, new double[] {30, -20.5, 8}),
    };
    private static final Shot[] KEEP = {
        new Shot("front", new double[] {24, 2.2, 5}, new double[] {33, 11, 20}),
        new Shot("struck_side", new double[] {68, 20, -4}, new double[] {31, 8, 30}),
        new Shot("claw_side", new double[] {-10, 14, 14}, new double[] {30, 10, 32}),
        new Shot("above", new double[] {56, 44, -2}, new double[] {30, 4, 31}),
        new Shot("inside", new double[] {30, 2, 17}, new double[] {29, 7, 40}),
        new Shot("gallery", new double[] {21, 9.7, 40}, new double[] {33, 2, 20}),
        new Shot("hatch", new double[] {29, 3, 35}, new double[] {30.5, 0, 42}),
        new Shot("crypt", new double[] {30, -18, 33}, new double[] {30, -17, 8}),
        new Shot("grave", new double[] {31, -18.7, 18}, new double[] {23, -20.5, 14.5}),
        new Shot("stone", new double[] {33, -18.7, 15}, new double[] {30, -16, 6}),
        new Shot("table", new double[] {18.5, -18.8, 21}, new double[] {8, -20.5, 21}),
        new Shot("beds", new double[] {41.5, -18.8, 21}, new double[] {52, -20.5, 21}),
    };
    private static final Shot[] HAMLET = {
        new Shot("front", new double[] {31, 5, -3}, new double[] {30, 7, 25}),
        new Shot("above", new double[] {4, 32, -4}, new double[] {31, 2, 29}),
        new Shot("other_side", new double[] {2, 22, 56}, new double[] {32, 3, 30}),
        new Shot("square", new double[] {39, 2.2, 19}, new double[] {22, 7, 39}),
        new Shot("trodden", new double[] {33, 7, 10}, new double[] {47, 2, 20}),
        new Shot("well", new double[] {33.5, 4.5, 23}, new double[] {30, -2, 27.4}),
        new Shot("hall", new double[] {30, 2, 37.5}, new double[] {30, 1.5, 49}),
        new Shot("cellar", new double[] {30, -10, 37}, new double[] {30, -10.5, 26}),
        new Shot("fire", new double[] {35.5, -9.5, 32}, new double[] {27, -10.5, 24}),
        new Shot("beds", new double[] {20, -11, 27}, new double[] {11, -12, 27}),
        new Shot("store", new double[] {40, -11, 27}, new double[] {49, -12, 27}),
    };
    private static final Shot[] ARENA = {
        new Shot("front", new double[] {38, 4, -8}, new double[] {43, 7, 20}),
        new Shot("gate", new double[] {43, 1.7, 5}, new double[] {43, -3, 30}),
        new Shot("above", new double[] {-6, 38, 0}, new double[] {43, -5, 43}),
        new Shot("floor", new double[] {30, -5.3, 33}, new double[] {56, 1, 56}),
        new Shot("seats", new double[] {17, 1.7, 47}, new double[] {52, -3, 40}),
    };

    private static final Shot[] CAVE_ARENA = {
        new Shot("front", new double[] {41, 3, 5}, new double[] {45, 3, 40}),
        new Shot("above", new double[] {20, 12, 22}, new double[] {48, -4, 48}),
        new Shot("floor", new double[] {30, -3.3, 32}, new double[] {54, 4, 57}),
        new Shot("stair", new double[] {44, 2, 74}, new double[] {44, -1, 45}),
        new Shot("steps", new double[] {69, 2, 39}, new double[] {40, 0, 46}),
        new Shot("far", new double[] {76, 3, 56}, new double[] {44, 1, 44}),
    };
    private static final Shot[] ARENA_IN_SPIRES = {
        new Shot("above", new double[] {-10, 46, -4}, new double[] {43, -5, 43}),
        new Shot("floor", new double[] {30, -5.3, 33}, new double[] {56, 1, 56}),
    };
    private static final Shot[] ARENA_AT_LAKE = {
        new Shot("above", new double[] {-14, 40, -10}, new double[] {43, -5, 43}),
        new Shot("above_back", new double[] {100, 40, 97}, new double[] {43, -5, 43}),
        new Shot("above_right", new double[] {100, 34, -10}, new double[] {43, -5, 43}),
        new Shot("shore", new double[] {-6, 6, 43}, new double[] {30, 2, 50}),
        new Shot("floor", new double[] {30, -5.3, 33}, new double[] {56, 1, 56}),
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
            shoot(context, world, "archivist_ruin", "ChapelRuin", BookwildModule.GOLDEN_PLAINS, "ruin", RUIN);
            shoot(context, world, "archivist_ruin", "ChapelRuin", BookwildModule.PAPER_FOREST, "ruin_in_forest", FROM_ABOVE);
            shoot(context, world, "archivist_ruin", "ObservatoryRuin", BookwildModule.GOLDEN_PLAINS, "observatory", OBSERVATORY);
            shoot(context, world, "archivist_ruin", "KeepRuin", BookwildModule.PAPER_FOREST, "keep", KEEP);
            shoot(context, world, "archivist_ruin", "HamletRuin", BookwildModule.GOLDEN_PLAINS, "hamlet", HAMLET);
            shoot(context, world, "open_arena", "WildArenaPiece", BookwildModule.GOLDEN_PLAINS, "arena", ARENA);
            shoot(context, world, "cave_arena", "CaveArenaPiece", BookwildModule.GOLDEN_PLAINS, "cave_arena", CAVE_ARENA);
            shoot(context, world, "arena_in_lakes_or_spires", "WildArenaPiece", BookwildModule.BLACK_SPIRES, "arena_in_spires", ARENA_IN_SPIRES);
            shoot(context, world, "arena_in_lakes_or_spires", "WildArenaPiece", BookwildModule.INK_FEN, "arena_at_lake", ARENA_AT_LAKE);
        }
    }

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, String structure, String kind, ResourceKey<Biome> biome, String name, Shot[] shots) {
        double[][] views = world.getServer().computeOnServer(server -> {
            ServerLevel level = server.getLevel(BookwildModule.DIMENSION);
            BuiltPiece piece = find(level, structure, kind, biome);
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
            // One in a fortress near by would show the bar of his health.
            world.getServer().runCommand("execute in spellbeasts:bookwild run kill @e[type=spellbeasts:keymaster]");
            BookwildPictures.look(world, views[i][0], views[i][1], views[i][2], (float) views[i][3], (float) views[i][4]);
            BookwildPictures.shoot(context, world, name + "_" + shots[i].name);
        }
    }

    /** The nearest one of this kind that stands in this biome. @param kind the name of its class */
    private static BuiltPiece find(ServerLevel level, String name, String kind, ResourceKey<Biome> biome) {
        var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, Spellbeasts.id(name)));
        var placement = (RandomSpreadStructurePlacement) level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET)
                .getOrThrow(ResourceKey.create(Registries.STRUCTURE_SET, Spellbeasts.id("wild_sites"))).value().placement();
        for (BlockPos step : BlockPos.spiralAround(BlockPos.ZERO, 24, Direction.EAST, Direction.SOUTH)) {
            ChunkPos chunk = placement.getPotentialStructureChunk(level.getSeed(), step.getX() * placement.spacing(), step.getZ() * placement.spacing());
            var start = level.getChunk(chunk.x(), chunk.z(), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(structure.value());
            if (start != null && start.getPieces().getFirst().getClass().getSimpleName().equals(kind) && level.getBiome(start.getBoundingBox().getCenter()).is(biome)) {
                System.out.println("RUINS " + kind + " " + start.getBoundingBox());
                return (BuiltPiece) start.getPieces().getFirst();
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
