package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Pictures of the tracks as the player sees them where they begin, on different ground and at different times. Writes
 * {@code build/pictures/tracks.png}. {@code -Pbeast=tracks} takes only these.
 */
public final class TrackPictures implements FabricClientGameTest {
    /** The player's feet on the grass of the flat world. The tracks lead south. */
    private static final BlockPos STAND = new BlockPos(0, -60, 0);
    private static final int NOON = 6000;
    private static final int DUSK = 12500;
    private static final int MIDNIGHT = 18000;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;

    @Override
    public void runTest(ClientGameTestContext testContext) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("tracks")) {
            return;
        }
        context = testContext;
        sheet = new Sheet(context, "tracks", 640, 360);
        try (TestSingleplayerContext created = context.worldBuilder().create()) {
            world = created;
            command("gamerule minecraft:spawn_mobs false");
            command("gamerule minecraft:advance_time false");
            command("gamemode creative @p");
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(server -> {
                BeastEntity beast = EmberwolfModule.TYPE.entity().create(server.overworld(), EntitySpawnReason.COMMAND);
                beast.snapTo(0.5, STAND.getY(), 50.5, 180, 0);
                beast.setNoAi(true);
                beast.setPersistenceRequired();
                server.overworld().addFreshEntity(beast);
                Poses.tracks(beast, server.getPlayerList().getPlayers().getFirst());
            });
            shoot("grass, noon", NOON, 0, 12);
            shoot("grass, dusk", DUSK, 0, 12);
            shoot("grass, midnight", MIDNIGHT, 0, 12);
            shoot("midnight, looking half away", MIDNIGHT, 45, 5);
            cover(Blocks.SHORT_GRASS.defaultBlockState(), 0.35F);
            shoot("tall grass, midnight", MIDNIGHT, 0, 12);
            cover(Blocks.SNOW.defaultBlockState(), 1);
            shoot("snow, noon", NOON, 0, 12);
            shoot("snow, midnight", MIDNIGHT, 0, 12);
            cover(Blocks.AIR.defaultBlockState(), 1);
            command("fill -20 -61 -5 20 -61 45 minecraft:sand");
            shoot("sand, noon", NOON, 0, 12);
            shoot("sand, midnight", MIDNIGHT, 0, 12);
            // One block up every four.
            for (int step = 0; step < 6; step++) {
                command(String.format(Locale.ROOT, "fill -20 %d %d 20 %d 45 minecraft:grass_block", -60 + step, 8 + 4 * step, -60 + step));
            }
            shoot("slope, midnight", MIDNIGHT, 0, 0);
            context.runOnClient(client -> client.options.particles().set(ParticleStatus.MINIMAL));
            shoot("slope, fewest particles", MIDNIGHT, 0, 0);
            context.runOnClient(client -> client.options.particles().set(ParticleStatus.ALL));
        }
        sheet.save();
    }

    /** @param yaw 0 looks along the tracks */
    private void shoot(String label, int time, int yaw, int pitch) {
        command("time set " + time);
        command(String.format(Locale.ROOT, "tp @p 0.5 %d 0.5 %d %d", STAND.getY(), yaw, pitch));
        // Long enough for prints to be renewed a few times.
        context.waitTicks(65);
        sheet.shoot(label);
    }

    /** Lays this over the meadow, on a part of the blocks. */
    private void cover(BlockState state, float share) {
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            RandomSource random = RandomSource.create(1);
            for (BlockPos pos : BlockPos.betweenClosed(STAND.offset(-20, 0, -5), STAND.offset(20, 0, 45))) {
                if (random.nextFloat() < share) {
                    level.setBlockAndUpdate(pos, state);
                }
            }
        });
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }
}
