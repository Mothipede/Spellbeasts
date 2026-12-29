package dev.spellbeasts.places;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.binder.Binder;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.places.PlaceStructure.Kind;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Pictures of every look of every small place and of the camps, in a normal world that has made them by itself. It also counts
 * how often they are there, and looks after a restart whether everything is still in its place. Run it with
 * {@code gradlew runClientGameTest -Pbeast=places}.
 */
public final class PlacePictures implements FabricClientGameTest {
    /** So many squares of the structure set are searched to each side. */
    private static final int REACH = 9;

    /** A place that the world has made. */
    private record Found(Kind kind, PlacePiece piece) {
        String name() {
            return kind.getSerializedName() + "_" + piece.look;
        }

        String dimension() {
            return kind == Kind.DROWNED_READING_ROOM ? "spellbeasts:bookwild" : "minecraft:overworld";
        }

        ServerLevel level(MinecraftServer server) {
            return server.getLevel(kind == Kind.DROWNED_READING_ROOM ? BookwildModule.DIMENSION : Level.OVERWORLD);
        }
    }

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !List.of(only.split(",")).contains("places")) {
            return;
        }
        this.context = context;
        List<Found> all = new ArrayList<>();
        TestWorldSave save;
        try (TestSingleplayerContext normal = context.worldBuilder().setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("places")).create()) {
            world = normal;
            for (String command : List.of("gamerule send_command_feedback false", "gamerule advance_time false", "gamemode spectator @a", "time set 5000", "weather clear 100000")) {
                world.getServer().runCommand(command);
            }
            context.runOnClient(client -> client.gui.hud.toggle());
            for (Kind kind : Kind.values()) {
                List<Found> found = world.getServer().computeOnServer(server -> find(server, kind));
                if (found.isEmpty()) {
                    throw new AssertionError("The world has no " + kind.getSerializedName());
                }
                all.addAll(found);
                found.forEach(this::shoot);
            }
            save = world.getWorldSave();
        }
        try (TestSingleplayerContext again = save.open()) {
            world = again;
            for (Found found : all) {
                view(found, "", 6, 30, 6, 6, 0, 7);
                check(found, "after a restart");
            }
        }
    }

    /** The nearest one of each look. */
    private static List<Found> find(MinecraftServer server, Kind kind) {
        ServerLevel level = new Found(kind, null).level(server);
        var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(Spellbeasts.id(kind.getSerializedName()));
        var set = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).stream()
                .filter(candidate -> candidate.structures().stream().anyMatch(entry -> entry.structure().value() == structure)).findFirst().orElseThrow();
        RandomSpreadStructurePlacement spread = (RandomSpreadStructurePlacement) set.placement();
        long seed = level.getChunkSource().getGeneratorState().getLevelSeed();
        Map<Integer, Found> looks = new TreeMap<>();
        int count = 0;
        for (int ring = 0; ring <= REACH; ring++) {
            for (int x = -ring; x <= ring; x++) {
                for (int z = -ring; z <= ring; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) == ring) {
                        ChunkPos chunk = spread.getPotentialStructureChunk(seed, x * spread.spacing(), z * spread.spacing());
                        StructureStart start = level.getChunk(chunk.x(), chunk.z(), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(structure);
                        if (start != null) {
                            count++;
                            PlacePiece piece = (PlacePiece) start.getPieces().getFirst();
                            looks.putIfAbsent(piece.look, new Found(kind, piece));
                        }
                    }
                }
            }
        }
        int squares = (2 * REACH + 1) * (2 * REACH + 1);
        double side = spread.spacing() * 16 * Math.sqrt((double) squares / Math.max(1, count));
        Spellbeasts.LOGGER.info("PLACES {}: {} in {} squares, one in every {} x {} blocks", kind.getSerializedName(), count, squares, Math.round(side), Math.round(side));
        looks.values().forEach(found -> Spellbeasts.LOGGER.info("PLACES {} at {}", found.name(), found.piece.getBoundingBox()));
        return List.copyOf(looks.values());
    }

    private void shoot(Found found) {
        int ground = found.kind == Kind.DROWNED_READING_ROOM ? ReadingRoomPiece.DEPTH : 0;
        view(found, "air", -9, ground + 13, -9, 6, ground + 2, 6);
        check(found, "in the new world");
        view(found, "path", 0, ground + 2, -9, 6, ground + 3, 6);
        switch (found.kind) {
            case HUNTERS_HIDE -> {
                int floor = found.piece.getBoundingBox().getYSpan() / 2;
                view(found, "far", -18, 6, 24, 6, 5, 6);
                view(found, "inside", 6, new int[] {9, 6, 8, 7}[found.piece.look], 3, 7, 0, 12);
                view(found, "run", 12, 2, 14, 6, floor - 2, 4);
            }
            case BEAST_DEN -> view(found, "inside", 6, 1, 3, 6, 0, 9);
            case BROKEN_WAGON -> view(found, "side", -7, 3, 5, 6, 2, 5);
            case DROWNED_READING_ROOM -> view(found, "inside", 6, ground + 2, 2, 6, ground, 9);
            case BINDER_CAMP -> view(found, "inside", 6, 2, 12, 6, 2, 0);
        }
    }

    /** Takes a picture from one spot towards another, both in the coordinates of the piece, or only goes there if it has no name. */
    private void view(Found found, String name, int x, int y, int z, int toX, int toY, int toZ) {
        Vec3 from = Vec3.atCenterOf(found.piece.world(x, y, z));
        Vec3 way = Vec3.atCenterOf(found.piece.world(toX, toY, toZ)).subtract(from);
        double yaw = Math.toDegrees(Math.atan2(-way.x, way.z));
        double pitch = Math.toDegrees(-Math.atan2(way.y, way.horizontalDistance()));
        world.getServer().runCommand(String.format(Locale.ROOT, "execute in %s run tp @p %.2f %.2f %.2f %.1f %.1f",
                found.dimension(), from.x, from.y - 1.62, from.z, yaw, pitch));
        context.waitTicks(10);
        world.getConnection().waitForChunksRender();
        context.waitTicks(20);
        if (!name.isEmpty()) {
            context.takeScreenshot(TestScreenshotOptions.of(found.name() + "_" + name).withSize(960, 600).disableCounterPrefix()
                    .withDestinationDir(Path.of(System.getProperty("spellbeasts.pictures"), "places")));
        }
    }

    /** What the generator sets on a creature or a barrel too late is lost, and that shows nowhere else. */
    private void check(Found found, String when) {
        String wrong = world.getServer().computeOnServer(server -> {
            ServerLevel level = found.level(server);
            BoundingBox box = found.piece.getBoundingBox();
            if (!level.getBlockState(new BlockPos(box.minX(), box.minY() - 1, box.minZ())).isSolid() && found.kind != Kind.DROWNED_READING_ROOM) {
                return "it stands over a hole";
            }
            long stores = BlockPos.betweenClosedStream(box).filter(pos -> level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity container
                    && container.getLootTable() != null).count();
            AABB around = AABB.of(box).inflate(24);
            long owners = level.getEntitiesOfClass(BeastEntity.class, around, beast -> beast.isPersistenceRequired() && beast.hasHome()).size();
            long binders = level.getEntitiesOfClass(Binder.class, around, binder -> binder.isPersistenceRequired() && binder.hasHome()).size();
            boolean isInhabited = switch (found.kind) {
                case BEAST_DEN -> owners >= 1;
                case BROKEN_WAGON -> binders >= 1;
                case BINDER_CAMP -> binders >= 2;
                default -> true;
            };
            return stores == 1 && isInhabited ? null : stores + " stores, " + owners + " beasts at home, " + binders + " Binders";
        });
        // A ravine that was cut later can leave a place out, which is meant to be so. It is logged, and more than one is a mistake.
        if (wrong != null) {
            Spellbeasts.LOGGER.warn("PLACES {} is incomplete {}: {}", found.name(), when, wrong);
            incomplete++;
            if (incomplete > 2) {
                throw new AssertionError(found.name() + " " + when + ": " + wrong);
            }
        }
    }

    /** Places that weren't complete, once in the new world and once after the restart. */
    private int incomplete;
}