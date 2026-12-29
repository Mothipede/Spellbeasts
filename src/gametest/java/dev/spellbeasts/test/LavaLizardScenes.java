package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.lavalizard.LavaLizard;
import dev.spellbeasts.beast.lavalizard.LavaLizardModule;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

/**
 * Pictures of the Slagmaw's attacks on a villager, with all their fire, in a cave of the Nether. The shared pictures show it
 * without AI, so nothing flies there. Writes {@code build/pictures/lava_lizard_scenes.png}, one row for each attack.
 */
public final class LavaLizardScenes implements FabricClientGameTest {
    private static final int Y = 60;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("lava_lizard")) {
            return;
        }
        Sheet sheet = new Sheet(context, "lava_lizard_scenes", 480, 360);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            command(world, "gamerule minecraft:spawn_mobs false");
            command(world, "gamemode spectator @a");
            command(world, "tp @p 0 62 6 180 0");
            context.waitTicks(40);
            command(world, "fill -14 60 -14 14 82 14 air");
            command(world, "fill -14 58 -14 14 59 14 netherrack");
            for (String at : List.of("-5 64 2", "5 64 2", "0 64 9", "0 64 -5")) {
                command(world, "setblock " + at + " light[level=10]");
            }
            world.getConnection().waitForChunksRender();
            int[][] ticks = {{10, 14}, {12, 17}, {14, 22, 30, 60}, {15, 27, 38, 55}, {14, 20, 27, 40}, {19, 40, 50, 66}};
            double[] away = {2.5, -2.5, 8, 5, 7, 6};
            List<Attack> attacks = LavaLizardModule.TYPE.attacks();
            for (int i = 0; i < attacks.size(); i++) {
                Attack attack = attacks.get(i);
                double distance = away[i];
                command(world, "kill @e[type=!minecraft:player]");
                command(world, "tp @p 7 62 4 facing 0.5 60.5 2.5");
                context.waitTicks(60);
                world.getServer().runOnServer(server -> begin(server.getLevel(Level.NETHER), attack, distance));
                int now = 0;
                for (int tick : ticks[i]) {
                    context.waitTicks(tick - now);
                    now = tick;
                    sheet.shoot(attack.name() + ", tick " + tick);
                }
            }
        }
        sheet.save();
    }

    /** Puts a villager and a lizard on the stage. A rare one, for the attacks that only it has. */
    private static void begin(ServerLevel level, Attack attack, double away) {
        Mob villager = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
        villager.removeFreeWill();
        villager.snapTo(0.5, Y, 0.5 + away, 180, 0);
        // Without goals it carries out what it is told, and nothing else.
        LavaLizard lizard = new LavaLizard(LavaLizardModule.TYPE.entity(), level) {
            @Override
            protected void registerGoals() {
            }
        };
        lizard.setBeastLevel(3);
        lizard.setRare(LavaLizardModule.TYPE.rareAttacks().contains(attack));
        lizard.snapTo(0.5, Y, 0.5, 0, 0);
        lizard.setYHeadRot(0);
        lizard.setYBodyRot(0);
        lizard.setPersistenceRequired();
        level.addFreshEntity(lizard);
        level.addFreshEntity(villager);
        lizard.setTarget(villager);
        Poses.attack(lizard, attack);
    }

    /** In the Nether. */
    private static void command(TestSingleplayerContext world, String command) {
        world.getServer().runCommand("execute in minecraft:the_nether run " + command);
    }
}
