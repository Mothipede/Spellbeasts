package dev.spellbeasts.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.bookwild.BookwildItems;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.hammer.HammersModule;
import dev.spellbeasts.hammer.TieredBlock;
import dev.spellbeasts.item.ExtendedItems;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Strikes blocks with hammers in a real world, closes that world, opens it again and checks that the tiers are still there.
 * On the way it takes pictures of the changed screens: {@code build/pictures/hammers_*.png}.
 *
 * <p>{@code gradlew runClientGameTest -Pbeast=hammers} runs only this.
 */
public final class HammerPictures implements FabricClientGameTest {
    /** The size of all four screens, and of the inventory. */
    private static final int SCREEN_WIDTH = 176;
    private static final int SCREEN_HEIGHT = 166;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("hammers")) {
            return;
        }
        this.context = context;
        // Messages belong to the part of the screen that the other pictures hide.
        context.runOnClient(client -> {
            if (client.gui.hud.isHidden()) {
                client.gui.hud.toggle();
            }
        });
        TestWorldSave save;
        try (TestSingleplayerContext first = context.worldBuilder().create()) {
            world = first;
            save = first.getWorldSave();
            first.getConnection().waitForChunksRender();
            first.getServer().runCommand("gamemode survival @a");
            first.getServer().runCommand("experience add @a 200 levels");
            enchantingTable("weak");
            mouse(160, 8);
            shoot("enchanting_weak_marker");
            hammerTooltip();
            smithing("smithing_untouched");

            strike(HammersModule.HUNDREDHIDE, Blocks.ANVIL);
            context.waitTicks(5);
            shoot("message");
            expectTiers(1);
            anvilTierOne();
            smithing("smithing_temper");
            grindstone();
        }
        try (TestSingleplayerContext second = save.open()) {
            world = second;
            second.getConnection().waitForChunksRender();
            // The restart: nothing has touched the tiers in this world since it was opened.
            expectTiers(1);
            strike(HammersModule.HUNDREDHIDE, Blocks.GRINDSTONE);
            context.waitTicks(5);
            expectTiers(2);
            enchantingTable("tier_2");
            anvilTierTwo();
            smithing("smithing_tier_2");
            grindstoneBeast();
        }
        try (TestSingleplayerContext third = save.open()) {
            world = third;
            third.getConnection().waitForChunksRender();
            expectTiers(2);
        }
    }

    private void anvilTierOne() {
        open(Blocks.ANVIL, server -> {
            ItemStack worked = new ItemStack(Items.DIAMOND_SWORD);
            worked.set(DataComponents.REPAIR_COST, 63);
            return List.of(worked, book(server, Enchantments.SHARPNESS, 5));
        });
        shoot("anvil_expensive");
        mouse(160, 8);
        shoot("anvil_marker");
        open(Blocks.ANVIL, server -> List.of(new ItemStack(Items.NETHERITE_SWORD), ExtendedFixtures.with(Items.NETHERITE_SWORD, EmberwolfModule.TYPE, 3)));
        shoot("anvil_refusal");
    }

    private void anvilTierTwo() {
        open(Blocks.ANVIL, server -> List.of(book(server, Enchantments.SHARPNESS, 5), book(server, Enchantments.SHARPNESS, 5)));
        mouse(142, 55);
        shoot("anvil_past_limit");
    }

    private void smithing(String name) {
        open(Blocks.SMITHING_TABLE, server -> List.of(new ItemStack(BookwildItems.RUNESILVER_INGOT),
                ExtendedFixtures.with(Items.NETHERITE_SWORD, EmberwolfModule.TYPE, 3), new ItemStack(Items.NETHERITE_INGOT)));
        mouse(106, 56);
        shoot(name);
    }

    private void grindstone() {
        open(Blocks.GRINDSTONE, server -> {
            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
            sword.enchant(holder(server, Enchantments.SHARPNESS), 5);
            sword.enchant(holder(server, Enchantments.LOOTING), 3);
            sword.enchant(holder(server, Enchantments.UNBREAKING), 3);
            return List.of(sword, new ItemStack(Items.BOOK, 3));
        });
        mouse(137, 42);
        shoot("grindstone_move");
        mouse(137, 61);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
        shoot("grindstone_next");
        ItemStack onClient = context.computeOnClient(client -> client.player.containerMenu.getSlot(2).getItem().copy());
        ItemStack onServer = world.getServer().computeOnServer(server -> player(server).containerMenu.getSlot(2).getItem().copy());
        System.out.println("[hammers] after a click on the button: client " + onClient.getComponents().get(DataComponents.STORED_ENCHANTMENTS)
                + ", server " + onServer.getComponents().get(DataComponents.STORED_ENCHANTMENTS));
        Holder<Enchantment> second = world.getServer().computeOnServer(server -> holder(server, Enchantments.SHARPNESS));
        if (EnchantmentHelper.getEnchantmentsForCrafting(onServer).getLevel(second) != 5 || !ItemStack.isSameItemSameComponents(onClient, onServer)) {
            throw new AssertionError("The button should have turned both sides to Sharpness V");
        }

        open(Blocks.GRINDSTONE, server -> List.of(new ItemStack(Items.NETHERITE_SWORD), ExtendedFixtures.with(Items.NETHERITE_SWORD, EmberwolfModule.TYPE, 3)));
        shoot("grindstone_refusal");
    }

    private void grindstoneBeast() {
        open(Blocks.GRINDSTONE, server -> List.of(ExtendedFixtures.with(Items.NETHERITE_SWORD, EmberwolfModule.TYPE, 3), new ItemStack(ExtendedItems.CHAINED_BOOK)));
        mouse(137, 42);
        shoot("grindstone_beast");
    }

    /** A table with all its shelves, and the mouse over the best offer. */
    private void enchantingTable(String name) {
        onServer(server -> EnchantingTableBlock.BOOKSHELF_OFFSETS.forEach(offset ->
                server.overworld().setBlockAndUpdate(table(server).offset(offset), Blocks.BOOKSHELF.defaultBlockState())));
        // Normally it makes maps.
        SpellbeastsConfig.get().beastMaps = false;
        open(Blocks.ENCHANTING_TABLE, server -> List.of(new ItemStack(Items.GOLDEN_SWORD), new ItemStack(Items.LAPIS_LAZULI, 3)));
        mouse(110, 62);
        shoot("enchanting_" + name);
        SpellbeastsConfig.get().beastMaps = true;
        onServer(server -> EnchantingTableBlock.BOOKSHELF_OFFSETS.forEach(offset ->
                server.overworld().removeBlock(table(server).offset(offset), false)));
    }

    /** A hammer's tooltip, in the first slot of the inventory. */
    private void hammerTooltip() {
        onServer(server -> {
            player(server).closeContainer();
            player(server).getInventory().setItem(9, new ItemStack(HammersModule.OLD_CINDER));
        });
        context.waitTicks(3);
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        mouse(16, 92);
        shoot("tooltip");
        context.setScreen(() -> null);
    }

    /** Uses a new hammer on a new block, the way a click does. */
    private void strike(Item hammer, Block block) {
        onServer(server -> {
            ServerPlayer player = player(server);
            player.closeContainer();
            server.overworld().setBlockAndUpdate(table(server), block.defaultBlockState());
            ItemStack stack = new ItemStack(hammer);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            player.gameMode.useItemOn(player, server.overworld(), stack, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(table(server)), Direction.UP, table(server), false));
        });
    }

    /** Opens a new block's screen and puts these things into its first slots. */
    private void open(Block block, Function<MinecraftServer, List<ItemStack>> inputs) {
        onServer(server -> {
            ServerPlayer player = player(server);
            player.closeContainer();
            player.getInventory().clearContent();
            server.overworld().setBlockAndUpdate(table(server), block.defaultBlockState());
            player.openMenu(server.overworld().getBlockState(table(server)).getMenuProvider(server.overworld(), table(server)));
            List<ItemStack> stacks = inputs.apply(server);
            for (int slot = 0; slot < stacks.size(); slot++) {
                player.containerMenu.getSlot(slot).set(stacks.get(slot));
            }
        });
        mouse(-20, -20);
        context.waitTicks(10);
    }

    /** Every kind has this tier. The client isn't asked, because in singleplayer it reads the server's own field. */
    private void expectTiers(int tier) {
        for (TieredBlock kind : TieredBlock.values()) {
            int found = world.getServer().computeOnServer(server -> kind.tier());
            if (found != tier) {
                throw new AssertionError(kind + " should have tier " + tier + ", but has " + found);
            }
        }
        System.out.println("[hammers] all four kinds have tier " + tier);
    }

    /** Moves the mouse to this place, counted from the corner of the open screen as in the game's own code. */
    private void mouse(int x, int y) {
        double[] at = context.computeOnClient(client -> {
            double scale = (double) client.getWindow().getScreenWidth() / client.getWindow().getGuiScaledWidth();
            return new double[]{((client.getWindow().getGuiScaledWidth() - SCREEN_WIDTH) / 2 + x + 0.5) * scale,
                    ((client.getWindow().getGuiScaledHeight() - SCREEN_HEIGHT) / 2 + y + 0.5) * scale};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(5);
    }

    private void shoot(String name) {
        context.takeScreenshot(TestScreenshotOptions.of("hammers_" + name).disableCounterPrefix()
                .withDestinationDir(Path.of(System.getProperty("spellbeasts.pictures"))));
    }

    private void onServer(Consumer<MinecraftServer> action) {
        world.getServer().runOnServer(action::accept);
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    /** Beside the player, who never moves. */
    private static BlockPos table(MinecraftServer server) {
        return player(server).blockPosition().offset(0, 0, 3);
    }

    private static ItemStack book(MinecraftServer server, ResourceKey<Enchantment> enchantment, int level) {
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        book.enchant(holder(server, enchantment), level);
        return book;
    }

    private static Holder<Enchantment> holder(MinecraftServer server, ResourceKey<Enchantment> enchantment) {
        return server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment);
    }
}
