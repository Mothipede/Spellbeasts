package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.binder.BinderModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.journal.Journal;
import dev.spellbeasts.journal.JournalItem;
import dev.spellbeasts.journal.Page;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The journal as a player sees it, opened with the real button at every GUI scale and in the smallest window, and the hints
 * and advancements of the first hour. Also a client on a dedicated server. Written to {@code build/pictures/journal*.png}.
 */
public final class JournalPictures implements FabricClientGameTest {
    private ClientGameTestContext context;
    private TestServerContext server;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("journal")) {
            return;
        }
        this.context = context;
        // Other pictures hide it, and the hints are a part of it.
        context.runOnClient(client -> {
            if (client.gui.hud.isHidden()) {
                client.gui.hud.toggle();
            }
        });
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            server = world.getServer();
            world.getConnection().waitForChunksRender();
            quietWorld();
            firstHour();
            pages();
            sizes();
        }
        try (TestDedicatedServerContext dedicated = context.worldBuilder().createServer(); var connection = dedicated.connect()) {
            server = dedicated;
            connection.waitForChunksRender();
            quietWorld();
            onDedicatedServer();
        }
        scale(0);
    }

    private void quietWorld() {
        server.runCommand("gamerule minecraft:spawn_mobs false");
        server.runCommand("gamerule minecraft:advance_time false");
        server.runCommand("time set 13000");
        server.runCommand("gamemode survival @a");
        server.runCommand("tp @a 0.5 -60 0.5 0 0");
        context.waitTicks(20);
    }

    /** The lines above the hotbar at the size a real window has, and the ribbon of the first catch. */
    private void firstHour() {
        Sheet sheet = new Sheet(context, "journal_first_hour", 854, 480);
        scale(2);
        fight(Items.IRON_SWORD, false, (player, wolf) -> hit(player, wolf, 1));
        context.waitTicks(3);
        sheet.shoot("first cold blow");
        context.waitTicks(110);
        sheet.shoot("the journal, when the blows have stopped");
        server.runCommand("setblock 0 -60 3 campfire");
        context.getInput().lookAt(0, 30);
        context.waitTicks(85);
        sheet.shoot("looking at a campfire");
        server.runCommand("setblock 0 -60 3 air");
        context.getInput().lookAt(0, 10);
        context.waitTicks(20);
        fight(Items.IRON_SWORD, false, (player, wolf) -> hit(player, wolf, 1000));
        context.waitTicks(3);
        sheet.shoot("first cold kill");
        context.waitTicks(80);
        fight(Items.IRON_SWORD, true, (player, wolf) -> hit(player, wolf, 1000));
        context.waitTicks(8);
        sheet.shoot("first hot kill");
        context.waitTicks(120);
        context.setScreen(() -> new AdvancementsScreen(Minecraft.getInstance().player.connection.getAdvancements()));
        context.waitTicks(5);
        sheet.shoot("advancements");
        context.setScreen(() -> null);
        sheet.save();
    }

    /** What the pages look like from nothing known to everything done. */
    private void pages() {
        Sheet sheet = new Sheet(context, "journal_pages", 854, 480);
        scale(2);
        // Some leave behind what still hurts, and there is no book for the dead.
        server.runCommand("effect give @a resistance infinite 4 true");
        context.runOnClient(client -> client.player.setXRot(10));
        openBook();
        sheet.shoot("one beast");
        nextPage();
        sheet.shoot("one beast, second page");
        close();
        for (BeastType<?> type : BeastTypes.all()) {
            onPlayer(player -> {
                BeastEntity beast = beast(player, type, 3);
                beast.open(20);
                player.setItemInHand(InteractionHand.MAIN_HAND, hot(player, Items.DIAMOND_PICKAXE));
                hit(player, beast, 100000);
            });
            context.waitTicks(5);
            openBook();
            sheet.shoot(type.id().getPath());
            close();
        }
        for (EntityType<? extends Fighter> type : List.of(BinderModule.CATCHER, BinderModule.GUARD, BinderModule.SCRIBE, BinderModule.KEYMASTER)) {
            onPlayer(player -> {
                Fighter binder = type.create(player.level(), EntitySpawnReason.COMMAND);
                binder.snapTo(player.getX(), player.getY(), player.getZ() + 3.5, 180, 0);
                binder.setNoAi(true);
                player.level().addFreshEntity(binder);
                binder.open(20);
                binder.discard();
            });
            context.waitTicks(3);
            openBook();
            sheet.shoot(type.getDescription().getString());
            close();
        }
        pair(Items.NETHERITE_PICKAXE, "anvilback", "quarrymole");
        openPairs();
        sheet.shoot("one pair");
        close();
        pair(Items.NETHERITE_PICKAXE, "goldwing", "hushmoth", "quarrymole");
        pair(Items.NETHERITE_SWORD, "stormheron", "emberwolf");
        pair(Items.NETHERITE_SWORD, "razorback", "hushmoth");
        openPairs();
        sheet.shoot("every pair");
        close();
        sheet.save();
    }

    /** Puts these into one item, the last one by a kill, because that is when the journal looks for pairs. */
    private void pair(Item item, String... names) {
        onPlayer(player -> {
            ItemStack holder = hot(player, item);
            for (int i = 0; i < names.length - 1; i++) {
                BeastItems.put(holder, new BoundBeast(type(names[i]), 3));
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, holder);
            hit(player, beast(player, type(names[names.length - 1]), 3), 100000);
        });
        context.waitTicks(5);
    }

    private static BeastType<?> type(String name) {
        return BeastTypes.all().stream().filter(type -> type.id().getPath().equals(name)).findFirst().orElseThrow();
    }

    private void openPairs() {
        openBook();
        context.clickScreenButton("spellbeasts.journal.tab.pairs");
        context.waitTicks(3);
    }

    /** Every GUI scale, also where the window is far too small for it, which the game corrects by itself. */
    private void sizes() {
        for (int[] window : List.of(new int[] {1920, 1080}, new int[] {854, 480}, new int[] {640, 480}, new int[] {320, 240})) {
            Sheet sheet = new Sheet(context, "journal_" + window[0], window[0], window[1]);
            context.getInput().resizeWindow(window[0], window[1]);
            for (int scale = 1; scale <= 4; scale++) {
                scale(scale);
                openBook();
                sheet.shoot("GUI scale " + scale);
                close();
            }
            sheet.save();
        }
        context.getInput().resizeWindow(854, 480);
    }

    /** The same through a real connection: the journal has to come over the network. */
    private void onDedicatedServer() {
        Sheet sheet = new Sheet(context, "journal_dedicated", 854, 480);
        scale(2);
        context.runOnClient(client -> {
            if (!Journal.of(client.player).pages().isEmpty()) {
                throw new AssertionError("A new world begins with an empty journal");
            }
        });
        fight(Items.IRON_SWORD, true, (player, wolf) -> hit(player, wolf, 1000));
        context.waitTicks(10);
        context.runOnClient(client -> {
            Journal journal = Journal.of(client.player);
            if (journal.count(Page.Note.TAKEN) != 1) {
                throw new AssertionError("The client doesn't know of the catch: " + journal);
            }
        });
        openBook();
        sheet.shoot("on a dedicated server");
        close();
        sheet.save();
    }

    private void openBook() {
        onPlayer(player -> player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(JournalItem.JOURNAL)));
        context.waitTicks(3);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitFor(client -> client.gui.screen() != null);
        // Turned a little, so that the picture shows more than the front.
        context.waitTicks(25);
    }

    private void nextPage() {
        context.runOnClient(client -> client.gui.screen().children().stream().filter(PageButton.class::isInstance).map(PageButton.class::cast)
                .reduce((first, second) -> second).orElseThrow().onPress(null));
        context.waitTicks(3);
    }

    private void close() {
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    private void scale(int scale) {
        context.runOnClient(client -> {
            client.options.guiScale().set(scale);
            client.resizeGui();
        });
        context.waitTicks(2);
    }

    /** An Emberwolf in front of the player, who holds this. */
    private void fight(Item weapon, boolean hot, BiConsumer<ServerPlayer, BeastEntity> blow) {
        onPlayer(player -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, hot ? hot(player, weapon) : new ItemStack(weapon));
            player.level().getEntitiesOfClass(BeastEntity.class, player.getBoundingBox().inflate(20)).forEach(BeastEntity::discard);
            blow.accept(player, beast(player, EmberwolfModule.TYPE, 3));
        });
    }

    private static ItemStack hot(ServerPlayer player, Item item) {
        ItemStack stack = new ItemStack(item);
        BeastItems.heat(stack, player.level());
        return stack;
    }

    private static BeastEntity beast(ServerPlayer player, BeastType<?> type, int level) {
        ServerLevel world = player.level();
        BeastEntity beast = type.entity().create(world, EntitySpawnReason.COMMAND);
        beast.snapTo(player.getX(), player.getY(), player.getZ() + 3.5, 180, 0);
        beast.setNoAi(true);
        beast.setBeastLevel(level);
        world.addFreshEntity(beast);
        return beast;
    }

    private static void hit(ServerPlayer player, BeastEntity beast, float damage) {
        beast.damageCooldownTime = 0;
        beast.hurtServer(player.level(), player.damageSources().playerAttack(player), damage);
    }

    private void onPlayer(Consumer<ServerPlayer> action) {
        server.runOnServer(it -> action.accept(it.getPlayerList().getPlayers().getFirst()));
        context.waitTicks(2);
    }
}
