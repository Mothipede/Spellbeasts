package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.Poses;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;

/**
 * Takes pictures of every beast, from all sides, by night, and in the middle of each attack. Needs nothing from the
 * beasts: it goes through the registry. Writes one sheet for each to {@code build/pictures/<id>.png}.
 *
 * <p>{@code gradlew runClientGameTest -Pbeast=emberwolf} takes only that one.
 */
public final class Pictures implements FabricClientGameTest {
    private static final int WIDTH = 480;
    private static final int HEIGHT = 360;
    private static final int COLUMNS = 4;
    private static final int LABEL = 18;
    private static final Vec3 STAGE = new Vec3(0.5, -60, 0.5);
    private static final int NOON = 6000;
    private static final int MIDNIGHT = 18000;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        context.runOnClient(client -> client.gui.hud.toggle());
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            world.getServer().runCommand("gamerule minecraft:spawn_mobs false");
            world.getServer().runCommand("gamemode spectator @a");
            for (BeastType<?> type : BeastTypes.all()) {
                if (only.isEmpty() || type.id().getPath().equals(only)) {
                    new Session(context, world, type).run();
                }
            }
        }
    }

    /** The pictures of one beast. */
    private static final class Session {
        private final ClientGameTestContext context;
        private final TestSingleplayerContext world;
        private final BeastType<?> type;
        private final List<Shot> shots = new ArrayList<>();
        private int beastId;

        private Session(ClientGameTestContext context, TestSingleplayerContext world, BeastType<?> type) {
            this.context = context;
            this.world = world;
            this.type = type;
        }

        private void run() {
            time(NOON);
            world.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                BeastEntity beast = type.entity().create(level, EntitySpawnReason.COMMAND);
                beast.snapTo(STAGE.x, STAGE.y, STAGE.z, 0, 0);
                // A new mob looks in a random direction until this is set.
                beast.setYHeadRot(0);
                beast.setNoAi(true);
                // Beasts leave at noon, which is when most of the pictures are taken.
                beast.setPersistenceRequired();
                beast.setBeastLevel(3);
                level.addFreshEntity(beast);
                beastId = beast.getId();
            });
            view("front", 0, 10);
            view("three quarters", 40, 20);
            view("side", 90, 5);
            view("back", 180, 15);
            view("above", 30, 65);
            time(MIDNIGHT);
            view("night", 40, 15);
            time(NOON);
            for (Attack attack : type.attacks()) {
                pose(attack.name() + ": wind-up", beast -> Poses.attack(beast, attack), attack.windUp() - 3);
                pose(attack.name() + ": strike", beast -> Poses.attack(beast, attack), attack.windUp() + attack.active() / 2);
            }
            pose("open", beast -> beast.open(200), 15);
            pose("after a splash of water", beast -> beast.onSplash(new PotionContents(Potions.WATER)), 5);
            // Some bring others with them.
            pose("has just appeared", Poses::appear, 25);
            // Out of the way of the last picture.
            world.getServer().runOnServer(server -> server.overworld().getEntities(type.entity(), other -> other.getId() != beastId)
                    .forEach(BeastEntity::discard));
            pose("dying", beast -> beast.kill((ServerLevel) beast.level()), 16);
            save();
        }

        private void time(int ticks) {
            world.getServer().runCommand("time set " + ticks);
        }

        /** Moves the camera around the beast, which looks to the south. Angles in degrees. */
        private void view(String label, double around, double up) {
            double size = Math.max(type.entity().getWidth() * 1.4, type.entity().getHeight());
            double distance = size * 1.5 + 0.8;
            double yaw = Math.toRadians(around);
            double pitch = Math.toRadians(up);
            Vec3 middle = STAGE.add(0, type.entity().getHeight() * 0.5, 0);
            Vec3 eye = middle.add(new Vec3(Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)).scale(distance));
            // The command places the feet; the eyes of a standing player are 1.62 higher.
            world.getServer().runCommand(String.format(Locale.ROOT, "tp @p %.3f %.3f %.3f %.1f %.1f",
                    eye.x, eye.y - 1.62, eye.z, 180 - around, up));
            context.waitTicks(6);
            shoot(label);
        }

        /** Shows it doing something, as many ticks in. */
        private void pose(String label, Consumer<BeastEntity> action, int ticks) {
            view(null, 55, 12);
            withBeast(Poses::idle);
            // The game's own pause between two openings would get in the way.
            context.waitTicks(3);
            withBeast(action);
            context.waitTicks(ticks);
            shoot(label);
        }

        private void withBeast(Consumer<BeastEntity> action) {
            world.getServer().runOnServer(server -> action.accept((BeastEntity) server.overworld().getEntity(beastId)));
        }

        private void shoot(String label) {
            if (label == null) {
                return;
            }
            Path file = context.takeScreenshot(TestScreenshotOptions.of(type.id().getPath() + "_" + shots.size()).withSize(WIDTH, HEIGHT));
            try {
                shots.add(new Shot(label, ImageIO.read(file.toFile())));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        private void save() {
            int rows = (shots.size() + COLUMNS - 1) / COLUMNS;
            BufferedImage sheet = new BufferedImage(COLUMNS * WIDTH, rows * (HEIGHT + LABEL), BufferedImage.TYPE_INT_RGB);
            Graphics2D pen = sheet.createGraphics();
            pen.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
            pen.setColor(Color.WHITE);
            for (int i = 0; i < shots.size(); i++) {
                int x = i % COLUMNS * WIDTH;
                int y = i / COLUMNS * (HEIGHT + LABEL);
                pen.drawString(shots.get(i).label, x + 6, y + 14);
                pen.drawImage(shots.get(i).image, x, y + LABEL, null);
            }
            pen.dispose();
            try {
                Path folder = Files.createDirectories(Path.of(System.getProperty("spellbeasts.pictures")));
                ImageIO.write(sheet, "png", folder.resolve(type.id().getPath() + ".png").toFile());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    private record Shot(String label, BufferedImage image) {
    }
}
