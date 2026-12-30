package dev.spellbeasts.boss.quietone;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.boss.ArenaLecternBlockEntity;
import dev.spellbeasts.boss.Boss;
import dev.spellbeasts.client.boss.quietone.QuietRoom;
import dev.spellbeasts.item.Essence;
import dev.spellbeasts.test.SilenceTest;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What a player sees and hears in the Quiet One's room: the clues while it is hidden, and that the sound comes back in every
 * way the silence can end. Takes pictures through the player's eyes, {@code build/pictures/the_quiet_one_eyes_*.png}.
 */
public final class QuietRoomTest implements FabricClientGameTest {
    private static final BlockPos LECTERN = new BlockPos(0, -60, 3);
    private static final float QUIET = 0.1F;

    /** What the client has played since the last look. */
    private final Set<Identifier> heard = ConcurrentHashMap.newKeySet();
    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("the_quiet_one")) {
            return;
        }
        this.context = context;
        context.runOnClient(client -> {
            client.options.showSubtitles().set(true);
            client.getSoundManager().addListener((sound, event, range, isLoaded) -> heard.add(sound.getIdentifier()));
        });
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("tp @p 0.5 -60 0.5 0 0");
            command("execute as @p at @s run spellbeasts boss the_quiet_one");
            command("gamemode survival @p");
            protect();
            stand(0, 6, 0, 0);
            context.waitTicks(40);
            expectVolume(1, "while it sleeps");
            wake(new ItemStack(TheQuietOneModule.TYPE.key()));
            hiddenPictures();
            attackPictures();
            edgeNeverFlashes();
            soundComesBack();
        }
        context.waitTicks(5);
        expectVolume(1, "in the menu");
    }

    /** It hovers where the player looks, and only its traces show. */
    private void hiddenPictures() {
        expectVolume(QUIET, "while it is hidden");
        // It hangs still for these. The room around it goes on.
        withMoth(moth -> moth.setNoAi(true));
        hover(3, -4);
        stand(-1, 3, 3, -4);
        context.waitTicks(40);
        picture("hidden");
        hover(6, -4);
        stand(1, 1, 6, -6);
        context.waitTicks(40);
        picture("hidden_near_a_bell");
        withMoth(moth -> moth.setNoAi(false));
    }

    private void attackPictures() {
        for (Attack attack : new Attack[] {TheQuietOne.DUST_LINE, TheQuietOne.SNUFF, TheQuietOne.SILK}) {
            stand(3, 4, 0, -6);
            heard.clear();
            attack(attack, 0, -6);
            context.waitTicks(attack.windUp() - 3);
            if (attack != TheQuietOne.SNUFF && !heard.contains(TheQuietOneModule.FLUTTER.location())) {
                throw new AssertionError("Nobody could hear the start of " + attack.name() + ", only " + heard);
            }
            lookAtMoth();
            picture(attack.name() + "_wind_up");
            context.waitTicks(attack == TheQuietOne.SNUFF ? 40 : attack.active() / 2);
            lookAtMoth();
            picture(attack.name());
            context.waitTicks(attack.length() - attack.windUp() - (attack == TheQuietOne.SNUFF ? 40 : attack.active() / 2));
        }
        // From behind, where the player doesn't look.
        stand(0, 0, 0, -8);
        attack(TheQuietOne.KISS, 0, -6);
        // The first beat has paled the edge by now, and the second has just begun.
        context.waitTicks(TheQuietOne.SECOND_BEAT);
        picture("heartbeat");
        context.waitTicks(2);
        stand(0, 0, 0, 8);
        context.waitTicks(4);
        picture("kiss_caught");
        context.waitTicks(40);

        stand(0, 1, 0, -6);
        attack(TheQuietOne.FALSE_MOTHS, 0, -6);
        context.waitTicks(TheQuietOne.FALSE_MOTHS.windUp() - 2);
        picture("false_moths_wind_up");
        context.waitTicks(TheQuietOne.DANCE_SHOWS + 10);
        lookAtMoth();
        // Its eyes are open for a part of every 50 ticks. One of these shows them.
        for (int i = 1; i <= 5; i++) {
            context.waitTicks(10);
            lookAtMoth();
            picture("dance_" + i);
        }
        command("execute as @p at @s run tp @s ~ ~ ~ facing entity @e[type=spellbeasts:false_moth,limit=1]");
        context.waitTicks(3);
        picture("dance_false_one");
        context.waitTicks(TheQuietOne.DANCE_ENDS);
        if (context.computeOnClient(client -> client.level.getEntitiesOfClass(FalseMoth.class, client.player.getBoundingBox().inflate(40)).size()) > 0) {
            throw new AssertionError("False moths stayed behind");
        }
    }

    /** In a dark room the pale edge must not blink: it grows slowly, and never fades before the kiss is over. */
    private static void edgeNeverFlashes() {
        float last = 0;
        for (int tick = 0; tick <= TheQuietOne.KISS.windUp(); tick++) {
            float edge = QuietRoom.edgeAt(tick);
            if (edge < last || edge > last + 0.1F || edge > 0.6F) {
                throw new AssertionError("The edge jumps from " + last + " to " + edge + " in tick " + tick);
            }
            last = edge;
        }
        if (last < 0.5F) {
            throw new AssertionError("Nobody would see the edge");
        }
    }

    /** Every way in which the silence can end at once. */
    private void soundComesBack() {
        context.waitTicks(30);
        expectVolume(QUIET, "while it is hidden again");
        open();
        context.waitTicks(25);
        lookAtMoth();
        picture("open");
        expectVolume(1, "while it is open");
        withMoth(Poses::idle);
        context.waitTicks(40);
        expectVolume(QUIET, "after it got up");
        stand(0, 30, 0, 0);
        context.waitTicks(30);
        expectVolume(1, "outside the room");
        stand(0, 5, 0, 0);
        context.waitTicks(40);
        expectVolume(QUIET, "back in the room");
        command("execute in minecraft:the_end run tp @p 100 60 0");
        context.waitTicks(60);
        expectVolume(1, "in another dimension");
        // The fight ends while nobody is there.
        context.waitTicks(TheQuietOneTests.ASLEEP_AFTER);
        command("execute in minecraft:overworld run tp @p 0.5 -60 0.5 0 0");
        context.waitTicks(80);
        stand(0, 6, 0, 0);
        context.waitTicks(30);
        expectVolume(1, "after it went back to sleep");
        wake(new ItemStack(TheQuietOneModule.TYPE.key()));
        expectVolume(QUIET, "in the second fight");
        command("damage @p 1000 minecraft:generic_kill");
        context.waitTicks(30);
        expectVolume(1, "after the player has died");
        context.runOnClient(client -> client.player.respawn());
        context.waitTicks(20);
        protect();
        stand(0, 6, 0, 0);
        context.waitTicks(40);
        // The game unloads the room for a moment when its only player respawns, which ends the fight.
        expectVolume(1, "after the only player has respawned");
        wake(new ItemStack(TheQuietOneModule.TYPE.key()));
        expectVolume(QUIET, "in the third fight");
        withMoth(moth -> moth.kill((ServerLevel) moth.level()));
        context.waitTicks(20);
        lookAtMoth();
        picture("dying");
        context.waitTicks(20);
        expectVolume(1, "after it is dead");
        // It has been beaten, so now it takes essence. Then the player leaves the world in the middle of the fight.
        wake(Essence.of(HushmothModule.TYPE, 8));
        expectVolume(QUIET, "just before leaving the world");
    }

    private void wake(ItemStack key) {
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.overworld().players().getFirst();
            // The game takes what is in the hand, not what it is given here.
            player.setItemInHand(InteractionHand.MAIN_HAND, key);
            player.gameMode.useItemOn(player, server.overworld(), key, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(LECTERN), Direction.UP, LECTERN, false));
        });
        context.waitTicks(Boss.PHASE_CHANGE.length() + 5);
    }

    private void attack(Attack attack, double x, double z) {
        Vec3 from = place(x, z).add(0, 0.5, 0);
        withMoth(moth -> {
            ServerPlayer player = (ServerPlayer) moth.level().players().getFirst();
            moth.snapTo(from.x, from.y, from.z, 0, 0);
            moth.setTarget(player);
            Poses.attack(moth, attack);
        });
    }

    private void hover(double x, double z) {
        Vec3 at = place(x, z).add(0, 0.5, 0);
        withMoth(moth -> {
            Poses.idle(moth);
            moth.snapTo(at.x, at.y, at.z);
            moth.setDeltaMovement(Vec3.ZERO);
        });
    }

    private void open() {
        withMoth(moth -> {
            Poses.idle(moth);
            moth.open(200);
        });
    }

    private void withMoth(Consumer<TheQuietOne> action) {
        world.getServer().runOnServer(server -> action.accept(
                (TheQuietOne) ((ArenaLecternBlockEntity) server.overworld().getBlockEntity(LECTERN)).boss()));
    }

    // The player

    private void protect() {
        command("effect give @p minecraft:resistance infinite 4 true");
    }

    /** From the plan's coordinates to the world's: the door is to the north here. */
    private static Vec3 place(double x, double z) {
        return new Vec3(LECTERN.getX() + 0.5 - x, LECTERN.getY(), LECTERN.getZ() + 0.5 - z);
    }

    private void stand(double x, double z, double toX, double toZ) {
        Vec3 at = place(x, z);
        Vec3 to = place(toX, toZ);
        command(String.format(Locale.ROOT, "tp @p %.2f %.2f %.2f facing %.2f %.2f %.2f", at.x, at.y, at.z, to.x, to.y + 1.5, to.z));
        context.waitTicks(2);
    }

    private void lookAtMoth() {
        command("execute as @p at @s run tp @s ~ ~ ~ facing entity @e[type=spellbeasts:the_quiet_one,limit=1]");
        context.waitTicks(2);
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }

    private void picture(String name) {
        context.takeScreenshot(TestScreenshotOptions.of("the_quiet_one_eyes_" + name).disableCounterPrefix().withSize(960, 540)
                .withDestinationDir(Path.of(System.getProperty("spellbeasts.pictures"))));
    }

    private void expectVolume(float expected, String when) {
        context.runOnClient(client -> {
            float volume = SilenceTest.volume(client, SoundSource.AMBIENT);
            if (Math.abs(volume - expected) > 0.03F) {
                throw new AssertionError("Volume " + when + ": expected " + expected + ", got " + volume);
            }
            if (SilenceTest.volume(client, SoundSource.HOSTILE) != 1) {
                throw new AssertionError("Bells and heartbeats should always be loud, but not " + when);
            }
        });
    }
}
