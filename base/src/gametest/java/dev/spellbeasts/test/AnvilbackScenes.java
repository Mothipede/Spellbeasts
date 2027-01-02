package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.anvilback.Anvilback;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Pictures of what the shared ones can't show, because there the beast doesn't act: the stamp as the player in front of it
 * sees it, the ring, the boulder on its way, and rolling onto its back and up again. Writes
 * {@code build/pictures/anvilback_scenes.png}, one row for each scene.
 */
public final class AnvilbackScenes implements FabricClientGameTest {
    private static final Vec3 STAGE = new Vec3(0.5, -60, 0.5);
    private static final int OPEN_FOR = 30;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;

    @Override
    public void runTest(ClientGameTestContext testContext) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("anvilback")) {
            return;
        }
        context = testContext;
        sheet = new Sheet(context, "anvilback_scenes", 480, 360);
        try (TestSingleplayerContext created = context.worldBuilder().create()) {
            world = created;
            world.getConnection().waitForChunksRender();
            world.getServer().runCommand("gamerule minecraft:spawn_mobs false");
            world.getServer().runCommand("gamemode spectator @a");
            world.getServer().runCommand("time set 6000");
            List<Attack> attacks = AnvilbackModule.TYPE.attacks();
            // From the eyes of a player 3.5 blocks in front of it.
            scene("stamp", "0.5 -60 4 180 5", beast -> Poses.attack(beast, attacks.get(0)), 5, 12, 25, 35);
            scene("ring", "6 -58 4 124 22", beast -> Poses.attack(beast, attacks.get(0)), 34, 37, 40, 44);
            scene("boulder", "5 -59 7 140 12", beast -> Poses.attack(beast, attacks.get(2)), 18, 21, 24, 27);
            scene("topple", "4 -59 4 135 15", beast -> beast.open(OPEN_FOR), 2, 5, 10, OPEN_FOR + 4);
        }
        sheet.save();
    }

    /**
     * Puts a new Anvilback on the stage and lets it begin.
     *
     * @param camera where the feet of the camera are and where it looks, as in the command {@code tp}
     * @param ticks  when to take the pictures, counted from the beginning
     */
    private void scene(String name, String camera, Consumer<Anvilback> begin, int... ticks) {
        world.getServer().runCommand("kill @e[type=!minecraft:player]");
        world.getServer().runCommand("tp @p " + camera);
        // Until the old one has fallen over, and its smoke is gone.
        context.waitTicks(60);
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            // Without goals it carries out what it is told, and nothing else.
            Anvilback beast = new Anvilback(AnvilbackModule.TYPE.entity(), level) {
                @Override
                protected void registerGoals() {
                }
            };
            beast.setBeastLevel(3);
            beast.snapTo(STAGE, 0, 0);
            beast.setYHeadRot(0);
            beast.setYBodyRot(0);
            beast.setPersistenceRequired();
            level.addFreshEntity(beast);
            begin.accept(beast);
        });
        int now = 0;
        for (int tick : ticks) {
            context.waitTicks(tick - now);
            now = tick;
            sheet.shoot(name + ", tick " + tick);
        }
    }
}
