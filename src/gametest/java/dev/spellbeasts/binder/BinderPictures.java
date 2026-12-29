package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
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
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Takes pictures of what the Binders throw and build: shots in flight, the chains over the hotbar, the Key Halls, and a
 * camp that a normal world has made by itself. Run it with {@code gradlew runClientGameTest -Pbeast=binders}.
 */
public final class BinderPictures implements FabricClientGameTest {
    private static final Vec3 STAGE = new Vec3(0.5, -60, 0.5);
    private static final int NOON = 6000;
    private static final int MIDNIGHT = 18000;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !List.of(only.split(",")).contains("binders")) {
            return;
        }
        this.context = context;
        try (TestSingleplayerContext flat = context.worldBuilder().create()) {
            world = flat;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("time set " + NOON);
            shots();
            turnkey();
            chains();
            halls();
        }
        try (TestSingleplayerContext normal = context.worldBuilder().setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("spellbeasts")).create()) {
            world = normal;
            camp();
        }
    }

    // Scenes

    /** Everything that flies, from the side, on its way to a cow. */
    private void shots() {
        hud(false);
        command("gamemode spectator @a");
        shot("chain_throw", BinderModule.CATCHER, Catcher.CHAIN_THROW, 4);
        shot("ink_shot", BinderModule.SCRIBE, Scribe.INK_SHOT, 5);
        shot("blot", BinderModule.SCRIBE, Scribe.BLOT, 12);
        shot("key_fan", BinderModule.KEYMASTER, Keymaster.KEY_FAN, 4);
        shot("chain_sweep", BinderModule.KEYMASTER, Keymaster.CHAIN_SWEEP, 4);
    }

    /** @param after ticks since the end of the wind-up */
    private void shot(String name, EntityType<? extends Binder> type, Attack attack, int after) {
        look(STAGE.add(5, 2.2, 4), 90, 14);
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            LivingEntity cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
            cow.snapTo(STAGE.x, STAGE.y, STAGE.z + 8, 90, 0);
            level.addFreshEntity(cow);
            Binder binder = type.create(level, EntitySpawnReason.COMMAND);
            binder.snapTo(STAGE.x, STAGE.y, STAGE.z, 0, 0);
            binder.setBeastLevel(3);
            level.addFreshEntity(binder);
            binder.setTarget(cow);
            Poses.attack(binder, attack);
        });
        context.waitTicks(attack.windUp() + after);
        shoot(name);
        clear();
    }

    /** Through the eyes of a player whose beast is pulled out. */
    private void turnkey() {
        command("gamemode survival @a");
        hud(true);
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
            Poses.attack(keymaster, Keymaster.TURNKEY);
        });
        context.waitTicks(Keymaster.TURNKEY.windUp() - 12);
        shoot("turnkey_wind_up");
        context.waitTicks(17);
        shoot("turnkey_pulled");
        clear();
    }

    private void chains() {
        look(STAGE.add(0, 0, 7), 180, 5);
        world.getServer().runOnServer(server -> Chains.set(server.getPlayerList().getPlayers().getFirst(), 2));
        context.waitTicks(5);
        shoot("chains_hud");
        world.getServer().runOnServer(server -> Chains.set(server.getPlayerList().getPlayers().getFirst(), 0));
    }

    /** Each hall from its way in, and one from above without its roof. */
    private void halls() {
        hud(false);
        command("gamemode spectator @a");
        int x = 100;
        for (Fortress fortress : Fortress.values()) {
            BlockPos wayIn = new BlockPos(x, -59, 0);
            look(Vec3.atBottomCenterOf(wayIn).add(0, 0.6, 1.2), 0, 4);
            context.waitTicks(40);
            world.getServer().runOnServer(server -> BinderCommands.buildHall(server.overworld(), fortress, wayIn, Direction.SOUTH));
            context.waitTicks(30);
            shoot("hall_" + fortress.id());
            x += 40;
        }
        command("fill 91 -52 0 109 -52 18 minecraft:air");
        look(new Vec3(100.5, -39, 1), 0, 62);
        context.waitTicks(60);
        shoot("hall_from_above");
        clear();
    }

    /** Proves that the camp's data works, because only the world's own generator places this one. */
    private void camp() {
        command("gamemode spectator @a");
        command("time set " + NOON);
        BlockPos camp = world.getServer().computeOnServer(server -> {
            ServerLevel level = server.overworld();
            var type = level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                    .getOrThrow(ResourceKey.create(Registries.STRUCTURE, Spellbeasts.id("binder_camp")));
            return level.findNearestMapStructure(HolderSet.direct(type), BlockPos.ZERO, 100, false);
        });
        if (camp == null) {
            throw new AssertionError("The world has no Binders' camp");
        }
        // The answer has no height. Being near loads the chunk, and then the campfire says how high it is.
        command(String.format(Locale.ROOT, "tp @p %d 200 %d", camp.getX(), camp.getZ()));
        world.getConnection().waitForChunksRender();
        Vec3 fire = world.getServer().computeOnServer(server -> {
            var binders = server.overworld().getEntitiesOfClass(Guard.class, new AABB(camp).inflate(40, 400, 40));
            if (binders.isEmpty()) {
                throw new AssertionError("Nobody lives in the camp at " + camp);
            }
            return binders.getFirst().position();
        });
        Vec3 middle = new Vec3((camp.getX() >> 4) * 16 + 7.5, fire.y, (camp.getZ() >> 4) * 16 + 7.5);
        Spellbeasts.LOGGER.info("The first camp stands at {}", middle);
        for (int time : new int[] {NOON, MIDNIGHT}) {
            command("time set " + time);
            String suffix = time == NOON ? "" : "_night";
            look(middle.add(0, 11, -14), 0, 38);
            context.waitTicks(40);
            shoot("camp_north" + suffix);
            look(middle.add(14, 9, 0), 90, 33);
            context.waitTicks(40);
            shoot("camp_east" + suffix);
        }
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
