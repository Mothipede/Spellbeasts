package dev.spellbeasts.colosseum;

import dev.spellbeasts.client.colosseum.ColosseumSky;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.phys.Vec3;

/**
 * Looks at the colosseum: "-Pbeast=colosseum" from all sides, "-Pbeast=colosseum_islands" at each island,
 * whole and breaking (with "_looks" at the end only whole), and "-Pbeast=colosseum_blast" films how each blows up, seen from the
 * air behind it and from the arena, with "_forest" and so on at the end only that one.
 * "-Pbeast=colosseum_sky" shows every black hole to choose from, and "-Pbeast=colosseum_sky_film" films them.
 */
public final class ColosseumPictures implements FabricClientGameTest {
    private static final String NAME = "colosseum";
    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        String asked = System.getProperty("spellbeasts.beast", "");
        if (!asked.startsWith(NAME)) {
            return;
        }
        this.context = context;
        context.runOnClient(client -> {
            client.options.renderDistance().set(14);
            client.options.fov().set(75);
            client.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            if (!client.gui.hud.isHidden()) {
                client.gui.hud.toggle();
            }
        });
        try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
            world = singleplayer;
            run("gamemode spectator @a");
            run("execute as @a at @s run spellbeasts colosseum");
            context.waitTicks(100);
            switch (asked.substring(NAME.length())) {
                case "" -> allSides();
                case "_islands", "_islands_looks" -> islands();
                case "_sky" -> skies(false);
                case "_sky_film" -> skies(true);
                case "_blast" -> List.of(Island.values()).forEach(this::blast);
                default -> blast(Island.valueOf(asked.substring((NAME + "_blast_").length()).toUpperCase(Locale.ROOT)));
            }
        }
    }

    private void allSides() {
        look("entrance", 0, 1.6, 75, 0, 11, 40);
        look("gate", 0, 1.6, 41, 0, 14, -44);
        look("middle_north", 0, 1.6, 6, 0, 14, -44);
        look("middle_east", 0, 1.6, 0, 44, 10, 16);
        look("middle_west", 0, 1.6, 0, -44, 12, 4);
        look("walk", -24, 1.6, -42, 10, 5, -48);
        look("floor", 0, 44, 52, 0, 0, -8);
        run("spellbeasts way_back");
        look("way_out_from_above", 0, 17, 0.1, 0, 0, 0);
        look("way_out", 0, 7, 17, 0, 0, 1);
        look("outside", 60, 34, 78, 0, 2, 0);
        look("all", 40, 60, 150, 0, 0, 0);
        look("below", -80, -30, 50, 0, 4, 0);
        look("outside_north", -60, 18, -90, 0, 12, 0);
    }

    private void islands() {
        for (Island island : Island.values()) {
            String name = island.name().toLowerCase(Locale.ROOT);
            Vec3 heart = island.heart().subtract(0.5, ColosseumModule.FLOOR, 0.5);
            Vec3 in = heart.multiply(1, 0, 1).normalize();
            Vec3 near = heart.subtract(in.scale(36)).add(in.z * 14, 14, 14);
            look(name, near.x, near.y, near.z, heart.x, heart.y + 5, heart.z);
            look(name + "_from_arena", -in.x * 12, 1.6, -in.z * 12, heart.x, heart.y * 0.8, heart.z);
            if (System.getProperty("spellbeasts.beast").endsWith("looks")) {
                continue;
            }
            Vec3 low = heart.subtract(in.scale(24)).add(0, -16, -26);
            look(name + "_below", low.x, low.y, low.z, heart.x, heart.y + 3, heart.z);
            for (int left : new int[] {6, 1}) {
                run("spellbeasts colosseum island " + name + " " + left);
                look(name + "_at_" + left, -in.x * 12, 1.6, 6, heart.x, 14, heart.z);
            }
            run("spellbeasts colosseum restore");
        }
    }

    private void skies(boolean film) {
        for (ColosseumSky.Look one : ColosseumSky.Look.values()) {
            context.runOnClient(client -> ColosseumSky.look = one);
            String name = "sky_" + one.name().toLowerCase(Locale.ROOT);
            if (!film) {
                look(name + "_arriving", 0, 1.6, 75, 0, 14, 40);
                look(name + "_arena", 0, 1.6, 20, -4, 22, -10);
                look(name + "_close", 0, 60, 75, -14, 148, -25);
                continue;
            }
            stand(0, 1.6, 75, -2, 18, 40);
            context.waitTicks(10);
            world.getConnection().waitForChunksRender(false, 20 * 30);
            long began = context.computeOnClient(client -> client.level.getGameTime());
            for (int frame = 0; frame < 100; frame++) {
                shoot(String.format(Locale.ROOT, "%s_%03d", name, frame), 1280, 720);
            }
            System.out.println("COLOSSEUM film of " + name + " took " + (context.computeOnClient(client -> client.level.getGameTime()) - began) + " ticks");
        }
    }

    private void blast(Island island) {
        String name = island.name().toLowerCase(Locale.ROOT);
        Vec3 heart = island.heart().subtract(0.5, ColosseumModule.FLOOR, 0.5);
        Vec3 out = heart.multiply(1, 0, 1).normalize();
        // From behind, because the other islands are in the way on both sides.
        Vec3 behind = heart.add(out.scale(52)).add(out.z * 24, 24, -out.x * 24);
        stand(behind.x, behind.y, behind.z, heart.x, heart.y + 2, heart.z);
        film(name, "from_the_air");
        // The Founder sits in the middle.
        stand(-out.x * 8 + out.z * 9, 1.6, -out.z * 8 - out.x * 9, heart.x, heart.y * 0.9, heart.z);
        film(name, "from_arena");
    }

    /** The last tenth of the health goes, and then the island. */
    private void film(String island, String from) {
        context.waitTicks(10);
        world.getConnection().waitForChunksRender(false, 20 * 30);
        long began = context.computeOnClient(client -> client.level.getGameTime());
        for (int frame = 0; frame < 75; frame++) {
            if (frame <= 24 && frame % 3 == 0) {
                run("spellbeasts colosseum island " + island + " " + (8 - frame / 3));
            }
            shoot(String.format(Locale.ROOT, "blast_%s_%s_%03d", island, from, frame), 960, 540);
        }
        System.out.println("COLOSSEUM film of " + island + " took " + (context.computeOnClient(client -> client.level.getGameTime()) - began) + " ticks");
        run("spellbeasts colosseum restore");
    }

    /** From one point to another, both counted from the middle of the arena's floor. */
    private void look(String name, double x, double y, double z, double toX, double toY, double toZ) {
        stand(x, y, z, toX, toY, toZ);
        context.waitTicks(8);
        world.getConnection().waitForChunksRender(false, 20 * 30);
        context.waitTicks(4);
        shoot(name, 1920, 1080);
    }

    private void stand(double x, double y, double z, double toX, double toY, double toZ) {
        double up = ColosseumModule.FLOOR;
        run(String.format(Locale.ROOT, "execute in spellbeasts:colosseum run tp @p %.2f %.2f %.2f facing %.2f %.2f %.2f",
            x + 0.5, up + y - 1.62, z + 0.5, toX + 0.5, up + toY, toZ + 0.5));
    }

    private void run(String command) {
        world.getServer().runCommand(command);
    }

    private void shoot(String name, int width, int height) {
        Path file = context.takeScreenshot(TestScreenshotOptions.of(NAME + "_" + name).disableCounterPrefix().withSize(width, height));
        try {
            Path folder = Files.createDirectories(Path.of(System.getProperty("spellbeasts.pictures")));
            Files.copy(file, folder.resolve(NAME + "_" + name + ".png"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
