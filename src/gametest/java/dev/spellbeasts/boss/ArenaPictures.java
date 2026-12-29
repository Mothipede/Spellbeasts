package dev.spellbeasts.boss;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Fights every boss in its arena in a real world and takes pictures: {@code build/pictures/<id>_arena_*.png}. In the
 * middle of the fight it closes the world and opens it again, and checks that the boss sleeps.
 *
 * <p>{@code gradlew runClientGameTest -Pbeast=old_cinder} does this for only that one, after the pictures of the boss alone.
 */
public final class ArenaPictures implements FabricClientGameTest {
    private static final int WIDTH = 960;
    private static final int HEIGHT = 540;
    /** Where the player stands to call the command, looking to the south. The lectern gets 3 blocks further. */
    public static final BlockPos START = new BlockPos(0, -60, 0);
    /** The eyes of a standing player are this far above the feet. */
    private static final double EYES = 1.62;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private BossType<?> type;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        this.context = context;
        for (BossType<?> type : BossType.all()) {
            if (only.isEmpty() || type.id().getPath().equals(only)) {
                this.type = type;
                visit();
            }
        }
    }

    private void visit() {
        TestWorldSave save;
        try (TestSingleplayerContext first = context.worldBuilder().create()) {
            world = first;
            save = first.getWorldSave();
            first.getConnection().waitForChunksRender();
            showHud(false);
            run("gamerule minecraft:spawn_mobs false");
            run("time set noon");
            run("gamemode creative @a");
            stand(new Vec3(0.5, -60, 0.5), new Vec3(0.5, -58.4, 5));
            run("execute as @p at @s run spellbeasts boss " + type.id().getPath());
            context.waitTicks(40);
            run("gamemode spectator @a");
            int radius = type.arena().radius;
            int height = type.arena().height;
            // The door is at plus z, as in the plan.
            look("door", 2, 2.6, radius + 5, 0, 2, 0);
            look("inside", 0, 2.6, radius - 1, 0, 2.5, 0);
            look("corner", radius * 0.6, height - 0.5, radius * 0.6, -3, 0, -3);
            look("lectern", 1.5, 2.6, 3, 0, 1.5, 0);
            fight();
        }
        try (TestSingleplayerContext second = save.open()) {
            world = second;
            second.getConnection().waitForChunksRender();
            context.waitTicks(5);
            onServer(level -> {
                if (lectern(level).boss() != null || !level.getEntities(type.entity(), boss -> true).isEmpty()) {
                    throw new AssertionError("After a restart the boss should sleep");
                }
                if (!level.getBlockState(lectern(level).arena().at(0, 1, type.arena().radius + 1)).isAir()) {
                    throw new AssertionError("After a restart the door should be open");
                }
            });
        }
    }

    private void fight() {
        run("gamemode survival @a");
        run("effect give @p resistance infinite 4 true");
        run("effect give @p fire_resistance infinite 0 true");
        showHud(true);
        stand(place(0, 1, 6), place(0, 2.6, 0));
        onServer(level -> {
            if (type.key() == null) {
                lectern(level).wakeBy(player(level));
            } else {
                lectern(level).use(player(level), new ItemStack(type.key()));
            }
        });
        context.waitTicks(40);
        look("waking", 0, 1 + EYES, 6, 0, 2, -type.arena().radius);
        context.waitTicks(40);
        for (Attack attack : type.attacks()) {
            if (attack != Boss.PHASE_CHANGE) {
                attack(attack);
            }
        }
        onServer(level -> lectern(level).boss().open(Boss.OPEN));
        context.waitTicks(20);
        lookAtBoss();
        shoot("open");
        // Alone for a while, to see it fight as it wants to.
        for (int i = 1; i <= 4; i++) {
            context.waitTicks(50);
            lookAtBoss();
            shoot("fight_" + i);
        }
    }

    /** Lets it attack the player for real, with a picture before and in the middle of the strike. */
    private void attack(Attack attack) {
        onServer(level -> {
            Boss boss = lectern(level).boss();
            Arena arena = lectern(level).arena();
            Vec3 there = arena.standAt(0, 1, -7);
            Poses.idle(boss);
            boss.snapTo(there.x, there.y, there.z, arena.door().toYRot(), 0);
            boss.setTarget(player(level));
            Poses.attack(boss, attack);
        });
        stand(place(1, 1, -1), place(0, 2, -7));
        context.waitTicks(attack.windUp() - 3);
        lookAtBoss();
        shoot(attack.name() + "_1");
        context.waitTicks(1 + attack.active() / 2);
        lookAtBoss();
        shoot(attack.name() + "_2");
        context.waitTicks(attack.active() / 2 + attack.recovery());
    }

    // The camera

    private void look(String label, double x, double y, double z, double toX, double toY, double toZ) {
        stand(place(x, y - EYES, z), place(toX, toY, toZ));
        context.waitTicks(10);
        shoot(label);
    }

    private void lookAtBoss() {
        run("execute as @p at @s run tp @s ~ ~ ~ facing entity @e[type=" + type.id() + ",limit=1]");
        context.waitTicks(1);
    }

    private void stand(Vec3 feet, Vec3 target) {
        run(String.format(Locale.ROOT, "tp @p %.2f %.2f %.2f facing %.2f %.2f %.2f", feet.x, feet.y, feet.z, target.x, target.y, target.z));
    }

    /** From the plan's coordinates to the world's: the door is to the north here. */
    public static Vec3 place(double x, double y, double z) {
        return new Vec3(START.getX() + 0.5 - x, START.getY() - 1 + y, START.getZ() + 3.5 - z);
    }

    private void shoot(String label) {
        String name = type.id().getPath() + "_arena_" + label;
        Path file = context.takeScreenshot(TestScreenshotOptions.of(name).withSize(WIDTH, HEIGHT));
        try {
            Path folder = Files.createDirectories(Path.of(System.getProperty("spellbeasts.pictures")));
            Files.copy(file, folder.resolve(name + ".png"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void showHud(boolean shown) {
        context.runOnClient((Minecraft client) -> {
            if (client.gui.hud.isHidden() == shown) {
                client.gui.hud.toggle();
            }
        });
    }

    // The world

    private void run(String command) {
        world.getServer().runCommand(command);
    }

    private void onServer(Consumer<ServerLevel> action) {
        world.getServer().runOnServer(server -> action.accept(server.overworld()));
    }

    private static ServerPlayer player(ServerLevel level) {
        return level.players().getFirst();
    }

    public static ArenaLecternBlockEntity lectern(ServerLevel level) {
        return (ArenaLecternBlockEntity) level.getBlockEntity(START.south(3));
    }
}
