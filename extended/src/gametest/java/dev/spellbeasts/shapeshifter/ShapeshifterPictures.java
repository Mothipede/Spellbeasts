package dev.spellbeasts.shapeshifter;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.test.SoundLog;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldBuilder;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.phys.Vec3;

/**
 * Goes through both fights: "-Pbeast=shapeshifter_fight" in an open arena ("..._in_lakes_or_spires" for one there), and "-Pbeast=founder_fight" in the
 * colosseum. "-Pbeast=founder_film" films The Founder there: first from all sides while it waits, then between its bosses, two of which it
 * leaves before they are beaten, and then as it fights to the end. "-Pbeast=founder_end" films only what happens once it is beaten.
 */
public final class ShapeshifterPictures implements FabricClientGameTest {
    /** So many bosses it leaves half beaten in the film. */
    private static final int LEFT = 2;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private String asked;

    @Override
    public void runTest(ClientGameTestContext context) {
        asked = System.getProperty("spellbeasts.beast", "");
        boolean isFounder = asked.startsWith("founder_");
        boolean isFilm = asked.equals("founder_film");
        boolean isEnd = asked.equals("founder_end");
        if (!isFilm && !isEnd && !asked.equals("founder_fight") && !asked.startsWith("shapeshifter_fight")) {
            return;
        }
        this.context = context;
        context.runOnClient(client -> {
            client.options.renderDistance().set(isFounder ? 12 : 8);
            client.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            // The films and the pictures of a Shifter show the bars over the fight.
            if (client.gui.hud.isHidden() == (isFilm || isEnd || !isFounder)) {
                client.gui.hud.toggle();
            }
        });
        try (TestSingleplayerContext singleplayer = builder(isFounder).create()) {
            world = singleplayer;
            run("gamemode creative @a");
            run("execute as @a at @s run spellbeasts " + (isFounder ? "colosseum" : "bookwild arena" + (asked.endsWith("lakes_or_spires") ? "_in_lakes_or_spires" : "")));
            context.waitTicks(100);
            shoot("arrives");
            until("It should be there", one -> true);
            look(isFounder ? 9 : 6);
            shoot("waits");
            for (int i = 0; isFilm && i < 24; i++) {
                film("waits", i, 20 + i * 15, 7);
            }
            run("gamemode survival @a");
            run("effect give @a resistance infinite 4 true");
            run("give @a netherite_sword");
            for (int shape = 1; shape <= (isFilm ? 6 + LEFT : isFounder ? 6 : 3); shape++) {
                for (int i = 0; isFilm && !isTrue(one -> one.shape() != null); i++) {
                    film("becomes_" + shape, i, 15, 7);
                }
                until("It should have a shape", one -> one.shape() != null);
                if (isFilm) {
                    for (int i = 0; i < 8; i++) {
                        film("is_" + shape, i, 30, 11);
                    }
                    if (shape > LEFT) {
                        each(one -> beat(one.shape()));
                    } else {
                        each(one -> one.shape().setHealth(one.shape().getMaxHealth() * 0.45F));
                        until("It should leave its shape", one -> one.shape() == null);
                    }
                    continue;
                }
                if (isEnd) {
                    each(one -> beat(one.shape()));
                    continue;
                }
                look(isFounder ? 14 : 9);
                context.waitTicks(30);
                look(isFounder ? 14 : 9);
                shoot("shape_" + shape);
                if (isFounder) {
                    each(one -> one.shape().setHealth(one.shape().getMaxHealth() * 0.05F));
                    context.waitTicks(20);
                    shoot("shape_" + shape + "_nearly");
                }
                each(one -> beat(one.shape()));
                context.waitTicks(isFounder ? 12 : 20);
                shoot("after_" + shape);
            }
            until("It should lie open or fight itself", one -> one.isOpen() || one instanceof Founder founder && founder.isItself());
            if (isFilm) {
                for (int i = 0; i < 110; i++) {
                    film("fights", i, 25, 8);
                }
            } else if (isFounder && !isEnd) {
                for (int i = 0; i < 6; i++) {
                    context.waitTicks(14);
                    look(10);
                    shoot("himself_" + i);
                }
            }
            if (isFilm || isEnd) {
                end();
                return;
            }
            each(this::beat);
            context.waitTicks(isFounder ? Founder.BURSTS_AT + Founder.GOES_OUT_FOR : 30);
            shoot("won");
        }
    }

    /** Beside the middle of the arena, so that one sees both it and the light. */
    private void end() {
        each(one -> {
            Vec3 middle = ((Founder) one).heart();
            one.teleportTo(middle.x + 4, middle.y, middle.z + 5);
            one.setYRot(25);
            one.setYBodyRot(25);
            ServerPlayer player = player(one);
            player.clearFire();
            player.teleportTo(middle.x + 1, middle.y + 0.1, middle.z + 12);
            player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, middle.add(1.6, 2.6, 0));
        });
        context.waitTicks(6);
        SoundLog sounds = new SoundLog(context);
        each(this::beat);
        for (int i = 0; i < (Founder.BURSTS_AT + Founder.GOES_OUT_FOR) / 2 + 20; i++) {
            sounds.tick(i * 2);
            frame("ends", i, 0);
        }
        sounds.save(context, asked + "_ends");
    }

    /** The arenas are in a real world only. */
    private TestWorldBuilder builder(boolean isFounder) {
        TestWorldBuilder builder = context.worldBuilder();
        return isFounder ? builder : builder.setUseConsistentSettings(false).adjustSettings(state -> state.setSeed("tryout"));
    }

    private void beat(BeastEntity one) {
        one.hurtServer((net.minecraft.server.level.ServerLevel) one.level(), one.damageSources().genericKill(), Float.MAX_VALUE);
    }

    private static ServerPlayer player(BeastEntity near) {
        return ((net.minecraft.server.level.ServerLevel) near.level()).players().getFirst();
    }

    private boolean isTrue(java.util.function.Predicate<Shapeshifter> what) {
        boolean[] found = {false};
        each(one -> found[0] = what.test(one));
        return found[0];
    }

    private void until(String what, java.util.function.Predicate<Shapeshifter> isTrue) {
        for (int waited = 0; waited < 60; waited++) {
            if (isTrue(isTrue)) {
                return;
            }
            context.waitTicks(10);
        }
        throw new AssertionError(what);
    }

    /** Puts the player in front of what fights now, looking at it. */
    private void look(double away) {
        each(one -> {
            BeastEntity seen = one.shape() == null ? one : one.shape();
            Vec3 at = seen.position().add(away * 0.4, 0, away * 0.9);
            ServerPlayer player = player(one);
            player.teleportTo(at.x, one.getY() + 0.1, at.z);
            player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, seen.position().add(0, seen.getBbHeight() * 0.6, 0));
        });
        context.waitTicks(4);
        world.getConnection().waitForChunksRender(false, 20 * 30);
    }

    /** One picture for every second tick, from this side of it and this far away. */
    private void film(String what, int number, double around, double away) {
        each(one -> {
            ServerPlayer player = player(one);
            Vec3 at = one.position().add(Vec3.directionFromRotation(0, one.yBodyRot + (float) around).scale(away));
            player.clearFire();
            player.teleportTo(at.x, one.getY() + 0.1, at.z);
            player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, one.position().add(0, 1.9, 0));
        });
        frame(what, number, 2);
    }

    private void frame(String what, int number, int ticks) {
        context.waitTicks(ticks);
        context.takeScreenshot(TestScreenshotOptions.of(String.format(java.util.Locale.ROOT, "%s_%s_%03d", asked, what, number)).disableCounterPrefix().withSize(960, 540));
    }

    private void each(Consumer<Shapeshifter> what) {
        world.getServer().runOnServer(server -> server.getAllLevels().forEach(level -> {
            for (ServerPlayer player : level.players()) {
                level.getEntitiesOfClass(Shapeshifter.class, player.getBoundingBox().inflate(120), Shapeshifter::isAlive).stream()
                        .min(java.util.Comparator.comparingDouble(player::distanceToSqr)).ifPresent(what);
            }
        }));
    }

    private void run(String command) {
        world.getServer().runCommand(command);
    }

    private void shoot(String name) {
        Path file = context.takeScreenshot(TestScreenshotOptions.of(asked + "_" + name).disableCounterPrefix().withSize(1600, 900));
        try {
            Path folder = Files.createDirectories(Path.of(System.getProperty("spellbeasts.pictures")));
            Files.copy(file, folder.resolve(asked + "_" + name + ".png"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
