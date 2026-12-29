package dev.spellbeasts.test;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.Fighter;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;

/**
 * Takes pictures of every beast and Binder, from all sides, by night, and in the middle of each attack. Needs nothing
 * from the mobs: it goes through the registry. Writes one sheet for each to {@code build/pictures/<id>.png}.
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
            for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
                String name = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
                boolean isWanted = Spellbeasts.id(name).equals(BuiltInRegistries.ENTITY_TYPE.getKey(type))
                        && (only.isEmpty() || name.equals(only));
                if (isWanted && world.getServer().computeOnServer(server ->
                        type.create(server.overworld(), EntitySpawnReason.COMMAND) instanceof Fighter)) {
                    new Session(context, world, type, name).run();
                }
            }
        }
    }

    /** The pictures of one mob. */
    private static final class Session {
        private final ClientGameTestContext context;
        private final TestSingleplayerContext world;
        private final EntityType<?> type;
        private final String name;
        private final List<Shot> shots = new ArrayList<>();
        private int mobId;
        private List<Attack> attacks;

        private Session(ClientGameTestContext context, TestSingleplayerContext world, EntityType<?> type, String name) {
            this.context = context;
            this.world = world;
            this.type = type;
            this.name = name;
        }

        private void run() {
            time(NOON);
            world.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                Fighter mob = (Fighter) type.create(level, EntitySpawnReason.COMMAND);
                mob.snapTo(STAGE.x, STAGE.y, STAGE.z, 0, 0);
                // A new mob looks in a random direction until this is set.
                mob.setYHeadRot(0);
                mob.setNoAi(true);
                // Beasts leave at noon, which is when most of the pictures are taken.
                mob.setPersistenceRequired();
                mob.setBeastLevel(3);
                level.addFreshEntity(mob);
                mobId = mob.getId();
                attacks = mob.attacks();
            });
            view("front", 0, 10);
            view("three quarters", 40, 20);
            view("side", 90, 5);
            view("back", 180, 15);
            view("above", 30, 65);
            time(MIDNIGHT);
            view("night", 40, 15);
            time(NOON);
            for (Attack attack : attacks) {
                pose(attack.name() + ": wind-up", mob -> Poses.attack(mob, attack), attack.windUp() - 3);
                pose(attack.name() + ": strike", mob -> Poses.attack(mob, attack), attack.windUp() + attack.active() / 2);
            }
            pose("open", mob -> mob.open(200), 15);
            if (BeastTypes.get(Spellbeasts.id(name)) != null) {
                pose("after a splash of water", mob -> ((BeastEntity) mob).onSplash(new PotionContents(Potions.WATER)), 5);
                // Some bring others with them.
                pose("has just appeared", mob -> Poses.appear((BeastEntity) mob), 25);
            }
            pose("dying", mob -> mob.kill((ServerLevel) mob.level()), 16);
            save();
        }

        private void time(int ticks) {
            world.getServer().runCommand("time set " + ticks);
        }

        /** Moves the camera around the mob, which looks to the south. Angles in degrees. */
        private void view(String label, double around, double up) {
            double size = Math.max(type.getWidth() * 1.4, type.getHeight());
            double distance = size * 1.5 + 0.8;
            double yaw = Math.toRadians(around);
            double pitch = Math.toRadians(up);
            Vec3 middle = STAGE.add(0, type.getHeight() * 0.5, 0);
            Vec3 eye = middle.add(new Vec3(Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)).scale(distance));
            // The command places the feet; the eyes of a standing player are 1.62 higher.
            world.getServer().runCommand(String.format(Locale.ROOT, "tp @p %.3f %.3f %.3f %.1f %.1f",
                    eye.x, eye.y - 1.62, eye.z, 180 - around, up));
            context.waitTicks(6);
            shoot(label);
        }

        /** Shows it doing something, as many ticks in. */
        private void pose(String label, Consumer<Fighter> action, int ticks) {
            view(null, 55, 12);
            withMob(Poses::idle);
            // The game's own pause between two openings would get in the way.
            context.waitTicks(3);
            withMob(action);
            context.waitTicks(ticks);
            shoot(label);
        }

        private void withMob(Consumer<Fighter> action) {
            world.getServer().runOnServer(server -> action.accept((Fighter) server.overworld().getEntity(mobId)));
        }

        private void shoot(String label) {
            if (label == null) {
                return;
            }
            Path file = context.takeScreenshot(TestScreenshotOptions.of(name + "_" + shots.size()).withSize(WIDTH, HEIGHT));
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
                ImageIO.write(sheet, "png", folder.resolve(name + ".png").toFile());
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    private record Shot(String label, BufferedImage image) {
    }
}
