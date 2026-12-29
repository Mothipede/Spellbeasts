package dev.spellbeasts.test;

import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.rockbeetle.RockBeetle;
import dev.spellbeasts.beast.rockbeetle.RockBeetleModule;
import dev.spellbeasts.util.Later;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;

/**
 * Pictures of what the shared ones can't show, because there the beast doesn't act: the Gritbeetle's attacks on a villager, with
 * its stones, and how it chokes. In a cave of deepslate. Writes {@code build/pictures/rock_beetle_scenes.png}, one row for each.
 */
public final class RockBeetleScenes implements FabricClientGameTest {
    /** The floor of the cave that the pictures are taken in. */
    private static final int Y = -60;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;

    @Override
    public void runTest(ClientGameTestContext testContext) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("rock_beetle")) {
            return;
        }
        context = testContext;
        sheet = new Sheet(context, "rock_beetle_scenes", 480, 360);
        try (TestSingleplayerContext created = context.worldBuilder().create()) {
            world = created;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("gamemode spectator @a");
            // So that the pictures show more than its glow.
            command("effect give @a minecraft:night_vision infinite 0 true");
            command("tp @p 0 " + (Y + 2) + " 6 180 0");
            context.waitTicks(20);
            command("fill -12 " + (Y - 2) + " -12 12 " + (Y + 8) + " 12 deepslate");
            command("fill -11 " + Y + " -11 11 " + (Y + 6) + " 11 air");
            for (String at : List.of("-6 -56 2", "6 -56 2", "0 -56 9", "0 -56 -6")) {
                command("setblock " + at + " light[level=11]");
            }
            world.getConnection().waitForChunksRender();
            String side = "7 -59 3 facing 0.5 -59.5 2.5";
            scene("bite", 3, false, "5 -59 3 facing 0.5 -59.5 1.5", "bite", 11, 15, 19, 26);
            scene("spew", 7, false, side, "spew", 6, 22, 33, 38);
            scene("rush", 6, false, side, "rush", 14, 20, 25, 34);
            scene("choking", 3, false, "4 -59 4.5 facing 0.5 -59.5 1.5", "spew", beetle -> Later.run(20, () -> beetle.open(50)), 19, 25, 35, 45);
            scene("rockfall", 6, true, "8 -58 5 facing 0.5 -58.5 3.5", "rockfall", 20, 36, 52, 64);
            scene("rampage", 7, true, side, "rampage", 17, 25, 38, 60);
            scene("shatter", 4, true, "5 -57.5 5 facing 0.5 -59.5 1", "shatter", 4, 22, 28, 40);
            // Its next meal, with a bare back.
            scene("regrowing", 6, true, "5 -57.5 5 facing 0.5 -59.5 1", "shatter", beetle -> Later.run(55, () ->
                    Poses.attack(beetle, RockBeetleModule.TYPE.attacks().get(1))), 50, 80, 95, 110);
        }
        sheet.save();
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }

    private void scene(String name, int away, boolean rare, String camera, String attack, int... ticks) {
        scene(name, away, rare, camera, attack, beetle -> { }, ticks);
    }

    /**
     * Puts a new RockBeetle and a villager on the stage and lets it begin its attack.
     *
     * @param away   how far the villager stands from the beetle
     * @param camera where the feet of the camera are and where it looks, as in the command {@code tp}
     * @param then   what else happens
     * @param ticks  when to take the pictures, counted from the beginning
     */
    private void scene(String name, int away, boolean rare, String camera, String attack, Consumer<RockBeetle> then, int... ticks) {
        command("kill @e[type=!minecraft:player]");
        command("tp @p " + camera);
        // Until the old ones have fallen over, and their smoke is gone.
        context.waitTicks(60);
        command("kill @e[type=minecraft:item]");
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            Mob villager = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
            villager.removeFreeWill();
            villager.snapTo(0.5, Y, 0.5 + away, 180, 0);
            // Without goals it carries out what it is told, and nothing else.
            RockBeetle beetle = new RockBeetle(RockBeetleModule.TYPE.entity(), level) {
                @Override
                protected void registerGoals() {
                }
            };
            beetle.setBeastLevel(3);
            beetle.setRare(rare);
            beetle.snapTo(0.5, Y, 0.5, 0, 0);
            beetle.setYHeadRot(0);
            beetle.setYBodyRot(0);
            beetle.setPersistenceRequired();
            level.addFreshEntity(beetle);
            level.addFreshEntity(villager);
            beetle.setTarget(villager);
            Poses.attack(beetle, RockBeetleModule.TYPE.attacks().stream().filter(one -> one.name().equals(attack)).findFirst().orElseThrow());
            then.accept(beetle);
        });
        int now = 0;
        for (int tick : ticks) {
            context.waitTicks(tick - now);
            now = tick;
            sheet.shoot(name + ", tick " + tick);
        }
    }
}
