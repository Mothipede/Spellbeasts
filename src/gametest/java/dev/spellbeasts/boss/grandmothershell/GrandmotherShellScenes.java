package dev.spellbeasts.boss.grandmothershell;

import dev.spellbeasts.boss.ArenaLecternBlockEntity;
import dev.spellbeasts.boss.ArenaPictures;
import dev.spellbeasts.boss.BossTests;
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
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Grandmother Shell's trick as the player sees it: a plate, how it catches her, the way up from the kerb, her back, and the
 * moment she shakes everyone off. {@link ArenaPictures} shows the rest. Writes {@code build/pictures/grandmother_shell_trick_*.png}.
 */
public final class GrandmotherShellScenes implements FabricClientGameTest {
    private static final int WIDTH = 1280;
    private static final int HEIGHT = 720;
    /** The plate in front of the door, 8 from the middle. */
    private static final int PLATE = 8;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("grandmother_shell")) {
            return;
        }
        this.context = context;
        try (TestSingleplayerContext created = context.worldBuilder().create()) {
            world = created;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("tp @p 0.5 -60 0.5 0 0");
            command("execute as @p at @s run spellbeasts boss grandmother_shell");
            command("gamemode survival @p");
            command("item replace entity @p weapon.mainhand with minecraft:diamond_sword");
            command("effect give @p minecraft:resistance infinite 4 true");
            context.waitTicks(40);
            stand(0, 1, 12.5, 0, 1, 0);
            shoot("plate");
            onLectern(lectern -> BossTests.wake(lectern, world(lectern).players().getFirst()));
            context.waitTicks(GrandmotherShell.PHASE_CHANGE.length() + 5);
            putHer(3);
            context.waitTicks(3);
            shoot("she_comes");
            putHer(PLATE);
            context.waitTicks(GrandmotherShell.KNEEL.length() / 2);
            shoot("kneels");
            context.waitTicks(GrandmotherShell.KNEEL.length());
            shoot("open");
            stand(3, 2, 10, 0, 2.5, PLATE);
            shoot("from_the_kerb");
            stand(0, 2.9, PLATE + 1, 0, 1.9, PLATE - 0.5);
            shoot("on_her_back");
            context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            context.waitTicks(2);
            shoot("on_her_back_from_outside");
            context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
            context.waitTicks(20);
            onLectern(lectern -> lectern.boss().hurtServer(world(lectern), world(lectern).damageSources().playerAttack(
                    world(lectern).players().getFirst()), 10));
            context.waitTicks(3);
            shoot("hit_from_above");
            waitForBuck();
            context.waitTicks(GrandmotherShell.BUCK.windUp() / 2);
            shoot("she_trembles");
            context.waitTicks(GrandmotherShell.BUCK.windUp() / 2 + 6);
            shoot("thrown_off");
            stand(0, 1, 2, 0, 0, PLATE);
            shoot("plate_rests");
            stand(2, 1, 1, 7, 0, -4);
            shoot("plate_is_ready");
        }
    }

    /** Puts her in the middle between the walls, looking to the door. */
    private void putHer(double z) {
        onLectern(lectern -> {
            Vec3 place = ArenaPictures.place(0, 1, z);
            lectern.boss().snapTo(place.x, place.y, place.z, lectern.arena().door().toYRot(), 0);
        });
    }

    private void waitForBuck() {
        for (int i = 0; i < 100; i++) {
            boolean bucks = world.getServer().computeOnServer(server ->
                    ArenaPictures.lectern(server.overworld()).boss().currentAttack() == GrandmotherShell.BUCK);
            if (bucks) {
                return;
            }
            context.waitTicks(1);
        }
        throw new AssertionError("She should shake the player off");
    }

    /** Both in the plan's coordinates; the second is where the player looks. */
    private void stand(double x, double y, double z, double toX, double toY, double toZ) {
        Vec3 feet = ArenaPictures.place(x, y, z);
        Vec3 target = ArenaPictures.place(toX, toY, toZ);
        command(String.format(Locale.ROOT, "tp @p %.2f %.2f %.2f facing %.2f %.2f %.2f", feet.x, feet.y, feet.z, target.x, target.y, target.z));
        context.waitTicks(4);
    }

    private void shoot(String label) {
        String name = "grandmother_shell_trick_" + label;
        Path file = context.takeScreenshot(TestScreenshotOptions.of(name).withSize(WIDTH, HEIGHT));
        try {
            Path folder = Files.createDirectories(Path.of(System.getProperty("spellbeasts.pictures")));
            Files.copy(file, folder.resolve(name + ".png"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }

    private void onLectern(Consumer<ArenaLecternBlockEntity> action) {
        world.getServer().runOnServer(server -> action.accept(ArenaPictures.lectern(server.overworld())));
    }

    private static ServerLevel world(ArenaLecternBlockEntity lectern) {
        return (ServerLevel) lectern.getLevel();
    }
}
