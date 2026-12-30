package dev.spellbeasts.places;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.binder.Binder;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.lair.LairStructure;
import dev.spellbeasts.places.PlaceStructure.Kind;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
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
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Pictures of every look of every small place, in a normal world that has made them by itself. It also counts
 * how often they are there, and looks after a restart whether everything is still in its place. Run it with
 * {@code gradlew runClientGameTest -Pbeast=places}, or for only one kind with {@code -Pbeast=places:hunters_hide}.
 */
public final class PlacePictures implements FabricClientGameTest {
    /** So many squares of the structure set are searched to each side at most. */
    private static final int REACH = 20;
    /** A ravine that is cut later leaves a place out, which is meant to be so. Then the next one of that look has to be there. */
    private static final int TRIES = 3;
    /** How many chunks one sees. No more than this: further out the server leaves away the corners, and the test library would wait for them until it gives up. */
    private static final int VIEW = 6;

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
        if (!only.isEmpty() && !List.of(only.split(",")).contains("places") && !only.startsWith("places:")) {
            return;
        }
        String part = only.startsWith("places:") ? only.substring("places:".length()) : "";
        this.context = context;
        List<Found> all = new ArrayList<>();
        TestWorldSave save;
        try (TestSingleplayerContext normal = context.worldBuilder().setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("places")).create()) {
            world = normal;
            for (String command : List.of("gamerule send_command_feedback false", "gamerule advance_time false", "gamemode spectator @a", "time set 5000", "weather clear 100000")) {
                world.getServer().runCommand(command);
            }
            context.runOnClient(client -> {
                client.gui.hud.toggle();
                // Most of the time goes into making land around twenty places, and with more of it this takes over a quarter of an hour.
                client.options.renderDistance().set(VIEW);
                // Or the server never sends the land further out, and the pictures wait for it in vain.
                client.options.broadcastOptions();
            });
            for (Kind kind : Arrays.stream(Kind.values()).filter(kind -> kind.getSerializedName().startsWith(part)).toList()) {
                if (!kind.isInPlay()) {
                    world.getServer().runOnServer(server -> assertNone(server, kind));
                    continue;
                }
                for (List<Found> nearest : world.getServer().computeOnServer(server -> find(server, kind))) {
                    all.add(shootFirstComplete(nearest));
                }
            }
            save = world.getWorldSave();
        }
        try (TestSingleplayerContext again = save.open()) {
            world = again;
            world.getServer().runOnServer(server -> all.forEach(found -> found.piece.getBoundingBox().inflatedBy(16).intersectingChunks()
                    .forEach(chunk -> found.level(server).setChunkForced(chunk.x(), chunk.z(), true))));
            context.waitTicks(100);
            for (Found found : all) {
                String wrong = wrong(found);
                if (wrong != null) {
                    throw new AssertionError(found.name() + " after a restart: " + wrong);
                }
            }
            Spellbeasts.LOGGER.info("PLACES all {} are complete after a restart", all.size());
        }
    }

    /** A place that is kept for the add-on must not be in a world of the base mod. */
    private static void assertNone(MinecraftServer server, Kind kind) {
        ServerLevel level = new Found(kind, null).level(server);
        var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                .getOrThrow(ResourceKey.create(Registries.STRUCTURE, Spellbeasts.id(kind.getSerializedName())));
        var found = level.findNearestMapStructure(HolderSet.direct(structure), BlockPos.ZERO, REACH, false);
        if (found != null) {
            throw new AssertionError("The base mod has a " + kind.getSerializedName() + " at " + found);
        }
        Spellbeasts.LOGGER.info("PLACES {}: none, as it should be without the add-on", kind.getSerializedName());
    }

    /** Asks the lairs that the world has really made, not where they should be. */
    private static void assertNoLair(ServerLevel level, Kind kind, BoundingBox box) {
        StructureStart lair = lairAt(level, box);
        if (lair != null) {
            throw new AssertionError("A " + kind.getSerializedName() + " at " + box + " stands in the lair at " + lair.getBoundingBox());
        }
    }

    private static @Nullable StructureStart lairAt(ServerLevel level, BoundingBox box) {
        long seed = level.getChunkSource().getGeneratorState().getLevelSeed();
        BlockPos middle = box.getCenter();
        for (var set : level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET)) {
            if (!(set.structures().getFirst().structure().value() instanceof LairStructure lair) || !(set.placement() instanceof RandomSpreadStructurePlacement spread)) {
                continue;
            }
            int step = spread.spacing();
            for (int x = Math.floorDiv((middle.getX() >> 4) - 9, step); x <= Math.floorDiv((middle.getX() >> 4) + 9, step); x++) {
                for (int z = Math.floorDiv((middle.getZ() >> 4) - 9, step); z <= Math.floorDiv((middle.getZ() >> 4) + 9, step); z++) {
                    ChunkPos chunk = spread.getPotentialStructureChunk(seed, x * step, z * step);
                    StructureStart start = level.getChunk(chunk.x(), chunk.z(), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(lair);
                    if (start != null && start.getPieces().stream().anyMatch(piece -> piece.getBoundingBox().intersects(box))) {
                        return start;
                    }
                }
            }
        }
        return null;
    }

    /** The nearest few of each look. */
    private static List<List<Found>> find(MinecraftServer server, Kind kind) {
        ServerLevel level = new Found(kind, null).level(server);
        var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getValue(Spellbeasts.id(kind.getSerializedName()));
        var set = level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).stream()
                .filter(candidate -> candidate.structures().stream().anyMatch(entry -> entry.structure().value() == structure)).findFirst().orElseThrow();
        RandomSpreadStructurePlacement spread = (RandomSpreadStructurePlacement) set.placement();
        long seed = level.getChunkSource().getGeneratorState().getLevelSeed();
        Map<Integer, List<Found>> looks = new TreeMap<>();
        int count = 0;
        int ring = 0;
        for (; ring <= REACH && (looks.size() < PlacePiece.LOOKS || looks.values().stream().anyMatch(found -> found.size() < TRIES)); ring++) {
            for (int x = -ring; x <= ring; x++) {
                for (int z = -ring; z <= ring; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) == ring) {
                        ChunkPos chunk = spread.getPotentialStructureChunk(seed, x * spread.spacing(), z * spread.spacing());
                        StructureStart start = level.getChunk(chunk.x(), chunk.z(), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(structure);
                        if (start != null) {
                            count++;
                            PlacePiece piece = (PlacePiece) start.getPieces().getFirst();
                            assertNoLair(level, kind, piece.getBoundingBox());
                            looks.computeIfAbsent(piece.look, look -> new ArrayList<>()).add(new Found(kind, piece));
                        }
                    }
                }
            }
        }
        int squares = (2 * ring - 1) * (2 * ring - 1);
        double side = spread.spacing() * 16 * Math.sqrt((double) squares / Math.max(1, count));
        Spellbeasts.LOGGER.info("PLACES {}: {} in {} squares, one in every {} x {} blocks", kind.getSerializedName(), count, squares, Math.round(side), Math.round(side));
        if (looks.size() < PlacePiece.LOOKS) {
            throw new AssertionError("Of " + kind.getSerializedName() + " the world only has the looks " + looks.keySet());
        }
        return looks.values().stream().map(found -> found.stream().limit(TRIES).toList()).toList();
    }

    private Found shootFirstComplete(List<Found> nearest) {
        for (Found found : nearest) {
            // From above, so that its chunk is made.
            view(found, "", 6, 30, 6, 6, 0, 7);
            String wrong = wrong(found);
            Spellbeasts.LOGGER.info("PLACES {} at {}: {}", found.name(), found.piece.getBoundingBox(), wrong == null ? "complete" : wrong);
            if (wrong == null) {
                shoot(found);
                return found;
            }
        }
        throw new AssertionError("None of these was built: " + nearest);
    }

    private void shoot(Found found) {
        int ground = found.kind.isInLake() ? ReadingRoomPiece.DEPTH : 0;
        if (found.kind != Kind.HUNTERS_HIDE) {
            view(found, "air", -9, ground + 13, -9, 6, ground + 2, 6);
        }
        // At the height of somebody who walks up to it, whether that is over a hill or through a dip.
        int path = world.getServer().computeOnServer(server -> {
            BlockPos column = found.piece.world(0, 0, -9);
            return found.level(server).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()) - column.getY();
        });
        view(found, "path", 0, path + 1, -9, 6, ground + 3, 6);
        switch (found.kind) {
            case HUNTERS_HIDE -> {
                int floor = found.piece.getBoundingBox().getYSpan() / 2;
                view(found, "inside", 6, new int[] {9, 6, 8, 7}[found.piece.look], 3, 7, 0, 12);
                view(found, "run", 12, 2, 14, 6, floor - 2, 4);
            }
            case BEAST_DEN -> view(found, "inside", 6, 1, 3, 6, 0, 9);
            case BROKEN_WAGON -> view(found, "side", -7, 3, 5, 6, 2, 5);
            case DROWNED_READING_ROOM, SUNKEN_READING_ROOM -> view(found, "inside", 6, ground + 2, 2, 6, ground, 9);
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
        // Up to 60 seconds, because each place is far from the last, and all the land there is new.
        world.getConnection().waitForChunksRender(true, 20 * 60);
        context.waitTicks(name.isEmpty() ? 2 : 10);
        if (!name.isEmpty()) {
            context.takeScreenshot(TestScreenshotOptions.of(found.name() + "_" + name).withSize(960, 600).disableCounterPrefix()
                    .withDestinationDir(Path.of(System.getProperty("spellbeasts.pictures"), "places")));
        }
    }

    /** What isn't as it should be, or null. What the generator sets on a creature or a barrel too late is lost, and that shows nowhere else. */
    private String wrong(Found found) {
        return world.getServer().computeOnServer(server -> {
            ServerLevel level = found.level(server);
            BoundingBox box = found.piece.getBoundingBox();
            long stores = BlockPos.betweenClosedStream(box).filter(pos -> level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity container
                    && container.getLootTable() != null).count();
            AABB around = AABB.of(box).inflate(24);
            int owners = level.getEntitiesOfClass(BeastEntity.class, around, beast -> beast.isPersistenceRequired() && beast.hasHome()).size();
            int binders = level.getEntitiesOfClass(Binder.class, around, binder -> binder.isPersistenceRequired() && binder.hasHome()).size();
            boolean isInhabited = switch (found.kind) {
                case BEAST_DEN -> owners >= 1;
                case BROKEN_WAGON -> binders >= 1;
                default -> true;
            };
            return stores == 1 && isInhabited ? null : stores + " stores, " + owners + " beasts at home, " + binders + " Binders";
        });
    }
}
