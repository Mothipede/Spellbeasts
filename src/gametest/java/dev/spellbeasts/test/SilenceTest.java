package dev.spellbeasts.test;

import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.hushmoth.Hushmoth;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import java.lang.reflect.Method;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;

/**
 * What the player hears and sees while a Hushmoth is near: the world grows quiet, and always comes back. Takes pictures of the
 * fight through the player's eyes, {@code build/pictures/hushmoth_*.png}. Runs before {@link Pictures}, which hides the HUD.
 */
public final class SilenceTest implements FabricClientGameTest {
    private static final double X = 0.5;
    private static final double Y = -60;
    private static final double Z = 0.5;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("hushmoth")) {
            return;
        }
        this.context = context;
        context.runOnClient(client -> client.options.showSubtitles().set(true));
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            buildCave();
            world.getConnection().waitForChunksRender();
            expectVolume(1, "before anything has happened");

            Hushmoth[] moth = {spawn(3, Z - 3, true)};
            context.waitTicks(45);
            expectVolume(0.15F, "with a moth 3 blocks behind");
            picture("silence");
            world.getServer().runOnServer(server -> Poses.attack(moth[0], moth[0].beastType().attacks().getFirst()));
            context.waitTicks(14);
            picture("heartbeat");
            look(180);
            context.waitTicks(25);
            expectVolume(1, "while the player looks at it");

            // Every way in which it can be gone at once.
            look(0);
            context.waitTicks(45);
            expectVolume(0.15F, "with the moth behind again");
            world.getServer().runOnServer(server -> moth[0].discard());
            context.waitTicks(25);
            expectVolume(1, "after the moth is gone");

            moth[0] = spawn(3, Z - 3, true);
            context.waitTicks(45);
            command("execute in minecraft:the_end run tp @p 100 60 0");
            context.waitTicks(60);
            expectVolume(1, "in another dimension");
            command("execute in minecraft:overworld run tp @p " + X + " " + Y + " " + Z + " 0 0");
            context.waitTicks(40);
            // It was saved in the meantime and is a new object now, without prey. Its AI is off, so it can't look for any.
            moth[0] = findMoth();
            context.waitTicks(45);
            expectVolume(0.15F, "back in the cave");
            command("damage @p 1000 minecraft:generic_kill");
            context.waitTicks(25);
            expectVolume(1, "after the player has died");
            context.runOnClient(client -> client.player.respawn());
            context.waitTicks(20);
            command("tp @p " + X + " " + Y + " " + Z + " 180 5");
            clearMoths();

            fightPictures(moth);
            look(0);
            moth[0] = spawn(3, Z - 3, true);
            context.waitTicks(45);
            expectVolume(0.15F, "just before leaving the world");
        }
        context.waitTicks(5);
        expectVolume(1, "in the menu");
        context.runOnClient(client -> {
            if (client.options.getSoundSourceVolume(SoundSource.AMBIENT) != 1) {
                throw new AssertionError("The player's own settings changed");
            }
        });
    }

    /** Frozen, shaking off its dust, and falling apart into two false moths. */
    private void fightPictures(Hushmoth[] moth) {
        moth[0] = spawn(5, Z - 4, false);
        context.waitTicks(20);
        picture("frozen");
        world.getServer().runOnServer(server -> moth[0].setHealth(moth[0].getMaxHealth() / 5));
        context.waitFor(client -> clientMoth(client) != null && clientMoth(client).shownAttack() != null, 200);
        context.waitTicks(11);
        picture("cloud_wind_up");
        context.waitFor(client -> clientMoth(client) != null && clientMoth(client).isDust(), 200);
        context.waitTicks(4);
        picture("dust");
        context.waitTicks(10);
        picture("false_moths");
        clearMoths();
        context.waitTicks(30);
    }

    private static Hushmoth clientMoth(Minecraft client) {
        return client.level.getEntitiesOfClass(Hushmoth.class, client.player.getBoundingBox().inflate(20), moth -> !moth.isFalseMoth())
                .stream().findFirst().orElse(null);
    }

    private void buildCave() {
        command("gamerule minecraft:spawn_mobs false");
        command("gamerule minecraft:show_death_messages false");
        command("fill -8 -61 -8 8 -52 8 minecraft:deepslate hollow");
        command("fill -8 -61 -8 8 -61 8 minecraft:moss_block");
        for (String pos : new String[] {"-4 -53 -5", "3 -53 -6", "5 -53 3", "-5 -53 4"}) {
            command("setblock " + pos + " minecraft:shroomlight");
        }
        // A little more light on the moth, from a block that can't be seen.
        command("setblock 0 -57 -2 minecraft:light");
        for (String pos : new String[] {"-3 -60 -5", "4 -60 -4", "-5 -60 5", "3 -60 6"}) {
            command("setblock " + pos + " minecraft:pointed_dripstone[vertical_direction=up]");
        }
        command("gamemode survival @p");
        command("tp @p " + X + " " + Y + " " + Z + " 0 0");
        context.waitTicks(20);
    }

    private Hushmoth spawn(int level, double z, boolean still) {
        return world.getServer().computeOnServer(server -> {
            ServerLevel overworld = server.overworld();
            Hushmoth moth = HushmothModule.TYPE.entity().create(overworld, EntitySpawnReason.COMMAND);
            moth.snapTo(X, Y + 0.7, z, 0, 0);
            moth.setYHeadRot(0);
            moth.setBeastLevel(level);
            moth.setNoAi(still);
            moth.setPersistenceRequired();
            overworld.addFreshEntity(moth);
            moth.setTarget(server.getPlayerList().getPlayers().getFirst());
            return moth;
        });
    }

    /** Removes them all, also those that were saved and loaded again and are other objects now. */
    private void clearMoths() {
        world.getServer().runOnServer(server -> {
            var cave = server.getPlayerList().getPlayers().getFirst().getBoundingBox().inflate(20);
            server.overworld().getEntitiesOfClass(Hushmoth.class, cave).forEach(Hushmoth::discard);
        });
    }

    /** The moth in the cave, with the player as its prey. */
    private Hushmoth findMoth() {
        return world.getServer().computeOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            Hushmoth moth = server.overworld().getEntitiesOfClass(Hushmoth.class, player.getBoundingBox().inflate(10)).getFirst();
            moth.setTarget(player);
            return moth;
        });
    }

    private void look(float yaw) {
        context.getInput().lookAt(yaw, 5);
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }

    private void picture(String name) {
        context.takeScreenshot(TestScreenshotOptions.of("hushmoth_" + name).disableCounterPrefix().withSize(854, 480)
                .withDestinationDir(Path.of(System.getProperty("spellbeasts.pictures"))));
    }

    /** Asks the sound engine itself, which also proves that the mixin is at work. */
    private void expectVolume(float expected, String when) {
        context.runOnClient(client -> {
            for (SoundSource source : new SoundSource[] {SoundSource.AMBIENT, SoundSource.PLAYERS}) {
                float volume = volume(client, source);
                float right = source == SoundSource.PLAYERS ? 1 : expected;
                if (Math.abs(volume - right) > 0.03F) {
                    throw new AssertionError("Volume of " + source + " " + when + ": expected " + right + ", got " + volume);
                }
            }
        });
    }

    /** How loud a sound from this source is right now, 1 for as loud as it was made. */
    public static float volume(Minecraft client, SoundSource source) {
        try {
            var field = SoundManager.class.getDeclaredField("soundEngine");
            field.setAccessible(true);
            Method method = SoundEngine.class.getDeclaredMethod("calculateVolume", float.class, SoundSource.class);
            method.setAccessible(true);
            return (float) method.invoke(field.get(client.getSoundManager()), 1F, source);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
