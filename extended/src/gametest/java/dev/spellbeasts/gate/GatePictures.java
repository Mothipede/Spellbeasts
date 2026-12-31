package dev.spellbeasts.gate;

import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.test.bookwild.BookwildPictures;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The portal in three states, its other end, the altar, and the hole in the arena, gone through as a player would. Only with "-Pbeast=portal" or "-Pbeast=altar". */
public final class GatePictures implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        String beast = System.getProperty("spellbeasts.beast", "");
        if (!beast.equals("portal") && !beast.equals("altar")) {
            return;
        }
        context.runOnClient(client -> {
            client.options.renderDistance().set(10);
            client.options.simulationDistance().set(5);
            client.gui.hud.toggle();
        });
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(state -> {
            state.setSeed("paper");
            state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        }).create()) {
            world.getServer().runCommand("gamerule send_command_feedback false");
            if (beast.equals("portal")) {
                portal(context, world);
            } else {
                world.getServer().runCommand("gamemode spectator @a");
                world.getServer().runCommand("execute in spellbeasts:bookwild run tp @p 0 60 0");
                context.waitFor(client -> client.level != null && client.level.dimension() == BookwildModule.DIMENSION, 20 * 60);
                altar(context, world);
            }
        }
    }

    private static void portal(ClientGameTestContext context, TestSingleplayerContext world) {
        BlockPos middle = world.getServer().computeOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            ServerLevel level = player.level();
            BlockPos pos = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, player.blockPosition().offset(8, 0, 8));
            BlockPos.betweenClosed(pos.offset(-9, 0, -9), pos.offset(9, 14, 9)).forEach(leaf -> level.setBlockAndUpdate(leaf, Blocks.AIR.defaultBlockState()));
            Direction.Plane.HORIZONTAL.forEach(side -> level.setBlockAndUpdate(pos.relative(side), GateModule.KEY_BLOCK.defaultBlockState()));
            return pos;
        });
        lookAt(world, middle);
        BookwildPictures.shoot(context, world, "portal_1_empty");
        world.getServer().runOnServer(server -> Direction.Plane.HORIZONTAL.forEach(side -> server.overworld()
            .setBlockAndUpdate(middle.relative(side), GateModule.KEY_BLOCK.defaultBlockState().setValue(KeyBlock.LOCK, KeyBlock.Lock.TURNED))));
        BookwildPictures.shoot(context, world, "portal_2_keys");
        world.getServer().runOnServer(server -> Gate.breathe(server.overworld(), Vec3.atCenterOf(middle), true));
        context.waitTicks(50);
        BookwildPictures.shoot(context, world, "portal_3_open");

        // Drops in from above, and then waits to be taken along.
        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runCommand("tp @p " + (middle.getX() + 0.5) + " " + (middle.getY() + 1.5) + " " + (middle.getZ() + 0.5));
        context.waitFor(client -> client.level != null && client.level.dimension() == BookwildModule.DIMENSION, 20 * 60);
        context.waitTicks(40);
        BlockPos exit = world.getServer().computeOnServer(server -> GateLinks.of(server).nearest(BookwildModule.DIMENSION,
            server.getPlayerList().getPlayers().getFirst().blockPosition(), 32));
        lookAt(world, exit);
        BookwildPictures.shoot(context, world, "portal_4_other_end");
    }

    private static void altar(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runCommand("execute as @p at @s run spellbeasts altar");
        context.waitTicks(60);
        BlockPos altar = world.getServer().computeOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            System.out.println("PORTAL at " + player.blockPosition() + " in " + player.level().dimension() + ", altar at " + GateModule.nearestAltar(player));
            BlockPos at = player.blockPosition();
            BlockPos seal = BlockPos.betweenClosedStream(at.offset(-24, -6, -24), at.offset(24, 6, 24)).filter(pos -> player.level().getBlockState(pos).is(GateModule.ALTAR_SEAL)
                && List.of(pos.north(), pos.south(), pos.east(), pos.west()).stream().allMatch(side -> player.level().getBlockState(side).is(GateModule.ALTAR_SEAL)))
                .map(BlockPos::immutable).findFirst().orElseThrow();
            System.out.println("PORTAL altar at " + seal + ")");
            return seal;
        });
        look(world, altar, -24, 14, -24);
        BookwildPictures.shoot(context, world, "altar_1_outside");
        look(world, altar, 0, 3, -13);
        BookwildPictures.shoot(context, world, "altar_2_empty");
        world.getServer().runOnServer(server -> {
            ServerLevel wild = server.getLevel(BookwildModule.DIMENSION);
            int[] next = {1};
            BlockPos.betweenClosedStream(altar.offset(-9, 1, -9), altar.offset(9, 1, 9)).filter(pos -> wild.getBlockState(pos).is(GateModule.ALTAR_STAND))
                .map(BlockPos::immutable).toList().forEach(pos -> wild.setBlockAndUpdate(pos, GateModule.ALTAR_STAND.defaultBlockState().setValue(AltarStandBlock.PIECE, next[0]++)));
            ColosseumWay.openAltar(wild, altar.offset(5, 1, 5));
        });
        look(world, altar, 0, 6, -10);
        BookwildPictures.shoot(context, world, "altar_3_open");

        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runCommand("execute as @p at @s run tp @s " + (altar.getX() + 0.5) + " " + (altar.getY() + 1) + " " + (altar.getZ() + 0.5));
        context.waitFor(client -> client.level != null && client.level.dimension() == dev.spellbeasts.colosseum.ColosseumModule.DIMENSION, 20 * 60);
        // The Founder sits down in the middle and shuts the way back. Only his death in a fight opens it.
        world.getServer().runCommand("effect give @a resistance 60 4");
        context.waitTicks(60);
        world.getServer().runCommand("execute in spellbeasts:colosseum run tp @p 0.5 80.5 6.5 180 0");
        context.waitTicks(160);
        world.getServer().runCommand("execute in spellbeasts:colosseum run kill @e[type=spellbeasts:founder]");
        for (int i = 0; !isWayBackOpen(world); i++) {
            if (i == 60) {
                throw new AssertionError("The way back stays shut after the Founder's death");
            }
            context.waitTicks(20);
        }
        world.getServer().runCommand("execute in spellbeasts:colosseum run tp @p 0.5 84 12.5 180 25");
        BookwildPictures.shoot(context, world, "altar_4_way_back");
        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runCommand("execute in spellbeasts:colosseum run tp @p 0.5 80.5 0.5");
        context.waitFor(client -> client.level != null && client.level.dimension() == BookwildModule.DIMENSION, 20 * 60);
    }

    private static boolean isWayBackOpen(TestSingleplayerContext world) {
        return world.getServer().computeOnServer(server -> ColosseumWay.isWayBackOpen(server.getLevel(dev.spellbeasts.colosseum.ColosseumModule.DIMENSION)));
    }

    private static void lookAt(TestSingleplayerContext world, BlockPos middle) {
        look(world, middle, 2.5, 2.2, -4.5);
    }

    private static void look(TestSingleplayerContext world, BlockPos at, double x, double y, double z) {
        float yaw = (float) Math.toDegrees(Math.atan2(x, -z)), pitch = (float) Math.toDegrees(Math.atan2(y + 1, Math.hypot(x, z)));
        world.getServer().runCommand("gamemode spectator @a");
        world.getServer().runCommand(String.format(Locale.ROOT, "execute as @p at @s run tp @s %.2f %.2f %.2f %.1f %.1f",
            at.getX() + 0.5 + x, at.getY() + y, at.getZ() + 0.5 + z, yaw, pitch));
    }
}
