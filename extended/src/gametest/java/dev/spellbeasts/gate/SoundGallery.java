package dev.spellbeasts.gate;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.colosseum.ColosseumModule;
import dev.spellbeasts.colosseum.Island;
import dev.spellbeasts.test.SoundLog;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Plays our sounds one after the other, in front of whoever or whatever makes them, and films that. {@code art/sounds/gallery.py}
 * writes the list, and puts the names under the pictures afterwards. Only with {@code -Pbeast=heard_<name of the list>}.
 */
public final class SoundGallery implements FabricClientGameTest {
    private static final String NAME = "heard_";
    private static final BlockPos MIDDLE = new BlockPos(0, -60, 0);
    private static final List<String> SWIMMERS = List.of("squid", "riptail", "lure_angler");
    private static final double ISLAND_FROM = 46;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    /** Where the camera stands. */
    private Vec3 eye = Vec3.ZERO;

    /** One line of the list: what to look at, which sound, for how many ticks and how high. */
    private record Sound(String scene, String event, int ticks, float pitch) {
        private static Sound of(String line) {
            String[] parts = line.split(" ");
            return new Sound(parts[0], parts[1], Integer.parseInt(parts[2]), Float.parseFloat(parts[3]));
        }
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        String asked = System.getProperty("spellbeasts.beast", "");
        if (!asked.startsWith(NAME)) {
            return;
        }
        this.context = context;
        List<Sound> sounds = read(Path.of(System.getProperty("spellbeasts.pictures")).resolve(asked + ".plan"));
        context.runOnClient(client -> {
            if (!client.gui.hud.isHidden()) {
                client.gui.hud.toggle();
            }
        });
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            world = singleplayer;
            for (String command : List.of("gamerule spawn_mobs false", "gamerule advance_time false", "gamerule advance_weather false", "time set 3000", "gamemode spectator @a")) {
                run(command);
            }
            SoundLog log = new SoundLog(context);
            String scene = "";
            int tick = 0;
            for (Sound sound : sounds) {
                // What is heard while the next scene is put up doesn't belong in the film.
                log.tick(-1);
                if (!sound.scene.equals(scene)) {
                    scene = sound.scene;
                    show(scene);
                }
                for (int i = 0; i < sound.ticks; i++, tick++) {
                    log.tick(tick);
                    if (i == 2) {
                        play(sound);
                    }
                    context.waitTick();
                    if (tick % 2 == 0) {
                        context.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, "%s_%03d", asked, tick / 2)).withSize(960, 540).disableCounterPrefix());
                    }
                }
            }
            log.save(context, asked);
        }
    }

    private static List<Sound> read(Path list) {
        try {
            return Files.readAllLines(list).stream().map(Sound::of).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void play(Sound sound) {
        if (sound.event.equals("island." + sound.scene.replace("island:", ""))) {
            // The game plays it itself when the island goes.
            run("spellbeasts colosseum island " + sound.scene.replace("island:", "") + " 0");
            return;
        }
        SoundEvent event = BuiltInRegistries.SOUND_EVENT.getValue(Spellbeasts.id(sound.event));
        context.runOnClient(client -> client.level.playLocalSound(eye.x, eye.y, eye.z, event, SoundSource.MASTER, 1, sound.pitch, false));
    }

    private void show(String scene) {
        String what = scene.substring(scene.indexOf(':') + 1);
        if (scene.startsWith("island:")) {
            Vec3 heart = Island.valueOf(what.equals("trembles") ? "FOREST" : what.toUpperCase(Locale.ROOT)).heart();
            Vec3 out = heart.subtract(ColosseumModule.MIDDLE).multiply(1, 0, 1).normalize();
            run("execute as @a at @s run spellbeasts colosseum");
            look(heart.subtract(out.scale(ISLAND_FROM)).add(0, 8, 0), heart.add(0, 2, 0));
            if (what.equals("trembles")) {
                run("spellbeasts colosseum island forest 4");
            } else {
                run("spellbeasts colosseum restore");
            }
            context.waitTicks(60);
            return;
        }
        boolean isPool = SWIMMERS.contains(what);
        run("execute in minecraft:overworld run tp @a 0 -55 8");
        run("execute in minecraft:overworld run kill @e[type=!player]");
        run("execute in minecraft:overworld run fill -12 -60 -12 12 -48 12 " + (isPool ? "glass" : "air"));
        run("execute in minecraft:overworld run fill -12 -61 -12 12 -61 12 grass_block");
        if (isPool) {
            run("execute in minecraft:overworld run fill -11 -60 -11 11 -49 11 water");
            run("effect give @a conduit_power infinite 0 true");
        }
        if (scene.startsWith("entity:")) {
            double size = world.getServer().computeOnServer(server -> put(server.overworld(), what));
            look(new Vec3(1.2 + size * 0.55, -60 + size * 0.45 + 0.8, 1.6 + size * 1.15), new Vec3(0.5, -60 + size * 0.28, 0.5));
        } else if (scene.equals("portal")) {
            world.getServer().runOnServer(server -> {
                Gate.build(server.overworld(), MIDDLE);
                Gate.open(server.overworld(), MIDDLE);
            });
            look(new Vec3(3.6, -56.6, 5), new Vec3(0.5, -60, 0.5));
        } else {
            run("setblock 0 -60 0 " + (what.contains(":") ? what : "spellbeasts:" + what));
            if (what.equals("red_wax")) {
                run("fill -2 -60 -3 2 -59 -1 spellbeasts:red_wax");
                run("fill -1 -58 -3 1 -58 -2 spellbeasts:red_wax");
            }
            look(new Vec3(2.1, -58.2, 3), new Vec3(0.5, -59.5, 0.5));
        }
        context.waitTicks(25);
    }

    /** @return its height or its width, whichever is more */
    private static double put(ServerLevel level, String what) {
        Entity entity = BuiltInRegistries.ENTITY_TYPE.getValue(Spellbeasts.id(what)).create(level, EntitySpawnReason.COMMAND);
        entity.snapTo(0.5, SWIMMERS.contains(what) ? -59 : -60, 0.5, 0, 0);
        if (entity instanceof Fighter fighter) {
            fighter.setBeastLevel(3);
            fighter.setNoAi(true);
            fighter.setPersistenceRequired();
        }
        if (entity instanceof LivingEntity living) {
            living.setYBodyRot(0);
            living.setYHeadRot(0);
        }
        entity.setSilent(true);
        entity.setNoGravity(true);
        level.addFreshEntity(entity);
        return Math.max(entity.getBbHeight(), entity.getBbWidth());
    }

    private void look(Vec3 from, Vec3 to) {
        eye = from;
        run(String.format(Locale.ROOT, "tp @a %.3f %.3f %.3f facing %.3f %.3f %.3f", from.x, from.y - 1.62, from.z, to.x, to.y, to.z));
        context.waitTicks(5);
        world.getConnection().waitForChunksRender(false, 20 * 30);
    }

    private void run(String command) {
        world.getServer().runCommand(command);
    }
}
