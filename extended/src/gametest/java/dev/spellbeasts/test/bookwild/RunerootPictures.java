package dev.spellbeasts.test.bookwild;

import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.bookwild.CaveBlocks;
import dev.spellbeasts.bookwild.CaveFeature;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Runeroots as the land makes them, from where a player would stand. Only with "-Pbeast=runeroot". */
public class RunerootPictures implements FabricClientGameTest {
    private static final int PICTURES = 3;
    private static final int CELLS = 8;

    private record View(Vec3 eye, float yaw, float pitch, double far) {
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
                // And with a torch, as somebody would mine it.
                world.getServer().runCommand("effect give @p minecraft:night_vision infinite 0 true");
                shoot(context, world, "runeroot_bright_" + i);
                world.getServer().runCommand("effect clear @p");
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

    private static void find(ServerLevel level, List<View> views) {
        CaveFeature.Land land = CaveFeature.Land.of(level);
        int caves = 0, roots = 0;
        for (int x = -CELLS; x < CELLS; x++) {
            for (int z = -CELLS; z < CELLS; z++) {
                CaveFeature.Cave cave = CaveFeature.at(level.getSeed(), land, x * CaveFeature.CELL, z * CaveFeature.CELL);
                caves += cave == null ? 0 : 1;
                if (cave == null || cave.runeroot() == null) {
                    continue;
                }
                roots++;
                if (views.size() < PICTURES) {
                    View best = view(level, cave.runeroot().above(7));
                    if (best != null) {
                        views.add(best);
                    }
                }
            }
        }
        System.out.println("RUNEROOT " + roots + " in " + caves + " caves, views " + views);
    }

    /** From the farthest place on the floor around it that sees its middle. */
    private static View view(ServerLevel level, BlockPos root) {
        View best = null;
        int blocks = 0;
        for (BlockPos at : BlockPos.betweenClosed(root.offset(-12, -8, -12), root.offset(12, 12, 12))) {
            blocks += level.getBlockState(at).is(CaveBlocks.RUNEROOT) ? 1 : 0;
            if (!level.getBlockState(at).isAir() || !level.getBlockState(at.above()).isAir() || !level.getBlockState(at.below()).canOcclude()) {
                continue;
            }
            Vec3 eye = Vec3.atBottomCenterOf(at).add(0, 1.62, 0), way = Vec3.atCenterOf(root).subtract(eye);
            double far = way.length();
            boolean free = far < 11.5;
            for (double t = 0.5; t < far - 3 && free; t += 0.5) {
                free = level.getBlockState(BlockPos.containing(eye.add(way.scale(t / far)))).isAir();
            }
            if (free && (best == null || far > best.far)) {
                best = new View(eye, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.asin(way.y / far)), far);
            }
        }
        System.out.println("RUNEROOT at " + root + " has " + blocks + " blocks");
        return best;
    }
}
