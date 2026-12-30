package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.boss.ArenaLecternBlockEntity;
import dev.spellbeasts.boss.BossTests;
import dev.spellbeasts.boss.longthunder.LongThunder;
import dev.spellbeasts.boss.longthunder.LongThunderModule;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Pictures of Long Thunder's marks from above, and of its song as a player sees it, at noon and in a rainy night. Written
 * to {@code build/pictures/long_thunder_scenes.png}.
 */
public final class LongThunderScenes implements FabricClientGameTest {
    /** Where the command puts the lectern for a player who stands at 0, -60, 0 and looks to the south. */
    private static final BlockPos LECTERN = new BlockPos(0, -60, 3);
    /** Longer than two songs are ever apart. */
    private static final int LONGEST_PAUSE = 1000;

    private static final Attack BALLS = LongThunderModule.TYPE.attacks().getLast();

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("long_thunder")) {
            return;
        }
        this.context = context;
        sheet = new Sheet(context, "long_thunder_scenes", 480, 270);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("gamerule minecraft:advance_time false");
            command("gamerule minecraft:advance_weather false");
            command("gamerule minecraft:send_command_feedback false");
            command("time set noon");
            command("gamemode creative @a");
            command("tp @p 0.5 -60 0.5 facing 0.5 -58.4 5");
            command("execute as @p at @s run spellbeasts boss long_thunder");
            context.waitTicks(40);
            context.runOnClient(client -> client.gui.hud.toggle());
            command("gamemode survival @a");
            command("effect give @p resistance infinite 4 true");
            world.getServer().runOnServer(server -> BossTests.wake(lectern(server.overworld()), server.getPlayerList().getPlayers().getFirst()));
            context.waitTicks(BossTests.WAKING);
            scenes("noon");
            command("time set midnight");
            command("weather thunder");
            context.waitTicks(130);
            scenes("rainy night");
        }
        sheet.save();
    }

    private void scenes(String label) {
        for (Attack attack : LongThunderModule.TYPE.attacks()) {
            switch (attack.name()) {
                case "volley", "spokes" -> attack(label, attack, attack.windUp() - 5, attack.windUp() + 3);
                case "spear_dive" -> attack(label, attack, attack.windUp() - 5, attack.windUp() + attack.active() + 5);
                default -> {
                }
            }
        }
        // The balls need a living victim, so this one is seen by it.
        world.getServer().runOnServer(server -> Poses.idle(bird(server.overworld())));
        command("tp @p -2.5 -60 0.5 facing -2.5 -58 10.5");
        context.waitTick();
        world.getServer().runOnServer(server -> {
            LongThunder bird = bird(server.overworld());
            Vec3 there = lectern(server.overworld()).arena().standAt(3, 1, -7);
            bird.snapTo(there.x, there.y, there.z, 180, 0);
            bird.setTarget(server.getPlayerList().getPlayers().getFirst());
            Poses.attack(bird, BALLS);
        });
        for (int i = 1; i <= 2; i++) {
            context.waitTicks(BALLS.windUp());
            sheet.shoot(label + ": ball_lightning " + i);
        }
        context.waitTicks(BALLS.length());
        for (int i = 0; i < LONGEST_PAUSE && !isSinging(); i++) {
            context.waitTick();
        }
        // By the door, where the whole roof and all clouds are in view.
        command("tp @p 0.5 -60 -9.5 facing 0.5 -57.5 3.5");
        for (int note = 1; note <= 3; note++) {
            waitForCloud(true);
            context.waitTicks(2);
            sheet.shoot(label + ": note " + note);
            waitForCloud(false);
        }
        context.waitTicks(12);
        sheet.shoot(label + ": your turn");
        command("tp @p 0.5 -60 1.5 facing -5.5 -54 -2.5");
        for (boolean isLit : new boolean[] {false, true}) {
            command("setblock -6 -54 -3 spellbeasts:storm_cloud[number=3,lit=" + isLit + "]");
            context.waitTicks(5);
            sheet.shoot(label + ": cloud from below, " + (isLit ? "lit" : "dark"));
        }
        command("setblock -6 -54 -3 spellbeasts:storm_cloud[number=3]");
        command("setblock -6 -60 -3 spellbeasts:storm_rod[number=3,raised=true]");
        command("tp @p -3 -60 -6.5 facing -5.5 -59.5 -2.5");
        context.waitTicks(5);
        sheet.shoot(label + ": raised rod");
        // Until it is done with this song.
        context.waitTicks(200);
    }

    /** Until one of the clouds is lit, or until none is. */
    private void waitForCloud(boolean lit) {
        for (int i = 0; i < 40 && lit != world.getServer().computeOnServer(server -> List.of(new BlockPos(6, 6, 6), new BlockPos(6, 6, -6),
                new BlockPos(-6, 6, 6), new BlockPos(-6, 6, -6)).stream().anyMatch(cloud ->
                        server.overworld().getBlockState(LECTERN.offset(cloud)).getLightEmission() > 0)); i++) {
            context.waitTick();
        }
    }

    /** Attacks the player, who leaves the body behind just before the first picture and flies up to look down. */
    private void attack(String label, Attack attack, int before, int after) {
        world.getServer().runOnServer(server -> {
            LongThunder bird = bird(server.overworld());
            Vec3 there = lectern(server.overworld()).arena().standAt(3, 1, -7);
            Poses.idle(bird);
            bird.snapTo(there.x, there.y, there.z, 0, 0);
            bird.setTarget(server.getPlayerList().getPlayers().getFirst());
        });
        command("tp @p -2.5 -60 2.5 facing -2.5 -59 10.5");
        // One tick alone, so that the marks of an earlier attack are gone.
        context.waitTick();
        world.getServer().runOnServer(server -> Poses.attack(bird(server.overworld()), attack));
        context.waitTicks(before - 4);
        command("gamemode spectator @a");
        command("tp @p 5.5 -53 -7.5 facing 0.5 -60 4.5");
        context.waitTicks(4);
        sheet.shoot(label + ": " + attack.name() + ", wind-up");
        context.waitTicks(after - before);
        sheet.shoot(label + ": " + attack.name());
        command("gamemode survival @a");
        context.waitTicks(attack.length() - after);
    }

    private boolean isSinging() {
        return world.getServer().computeOnServer(server -> bird(server.overworld()).isSinging());
    }

    private static LongThunder bird(ServerLevel level) {
        return (LongThunder) lectern(level).boss();
    }

    private static ArenaLecternBlockEntity lectern(ServerLevel level) {
        return (ArenaLecternBlockEntity) level.getBlockEntity(LECTERN);
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }
}
