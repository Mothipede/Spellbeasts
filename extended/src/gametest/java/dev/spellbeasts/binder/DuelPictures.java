package dev.spellbeasts.binder;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Takes pictures of the Keymaster as he pulls a beast out of a player's sword, and of the Key Halls. It also stops and starts the
 * server for real while he has the beast. Run it with {@code gradlew :extended:runClientGameTest -Pbeast=binders}.
 */
public final class DuelPictures implements FabricClientGameTest {
    private static final Vec3 STAGE = new Vec3(0.5, -60, 0.5);

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !List.of(only.split(",")).contains("binders")) {
            return;
        }
        this.context = context;
        TestWorldSave save;
        try (TestSingleplayerContext flat = context.worldBuilder().create()) {
            world = flat;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("time set noon");
            turnkey();
            halls();
            save = stopInADuel();
        }
        try (TestSingleplayerContext again = save.open()) {
            world = again;
            afterTheRestart();
        }
    }

    /** Through the eyes of a player whose beast is pulled out. */
    private void turnkey() {
        hud(true);
        startTurnkey();
        context.waitTicks(FortressKeymaster.TURNKEY.windUp() - 12);
        shoot("turnkey_wind_up");
        context.waitTicks(17);
        shoot("turnkey_pulled");
        clear();
    }

    /** A Keymaster begins to pull an Emberwolf out of the player's sword. */
    private void startTurnkey() {
        command("gamemode survival @a");
        // The book from the last time.
        command("clear @a");
        look(STAGE.add(0, 0, 7), 180, 5);
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
            BeastItems.put(sword, new BoundBeast(EmberwolfModule.TYPE, 3));
            player.setItemInHand(InteractionHand.MAIN_HAND, sword);
            Keymaster keymaster = BinderModule.KEYMASTER.create(level, EntitySpawnReason.COMMAND);
            keymaster.snapTo(STAGE.x, STAGE.y, STAGE.z, 0, 0);
            keymaster.setBeastLevel(3);
            level.addFreshEntity(keymaster);
            keymaster.setTarget(player);
            Poses.attack(keymaster, FortressKeymaster.TURNKEY);
        });
    }

    /** Leaves the world while the beast is neither in the sword nor beaten. */
    private TestWorldSave stopInADuel() {
        startTurnkey();
        context.waitTicks(FortressKeymaster.TURNKEY.windUp() + 5);
        check(beastsOfThePlayer(), List.of(), "while the Keymaster has the beast");
        return world.getWorldSave();
    }

    /** The beast has come back as a book, and only once: the pulled one was not saved with the world. */
    private void afterTheRestart() {
        world.getConnection().waitForChunksRender();
        check(beastsOfThePlayer(), List.of(new BoundBeast(EmberwolfModule.TYPE, 3)), "after the restart");
        int wild = world.getServer().computeOnServer(server ->
                server.overworld().getEntitiesOfClass(BeastEntity.class, new AABB(BlockPos.containing(STAGE)).inflate(48)).size());
        if (wild != 0) {
            throw new AssertionError("The pulled beast was saved with the world");
        }
        hud(true);
        shoot("after_a_restart");
    }

    /** Everything in the inventory that holds beasts. */
    private List<BoundBeast> beastsOfThePlayer() {
        return world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst().getInventory()
                .getNonEquipmentItems().stream().flatMap(stack -> BeastItems.beasts(stack).stream()).toList());
    }

    private static void check(List<BoundBeast> actual, List<BoundBeast> expected, String when) {
        if (!actual.equals(expected)) {
            throw new AssertionError("The player should have " + expected + " " + when + ", but has " + actual);
        }
    }

    /** Each hall from its way in. */
    private void halls() {
        hud(false);
        command("gamemode spectator @a");
        int x = 100;
        for (Fortress fortress : Fortress.values()) {
            BlockPos wayIn = new BlockPos(x, -59, 0);
            look(Vec3.atBottomCenterOf(wayIn).add(0, 0.6, 1.2), 0, 4);
            context.waitTicks(40);
            world.getServer().runOnServer(server -> FortressCommands.buildHall(server.overworld(), fortress, wayIn, Direction.SOUTH));
            context.waitTicks(30);
            shoot("hall_" + fortress.id());
            x += 40;
        }
        clear();
    }

    // Helpers

    private void command(String command) {
        world.getServer().runCommand(command);
    }

    private void hud(boolean isShown) {
        context.runOnClient((Minecraft client) -> {
            if (client.gui.hud.isHidden() == isShown) {
                client.gui.hud.toggle();
            }
        });
    }

    /** Puts the player's feet here. */
    private void look(Vec3 from, double yaw, double pitch) {
        command(String.format(Locale.ROOT, "tp @p %.3f %.3f %.3f %.1f %.1f", from.x, from.y, from.z, yaw, pitch));
        context.waitTicks(6);
    }

    private void clear() {
        command("kill @e[type=!minecraft:player]");
        context.waitTicks(25);
        command("kill @e[type=!minecraft:player]");
    }

    private void shoot(String name) {
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(960, 600).disableCounterPrefix()
                .withDestinationDir(Path.of(System.getProperty("spellbeasts.pictures"), "binders")));
    }
}
