package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.BookwildModule;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.phys.Vec3;

/**
 * Pictures of a fortress of each kind that a normal world has made by itself: from afar, from the front, and every part from
 * its way in. Run it with {@code gradlew runClientGameTest -Pbeast=fortresses}.
 */
public final class FortressPictures implements FabricClientGameTest {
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
        context.runOnClient(client -> client.options.renderDistance().set(8));
        List<Fortress> built = Arrays.stream(Fortress.values()).filter(fortress -> Fortresses.boss(fortress) != null).toList();
        TestWorldSave save;
        try (TestSingleplayerContext normal = context.worldBuilder().setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("paper")).create()) {
            world = normal;
            world.getServer().runCommand("gamerule send_command_feedback false");
            world.getServer().runCommand("gamemode spectator @a");
            context.runOnClient(client -> client.gui.hud.toggle());
            for (Fortress fortress : built) {
                views(fortress).forEach(this::shoot);
                checkPeople(fortress, "in the new world");
            }
            save = world.getWorldSave();
        }
        try (TestSingleplayerContext again = save.open()) {
            world = again;
            for (Fortress fortress : built) {
                // Going there loads it again.
                views(fortress).stream().filter(view -> view.name.endsWith("_hall")).forEach(this::goTo);
                checkPeople(fortress, "after a restart");
            }
        }
    }

    /**
     * The same checks as in the server test, but here the chunks were made in the background while somebody walked up to them.
     * Only then does the game stand still if a piece asks the world about a chunk that isn't finished.
     */
    private void checkPeople(Fortress fortress, String when) {
        world.getServer().runOnServer(server -> {
            ServerLevel wild = server.getLevel(BookwildModule.DIMENSION);
            List<StructurePiece> pieces = FortressTests.find(wild, fortress, BlockPos.ZERO, 60).getPieces();
            String wrong = FortressTests.wrongPeople(wild, fortress, pieces);
            if (wrong != null) {
                throw new AssertionError(when + ": " + wrong);
            }
            if (!(wild.getBlockEntity(((ArenaPiece) pieces.getLast()).arena().lectern()) instanceof ArenaLecternBlockEntity)) {
                throw new AssertionError(when + ": no lectern in the arena");
            }
        });
        Spellbeasts.LOGGER.info("The fortress of {} is complete {}", fortress.id(), when);
    }

    private List<View> views(Fortress fortress) {
        return world.getServer().computeOnServer(server -> {
            ServerLevel wild = server.getLevel(BookwildModule.DIMENSION);
            List<StructurePiece> pieces = FortressTests.find(wild, fortress, BlockPos.ZERO, 60).getPieces();
            return pieces.stream().flatMap(piece -> views(fortress.id(), piece, pieces.indexOf(piece)).stream()).toList();
        });
    }

    private static List<View> views(String id, StructurePiece piece, int number) {
        Direction ahead = piece.getOrientation();
        if (piece instanceof GatePiece gate) {
            int ground = gate.getBoundingBox().getYSpan() - 7;
            return List.of(new View(id + "_0_far", Vec3.atBottomCenterOf(gate.world(4, ground, 0)).add(Vec3.atLowerCornerOf(ahead.getUnitVec3i()).scale(-60)).add(0, 28, 0), ahead, 18),
                    new View(id + "_0_front", Vec3.atBottomCenterOf(gate.world(8, ground + 3, 0)).add(Vec3.atLowerCornerOf(ahead.getUnitVec3i()).scale(-10)), ahead, 10),
                    new View(id + "_0_door", Vec3.atBottomCenterOf(gate.world(4, ground, 0)), ahead, 25),
                    new View(id + "_0_stairs", Vec3.atBottomCenterOf(gate.world(7, ground - 2, 9)), ahead.getAxis() == Direction.Axis.Z ? Direction.WEST : Direction.NORTH, 35),
                    new View(id + "_0_bottom", Vec3.atBottomCenterOf(gate.world(4, 1, 11)), ahead.getOpposite(), -10));
        }
        if (piece instanceof RoomPiece room) {
            return List.of(new View(id + "_" + number + "_" + room.kind().name().toLowerCase(Locale.ROOT), Vec3.atBottomCenterOf(room.world(5, 2, 0)), ahead, 12));
        }
        if (piece instanceof ArenaPiece arena) {
            return List.of(new View(id + "_" + number + "_arena", Vec3.atBottomCenterOf(arena.arena().at(0, 1, 14)), ahead, 0));
        }
        BlockPos middle = piece.getBoundingBox().getCenter().atY(piece.getBoundingBox().minY() + 1);
        return List.of(new View(id + "_" + number + "_hall", Vec3.atBottomCenterOf(middle.relative(ahead, -9)), ahead, 5),
                new View(id + "_" + number + "_arena_door", Vec3.atBottomCenterOf(middle.relative(ahead, 3)), ahead, 5));
    }

    private void goTo(View view) {
        world.getServer().runCommand(String.format(Locale.ROOT, "execute in spellbeasts:bookwild run tp @p %.3f %.3f %.3f %.1f %d",
                view.at.x, view.at.y, view.at.z, view.to.toYRot(), view.pitch));
        context.waitTicks(10);
        world.getConnection().waitForChunksRender();
        context.waitTicks(30);
    }

    private void shoot(View view) {
        goTo(view);
        context.takeScreenshot(TestScreenshotOptions.of(view.name).withSize(960, 600).disableCounterPrefix()
                .withDestinationDir(Path.of(System.getProperty("spellbeasts.pictures"), "fortresses")));
    }
}