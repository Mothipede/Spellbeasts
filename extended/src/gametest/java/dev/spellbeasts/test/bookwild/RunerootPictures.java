package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.bookwild.BookwildBlocks;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.bookwild.CaveBlocks;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Runeroots, and one runesilver ore, as the land makes them, from where a player would stand. Only with "-Pbeast=runeroot". */
public class RunerootPictures implements FabricClientGameTest {
    private static final int PICTURES = 4;
    private static final int REACH = 264;

    private record View(Vec3 eye, Vec3 near, float yaw, float pitch) {
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("runeroot")) {
            return;
        }
        context.runOnClient(client -> {
            client.options.renderDistance().set(6);
            client.options.simulationDistance().set(5);
            client.options.vignette().set(false);
            client.gui.hud.toggle();
        });
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(state -> {
            state.setSeed("paper");
            state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        }).create()) {
            world.getServer().runCommand("gamerule send_command_feedback false");
            List<View> views = new ArrayList<>();
            world.getServer().runOnServer(server -> find(server.getLevel(BookwildModule.DIMENSION), views));
            for (int i = 0; i < views.size(); i++) {
                View view = views.get(i);
                BookwildPictures.look(world, view.eye.x, view.eye.y - 1.62, view.eye.z, view.yaw, view.pitch);
                shoot(context, world, "runeroot_" + i);
                // And from near by, from the side, with light, as somebody would mine it.
                BookwildPictures.look(world, view.near.x, view.near.y - 1.62, view.near.z, view.yaw + 28, 8);
                world.getServer().runCommand("setblock %d %d %d minecraft:light[level=13] keep".formatted(BlockPos.containing(view.near).getX(), BlockPos.containing(view.near).getY(), BlockPos.containing(view.near).getZ()));
                shoot(context, world, "runeroot_near_" + i);
            }
        }
    }

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, String name) {
        world.getConnection().waitForClientboundPackets();
        context.waitTicks(20);
        world.getConnection().waitForChunksRender(false, 20 * 30);
        context.waitTicks(10);
        context.takeScreenshot(TestScreenshotOptions.of("bookwild_" + name).disableCounterPrefix().withSize(1280, 720));
    }

    /** Counts what the walls of the caves are made of, and looks for good views of a root and of runesilver. */
    private static void find(ServerLevel level, List<View> views) {
        int walls = 0, roots = 0, ores = 0;
        for (BlockPos at : BlockPos.betweenClosed(-REACH, 5, -REACH, REACH - 1, 42, REACH - 1)) {
            BlockState state = level.getBlockState(at);
            boolean root = state.is(CaveBlocks.RUNEROOT), ore = state.is(BookwildBlocks.RUNESILVER_ORE);
            if (!root && !ore && !state.is(BookwildBlocks.PRESSED_PAPER)) {
                continue;
            }
            Direction open = null;
            for (Direction side : Direction.values()) {
                if (level.getBlockState(at.relative(side)).is(Blocks.CAVE_AIR) && (open == null || side.getAxis().isHorizontal())) {
                    open = side;
                }
            }
            if (open == null) {
                continue;
            }
            walls++;
            roots += root ? 1 : 0;
            ores += ore ? 1 : 0;
            // The last picture is of runesilver.
            boolean wanted = views.size() < PICTURES - 1 ? root : ore;
            if (wanted && open.getAxis().isHorizontal() && views.size() < PICTURES && views.stream().allMatch(view -> view.eye.distanceTo(Vec3.atCenterOf(at)) > 12)) {
                Vec3 root3 = Vec3.atCenterOf(at), eye = root3;
                for (int away = 1; away < 6 && level.getBlockState(at.relative(open, away)).isAir(); away++) {
                    eye = Vec3.atCenterOf(at.relative(open, away));
                }
                if (eye.distanceTo(root3) > 3) {
                    views.add(new View(eye, root3.relative(open, 2.3).relative(open.getClockWise(), 1.1).add(0, 0.4, 0), open.getOpposite().toYRot(), 0));
                }
            }
        }
        int chunks = REACH * REACH * 4 / 256;
        System.out.println("RUNEROOT in " + chunks + " chunks: " + walls + " blocks of wall, " + roots + " of them runeroot, " + ores + " runesilver; views " + views);
    }
}
