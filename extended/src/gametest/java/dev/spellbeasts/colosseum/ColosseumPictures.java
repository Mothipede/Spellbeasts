package dev.spellbeasts.colosseum;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.phys.Vec3;

/**
 * Looks at the colosseum: "-Pbeast=colosseum" from all sides, "-Pbeast=colosseum_islands" at each island,
 * whole and breaking (with "_looks" at the end only whole), and "-Pbeast=colosseum_blast_own" or "..._tnt" films how one blows up, twenty pictures for each second.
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
                case "_blast_own" -> blast("own");
                case "_blast_tnt" -> blast("tnt");
                default -> throw new IllegalArgumentException(asked);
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

    /** From inside the arena, as a player sees it: the last tenth of the health goes, and then the island. */
    private void blast(String kind) {
        run("spellbeasts colosseum explosion " + kind);
        context.runOnClient(client -> client.options.fov().set(60));
        Vec3 heart = Island.NETHER.heart();
        stand(6, 1.6, 4, heart.x, 19, heart.z);
        context.waitTicks(10);
        world.getConnection().waitForChunksRender(false, 20 * 30);
        for (int frame = 0; frame < 110; frame++) {
            if (frame < 40 && frame % 4 == 0) {
                run("spellbeasts colosseum island nether " + (9 - frame * 9 / 40));
            } else if (frame == 40) {
                run("spellbeasts colosseum island nether 0");
            }
            context.waitTicks(1);
            shoot(String.format(Locale.ROOT, "blast_%s_%03d", kind, frame), 960, 540);
        }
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
