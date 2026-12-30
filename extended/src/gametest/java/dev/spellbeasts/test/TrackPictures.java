package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.ExtendedPoses;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import dev.spellbeasts.beast.stormheron.StormheronModule;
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
    private static final int MIDNIGHT = 18000;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;
    private BeastEntity beast;

    @Override
    public void runTest(ClientGameTestContext testContext) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("tracks")) {
            return;
        }
        context = testContext;
        sheet = new Sheet(context, "tracks", 960, 540);
        try (TestSingleplayerContext created = context.worldBuilder().create()) {
            world = created;
            command("gamerule minecraft:spawn_mobs false");
            command("gamerule minecraft:advance_time false");
            command("gamemode creative @p");
            world.getConnection().waitForChunksRender();
            command("tp @p 0.5 -60 0.5 0 0");
            ground("grass", EmberwolfModule.TYPE);
            command("fill -20 -61 -5 20 -61 45 minecraft:podzol");
            cover(Blocks.FERN.defaultBlockState(), 0.2F);
            ground("forest floor", RazorbackModule.TYPE);
            cover(Blocks.SNOW.defaultBlockState(), 1);
            ground("snow", StormheronModule.TYPE);
            cover(Blocks.AIR.defaultBlockState(), 1);
            command("fill -20 -61 -5 20 -61 45 minecraft:sand");
            ground("sand", AnvilbackModule.TYPE);
            // One block up every four.
            for (int step = 0; step < 6; step++) {
                command(String.format(Locale.ROOT, "fill -20 %d %d 20 %d 45 minecraft:grass_block", -60 + step, 8 + 4 * step, -60 + step));
            }
            lay(EmberwolfModule.TYPE);
            shoot("slope, midnight", MIDNIGHT, 0, 0);
            context.runOnClient(client -> client.options.particles().set(ParticleStatus.MINIMAL));
            shoot("slope, fewest particles", MIDNIGHT, 0, 0);
            context.runOnClient(client -> client.options.particles().set(ParticleStatus.ALL));
        }
        sheet.save();
    }

    private void ground(String label, BeastType<?> type) {
        lay(type);
        shoot(label + ", noon", NOON, 0, 12);
        shoot(label + ", midnight", MIDNIGHT, 0, 12);
    }

    /** Puts a beast 50 blocks away, instead of the last one, and lays its tracks over the ground as it is now. */
    private void lay(BeastType<?> type) {
        world.getServer().runOnServer(server -> {
            if (beast != null) {
                beast.discard();
            }
            beast = type.entity().create(server.overworld(), EntitySpawnReason.COMMAND);
            beast.snapTo(0.5, STAND.getY(), 50.5, 180, 0);
            beast.setNoAi(true);
            beast.setPersistenceRequired();
            server.overworld().addFreshEntity(beast);
            ExtendedPoses.tracks(beast, server.getPlayerList().getPlayers().getFirst());
        });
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
