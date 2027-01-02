package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.webspider.SilkThread;
import dev.spellbeasts.beast.webspider.WebSpider;
import dev.spellbeasts.beast.webspider.WebSpiderModule;
import dev.spellbeasts.util.Later;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * Pictures of what the shared ones can't show, because there the beast doesn't act: the thread, the webs and the young, in a
 * cave of deepslate. Writes {@code build/pictures/web_spider_scenes.png}, one row for each scene. The last one also proves
 * on a real client that the thread hauls a player in.
 */
public final class WebSpiderScenes implements FabricClientGameTest {
    /** The floor of the cave that the pictures are taken in. */
    private static final int Y = -40;
    /** How far the villager stands from the spider. */
    private static final int AWAY = 8;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;

    @Override
    public void runTest(ClientGameTestContext testContext) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("web_spider")) {
            return;
        }
        context = testContext;
        sheet = new Sheet(context, "web_spider_scenes", 480, 360);
        try (TestSingleplayerContext created = context.worldBuilder().create()) {
            world = created;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("gamemode spectator @a");
            // So that the pictures show more than its glow.
            command("effect give @a minecraft:night_vision infinite 0 true");
            command("tp @p 0 " + (Y + 2) + " 6 180 0");
            context.waitTicks(40);
            command("fill -13 " + (Y - 1) + " -13 13 " + (Y + 9) + " 13 deepslate");
            command("fill -12 " + Y + " -12 12 " + (Y + 8) + " 12 air");
            for (String at : List.of("-6 -36 4", "6 -36 4", "0 -36 11", "0 -36 -6")) {
                command("setblock " + at + " light[level=14]");
            }
            world.getConnection().waitForChunksRender();
            String side = "8.5 -38.5 4.5 facing 0.5 -39.5 4.5";
            scene("snare", side, false, spider -> Poses.attack(spider, attack("snare")), 15, 21, 30, 40);
            scene("cut", side, false, spider -> {
                Poses.attack(spider, attack("snare"));
                cutAfter(spider, 34);
            }, 33, 36, 42, 60);
            scene("web", side, false, spider -> Poses.attack(spider, attack("web")), 12, 20, 26, 40);
            scene("net", "7 -36 9 facing 0.5 -39.5 6", true, spider -> Poses.attack(spider, attack("net")), 18, 28, 36, 50);
            scene("brood", side, true, spider -> Poses.attack(spider, attack("brood")), 24, 28, 34, 50);
            scene("rare", "-1.8 -39.6 3 facing 0.5 -39.2 0.5", true, spider -> { }, 5);
            scene("rare from behind", "2.6 -39 -2.4 facing 0.5 -39.1 0", true, spider -> { }, 5);
            scene("rare flurry", "3.5 -39.8 3.5 facing 0.5 -39 0.8", true, spider -> Poses.attack(spider, attack("flurry")), 14, 19);
            hauled();
        }
        sheet.save();
    }

    /** The thread as the player sees it who hangs on it. */
    private void hauled() {
        command("gamemode survival @a");
        scene("hauled", "0.5 " + Y + " 9.5 facing 0.5 -39.5 0.5", false, spider -> {
            LivingEntity player = spider.level().getServer().getPlayerList().getPlayers().getFirst();
            spider.getTarget().discard();
            spider.setTarget(player);
            Poses.attack(spider, attack("snare"));
        }, 17, 28, 40, 50);
        double z = context.computeOnClient(client -> client.player.getZ());
        if (z > 6) {
            throw new AssertionError("The player should have been hauled in from 9.5, but is at " + z);
        }
    }

    private static void cutAfter(WebSpider spider, int ticks) {
        Later.run(ticks, () -> {
            LivingEntity player = spider.level().getServer().getPlayerList().getPlayers().getFirst();
            spider.level().getEntities(spider, spider.getBoundingBox().inflate(12), SilkThread.class::isInstance)
                    .forEach(thread -> thread.hurtServer((ServerLevel) spider.level(), player.damageSources().mobAttack(player), 1));
        });
    }

    private static Attack attack(String name) {
        return WebSpiderModule.TYPE.attacks().stream().filter(attack -> attack.name().equals(name)).findFirst().orElseThrow();
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }

    /**
     * Puts a new spider and a villager on the stage and lets it begin.
     *
     * @param camera where the feet of the camera are and where it looks, as in the command {@code tp}
     * @param ticks  when to take the pictures, counted from the beginning
     */
    private void scene(String name, String camera, boolean rare, Consumer<WebSpider> begin, int... ticks) {
        command("kill @e[type=!minecraft:player]");
        command("tp @p " + camera);
        // Until the old ones have fallen over, and their smoke is gone.
        context.waitTicks(60);
        command("kill @e[type=minecraft:item]");
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            Mob villager = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
            villager.removeFreeWill();
            villager.snapTo(0.5, Y, 0.5 + AWAY, 180, 0);
            WebSpider spider = WebSpiderModule.TYPE.entity().create(level, EntitySpawnReason.COMMAND);
            // Without goals it carries out what it is told, and nothing else.
            spider.removeFreeWill();
            spider.setBeastLevel(3);
            spider.setRare(rare);
            spider.snapTo(0.5, Y, 0.5, 0, 0);
            spider.setYHeadRot(0);
            spider.setYBodyRot(0);
            spider.setPersistenceRequired();
            level.addFreshEntity(spider);
            level.addFreshEntity(villager);
            spider.setTarget(villager);
            begin.accept(spider);
        });
        int now = 0;
        for (int tick : ticks) {
            context.waitTicks(tick - now);
            now = tick;
            sheet.shoot(name + ", tick " + tick);
        }
    }
}
