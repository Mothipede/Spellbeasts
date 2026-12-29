package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.leadtoad.Leadtoad;
import dev.spellbeasts.beast.leadtoad.LeadtoadModule;
import dev.spellbeasts.util.Later;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * Pictures of what the shared ones can't show, because there the beast doesn't act: its attacks on a villager, being batted
 * away, and enemies in a pile. In a cave of the Nether, with its own light and fog. Writes
 * {@code build/pictures/leadtoad_scenes.png}, one row for each scene.
 */
public final class LeadtoadScenes implements FabricClientGameTest {
    /** The floor of the cave that the pictures are taken in. */
    private static final int Y = 60;
    /** How far the villager stands from the toad. */
    private static final int AWAY = 5;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;

    @Override
    public void runTest(ClientGameTestContext testContext) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("leadtoad")) {
            return;
        }
        context = testContext;
        sheet = new Sheet(context, "leadtoad_scenes", 480, 360);
        try (TestSingleplayerContext created = context.worldBuilder().create()) {
            world = created;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("gamemode spectator @a");
            // So that the pictures show more than its glow.
            command("effect give @a minecraft:night_vision infinite 0 true");
            command("execute in minecraft:the_nether run tp @p 0 " + (Y + 2) + " 6 180 0");
            context.waitTicks(40);
            command("fill -14 " + Y + " -14 14 " + (Y + 22) + " 14 air");
            command("fill -14 " + (Y - 2) + " -14 14 " + (Y - 1) + " 14 netherrack");
            // As bright as beside a lake of lava.
            for (String at : List.of("-5 64 2", "5 64 2", "0 64 9", "0 64 -5")) {
                command("setblock " + at + " light[level=12]");
            }
            world.getConnection().waitForChunksRender();
            List<Attack> attacks = LeadtoadModule.TYPE.attacks();
            String side = "6 61.5 2.5 facing 0.5 60.5 2.5";
            scene("hop", side, toad -> Poses.attack(toad, attacks.get(0)), 12, 17, 24, 33);
            // A few steps behind the villager, who is about to be hit.
            scene("high hop", "3 61 10 facing 0.5 61 5.5", toad -> Poses.attack(toad, attacks.get(1)), 26, 40, 52, 65);
            scene("tongue", side, toad -> Poses.attack(toad, attacks.get(2)), 10, 15, 18, 26);
            scene("heavy", "5 62 5 facing 0.5 60.5 1.5", toad -> Poses.attack(toad, attacks.get(3)), 15, 35, 55, 67);
            scene("quake", "5 62.5 7 facing 0.5 60.5 1.5", toad -> {
                toad.setRare(true);
                Poses.attack(toad, attacks.get(4));
            }, 10, 16, 21, 27, 36, 47, 52, 58);
            scene("lash", "5 63 6 facing 0.5 60.5 1", toad -> {
                toad.setRare(true);
                Poses.attack(toad, attacks.get(5));
            }, 7, 10, 13, 16, 19, 24, 30, 36, 41, 45, 48, 54);
            scene("batted", "7 62 5.5 facing 0.5 60.5 5.5", toad -> {
                Poses.attack(toad, attacks.get(0));
                Later.run(18, () -> {
                    ServerPlayer player = toad.level().getServer().getPlayerList().getPlayers().getFirst();
                    // It flies where the player looks, but only for the server, so the camera stays as it is.
                    player.setYRot(0);
                    toad.hurtServer(player.level(), player.damageSources().playerAttack(player), 4);
                });
            }, 17, 22, 28, 50);
            scene("pile", "0.5 62 8 facing 0.5 60.5 0.5", toad -> {
                ServerPlayer player = toad.level().getServer().getPlayerList().getPlayers().getFirst();
                player.setItemInHand(InteractionHand.MAIN_HAND, Fixtures.with(Items.IRON_SWORD, LeadtoadModule.TYPE, 3));
                Mob middle = husk(player.level(), 0.5, 0.5);
                husk(player.level(), 3.7, 0.5);
                husk(player.level(), -2.7, 1.5);
                husk(player.level(), 0.5, -2.7);
                toad.getTarget().discard();
                toad.discard();
                Later.run(10, () -> middle.hurtServer(player.level(), player.damageSources().playerAttack(player), 1));
            }, 9, 13, 18, 30);
            dragged(attacks.get(3));
        }
        sheet.save();
    }

    /** The heavy stamp as the player sees it who is dragged in by it, and proof that this works on a real client. */
    private void dragged(Attack heavy) {
        command("gamemode survival @a");
        scene("dragged", "0.5 60 5.5 facing 0.5 60 0.5", toad -> {
            toad.getTarget().discard();
            Poses.attack(toad, heavy);
        }, 20, 40, 60);
        double z = context.computeOnClient(client -> client.player.getZ());
        if (z > 3.5) {
            throw new AssertionError("The player should have been dragged from 5.5 to 2, but is at " + z);
        }
    }

    /** In the Nether. */
    private void command(String command) {
        world.getServer().runCommand("execute in minecraft:the_nether run " + command);
    }

    /** An enemy that stands where it is. */
    private static Mob husk(ServerLevel level, double x, double z) {
        Mob husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
        husk.removeFreeWill();
        husk.snapTo(x, Y, z, 0, 0);
        level.addFreshEntity(husk);
        return husk;
    }

    /**
     * Puts a new Leadtoad and a villager on the stage and lets it begin.
     *
     * @param camera where the feet of the camera are and where it looks, as in the command {@code tp}
     * @param ticks  when to take the pictures, counted from the beginning
     */
    private void scene(String name, String camera, Consumer<Leadtoad> begin, int... ticks) {
        command("kill @e[type=!minecraft:player]");
        command("tp @p " + camera);
        // Until the old ones have fallen over, and their smoke is gone.
        context.waitTicks(60);
        command("kill @e[type=minecraft:item]");
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.getLevel(Level.NETHER);
            Mob villager = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
            villager.removeFreeWill();
            villager.snapTo(0.5, Y, 0.5 + AWAY, 180, 0);
            // Without goals it carries out what it is told, and nothing else.
            Leadtoad toad = new Leadtoad(LeadtoadModule.TYPE.entity(), level) {
                @Override
                protected void registerGoals() {
                }
            };
            toad.setBeastLevel(3);
            toad.snapTo(0.5, Y, 0.5, 0, 0);
            toad.setYHeadRot(0);
            toad.setYBodyRot(0);
            toad.setPersistenceRequired();
            level.addFreshEntity(toad);
            level.addFreshEntity(villager);
            toad.setTarget(villager);
            begin.accept(toad);
        });
        int now = 0;
        for (int tick : ticks) {
            context.waitTicks(tick - now);
            now = tick;
            sheet.shoot(name + ", tick " + tick);
        }
    }
}
