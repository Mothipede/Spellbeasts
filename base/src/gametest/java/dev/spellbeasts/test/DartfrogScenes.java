package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.dartfrog.Dartfrog;
import dev.spellbeasts.beast.dartfrog.DartfrogModule;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;

/**
 * The Dartfrog's attacks on a pig, with the tongue at its real length, the darts and the bones in the air. Writes
 * {@code build/pictures/dart_frog_scenes.png}, one row for each attack.
 */
public final class DartfrogScenes implements FabricClientGameTest {
    /** The attack by its number, the distance of the pig, and the ticks at which a picture is taken. */
    private record Scene(int attack, double away, int... ticks) {
    }

    private static final List<Scene> SCENES = List.of(
            new Scene(6, 8, 12, 17, 19, 22, 30, 38, 41, 44),
            new Scene(0, 7, 14, 17, 19, 25),
            new Scene(1, 6, 12, 18, 26, 32),
            new Scene(2, 2.5, 11, 14, 17, 24),
            new Scene(3, 6, 12, 30, 40, 56),
            new Scene(4, 2, 10, 15, 22, 26),
            new Scene(5, 5, 20, 27, 33, 40));

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("dart_frog")) {
            return;
        }
        Sheet sheet = new Sheet(context, "dart_frog_scenes", 480, 300);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            command(world, "gamerule minecraft:spawn_mobs false");
            command(world, "gamerule minecraft:advance_time false");
            command(world, "gamemode spectator @a");
            command(world, "time set noon");
            command(world, "tp @p 7.5 -58.5 4.5 facing 0.5 -59.8 4");
            List<Attack> attacks = DartfrogModule.TYPE.attacks();
            for (Scene scene : SCENES) {
                command(world, "kill @e[type=!minecraft:player]");
                context.waitTicks(40);
                Attack attack = attacks.get(scene.attack);
                world.getServer().runOnServer(server -> begin(server.overworld(), attack, scene.away));
                int now = 0;
                for (int tick : scene.ticks) {
                    context.waitTicks(tick - now);
                    now = tick;
                    sheet.shoot(attack.name() + ", tick " + tick);
                }
            }
        }
        sheet.save();
    }

    /** Puts a pig and a frog on the stage. A rare one, for the attacks that only it has. */
    private static void begin(ServerLevel level, Attack attack, double away) {
        Pig pig = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
        pig.removeFreeWill();
        pig.snapTo(0.5, -60, 0.5 + away, 180, 0);
        Dartfrog frog = new Dartfrog(DartfrogModule.TYPE.entity(), level) {
            @Override
            protected void registerGoals() {
            }
        };
        frog.setBeastLevel(3);
        frog.setRare(DartfrogModule.TYPE.rareAttacks().contains(attack));
        frog.snapTo(0.5, -60, 0.5, 0, 0);
        frog.setYHeadRot(0);
        frog.setYBodyRot(0);
        frog.setPersistenceRequired();
        level.addFreshEntity(frog);
        level.addFreshEntity(pig);
        // Or the first blow would be the last picture of it.
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        pig.setHealth(200);
        frog.setTarget(pig);
        Poses.attack(frog, attack);
    }

    private static void command(TestSingleplayerContext world, String command) {
        world.getServer().runCommand(command);
    }
}
