package dev.spellbeasts.shapeshifter;

import com.mojang.authlib.GameProfile;
import dev.spellbeasts.beast.Fighter;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.test.Legs;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;

/**
 * Films somebody in runesilver who fights a Shifter in its arena, through two of its shapes: "-Pbeast=shifter_film". Every picture has
 * the tick of the server in its name, because the server does not wait for the pictures.
 */
public final class ShifterFilm implements FabricClientGameTest {
    /** Each shape is beaten after so many ticks, so that the change is in the film as well. */
    private static final int SHAPE_LASTS = 130;
    private static final int TICKS = 560;
    private static final double ARM = 3;
    private static final double NEAR = 1.2;
    private static final double AWAY = 5.5;

    private Shapeshifter one;
    private ServerPlayer player;
    private Legs legs;
    private int shapeFor;
    private Vec3 seen;
    private Vec3 side = new Vec3(1, 0, 0);
    private volatile boolean isOn;
    private volatile int fought;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("shifter_film")) {
            return;
        }
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (isOn && fought < TICKS) {
                fight();
                fought++;
            }
        });
        context.runOnClient(client -> {
            client.options.renderDistance().set(8);
            client.options.chatVisibility().set(ChatVisiblity.HIDDEN);
            if (!client.gui.hud.isHidden()) {
                client.gui.hud.toggle();
            }
        });
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(state -> state.setSeed("tryout")).create()) {
            for (String command : List.of("gamerule spawn_mobs false", "gamemode creative @a", "execute as @a at @s run spellbeasts bookwild arena")) {
                world.getServer().runCommand(command);
            }
            context.waitTicks(100);
            world.getServer().runCommand("gamemode spectator @a");
            world.getServer().runOnServer(server -> server.getAllLevels().forEach(this::begin));
            watch(world);
            context.waitTicks(20);
            world.getConnection().waitForChunksRender(false, 20 * 30);
            isOn = true;
            Path folder = Path.of(System.getProperty("spellbeasts.pictures"), "shifter_film");
            for (int last = -1; fought < TICKS;) {
                watch(world);
                int now = fought;
                if (now > last) {
                    last = now;
                    move(context.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, "shifter_film_%04d", now)).withSize(960, 540).disableCounterPrefix()), folder);
                } else {
                    context.waitTick();
                }
            }
            isOn = false;
            world.getServer().runOnServer(server -> Fixtures.leave(player));
        }
    }

    /** From beside them, so that neither stands in front of the other. */
    private void watch(TestSingleplayerContext world) {
        Vec3 from = seen.add(side.scale(AWAY)).add(0, 1.1, 0);
        world.getServer().runCommand(String.format(Locale.ROOT, "execute as @a[gamemode=spectator] in spellbeasts:bookwild run tp @s %.3f %.3f %.3f facing %.3f %.3f %.3f",
                from.x, from.y, from.z, seen.x, seen.y, seen.z));
    }

    private static void move(Path picture, Path folder) {
        try {
            Files.move(picture, Files.createDirectories(folder).resolve(picture.getFileName()), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void begin(ServerLevel level) {
        for (ServerPlayer watcher : List.copyOf(level.players())) {
            one = level.getEntitiesOfClass(Shapeshifter.class, watcher.getBoundingBox().inflate(120), Shapeshifter::isAlive).stream()
                    .min(Comparator.comparingDouble(watcher::distanceToSqr)).orElseThrow();
            player = Fixtures.player(level, one.position().add(0, 0, 4), new GameProfile(UUID.randomUUID(), "hunter"));
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100000, 4));
            legs = new Legs(player);
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
            player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
            seen = one.position().add(0, 1.2, 1);
        }
    }

    private void fight() {
        Fighter foe = one.shape() == null ? one : one.shape();
        seen = seen.lerp(player.position().lerp(foe.position(), 0.6).add(0, 1.2, 0), 0.1);
        player.setHealth(player.getMaxHealth());
        player.clearFire();
        player.doTick();
        Vec3 out = player.position().subtract(foe.position()).multiply(1, 0, 1);
        Vec3 way = out.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : out.normalize();
        Vec3 beside = new Vec3(way.z, 0, -way.x);
        side = side.lerp(beside.dot(side) < 0 ? beside.scale(-1) : beside, 0.05).normalize();
        legs.drift();
        legs.walkTo(foe.position().add(way.scale(foe.getBbWidth() / 2 + NEAR)), 0, false);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, foe.getBoundingBox().getCenter());
        shapeFor = one.shape() == null ? 0 : shapeFor + 1;
        if (shapeFor >= SHAPE_LASTS) {
            foe.hurtServer((ServerLevel) foe.level(), foe.damageSources().genericKill(), Float.MAX_VALUE);
        } else if (foe.getBoundingBox().distanceToSqr(player.getEyePosition()) < ARM * ARM && player.getAttackStrengthScale(0) >= 1) {
            player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
            player.attack(foe);
            player.resetAttackStrengthTicker();
        }
    }
}
