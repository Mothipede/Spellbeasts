package dev.spellbeasts.map;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.test.Sheet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The enchanting table that makes maps, and the trail of one of them in a normal world, from the first step until the map has
 * lost its magic. {@code gradlew runClientGameTest -Pbeast=maps} writes {@code build/pictures/maps.png}.
 */
public final class MapPictures implements FabricClientGameTest {
    /** The size of the table's screen. */
    private static final int SCREEN_WIDTH = 176;
    private static final int SCREEN_HEIGHT = 166;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;
    /** The way that the map leads. */
    private @Nullable Vec3 start;
    private Vec3 end;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("maps")) {
            return;
        }
        this.context = context;
        sheet = new Sheet(context, "maps", 960, 540);
        try (TestSingleplayerContext normal = context.worldBuilder().setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("maps")).create()) {
            world = normal;
            for (String command : List.of("gamerule send_command_feedback false", "gamerule advance_time false", "gamerule spawn_mobs false",
                    "gamemode survival @a", "time set 5000", "weather clear 100000", "effect give @a minecraft:resistance infinite 255 true")) {
                world.getServer().runCommand(command);
            }
            context.runOnClient(client -> {
                // Messages belong to the part of the screen that other pictures hide.
                if (client.gui.hud.isHidden()) {
                    client.gui.hud.toggle();
                }
                // No more, see PlacePictures.
                client.options.renderDistance().set(6);
                client.options.broadcastOptions();
            });
            world.getConnection().waitForChunksRender();
            table();
            trail(BeastGroup.SNOW, List.of(0, 30, 60, 85));
            // A real lair, and one that is rare and far away.
            trail(BeastGroup.DESERT, List.of(0, 97));
        }
        sheet.save();
    }

    private void table() {
        world.getServer().runOnServer(server -> {
            ServerPlayer player = player(server);
            BlockPos table = player.blockPosition().above(3);
            // The player starts somewhere in a wood, and leaves between the table and a bookshelf would take its effect.
            BlockPos.betweenClosed(table.offset(-2, 0, -2), table.offset(2, 1, 2)).forEach(pos -> player.level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
            player.level().setBlockAndUpdate(table, Blocks.ENCHANTING_TABLE.defaultBlockState());
            // Not all bookshelves yet.
            for (BlockPos offset : EnchantingTableBlock.BOOKSHELF_OFFSETS.subList(0, 14)) {
                player.level().setBlockAndUpdate(table.offset(offset), Blocks.BOOKSHELF.defaultBlockState());
            }
            player.openMenu(player.level().getBlockState(table).getMenuProvider(player.level(), table));
        });
        mouse(-20, -20);
        sheet.shoot("table, empty");
        over(MapTableMenu.PLACE);
        sheet.shoot("table, pointing at an empty slot");
        // Every map of this size has caves below it, and lairs in them.
        put(Map.of(MapTableMenu.PLACE, new ItemStack(BeastGroup.CAVES.mapItem(), 5), MapTableMenu.LAPIS, new ItemStack(Items.LAPIS_LAZULI, 2)));
        mouse(-20, -20);
        sheet.shoot("table, something is missing");
        put(Map.of(MapTableMenu.MAP, new ItemStack(Items.MAP), MapTableMenu.LAPIS, new ItemStack(Items.LAPIS_LAZULI, 9)));
        untilReady();
        over(MapTableMenu.RESULT);
        sheet.shoot("table, ready");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
        sheet.shoot("table, the map in hand");
        boolean isMade = world.getServer().computeOnServer(server ->
                LairMapItem.groupOf(player(server).containerMenu.getCarried()) == BeastGroup.CAVES);
        if (!isMade) {
            throw new AssertionError("The click made no map");
        }
        world.getServer().runOnServer(server -> {
            ServerPlayer player = player(server);
            BlockPos table = player.blockPosition().above(3);
            player.level().setBlockAndUpdate(table.offset(EnchantingTableBlock.BOOKSHELF_OFFSETS.get(14)), Blocks.BOOKSHELF.defaultBlockState());
            player.containerMenu.setCarried(ItemStack.EMPTY);
            player.openMenu(player.level().getBlockState(table).getMenuProvider(player.level(), table));
        });
        put(Map.of(MapTableMenu.MAP, new ItemStack(Items.MAP), MapTableMenu.PLACE, new ItemStack(BeastGroup.PLAINS.mapItem()), MapTableMenu.LAPIS, new ItemStack(Items.LAPIS_LAZULI)));
        untilReady();
        mouse(-20, -20);
        sheet.shoot("table, all bookshelves");
        // A drawn map keeps its land, and has no lair of the Nether on it. An empty one leads to the Nether from here.
        drawn(3);
        put(Map.of(MapTableMenu.PLACE, new ItemStack(BeastGroup.DEEP_CAVES.mapItem())));
        untilReady();
        over(MapTableMenu.RESULT);
        sheet.shoot("table, a drawn map again");
        // On a map of the End there are no lairs at all.
        world.getServer().runOnServer(server -> player(server).containerMenu.getSlot(MapTableMenu.MAP)
                .set(MapItem.create(server.getLevel(Level.END), 0, 0, (byte) 3, true, false)));
        mouse(-20, -20);
        for (BeastGroup group : BeastGroup.values()) {
            put(Map.of(MapTableMenu.PLACE, new ItemStack(group.mapItem())));
            sheet.shoot("table, no lairs of " + group.getSerializedName());
        }
        put(Map.of(MapTableMenu.MAP, new ItemStack(Items.MAP)));
        untilReady();
        world.getServer().runOnServer(server -> {
            ServerPlayer player = player(server);
            BlockPos table = player.blockPosition().above(3);
            EnchantingTableBlock.BOOKSHELF_OFFSETS.forEach(offset -> player.level().setBlockAndUpdate(table.offset(offset), Blocks.AIR.defaultBlockState()));
            player.openMenu(player.level().getBlockState(table).getMenuProvider(player.level(), table));
        });
        put(Map.of(MapTableMenu.PLACE, new ItemStack(BeastGroup.DEEP_CAVES.mapItem())));
        for (int scale = 2; scale <= 3; scale++) {
            drawn(scale);
            mouse(-20, -20);
            sheet.shoot("table, too few bookshelves for a map of level " + scale);
        }
        over(MapTableMenu.MAP);
        sheet.shoot("table, pointing at a drawn map");
        context.setScreen(() -> null);
        world.getServer().runOnServer(server -> {
            ServerPlayer player = player(server);
            player.closeContainer();
            player.getInventory().clearContent();
            for (int slot = 0; slot < 9; slot++) {
                player.getInventory().setItem(slot, LairMapItem.of(BeastGroup.values()[slot]));
            }
            player.setItemInHand(InteractionHand.OFF_HAND, LairMapItem.of(BeastGroup.NETHER));
        });
        context.waitTicks(30);
        sheet.shoot("maps in the hotbar");
    }

    /** Puts a map of the land here into the table. */
    private void drawn(int scale) {
        world.getServer().runOnServer(server -> {
            ServerPlayer player = player(server);
            player.getInventory().setItem(20, MapItem.create(player.level(), player.getBlockX(), player.getBlockZ(), (byte) scale, true, false));
        });
        // The game only tells players about the maps that they carry.
        context.waitTicks(10);
        world.getServer().runOnServer(server -> {
            ServerPlayer player = player(server);
            player.containerMenu.getSlot(MapTableMenu.MAP).set(player.getInventory().removeItemNoUpdate(20));
        });
        context.waitTicks(10);
    }

    /** Until the table has found a lair. */
    private void untilReady() {
        long begin = System.nanoTime();
        for (int tries = 0; !world.getServer().computeOnServer(server -> player(server).containerMenu.getSlot(MapTableMenu.RESULT).hasItem()); tries++) {
            if (tries > 300) {
                throw new AssertionError("The table found no lair: " + world.getServer().computeOnServer(server -> player(server).position() + ", "
                        + (player(server).containerMenu instanceof MapTableMenu menu ? "looking " + menu.isLooking() + ", none " + menu.hasNoLairs() + ", with "
                                + MapLevels.shelvesAround(player(server).level(), player(server).blockPosition().above(3)) + " bookshelves" : "the table is closed")));
            }
            context.waitTicks(5);
        }
        Spellbeasts.LOGGER.info("MAPS the table took {} ms", (System.nanoTime() - begin) / 1_000_000);
        context.waitTicks(3);
    }

    /** Follows a map from here, with pictures after so much of the way in percent. */
    private void trail(BeastGroup group, List<Integer> stops) {
        start = null;
        world.getServer().runOnServer(server -> {
            player(server).getInventory().clearContent();
            player(server).setItemInHand(InteractionHand.MAIN_HAND, LairMapItem.of(group));
        });
        long begin = System.nanoTime();
        for (int tries = 0; world.getServer().computeOnServer(server -> target(server) == null); tries++) {
            if (tries > 600) {
                throw new AssertionError("The map found no lair");
            }
            context.waitTicks(10);
        }
        Spellbeasts.LOGGER.info("MAPS the search for {} took {} ms", group, (System.nanoTime() - begin) / 1_000_000);
        for (int percent : stops) {
            walkTo(percent / 100.0);
            if (percent == 30) {
                world.getServer().runCommand("time set 18000");
            }
            if (world.getServer().computeOnServer(server -> LairMapItem.groupOf(player(server).getMainHandItem()) == null)) {
                throw new AssertionError("The map lost its magic after " + percent + "% of the way");
            }
            context.waitTicks(65);
            sheet.shoot(group.getSerializedName() + " trail, " + percent + "% of the way" + (percent == 30 ? ", midnight" : ""));
            world.getServer().runCommand("time set 5000");
        }
        walkTo(1);
        context.waitTicks(25);
        sheet.shoot(group.getSerializedName() + ", arrived");
        if (world.getServer().computeOnServer(server -> !player(server).getMainHandItem().is(Items.FILLED_MAP))) {
            throw new AssertionError("The map didn't become a normal one at the lair");
        }
    }

    /** Puts the player on the ground at this part of the way, looking along it. */
    private void walkTo(double share) {
        world.getServer().runOnServer(server -> {
            ServerPlayer player = player(server);
            if (start == null) {
                start = player.position();
                end = Vec3.atBottomCenterOf(target(server).at());
            }
            Vec3 at = start.lerp(end, share);
            int x = (int) Math.floor(at.x);
            int z = (int) Math.floor(at.z);
            player.level().getChunk(x >> 4, z >> 4);
            // The way in can be under a roof.
            int y = share == 1 ? target(server).at().getY() : player.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            float yaw = (float) Math.toDegrees(Math.atan2(start.x - end.x, end.z - start.z));
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
                    String.format(Locale.ROOT, "tp @p %.1f %d %.1f %.1f 20", x + 0.5, y, z + 0.5, yaw));
        });
        context.waitTicks(30);
        world.getConnection().waitForChunksRender();
    }

    private void put(Map<Integer, ItemStack> stacks) {
        world.getServer().runOnServer(server -> stacks.forEach((slot, stack) -> player(server).containerMenu.getSlot(slot).set(stack)));
        context.waitTicks(10);
    }

    private void over(int slot) {
        Slot at = world.getServer().computeOnServer(server -> player(server).containerMenu.getSlot(slot));
        mouse(at.x + 8, at.y + 8);
    }

    /** Moves the mouse to this place, counted from the corner of the open screen as in the game's own code. */
    private void mouse(int x, int y) {
        double[] at = context.computeOnClient(client -> {
            double scale = (double) client.getWindow().getScreenWidth() / client.getWindow().getGuiScaledWidth();
            return new double[]{((client.getWindow().getGuiScaledWidth() - SCREEN_WIDTH) / 2 + x + 0.5) * scale,
                    ((client.getWindow().getGuiScaledHeight() - SCREEN_HEIGHT) / 2 + y + 0.5) * scale};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(8);
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private static @Nullable LairTarget target(MinecraftServer server) {
        return player(server).getMainHandItem().get(MapsModule.TARGET);
    }
}
