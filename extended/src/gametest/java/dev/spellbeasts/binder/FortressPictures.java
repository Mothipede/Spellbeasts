package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.boss.Arena;
import dev.spellbeasts.boss.ArenaLecternBlockEntity;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;

/**
 * Pictures of a fortress of each kind that a normal world has made by itself: from afar, from the front, and every part from
 * its way in. Run it with {@code gradlew runClientGameTest -Pbeast=fortresses}.
 */
public final class FortressPictures implements FabricClientGameTest {
    private static final String BOOKWILD = "spellbeasts:bookwild";

    /** A place for the camera. */
    private record View(String name, Vec3 at, Direction to, int pitch) {
    }

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !List.of(only.split(",")).contains("fortresses")) {
            return;
        }
        this.context = context;
        List<Fortress> built = Arrays.stream(Fortress.values()).filter(fortress -> Fortresses.boss(fortress) != null).toList();
        TestWorldSave save;
        try (TestSingleplayerContext normal = context.worldBuilder().setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("paper")).create()) {
            world = normal;
            world.getServer().runCommand("gamerule send_command_feedback false");
            world.getServer().runCommand("gamemode spectator @a");
            context.runOnClient(client -> client.gui.hud.toggle());
            for (Fortress fortress : built) {
                views(fortress).forEach(view -> shoot(FortressTests.OUTSIDE_THE_BOOKWILD.contains(fortress) ? "minecraft:overworld" : BOOKWILD, view));
                if (fortress == Fortress.LONG_THUNDER) {
                    shootSong();
                }
                check(fortress, "in the new world");
            }
            visitTheLastArena();
            save = world.getWorldSave();
        }
        try (TestSingleplayerContext again = save.open()) {
            world = again;
            built.forEach(fortress -> check(fortress, "after a restart"));
        }
    }

    /**
     * The same checks as in {@link FortressTests}, but here the chunks were made in the background while somebody came closer.
     * Only then does the game stand still if a piece asks the world about a chunk that isn't finished.
     */
    private void check(Fortress fortress, String when) {
        world.getServer().runOnServer(server -> FortressTests.load(home(server, fortress), locate(server, fortress).getBoundingBox().inflatedBy(16), true));
        context.waitTicks(100);
        world.getServer().runOnServer(server -> {
            ServerLevel wild = home(server, fortress);
            StructureStart start = locate(server, fortress);
            String way = FortressTests.wrongWay(wild, start.getPieces());
            String people = FortressTests.wrongPeople(wild, fortress, start.getPieces());
            if (way != null || people != null) {
                throw new AssertionError(when + ": " + way + "; " + people);
            }
            FortressTests.load(wild, start.getBoundingBox().inflatedBy(16), false);
        });
        Spellbeasts.LOGGER.info("The fortress of {} is complete {}", fortress.id(), when);
    }

    /** Hundredhide's arena belongs to no fortress. It lies open on the Golden Plains, so its ground has to be flat. */
    private void visitTheLastArena() {
        BoundingBox box = world.getServer().computeOnServer(server -> locate(server.getLevel(BookwildModule.DIMENSION), "hundredhide_arena").getBoundingBox());
        BlockPos middle = box.getCenter().atY(box.minY() + 2);
        shoot(BOOKWILD, new View("hundredhide_far", Vec3.atBottomCenterOf(middle.offset(0, 24, -34)), Direction.SOUTH, 38));
        shoot(BOOKWILD, new View("hundredhide_lectern", Vec3.atBottomCenterOf(middle.offset(0, 1, -7)), Direction.SOUTH, 12));
        world.getServer().runOnServer(server -> {
            if (!(server.getLevel(BookwildModule.DIMENSION).getBlockEntity(middle) instanceof ArenaLecternBlockEntity)) {
                throw new AssertionError("No lectern in the middle of Hundredhide's arena");
            }
        });
    }

    /** The world in which this fortress stands. */
    private static ServerLevel home(MinecraftServer server, Fortress fortress) {
        return FortressTests.OUTSIDE_THE_BOOKWILD.contains(fortress) ? server.overworld() : server.getLevel(BookwildModule.DIMENSION);
    }

    /** What {@code /locate} finds. */
    private static StructureStart locate(MinecraftServer server, Fortress fortress) {
        return locate(home(server, fortress), fortress.id() + "_fortress");
    }

    private static StructureStart locate(ServerLevel wild, String id) {
        Holder<Structure> structure = wild.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                .getOrThrow(ResourceKey.create(Registries.STRUCTURE, Spellbeasts.id(id)));
        BlockPos found = wild.findNearestMapStructure(HolderSet.direct(structure), BlockPos.ZERO, 100, false);
        if (found == null) {
            throw new AssertionError("/locate finds no " + id);
        }
        return wild.getChunk(found.getX() >> 4, found.getZ() >> 4, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(structure.value());
    }

    private List<View> views(Fortress fortress) {
        return world.getServer().computeOnServer(server -> {
            List<StructurePiece> pieces = locate(server, fortress).getPieces();
            Spellbeasts.LOGGER.info("The fortress of {} is at {}", fortress.id(), pieces.getFirst().getBoundingBox());
            return pieces.stream().flatMap(piece -> views(fortress.id(), piece, pieces.indexOf(piece)).stream()).toList();
        });
    }
    private static List<View> views(String id, StructurePiece piece, int number) {
        Direction ahead = piece.getOrientation();
        if (piece instanceof GatePiece gate) {
            int ground = gate.getBoundingBox().getYSpan() - 7;
            return List.of(new View(id + "_0_far", Vec3.atBottomCenterOf(gate.world(4, ground, 0)).add(Vec3.atLowerCornerOf(ahead.getUnitVec3i()).scale(-30)).add(0, 26, 0), ahead, 38),
                    new View(id + "_0_front", Vec3.atBottomCenterOf(gate.world(8, ground + 3, 0)).add(Vec3.atLowerCornerOf(ahead.getUnitVec3i()).scale(-10)), ahead, 10),
                    new View(id + "_0_door", Vec3.atBottomCenterOf(gate.world(4, ground, 0)), ahead, 25),
                    new View(id + "_0_stairs", Vec3.atBottomCenterOf(gate.world(4, ground + 3, 5)), ahead, 65),
                    new View(id + "_0_bottom", Vec3.atBottomCenterOf(gate.world(4, 1, 11)), ahead.getOpposite(), -10));
        }
        if (piece instanceof RoomPiece room) {
            return List.of(new View(id + "_" + number + "_" + room.kind().name().toLowerCase(Locale.ROOT), Vec3.atBottomCenterOf(room.world(5, 3, 0)), ahead, 18));
        }
        if (piece instanceof ArenaPiece arena) {
            return List.of(new View(id + "_" + number + "_arena", Vec3.atBottomCenterOf(arena.arena().at(0, 1, 14)), ahead, 0));
        }
        BlockPos middle = piece.getBoundingBox().getCenter().atY(piece.getBoundingBox().minY() + 1);
        return List.of(new View(id + "_" + number + "_hall", Vec3.atBottomCenterOf(middle.relative(ahead, -8).above(4)), ahead, 20),
                new View(id + "_" + number + "_arena_door", Vec3.atBottomCenterOf(middle.relative(ahead, 3)), ahead, 5));
    }

    /** From the middle of the floor, with one of the two far clouds lit, to see whether both stand out from the pit behind them. */
    private void shootSong() {
        Arena arena = world.getServer().computeOnServer(server -> ((ArenaPiece) locate(server, Fortress.LONG_THUNDER).getPieces().getLast()).arena());
        BlockPos cloud = arena.at(-6, 7, -6);
        world.getServer().runCommand(String.format(Locale.ROOT, "execute in spellbeasts:bookwild run setblock %d %d %d spellbeasts:storm_cloud[number=1,lit=true]",
                cloud.getX(), cloud.getY(), cloud.getZ()));
        shoot(BOOKWILD, new View("long_thunder_song", Vec3.atBottomCenterOf(arena.at(0, 1, 3)), arena.door().getOpposite(), -20));
    }

    private void shoot(String place, View view) {
        world.getServer().runCommand(String.format(Locale.ROOT, "execute in %s run tp @p %.3f %.3f %.3f %.1f %d",
                place, view.at.x, view.at.y, view.at.z, view.to.toYRot(), view.pitch));
        context.waitTicks(10);
        world.getConnection().waitForChunksRender();
        context.waitTicks(30);
        context.takeScreenshot(TestScreenshotOptions.of(view.name).withSize(960, 600).disableCounterPrefix()
                .withDestinationDir(Path.of(System.getProperty("spellbeasts.pictures"), "fortresses")));
    }
}
