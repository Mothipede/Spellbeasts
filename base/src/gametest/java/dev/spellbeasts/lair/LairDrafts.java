package dev.spellbeasts.lair;

import dev.spellbeasts.lair.DesertHalls.Look;
import dev.spellbeasts.test.Gallery;
import dev.spellbeasts.test.Sheet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/** Designs that nobody has chosen yet, each in a block of land made for it: {@code -Pbeast=lair_drafts}, or {@code lair_drafts:burrow}. */
public final class LairDrafts implements FabricClientGameTest {
    private enum Land { ROCK, CAVE, SEA }

    /** @param views from where to where, in the coordinates of the piece: six numbers each */
    private record Draft(String name, Land land, Function<BlockPos, LairPiece> maker, int[]... views) {
    }

    private static final int DEPTH = 26;

    private static List<Draft> drafts() {
        List<Draft> drafts = new ArrayList<>();
        int[][] halls = {{23, 3, 11, 13, 3, 31}, {17, 3, 9, 17, 4, 31}, {8, 2, 14, 26, 4, 27}, {17, 4, 29, 18, 3, 9}, {17, 2, 19, 6, 6, 22}, {17, 2, 20, 17, 11, 25}};
        for (Look look : Look.values()) {
            drafts.add(new Draft("hall_" + look.name().toLowerCase(Locale.ROOT), Land.ROCK, door -> new DesertHalls(door, Direction.SOUTH, look), halls));
        }
        drafts.add(new Draft("burrow", Land.CAVE, door -> new BurrowLair.Piece(door, Direction.SOUTH), new int[] {22, 4, 5, 22, 3, 23}, new int[] {31, 4, 9, 19, 3, 23},
                new int[] {20, 1, 27, 15, -1, 36}, new int[] {19, -4, 42, 22, -4, 60}, new int[] {12, -4, 46, 32, -3, 62}, new int[] {22, -3, 63, 18, -3, 44},
                new int[] {32, -4, 60, 10, -2, 48}, new int[] {22, -4, 60, 22, -5, 70}, new int[] {22, -4, 50, 24, 5, 58}));
        drafts.add(new Draft("library", Land.CAVE, door -> new LibraryLair.Piece(door, Direction.SOUTH), new int[] {20, 4, 5, 20, 5, 23}, new int[] {29, 4, 10, 17, 5, 23},
                new int[] {20, 2, 23, 20, -5, 36}, new int[] {19, -6, 35, 28, -6, 40}, new int[] {27, -5, 45, 14, -4, 64}, new int[] {20, -5, 44, 20, -3, 68},
                new int[] {10, -6, 48, 32, -2, 62}, new int[] {20, -5, 64, 24, -3, 42}, new int[] {20, -7, 50, 20, 6, 57}, new int[] {20, -6, 60, 20, -5, 70}));
        drafts.add(new Draft("sunken", Land.SEA, door -> new SunkenLair.Piece(door, Direction.SOUTH, DEPTH), new int[] {-8, 38, -14, 27, 22, 27}, new int[] {54, 20, 60, 27, 14, 27},
                new int[] {2, 13, 4, 27, 11, 27}, new int[] {27, 23, 12, 27, 8, 28}, new int[] {27, 6, 27, 28, -10, 30}, new int[] {27, -5, 14, 27, -6, 42},
                new int[] {15, -6, 20, 38, -4, 36}, new int[] {27, -7, 38, 24, -4, 16}, new int[] {27, -6, 33, 27, -7, 47}, new int[] {27, -9, 20, 27, 9, 28}));
        return drafts;
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Gallery.isAskedFor("lair_drafts")) {
            return;
        }
        String[] asked = System.getProperty("spellbeasts.beast", "").split(":");
        String part = asked.length > 1 ? asked[1] : "";
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            for (String command : List.of("gamerule minecraft:send_command_feedback false", "gamerule minecraft:spawn_mobs false", "gamerule minecraft:advance_time false", "time set 5000", "gamemode spectator @a")) {
                world.getServer().runCommand(command);
            }
            context.runOnClient(client -> {
                client.gui.hud.toggle();
                client.options.renderDistance().set(6);
                client.options.vignette().set(false);
                client.options.gamma().set(1.0);
                client.options.broadcastOptions();
            });
            int number = 0;
            for (Draft draft : drafts()) {
                if (draft.name.contains(part)) {
                    show(context, world, draft, new BlockPos(400 * number++, 100, 0));
                }
            }
        }
    }

    private static void show(ClientGameTestContext context, TestSingleplayerContext world, Draft draft, BlockPos door) {
        Sheet sheet = new Sheet(context, "draft_" + draft.name, 1280, 800);
        LairPiece piece = draft.maker.apply(door);
        go(context, world, piece, draft.views[0]);
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            BoundingBox box = piece.getBoundingBox().inflatedBy(draft.land == Land.SEA ? 20 : 3);
            for (BlockPos pos : BlockPos.betweenClosed(box.minX(), door.getY() - 14, box.minZ(), box.maxX(), door.getY() + (draft.land == Land.SEA ? DEPTH - 1 : 18), box.maxZ())) {
                BlockPos from = pos.subtract(door);
                boolean isOpen = switch (draft.land) {
                    case ROCK -> false;
                    case CAVE -> from.getY() >= 0 && from.getZ() < 12 && from.getY() < 9 && Math.abs(from.getX()) < 15;
                    case SEA -> from.getY() >= 0;
                };
                Block block = !isOpen ? draft.land == Land.SEA && from.getY() == -1 ? Blocks.GRAVEL : Blocks.STONE : draft.land == Land.SEA ? Blocks.WATER : Blocks.AIR;
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.getRandom(), BoundingBox.infinite(), ChunkPos.containing(door), door);
        });
        for (int[] view : draft.views) {
            go(context, world, piece, view);
            sheet.shoot(draft.name + " " + view[0] + " " + view[1] + " " + view[2]);
        }
        sheet.save();
    }

    private static void go(ClientGameTestContext context, TestSingleplayerContext world, LairPiece piece, int[] view) {
        Vec3 eye = Vec3.atCenterOf(piece.inWorld(new BlockPos(view[0], view[1], view[2])));
        Vec3 way = Vec3.atCenterOf(piece.inWorld(new BlockPos(view[3], view[4], view[5]))).subtract(eye);
        world.getServer().runCommand(String.format(Locale.ROOT, "tp @p %.2f %.2f %.2f %.1f %.1f", eye.x, eye.y - 1.62, eye.z,
                Math.toDegrees(Math.atan2(-way.x, way.z)), Math.toDegrees(-Math.atan2(way.y, way.horizontalDistance()))));
        context.waitTicks(8);
        world.getConnection().waitForChunksRender(true, 20 * 60);
        context.waitTicks(4);
    }
}
