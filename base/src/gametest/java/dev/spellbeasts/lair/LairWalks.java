package dev.spellbeasts.lair;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.lair.DesertHalls.Look;
import dev.spellbeasts.test.Gallery;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Walks through the drafts, each in a normal world that has made its lair by itself, from where one first sees it to the chest:
 * {@code -Pbeast=lair_walks:burrow}. The frames end up in {@code build/pictures/walk_<name>}.
 */
public final class LairWalks implements FabricClientGameTest {
    /**
     * @param look a hall to put in the place of the one that is there, or null
     * @param way  the eyes of whoever walks, in the coordinates of the piece
     * @param end  what they look at last
     * @param cut  where the rock ends in the picture of the lair cut open: from which z on, up to which x
     */
    private record Walk(String name, BeastGroup group, String biome, Class<? extends LairPiece> piece, @Nullable Look look, double[][] way, double[] end, int[]... cut) {
    }

    private static final double[][] DESERT = {{-14, 6, -46}, {-3, 3, -20}, {6, 1.6, -2}, {12, 1.6, 8}, {19, 1.6, 15}, {20, 0.6, 19}, {20, -4.4, 24}, {20, -11.2, 31}, {21, -11.4, 33.5},
            {25, -11.4, 34}, {26, -11.4, 37.5}, {25, -11.4, 43}, {20, -11.4, 53}};
    private static final double STEP = 0.5;
    private static final int TURN = 72;

    private static List<Walk> walks() {
        List<Walk> walks = new ArrayList<>();
        for (Look look : Look.values()) {
            walks.add(new Walk("hall_" + look.name().toLowerCase(Locale.ROOT), BeastGroup.DESERT, "desert", DesertLair.Piece.class, look, DESERT, new double[] {20, -11, 66}, new int[] {-99, 20}, new int[] {36, 26}));
        }
        walks.add(new Walk("burrow", BeastGroup.CAVES, "", BurrowLair.Piece.class, null, new double[][] {{24, 2.6, 2}, {22, 1.8, 10}, {22, 1.6, 18}, {22, 1.6, 26}, {15.3, -0.4, 32},
                {15.3, -2.4, 37}, {20, -4.4, 43}, {22, -4.4, 53}}, new double[] {22, -5.5, 70}, new int[] {-99, 22}, new int[] {27, 16}, new int[] {42, 22}));
        walks.add(new Walk("library", BeastGroup.CAVES, "", LibraryLair.Piece.class, null, new double[][] {{23, 2.6, 2}, {20, 1.8, 10}, {20, 1.6, 25}, {20, -6.2, 33}, {21, -6.4, 35.5},
                {26, -6.4, 36}, {27, -6.4, 40}, {26, -6.4, 45}, {20, -6.4, 54}}, new double[] {20, -5, 69}, new int[] {-99, 20}, new int[] {34, 27}, new int[] {42, 20}));
        // Heights above 20 count from the surface: the sea is not equally deep everywhere.
        walks.add(new Walk("sunken", BeastGroup.WATER, "deep_ocean", SunkenLair.Piece.class, null, new double[][] {{0, 103, -26}, {12, 102, -8}, {20, 99, 4}, {27, 17, 16}, {27, 12, 25}, {27, 4, 27},
                {27, -4, 26}, {27, -6, 23}}, new double[] {27, -7, 47}, new int[] {-99, 27}));
        return walks;
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Gallery.isAskedFor("lair_walks")) {
            return;
        }
        String[] asked = System.getProperty("spellbeasts.beast", "").split(":");
        for (Walk walk : walks()) {
            if (asked.length < 2 || walk.name.matches(".*(" + asked[1] + ").*")) {
                try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> settings.setSeed("lairs")).create()) {
                    record(context, world, walk);
                }
            }
        }
    }

    private static void record(ClientGameTestContext context, TestSingleplayerContext world, Walk walk) {
        for (String command : List.of("gamerule send_command_feedback false", "gamerule advance_time false", "gamerule spawn_mobs false", "gamerule show_advancement_messages false",
                "gamemode spectator @a", "time set 4000", "weather clear 100000")) {
            world.getServer().runCommand(command);
        }
        context.runOnClient(client -> {
            client.gui.hud.toggle();
            client.options.renderDistance().set(6);
            client.options.vignette().set(false);
            client.options.gamma().set(1.0);
            client.options.broadcastOptions();
        });
        StructureStart start = world.getServer().computeOnServer(server -> {
            StructureStart found = null;
            for (int i = 0; found == null && i < 9; i++) {
                found = LairPictures.find(server, walk.group, walk.biome, new BlockPos((i % 3) * 3500, 0, i / 3 * 3500),
                        any -> walk.piece.isInstance(any.getPieces().getFirst()) && isAlone(server.overworld(), any, walk));
            }
            return found;
        });
        if (start == null) {
            throw new AssertionError("No " + walk.name);
        }
        LairPiece piece = (LairPiece) start.getPieces().getFirst();
        List<Vec3> eyes = world.getServer().computeOnServer(server -> {
            ServerLevel level = server.overworld();
            piece.getBoundingBox().inflatedBy(48).intersectingChunks().forEach(chunk -> level.getChunk(chunk.x(), chunk.z()));
            if (walk.look != null) {
                DesertHalls hall = DesertHalls.in(piece, walk.look);
                BlockPos at = piece.entrance();
                hall.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), BoundingBox.infinite(), ChunkPos.containing(at), at);
            }
            // No beast, no guards: only the building.
            level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, net.minecraft.world.phys.AABB.of(piece.getBoundingBox().inflatedBy(20))).forEach(net.minecraft.world.entity.Entity::discard);
            return eyes(level, piece, walk);
        });
        if (!System.getProperty("spellbeasts.beast", "").endsWith(":cut")) {
            film(context, world, walk, piece, eyes);
        }
        cut(context, world, walk, piece);
    }

    /** From the side, with everything taken away that is in front of its middle. */
    private static void cut(ClientGameTestContext context, TestSingleplayerContext world, Walk walk, LairPiece piece) {
        world.getServer().runCommand("tick freeze");
        world.getServer().runCommand("effect give @a night_vision infinite 0 true");
        int last = 78;
        int side = walk.cut[walk.cut.length - 1][1];
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            for (int z = -30; z <= last + 30; z++) {
                int keep = 0;
                for (int[] from : walk.cut) {
                    keep = z >= from[0] ? from[1] : keep;
                }
                for (int x = keep + 1; x <= side + 74; x++) {
                    for (int y = -34; y <= 50; y++) {
                        BlockPos pos = piece.inWorld(new BlockPos(x, y, z));
                        // The skeleton stays whole.
                        if (walk.look == null || y < 0 || !piece.getBoundingBox().isInside(pos) || level.getBlockState(pos).is(net.minecraft.tags.BlockTags.SAND)) {
                            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
                        }
                    }
                }
            }
        });
        context.runOnClient(client -> client.options.fov().set(55));
        Vec3 eye = at(piece, new double[] {side + 66, 14, 36});
        Vec3 way = at(piece, new double[] {side, walk.group == BeastGroup.WATER ? 6 : -1, 36}).subtract(eye);
        world.getServer().runCommand(String.format(Locale.ROOT, "tp @p %.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z,
                Math.toDegrees(Math.atan2(-way.x, way.z)), Math.toDegrees(-Math.atan2(way.y, way.horizontalDistance()))));
        context.waitTicks(20);
        world.getConnection().waitForChunksRender(true, 20 * 90);
        context.waitTicks(20);
        Path shot = context.takeScreenshot(TestScreenshotOptions.of("cut").withSize(1920, 1080));
        try {
            Files.createDirectories(Path.of(System.getProperty("spellbeasts.pictures")));
            Files.move(shot, Path.of(System.getProperty("spellbeasts.pictures")).resolve("cut_" + walk.name + ".png"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void film(ClientGameTestContext context, TestSingleplayerContext world, Walk walk, LairPiece piece, List<Vec3> eyes) {
        world.getServer().runCommand("kill @e[type=item]");
        Vec3 end = at(piece, walk.end);
        int frames = eyes.size() + TURN;
        Path folder = Path.of(System.getProperty("spellbeasts.pictures")).resolve("walk_" + walk.name);
        double yaw = 0;
        double pitch = 0;
        for (int i = 0; i < frames; i++) {
            Vec3 eye = eyes.get(Math.min(i, eyes.size() - 1));
            Vec3 to = i + 14 < eyes.size() ? eyes.get(i + 14) : end;
            Vec3 way = to.subtract(eye);
            double wantedYaw = Math.toDegrees(Math.atan2(-way.x, way.z));
            double wantedPitch = Math.clamp(Math.toDegrees(-Math.atan2(way.y, way.horizontalDistance())), -40, 50);
            if (i == 0) {
                yaw = wantedYaw;
                pitch = wantedPitch;
            } else if (i < eyes.size()) {
                yaw += Mth.wrapDegrees(wantedYaw - yaw) * 0.16;
                pitch += (wantedPitch - pitch) * 0.16;
            } else {
                // Once round the room, and back to what matters.
                double part = (i - eyes.size() + 1) / (double) TURN;
                double turned = 360 * part * part * (3 - 2 * part);
                yaw += (Mth.wrapDegrees(wantedYaw + turned - yaw)) * 0.5;
                pitch += ((part > 0.85 ? wantedPitch : -8) - pitch) * 0.1;
            }
            if (i % 24 == 0) {
                // The server has to come along, or it wouldn't send the land.
                world.getServer().runCommand(String.format(Locale.ROOT, "tp @p %.2f %.2f %.2f", eye.x, eye.y - 1.62, eye.z));
                context.waitTicks(3);
            }
            float turnTo = (float) yaw;
            float tilt = (float) pitch;
            context.runOnClient(client -> client.player.snapTo(eye.x, eye.y - 1.62, eye.z, turnTo, tilt));
            context.waitTicks(1);
            if (i % 24 == 0) {
                world.getConnection().waitForChunksRender(true, 20 * 90);
            }
            context.runOnClient(client -> client.player.snapTo(eye.x, eye.y - 1.62, eye.z, turnTo, tilt));
            Path shot = context.takeScreenshot(TestScreenshotOptions.of("walk").withSize(1280, 800));
            try {
                Files.createDirectories(folder);
                Files.move(shot, folder.resolve("%04d.png".formatted(i)), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    /** Far enough from other land that one sees what it looks like in its own. */
    private static boolean isAlone(ServerLevel level, StructureStart start, Walk walk) {
        LairPiece piece = (LairPiece) start.getPieces().getFirst();
        return walk.group != BeastGroup.DESERT || BlockPos.betweenClosedStream(-1, 0, -3, 2, 0, 3).map(way -> piece.inWorld(new BlockPos(way.getX() * 20, 0, way.getZ() * 20)))
                .allMatch(pos -> level.getUncachedBiome(pos.getX(), pos.getY(), pos.getZ()).is(net.minecraft.world.level.biome.Biomes.DESERT));
    }

    private static Vec3 at(LairPiece piece, double[] place) {
        // Between blocks as well.
        Vec3 corner = Vec3.atCenterOf(piece.inWorld(BlockPos.ZERO));
        Vec3 right = Vec3.atCenterOf(piece.inWorld(new BlockPos(1, 0, 0))).subtract(corner);
        Vec3 ahead = Vec3.atCenterOf(piece.inWorld(new BlockPos(0, 0, 1))).subtract(corner);
        return corner.add(right.scale(place[0])).add(ahead.scale(place[2])).add(0, place[1] - 0.5, 0);
    }

    /** One place for each frame, all equally far apart, and never in the ground outside. */
    private static List<Vec3> eyes(ServerLevel level, LairPiece piece, Walk walk) {
        List<Vec3> fine = new ArrayList<>();
        int zero = piece.inWorld(BlockPos.ZERO).getY();
        double[][] way = walk.way;
        int feet = 0;
        for (int i = 0; i + 1 < way.length; i++) {
            for (int part = 0; part < 100; part++) {
                double[] place = new double[3];
                for (int k = 0; k < 3; k++) {
                    double[] values = new double[4];
                    for (int j = 0; j < 4; j++) {
                        double value = way[Math.clamp(i + j - 1, 0, way.length - 1)][k];
                        values[j] = k == 1 && value > 90 ? value - 100 + level.getSeaLevel() - zero : value;
                    }
                    place[k] = Mth.catmullrom(part / 100F, (float) values[0], (float) values[1], (float) values[2], (float) values[3]);
                }
                Vec3 eye = at(piece, place);
                if (walk.group == BeastGroup.DESERT && place[2] < 14) {
                    if (fine.isEmpty()) {
                        feet = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(eye.x), Mth.floor(eye.z));
                    }
                    // On foot, so under the bones and not over them.
                    BlockPos at = BlockPos.containing(eye.x, feet + 1, eye.z);
                    while (level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty() && at.getY() > feet - 6) {
                        at = at.below();
                    }
                    feet = at.getY();
                    eye = new Vec3(eye.x, feet + 1.7, eye.z);
                }
                fine.add(eye);
            }
        }
        List<Vec3> even = new ArrayList<>();
        double gone = STEP;
        for (int i = 1; i < fine.size(); i++) {
            gone += fine.get(i).distanceTo(fine.get(i - 1));
            if (gone >= STEP) {
                even.add(fine.get(i));
                gone -= STEP;
            }
        }
        List<Vec3> smooth = new ArrayList<>();
        for (int i = 0; i < even.size(); i++) {
            double y = 0;
            int count = 0;
            for (int j = Math.max(0, i - 4); j <= Math.min(even.size() - 1, i + 4); j++) {
                y += even.get(j).y;
                count++;
            }
            // Never in the step of a dune.
            smooth.add(new Vec3(even.get(i).x, walk.group == BeastGroup.DESERT ? Math.max(y / count, even.get(i).y - 0.3) : y / count, even.get(i).z));
        }
        return smooth;
    }
}
