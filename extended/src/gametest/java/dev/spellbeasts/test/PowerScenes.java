package dev.spellbeasts.test;

import dev.spellbeasts.beast.leadtoad.LeadtoadModule;
import dev.spellbeasts.beast.mockmonkey.MockmonkeyModule;
import dev.spellbeasts.beast.rimehare.RimehareModule;
import dev.spellbeasts.beast.stormheron.StormheronModule;
import dev.spellbeasts.power.PowerEvents;
import dev.spellbeasts.util.Later;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Pictures of powers that need a player who uses them: the Mockmonkey's thrown sword and ghost shots, the Storm Heron's
 * sparks in a mined wall, the Rimehare's ice, and the enemies that the Leadtoad pulls into a pile. {@code -Pbeast=mockmonkey}
 * takes only those of one beast. Written to {@code build/pictures/power_scenes.png}.
 */
public final class PowerScenes implements FabricClientGameTest {
    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        List<String> beasts = Stream.of("mockmonkey", "stormheron", "rimehare", "leadtoad").filter(beast -> only.isEmpty() || only.equals(beast)).toList();
        if (beasts.isEmpty()) {
            return;
        }
        this.context = context;
        sheet = new Sheet(context, "power_scenes", 480, 360);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            world.getConnection().waitForChunksRender();
            for (String command : List.of("gamerule minecraft:spawn_mobs false", "gamerule minecraft:advance_time false", "time set noon",
                    "gamemode survival @a")) {
                command(command);
            }
            for (String beast : beasts) {
                switch (beast) {
                    case "mockmonkey" -> {
                        thrownSword();
                        ghosts();
                    }
                    case "stormheron" -> oreSparks();
                    case "rimehare" -> ice();
                    default -> pile();
                }
                clear();
            }
        }
        sheet.save();
    }

    /** With the real keys, so that this also tests what the client sends. */
    private void thrownSword() {
        stand("0.5 -60 -4.5 0 5");
        give(ExtendedFixtures.with(Items.IRON_SWORD, MockmonkeyModule.TYPE, 7));
        command("summon cow 0.5 -60 6 {NoAI:1b,Health:10f}");
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(30);
        context.getInput().pressKey(options -> options.keyAttack);
        shots("thrown sword", 3, 6, 10, 20, 27);
        context.getInput().releaseKey(options -> options.keyShift);
        boolean thrown = world.getServer().computeOnServer(server -> {
            ServerPlayer player = player(server);
            return player.getCooldowns().isOnCooldown(player.getMainHandItem());
        });
        if (!thrown) {
            throw new AssertionError("The click didn't throw the sword");
        }
    }

    private void ghosts() {
        stand("0.5 -60 -4.5 0 -5");
        give(ExtendedFixtures.with(Items.BOW, MockmonkeyModule.TYPE, 7));
        context.waitTicks(20);
        world.getServer().runOnServer(server -> {
            ServerPlayer player = player(server);
            // Slower than a real shot, to have them in the picture.
            Projectile.spawnProjectile(new Arrow(player.level(), player, new ItemStack(Items.ARROW), player.getMainHandItem()), player.level(),
                    new ItemStack(Items.ARROW), shot -> shot.shootFromRotation(player, player.getXRot(), player.getYRot(), 0, 1, 0));
        });
        shots("ghost shots", 3, 6);
    }

    /** Mines an ore out of a wall. Another one is hidden behind the stone to the right of it, so the sparks belong on the right. */
    private void oreSparks() {
        command("fill -4 -61 -4 4 -61 4 stone");
        command("fill -4 -60 -3 4 -57 0 stone");
        command("setblock 0 -59 0 iron_ore");
        command("setblock 2 -59 -1 iron_ore");
        // Aimed from the feet, so this is as far below the ore as the feet are below the eyes.
        command("tp @p -0.6 -60 2.8 facing 0.5 -60.12 0.5");
        context.waitTicks(20);
        world.getServer().runOnServer(server -> {
            ServerPlayer player = player(server);
            player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_PICKAXE, StormheronModule.TYPE, 3));
            player.gameMode.destroyBlock(new BlockPos(0, -59, 0));
        });
        context.waitTicks(12);
        sheet.shoot("ore sparks");
    }

    /** On water and on a husk. */
    private void ice() {
        world.getServer().runOnServer(server -> {
            ServerPlayer player = player(server);
            player.setItemSlot(EquipmentSlot.FEET, ExtendedFixtures.with(Items.IRON_BOOTS, RimehareModule.TYPE, 5));
            // The husk must not end the scene.
            player.setPermanentlyInvulnerable(true);
        });
        command("tp @p 0.5 -60 0.5");
        // The game asks the armour only every 10 ticks, and not at all in Spectator mode.
        context.waitTicks(15);
        command("fill -10 -61 -10 10 -61 10 water");
        // A block up, so that the water is frozen before the player is in it.
        command("tp @p 0.5 -59 0.5 20 20");
        context.waitTicks(30);
        sheet.shoot("on the water, after 1.5 s");
        world.getServer().runOnServer(server -> {
            ServerPlayer player = player(server);
            Arrow arrow = new Arrow(player.level(), player, new ItemStack(Items.ARROW), ExtendedFixtures.with(Items.BOW, RimehareModule.TYPE, 5));
            Projectile.spawnProjectile(arrow, player.level(), new ItemStack(Items.ARROW), shot -> {
                shot.snapTo(-2.5, -56, 7.5);
                shot.setDeltaMovement(0, -1, 0);
            });
        });
        context.waitTicks(15);
        sheet.shoot("a raft");
        world.getServer().runOnServer(server -> {
            ServerPlayer player = player(server);
            Husk husk = EntityTypes.HUSK.create(player.level(), EntitySpawnReason.COMMAND);
            husk.snapTo(-1, -60, 4.5, 160, 0);
            husk.setTarget(player);
            player.level().addFreshEntity(husk);
            PowerEvents.onGuard(player, ExtendedFixtures.with(Items.SHIELD, RimehareModule.TYPE, 5), husk);
        });
        // Level V: 1.5 seconds.
        context.waitTicks(5);
        sheet.shoot("a frozen husk");
        context.waitTicks(20);
        sheet.shoot("a frozen husk, a second later");
    }

    /** A blow at one of four husks pulls the others in. */
    private void pile() {
        command("tp @p 0.5 -58 8 facing 0.5 -59.5 0.5");
        context.waitTicks(20);
        world.getServer().runOnServer(server -> {
            ServerPlayer player = player(server);
            player.setItemInHand(InteractionHand.MAIN_HAND, ExtendedFixtures.with(Items.IRON_SWORD, LeadtoadModule.TYPE, 3));
            Mob middle = husk(player.level(), 0.5, 0.5);
            husk(player.level(), 3.7, 0.5);
            husk(player.level(), -2.7, 1.5);
            husk(player.level(), 0.5, -2.7);
            Later.run(10, () -> middle.hurtServer(player.level(), player.damageSources().playerAttack(player), 1));
        });
        shots("pile", 9, 13, 18, 30);
    }

    /** An enemy that stands where it is. */
    private static Mob husk(ServerLevel level, double x, double z) {
        Mob husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
        husk.removeFreeWill();
        husk.snapTo(x, -60, z, 0, 0);
        level.addFreshEntity(husk);
        return husk;
    }

    /** @param at the end of a {@code tp} command */
    private void stand(String at) {
        command("tp @p " + at);
        context.waitTicks(10);
    }

    private void give(ItemStack stack) {
        world.getServer().runOnServer(server -> player(server).setItemInHand(InteractionHand.MAIN_HAND, stack));
    }

    /** Takes one picture at each of these ticks from now on. */
    private void shots(String label, int... ticks) {
        int now = 0;
        for (int tick : ticks) {
            context.waitTicks(tick - now);
            now = tick;
            sheet.shoot(label + ", tick " + tick);
        }
    }

    private void clear() {
        command("kill @e[type=!player]");
        command("clear @a");
        command("tp @p 0.5 -60 0.5");
        command("fill -14 -60 -14 14 -52 14 air");
        command("fill -14 -61 -14 14 -61 14 grass_block");
        // Until the smoke of the dead is gone.
        context.waitTicks(60);
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }
}
