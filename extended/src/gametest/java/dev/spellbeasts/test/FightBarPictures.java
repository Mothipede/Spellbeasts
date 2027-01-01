package dev.spellbeasts.test;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Fighter;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.ChatVisiblity;

/**
 * The bar over each kind of fight, with {@code -Pbeast=fight_bars}: first a beast that hasn't noticed anybody, then the same one
 * once it is after the player.
 */
public final class FightBarPictures implements FabricClientGameTest {
    private record Scene(String id, boolean isRare) {
    }

    private static final Scene[] SCENES = {new Scene("razorback", false), new Scene("razorback", true), new Scene("stormheron", false),
        new Scene("stormheron", true), new Scene("shapeshifter", false), new Scene("keymaster", false)};

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("fight_bars")) {
            return;
        }
        context.runOnClient(client -> {
            client.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            // Another scene may have hidden it, and the bars with it.
            if (client.gui.hud.isHidden()) {
                client.gui.hud.toggle();
            }
        });
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            for (String command : new String[] {"gamerule spawn_mobs false", "gamerule advance_time false", "gamerule advance_weather false",
                    "time set 6000", "gamemode survival @a", "effect give @a resistance infinite 4 true"}) {
                world.getServer().runCommand(command);
            }
            int number = 0;
            for (Scene scene : SCENES) {
                world.getServer().runOnServer(server -> put(server.overworld(), scene));
                world.getServer().runCommand("tp @p 1.5 -60 7.5 facing 0.5 -60.5 0.5");
                context.waitTicks(40);
                shoot(context, ++number, scene, "before");
                world.getServer().runOnServer(server -> server.overworld().getEntitiesOfClass(Fighter.class,
                        server.getPlayerList().getPlayers().getFirst().getBoundingBox().inflate(20)).forEach(one -> {
                            one.setTarget(server.getPlayerList().getPlayers().getFirst());
                            one.setHealth(one.getMaxHealth() * 0.7F);
                        }));
                context.waitTicks(25);
                shoot(context, number, scene, "fight");
                world.getServer().runCommand("kill @e[type=!player]");
                context.waitTicks(40);
                world.getServer().runCommand("kill @e[type=!player]");
            }
        }
    }

    private static void put(ServerLevel level, Scene scene) {
        Fighter one = (Fighter) BuiltInRegistries.ENTITY_TYPE.getValue(Spellbeasts.id(scene.id)).create(level, EntitySpawnReason.COMMAND);
        one.snapTo(0.5, -60, 0.5, 0, 0);
        one.setYHeadRot(0);
        one.setNoAi(true);
        one.setOnGround(true);
        one.setPersistenceRequired();
        one.setBeastLevel(Fighter.WILD_LEVEL);
        if (one instanceof BeastEntity beast) {
            beast.setRare(scene.isRare);
        }
        level.addFreshEntity(one);
    }

    private static void shoot(ClientGameTestContext context, int number, Scene scene, String when) {
        context.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, "fight_bar_%d_%s%s_%s", number, scene.id,
                scene.isRare ? "_rare" : "", when)).withSize(960, 540).disableCounterPrefix());
    }
}
