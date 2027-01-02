package dev.spellbeasts.gate;

import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.shapeshifter.Lands;
import dev.spellbeasts.test.SoundLog;
import dev.spellbeasts.test.bookwild.BookwildPictures;
import dev.spellbeasts.config.ExtendedConfig;
import dev.spellbeasts.rune.RuneItems;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The portal in three states, its other end, the temple with the altar, and the hole in the arena, gone through as a player would. Only with "-Pbeast=portal", "-Pbeast=portal_fade" (only the opening) or "-Pbeast=altar". */
public final class GatePictures implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        String beast = System.getProperty("spellbeasts.beast", "");
        if (!beast.equals("portal") && !beast.equals("altar") && !beast.equals("rune_key") && !beast.equals("altar_joins") && !beast.equals("portal_fade")) {
            return;
        }
        context.runOnClient(client -> {
            client.options.renderDistance().set(10);
            client.options.simulationDistance().set(5);
            client.options.autoJump().set(true);
            client.gui.hud.toggle();
        });
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(state -> {
            state.setSeed("paper");
            state.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        }).create()) {
            world.getServer().runCommand("gamerule send_command_feedback false");
            if (beast.startsWith("portal")) {
                portal(context, world);
            } else if (beast.equals("rune_key")) {
                runeKey(context, world);
            } else if (beast.equals("altar_joins")) {
                altarJoins(context, world);
            } else {
                world.getServer().runCommand("gamemode spectator @a");
                world.getServer().runCommand("execute in spellbeasts:bookwild run tp @p 0 60 0");
                context.waitFor(client -> client.level != null && client.level.dimension() == BookwildModule.DIMENSION, 20 * 60);
                altar(context, world);
            }
        }
    }

    /** Four key fragments become a key on a rune stone, with a keystone beside it. */
    private static void runeKey(ClientGameTestContext context, TestSingleplayerContext world) {
        BlockPos stone = world.getServer().computeOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            BlockPos pos = player.blockPosition().above(40);
            BlockPos.betweenClosed(pos.offset(-6, -1, -6), pos.offset(6, -1, 6)).forEach(ground -> player.level().setBlockAndUpdate(ground, Blocks.GRASS_BLOCK.defaultBlockState()));
            player.level().setBlockAndUpdate(pos, RuneItems.STONE.defaultBlockState());
            player.level().setBlockAndUpdate(pos.west(), GateModule.KEYSTONE.defaultBlockState());
            return pos;
        });
        look(world, stone, 0.3, 0.45, -1.3);
        context.waitTicks(20);
        SoundLog sounds = new SoundLog(context);
        for (int frame = 0; frame < 70; frame++) {
            sounds.tick(frame * 2);
            if (frame == 3 || frame == 8 || frame == 13 || frame == 18) {
                world.getServer().runOnServer(server -> {
                    ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                    server.overworld().getBlockState(stone).useItemOn(new ItemStack(GateModule.KEY_FRAGMENT), server.overworld(), player, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(stone), Direction.UP, stone, false));
                });
            }
            film(context, "rune_key", frame);
        }
        sounds.save(context, "rune_key_film");
    }

    /** All six tablets go onto an altar, one after the other, and become one. Only the altar, on grass, for its sounds. */
    private static void altarJoins(ClientGameTestContext context, TestSingleplayerContext world) {
        BlockPos altar = world.getServer().computeOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            BlockPos pos = player.blockPosition().above(40);
            BlockPos.betweenClosed(pos.offset(-8, -1, -8), pos.offset(8, -1, 8)).forEach(ground -> player.level().setBlockAndUpdate(ground, Blocks.GRASS_BLOCK.defaultBlockState()));
            player.level().setBlockAndUpdate(pos, GateModule.ALTAR.defaultBlockState());
            return pos;
        });
        look(world, altar, 0.8, 1.3, -2.2);
        context.waitTicks(20);
        SoundLog sounds = new SoundLog(context);
        int begins = 5 + Lands.values().length * 7;
        for (int frame = 0; frame < begins + AltarBlockEntity.END / 2 + 10; frame++) {
            sounds.tick(frame * 2);
            if (frame >= 5 && frame < begins && (frame - 5) % 7 == 0) {
                lay(world, altar, Lands.values()[(frame - 5) / 7]);
            }
            film(context, "altar_joins", frame);
        }
        sounds.save(context, "altar_joins_film");
    }

    private static void portal(ClientGameTestContext context, TestSingleplayerContext world) {
        BlockPos middle = world.getServer().computeOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            ServerLevel level = player.level();
            BlockPos pos = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, player.blockPosition().offset(8, 0, 8));
            BlockPos.betweenClosed(pos.offset(-9, 0, -9), pos.offset(9, 14, 9)).forEach(leaf -> level.setBlockAndUpdate(leaf, Blocks.AIR.defaultBlockState()));
            Gate.build(level, pos);
            BlockPos.betweenClosed(pos.offset(-9, -1, -9), pos.offset(9, -1, 9)).forEach(ground -> level.setBlockAndUpdate(ground, Blocks.GRASS_BLOCK.defaultBlockState()));
            BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1)).forEach(hole -> level.setBlockAndUpdate(hole, Blocks.AIR.defaultBlockState()));
            return pos;
        });
        world.getServer().runCommand("kill @e[type=item]");
        lookAt(world, middle);
        if (System.getProperty("spellbeasts.beast").equals("portal_fade")) {
            turnAll(world, middle);
            context.waitTicks(40);
            fadeIn(context, world, middle);
            return;
        }
        BookwildPictures.shoot(context, world, "portal_1_empty");
        // The key goes in, turns and comes out again.
        BlockPos lock = middle.north(2);
        look(world, lock, 1.2, 1.3, -2);
        context.waitTicks(10);
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        for (int frame = 0; frame < 50; frame++) {
            if (frame == 3 || frame == 17 || frame == 41) {
                boolean isFirst = frame == 3;
                world.getServer().runOnServer(server -> {
                    ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                    player.setItemInHand(InteractionHand.MAIN_HAND, isFirst ? new ItemStack(GateModule.RUNE_KEY) : ItemStack.EMPTY);
                    server.overworld().getBlockState(lock).useItemOn(player.getMainHandItem(), server.overworld(), player, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(lock), Direction.UP, lock, false));
                });
            }
            film(context, "key", frame);
        }
        world.getServer().runCommand("clear @a");
        lookAt(world, middle);
        turnAll(world, middle);
        BookwildPictures.shoot(context, world, "portal_2_keys");
        fadeIn(context, world, middle);
        BookwildPictures.shoot(context, world, "portal_3_open");
        for (int frame = 0; frame < 48; frame++) {
            context.waitTicks(2);
            film(context, "portal", frame);
        }
        look(world, middle, 0.6, 5, -2.6);
        BookwildPictures.shoot(context, world, "portal_3_from_above");
        look(world, middle, 0.8, 0.5, -5);
        BookwildPictures.shoot(context, world, "portal_3_from_the_side");
        // From a room below it, for one look up through the bottom.
        world.getServer().runOnServer(server -> BlockPos.betweenClosed(middle.offset(-3, -5, -3), middle.offset(3, -1, 3)).forEach(pos -> {
            boolean isWall = pos.getX() == middle.getX() - 3 || pos.getX() == middle.getX() + 3 || pos.getZ() == middle.getZ() - 3 || pos.getZ() == middle.getZ() + 3
                || pos.getY() == middle.getY() - 1 && Math.max(Math.abs(pos.getX() - middle.getX()), Math.abs(pos.getZ() - middle.getZ())) == 2;
            server.overworld().setBlockAndUpdate(pos, (isWall || pos.getY() == middle.getY() - 5 ? Blocks.STONE_BRICKS : Blocks.AIR).defaultBlockState());
        }));
        world.getServer().runCommand(String.format(Locale.ROOT, "tp @p %.1f %.1f %.1f 20 -62", middle.getX() + 1.3, middle.getY() - 4.0, middle.getZ() - 1.4));
        BookwildPictures.shoot(context, world, "portal_3_from_below");
        world.getServer().runOnServer(server -> BlockPos.betweenClosed(middle.offset(-3, -5, -3), middle.offset(3, -1, 3)).forEach(pos ->
            server.overworld().setBlockAndUpdate(pos, Blocks.GRASS_BLOCK.defaultBlockState())));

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
        BlockPos front = world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().blockPosition());
        BlockPos altar = world.getServer().computeOnServer(server -> BlockPos.betweenClosedStream(front.offset(-60, 10, -60), front.offset(60, 45, 60))
            .filter(pos -> server.getLevel(BookwildModule.DIMENSION).getBlockEntity(pos) instanceof AltarBlockEntity).map(BlockPos::immutable).findFirst().orElseThrow());
        Direction side = world.getServer().computeOnServer(server -> server.getLevel(BookwildModule.DIMENSION).getBlockState(altar).getValue(AltarBlock.FACING));
        System.out.println("PORTAL altar at " + altar + ", foot of the temple at " + front);
        see(world, altar, side, 40, 4, 72);
        BookwildPictures.shoot(context, world, "altar_1_outside");
        see(world, altar, side, 1, -26, 47);
        BookwildPictures.shoot(context, world, "altar_2_stair");
        BlockPos chest = world.getServer().computeOnServer(server -> BlockPos.betweenClosedStream(front.offset(-25, -4, -25), front.offset(25, 4, 25))
            .filter(pos -> server.getLevel(BookwildModule.DIMENSION).getBlockState(pos).is(Blocks.CHEST)).map(BlockPos::immutable).findFirst().orElseThrow());
        see(world, chest, side, -3, 2, 6);
        BookwildPictures.shoot(context, world, "altar_2_chest");
        see(world, altar, side, -40, 14, -44);
        BookwildPictures.shoot(context, world, "altar_3_behind");
        see(world, altar, side, 7, 5, 9);
        BookwildPictures.shoot(context, world, "altar_4_top");

        climb(context, world, front, altar);
        for (Lands lands : Lands.values()) {
            lay(world, altar, lands);
            if (lands == Lands.BLACK_LAKES) {
                see(world, altar, side, 0.8, 2.1, 2.6);
                BookwildPictures.shoot(context, world, "altar_5_three_tablets");
            }
        }
        see(world, altar, side, 1.5, 2, 5);
        for (int frame = 0; frame <= AltarBlockEntity.END / 2; frame++) {
            context.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, "altar_film_%03d", frame)).withSize(960, 540).disableCounterPrefix());
        }
        context.waitTicks(20);
        BookwildPictures.shoot(context, world, "altar_6_whole");

        // Once more from afar, and then as someone who stands there.
        touch(world, altar);
        see(world, altar, side, 34, 0, 72);
        context.waitTicks(85);
        context.takeScreenshot(TestScreenshotOptions.of("bookwild_altar_7_beam").withSize(1280, 720).disableCounterPrefix());
        context.waitTicks(40);
        see(world, altar, side, 0, 0, 3);
        world.getServer().runCommand("gamemode survival @a");
        touch(world, altar);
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
        BookwildPictures.shoot(context, world, "altar_8_way_back");
        world.getServer().runCommand("gamemode survival @a");
        world.getServer().runCommand("execute in spellbeasts:colosseum run tp @p 0.5 80.5 0.5");
        context.waitFor(client -> client.level != null && client.level.dimension() == BookwildModule.DIMENSION, 20 * 60);
    }

    /** Walks from the foot of the temple straight up to the altar. */
    private static void climb(ClientGameTestContext context, TestSingleplayerContext world, BlockPos front, BlockPos altar) {
        world.getServer().runCommand("gamemode survival @a");
        float yaw = (float) Math.toDegrees(Math.atan2(front.getX() - altar.getX(), altar.getZ() - front.getZ()));
        world.getServer().runCommand(String.format(Locale.ROOT, "execute in spellbeasts:bookwild run tp @p %d %d %d %.1f 0", front.getX(), front.getY() + 1, front.getZ(), yaw));
        context.waitTicks(20);
        for (int i = 0; i < 40; i++) {
            context.getInput().holdKeyFor(options -> options.keyUp, 10);
            if (world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().blockPosition().closerThan(altar, 4))) {
                return;
            }
        }
        throw new AssertionError("The stair from " + front + " doesn't lead to " + altar);
    }

    private static void lay(TestSingleplayerContext world, BlockPos altar, Lands lands) {
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            use(player, new ItemStack(lands.piece()), altar);
        });
    }

    private static void touch(TestSingleplayerContext world, BlockPos altar) {
        world.getServer().runOnServer(server -> use(server.getPlayerList().getPlayers().getFirst(), ItemStack.EMPTY, altar));
    }

    private static void use(ServerPlayer player, ItemStack stack, BlockPos altar) {
        player.level().getBlockState(altar).useItemOn(stack, player.level(), player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(altar), Direction.UP, altar, false));
    }

    private static boolean isWayBackOpen(TestSingleplayerContext world) {
        return world.getServer().computeOnServer(server -> ColosseumWay.isWayBackOpen(server.getLevel(dev.spellbeasts.colosseum.ColosseumModule.DIMENSION)));
    }

    private static void turnAll(TestSingleplayerContext world, BlockPos middle) {
        world.getServer().runOnServer(server -> Direction.Plane.HORIZONTAL.forEach(side -> server.overworld()
            .setBlockAndUpdate(middle.relative(side, 2), server.overworld().getBlockState(middle.relative(side, 2)).setValue(KeystoneBlock.LOCK, KeystoneBlock.Lock.TURNED))));
    }

    /** A bottle falls into the middle, and the sheet fades in. Ten pictures for each second, because each takes two ticks, and a list of the sounds. */
    private static void fadeIn(ClientGameTestContext context, TestSingleplayerContext world, BlockPos middle) {
        look(world, middle, 2, 2.6, -4);
        context.waitTicks(10);
        SoundLog sounds = new SoundLog(context);
        long start = context.computeOnClient(client -> client.level.getGameTime());
        for (int frame = 0; frame < 70; frame++) {
            sounds.tick((int) (context.computeOnClient(client -> client.level.getGameTime()) - start));
            if (frame == 5) {
                world.getServer().runOnServer(server -> {
                    ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                    // Nobody has beaten her in this world.
                    ExtendedConfig.get().portalNeedsDragon = false;
                    var bottle = ((DragonBreathItem) GateModule.SPLASH_DRAGON_BREATH).createPotion(server.overworld(), player, new ItemStack(GateModule.SPLASH_DRAGON_BREATH));
                    Vec3 from = player.getEyePosition().add(0, -0.1, 0), way = Vec3.atBottomCenterOf(middle).subtract(from);
                    bottle.setPos(from);
                    bottle.shoot(way.x, way.y + 0.9, way.z, 0.7F, 0);
                    server.overworld().addFreshEntity(bottle);
                });
            }
            context.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, "portal_fade_%03d", frame)).withSize(960, 540).disableCounterPrefix());
        }
        System.out.println("PORTAL 70 pictures in " + (context.computeOnClient(client -> client.level.getGameTime()) - start) + " ticks");
        sounds.save(context, "portal_fade");
    }

    private static void film(ClientGameTestContext context, String name, int frame) {
        context.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, "%s_film_%03d", name, frame)).withSize(960, 540).disableCounterPrefix());
    }

    private static void lookAt(TestSingleplayerContext world, BlockPos middle) {
        look(world, middle, 3, 3, -5.5);
    }

    /** Looks at the altar as someone who reads it would. @param right, up, back from it */
    private static void see(TestSingleplayerContext world, BlockPos altar, Direction side, double right, double up, double back) {
        Direction across = side.getCounterClockWise();
        look(world, altar, right * across.getStepX() + back * side.getStepX(), up, right * across.getStepZ() + back * side.getStepZ());
    }

    private static void look(TestSingleplayerContext world, BlockPos at, double x, double y, double z) {
        float yaw = (float) Math.toDegrees(Math.atan2(x, -z)), pitch = (float) Math.toDegrees(Math.atan2(y + 1, Math.hypot(x, z)));
        world.getServer().runCommand("gamemode spectator @a");
        world.getServer().runCommand(String.format(Locale.ROOT, "execute as @p at @s run tp @s %.2f %.2f %.2f %.1f %.1f",
            at.getX() + 0.5 + x, at.getY() + y, at.getZ() + 0.5 + z, yaw, pitch));
    }
}
