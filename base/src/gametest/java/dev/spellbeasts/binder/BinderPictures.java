package dev.spellbeasts.binder;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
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
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Takes pictures of what the Binders throw and build: shots in flight, the chains over the hotbar, and a camp that a
 * normal world has made by itself. It also stops and starts the server for real, to see whether the camp is still the same. Run it with {@code gradlew :base:runClientGameTest -Pbeast=binders}.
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
        TestWorldSave save;
        try (TestSingleplayerContext flat = context.worldBuilder().create()) {
            world = flat;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("time set " + NOON);
            shots();
            chains();
        }
        try (TestSingleplayerContext normal = context.worldBuilder().setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("binders")).create()) {
            world = normal;
            camp();
            save = world.getWorldSave();
        }
        try (TestSingleplayerContext again = save.open()) {
            world = again;
            world.getConnection().waitForChunksRender();
            checkCamp("after a restart");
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
        shot("ring_open", BinderModule.KEYMASTER, Keymaster.SHUT, -8);
        shot("ring_shut", BinderModule.KEYMASTER, Keymaster.SHUT, 3);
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

    private void chains() {
        // They are drawn over the food bar, which only someone in Survival has.
        command("gamemode survival @a");
        hud(true);
        look(STAGE.add(0, 0, 7), 180, 5);
        world.getServer().runOnServer(server -> Chains.set(server.getPlayerList().getPlayers().getFirst(), 2));
        context.waitTicks(5);
        shoot("chains_hud");
        world.getServer().runOnServer(server -> Chains.set(server.getPlayerList().getPlayers().getFirst(), 0));
    }

    /** Proves that the data works, because only the world's own generator places these. */
    private void camp() {
        command("gamemode spectator @a");
        command("time set " + NOON);
        Vec3 hold = goTo("keymaster_hold").add(0, world.getServer().computeOnServer(server -> server.overworld()
                .getEntitiesOfClass(Keymaster.class, around(server)).stream().findFirst().orElseThrow(() -> new AssertionError("Nobody keeps the hold")).getY()), 0);
        Spellbeasts.LOGGER.info("The first hold stands at {}", hold);
        look(hold.add(-24, 16, -29), -40, 22);
        context.waitTicks(40);
        shoot("hold");
        // The last one, because after a restart the player is still here.
        Vec3 middle = goTo("binder_camp");
        middle = middle.add(0, checkCamp("in the new world"), 0);
        Spellbeasts.LOGGER.info("The first camp stands at {}", middle);
        for (int time : new int[] {NOON, MIDNIGHT}) {
            command("time set " + time);
            String suffix = time == NOON ? "" : "_night";
            look(middle.add(0, 17, -27), 0, 34);
            context.waitTicks(40);
            shoot("camp_north" + suffix);
            look(middle.add(27, 15, 0), 90, 30);
            context.waitTicks(40);
            shoot("camp_east" + suffix);
        }
    }

    /** Flies to the nearest one. Being near loads the land, and then its people say how high it is; the answer here has height 0. */
    private Vec3 goTo(String place) {
        BlockPos at = world.getServer().computeOnServer(server -> {
            ServerLevel level = server.overworld();
            var type = level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
                    .getOrThrow(ResourceKey.create(Registries.STRUCTURE, Spellbeasts.id(place)));
            return level.findNearestMapStructure(HolderSet.direct(type), BlockPos.ZERO, 100, false);
        });
        if (at == null) {
            throw new AssertionError("The world has no " + place);
        }
        command(String.format(Locale.ROOT, "tp @p %d 200 %d", at.getX(), at.getZ()));
        // Until the player is there, the land at the last place still counts as drawn.
        context.waitTicks(20);
        world.getConnection().waitForChunksRender();
        return new Vec3((at.getX() >> 4) * 16 + 8.5, 0, (at.getZ() >> 4) * 16 + 8.5);
    }

    private static AABB around(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst().getBoundingBox().inflate(48, 400, 48);
    }

    /**
     * Checks the people of the camp the player is at. What the generator sets on a creature too late is lost, and that shows
     * nowhere else.
     *
     * @return how high the camp stands
     */
    private double checkCamp(String when) {
        return world.getServer().computeOnServer(server -> {
            List<Binder> binders = server.overworld().getEntitiesOfClass(Binder.class, around(server));
            if (binders.size() < 2 || !binders.stream().allMatch(binder -> binder.isPersistenceRequired() && binder.hasHome())) {
                throw new AssertionError("These should live in the camp " + when + ": " + binders);
            }
            return binders.stream().mapToDouble(Binder::getY).min().orElseThrow();
        });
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
