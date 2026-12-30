package dev.spellbeasts.beast.quarrymole;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;

/**
 * Pictures of what only the Quarrymole does, seen by the player it attacks: coming out of a wall, a floor and a ceiling,
 * three cracks at once, and a mound. Then some of them again from the side, with a cow as the target. The shared pictures have no rock. Writes {@code build/pictures/quarrymole_scenes.png},
 * one row for each scene, one picture every 4 ticks.
 */
public final class QuarrymoleScenes implements FabricClientGameTest {
    private static final int WIDTH = 400;
    private static final int HEIGHT = 300;
    private static final int COLUMNS = 8;
    /** The player's feet, in a cave of 9x9 blocks and 4 high. */
    private static final BlockPos STAND = new BlockPos(0, -40, 0);

    private final List<BufferedImage> shots = new ArrayList<>();
    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext testContext) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("quarrymole")) {
            return;
        }
        context = testContext;
        try (TestSingleplayerContext created = context.worldBuilder().create()) {
            world = created;
            command("gamerule minecraft:spawn_mobs false");
            command("fill -8 -45 -8 8 -32 8 minecraft:stone");
            command("fill -4 -40 -4 4 -37 4 minecraft:air");
            command("setblock 3 -40 -3 minecraft:torch");
            command("setblock -3 -40 -3 minecraft:torch");
            command("gamemode survival @p");
            command("effect give @p minecraft:regeneration infinite 10 true");
            world.getConnection().waitForChunksRender();
            burst(STAND.offset(0, 0, 5), Direction.NORTH, 12, 1);
            burst(STAND.offset(1, -1, 3), Direction.UP, 35, 1);
            burst(STAND.offset(-1, 4, 3), Direction.DOWN, -35, 1);
            // At a fifth of its health it cracks two more spots of its own choice.
            burst(STAND.offset(0, 0, 5), Direction.NORTH, 12, 0.2F);
            scene(12, mole -> {
                mole.snapTo(0.5, STAND.getY(), 4, 180, 0);
                mole.setYBodyRot(180);
                Poses.attack(mole, Quarrymole.MOUND_RUN);
            }, 7);
            // The shared pictures of a rare one show nothing, because it has just gone into the ground there.
            scene(20, mole -> {
                mole.snapTo(0.5, STAND.getY(), 2.8, 140, 0);
                mole.setYBodyRot(140);
                mole.setYHeadRot(140);
                mole.setRare(true);
                mole.setNoAi(true);
            }, 4);
            rare(Quarrymole.FISSURE, 7);
            rare(Quarrymole.UPHEAVAL, 9);
            command("gamemode spectator @p");
            fromTheSide(Quarrymole.RAKE, false, 1.4, 3);
            fromTheSide(Quarrymole.FISSURE, true, 3, 6);
            // Far enough to see the shafts cut through the ground on the way, near enough to stay in the picture.
            fromTheSide(Quarrymole.UPHEAVAL, true, 4, 6);
        }
        save();
    }

    /** An attack that only a rare one has, from the other end of the cave. */
    private void rare(Attack attack, int ticksBetween) {
        scene(20, mole -> {
            mole.snapTo(0.5, STAND.getY(), 4.4, 180, 0);
            mole.setYBodyRot(180);
            mole.setRare(true);
            Poses.attack(mole, attack);
        }, ticksBetween);
    }

    /** The same with a cow as the target, to see what its body does. */
    private void fromTheSide(Attack attack, boolean rare, double distance, int ticksBetween) {
        scene(0, mole -> {
            ServerLevel level = (ServerLevel) mole.level();
            Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
            cow.snapTo(-0.5, STAND.getY(), 3.2 - distance, 90, 0);
            cow.setNoAi(true);
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            cow.setHealth(1000);
            level.addFreshEntity(cow);
            mole.snapTo(-0.5, STAND.getY(), 3.2, 180, 0);
            mole.setYBodyRot(180);
            mole.setRare(rare);
            mole.setTarget(cow);
            Poses.attack(mole, attack);
            level.players().getFirst().teleportTo(level, 3.8, STAND.getY(), 3.2 - distance / 2, Set.of(), 90, 24, true);
        }, ticksBetween);
    }

    /** @param health the share of its health it has left */
    private void burst(BlockPos rock, Direction face, int pitch, float health) {
        scene(pitch, mole -> {
            mole.setHealth(mole.getMaxHealth() * health);
            mole.hide();
            mole.startBurst(mole.getTarget(), new BurstSpot(rock, face), true);
        }, 4);
    }

    /** What happens to the mole at the start of a scene. */
    private interface Start {
        void begin(Quarrymole mole);
    }

    /** Sets everything back, lets the mole begin, and takes a row of pictures. */
    private void scene(int pitch, Start start, int ticksBetween) {
        command(String.format(Locale.ROOT, "tp @p %.1f %d %.1f 0 %d", 0.5, STAND.getY(), 0.5, pitch));
        // Killed, they would leave clouds and meat in the picture.
        world.getServer().runOnServer(server -> {
            List<Entity> all = new ArrayList<>();
            server.overworld().getAllEntities().forEach(all::add);
            all.stream().filter(entity -> !(entity instanceof ServerPlayer)).forEach(Entity::discard);
        });
        context.waitTicks(25);
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            player.setHealth(1000);
            Quarrymole mole = QuarrymoleModule.TYPE.entity().create(level, EntitySpawnReason.COMMAND);
            mole.snapTo(STAND.getX() + 0.5, STAND.getY(), STAND.getZ() + 3.5, 180, 0);
            mole.setBeastLevel(3);
            mole.setPersistenceRequired();
            mole.setTarget(player);
            level.addFreshEntity(mole);
            start.begin(mole);
        });
        for (int i = 0; i < COLUMNS; i++) {
            context.waitTicks(ticksBetween);
            Path file = context.takeScreenshot(TestScreenshotOptions.of("quarrymole_scene_" + shots.size()).withSize(WIDTH, HEIGHT));
            try {
                shots.add(ImageIO.read(file.toFile()));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    /** Runs a command on the server. */
    private void command(String command) {
        world.getServer().runCommand(command);
    }

    /** Puts all pictures on one sheet. */
    private void save() {
        BufferedImage sheet = new BufferedImage(COLUMNS * WIDTH, shots.size() / COLUMNS * HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D pen = sheet.createGraphics();
        for (int i = 0; i < shots.size(); i++) {
            pen.drawImage(shots.get(i), i % COLUMNS * WIDTH, i / COLUMNS * HEIGHT, null);
        }
        pen.dispose();
        try {
            Path folder = Files.createDirectories(Path.of(System.getProperty("spellbeasts.pictures")));
            ImageIO.write(sheet, "png", folder.resolve("quarrymole_scenes.png").toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
