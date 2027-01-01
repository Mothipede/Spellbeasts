package dev.spellbeasts.gate;

import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.shapeshifter.Lands;
import dev.spellbeasts.test.Gallery;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Films somebody in the Rune Wilds who uses a tablet and follows the red runes to the temple, with {@code -Pbeast=temple_trail}. It
 * takes single pictures, ten for each second, in {@code extended/build/run/clientGameTest/screenshots}.
 */
public final class TempleTrailFilm implements FabricClientGameTest {
    private static final double PACE = 0.216;
    /** How far from the foot of the temple the walk begins and ends, in blocks. */
    private static final int BEGINS = 62;
    private static final int ENDS = 30;
    /** In ticks before the first step. */
    private static final int USES_IT_AT = 30;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Gallery.isAskedFor("temple_trail")) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> settings.setSeed("paper")).create()) {
            for (String command : List.of("gamerule send_command_feedback false", "gamerule spawn_mobs false", "gamemode creative @a", "execute in spellbeasts:bookwild run tp @p 0 90 0")) {
                world.getServer().runCommand(command);
            }
            context.runOnClient(client -> {
                client.options.chatVisibility().set(ChatVisiblity.HIDDEN);
                client.options.renderDistance().set(6);
                client.options.broadcastOptions();
            });
            context.waitFor(client -> client.level != null && client.level.dimension() == BookwildModule.DIMENSION, 20 * 60);
            BlockPos temple = world.getServer().computeOnServer(server -> Objects.requireNonNull(GateModule.nearestAltar(player(server))));
            List<BlockPos> way = world.getServer().computeOnServer(server -> levelWay(player(server).level(), temple));
            Direction ahead = Direction.getApproximateNearest(way.getLast().getX() - way.getFirst().getX(), 0, way.getLast().getZ() - way.getFirst().getZ());
            walk(world, way, ahead, 0);
            context.waitTicks(40);
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> player(server).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Lands.values()[0].piece())));
            int ticks = (int) ((way.size() - 1) / PACE);
            for (int tick = -USES_IT_AT - 10; tick < ticks; tick++) {
                walk(world, way, ahead, Math.max(tick, 0) * PACE);
                if (tick == -USES_IT_AT) {
                    world.getServer().runOnServer(server -> {
                        ServerPlayer player = player(server);
                        player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
                    });
                }
                context.waitTick();
                if (tick % 2 == 0) {
                    context.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, "trail_temple_%03d", (tick + USES_IT_AT + 10) / 2)).withSize(854, 480).disableCounterPrefix());
                }
            }
        }
    }

    /** The one of the four straight ways to the temple with the lowest steps. */
    private static List<BlockPos> levelWay(ServerLevel level, BlockPos temple) {
        List<BlockPos> best = List.of();
        int lowest = Integer.MAX_VALUE;
        for (Direction from : Direction.Plane.HORIZONTAL) {
            List<BlockPos> way = new ArrayList<>();
            int highestStep = 0;
            for (int away = BEGINS; away >= ENDS; away--) {
                BlockPos column = temple.relative(from, away);
                level.getChunk(column);
                BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column);
                highestStep = way.isEmpty() ? 0 : Math.max(highestStep, Math.abs(at.getY() - way.getLast().getY()));
                way.add(at);
            }
            if (highestStep < lowest) {
                lowest = highestStep;
                best = way;
            }
        }
        return Collections.unmodifiableList(best);
    }

    private static void walk(TestSingleplayerContext world, List<BlockPos> way, Direction ahead, double along) {
        int step = Math.min((int) along, way.size() - 1);
        BlockPos at = way.get(step);
        double y = Mth.lerp(along - step, at.getY(), way.get(Math.min(step + 1, way.size() - 1)).getY());
        world.getServer().runCommand(String.format(Locale.ROOT, "execute in spellbeasts:bookwild run tp @p %.3f %.3f %.3f %.1f 18", at.getX() + 0.5 + ahead.getStepX() * (along - step), y,
                at.getZ() + 0.5 + ahead.getStepZ() * (along - step), ahead.toYRot()));
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }
}
