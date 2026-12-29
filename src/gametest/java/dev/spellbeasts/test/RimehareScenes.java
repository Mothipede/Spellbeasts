package dev.spellbeasts.test;

import dev.spellbeasts.beast.rimehare.RimePlate;
import dev.spellbeasts.beast.rimehare.Rimehare;
import dev.spellbeasts.beast.rimehare.RimehareModule;
import dev.spellbeasts.power.PowerEvents;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Pictures of the Rimehare's fight as it really goes, with a cow as the target, and of its power on water and on a husk.
 * Written to {@code build/pictures/rimehare_scenes.png}.
 */
public final class RimehareScenes implements FabricClientGameTest {
    /** The longest wait for anything in a scene, in ticks. Without a limit a mistake would hang the whole run. */
    private static final int PATIENCE = 400;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("rimehare")) {
            return;
        }
        this.context = context;
        sheet = new Sheet(context, "rimehare_scenes", 480, 270);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("gamerule minecraft:advance_time false");
            command("gamerule minecraft:advance_weather false");
            command("gamemode spectator @a");
            command("time set noon");
            command("fill -14 -61 -14 14 -61 14 snow_block");
            command("tp @p 5 -56 7 facing -1 -60.5 0.5");
            track("snow", 120);
            star("snow");
            command("fill -14 -61 -14 14 -61 14 grass_block");
            command("time set midnight");
            command("fill -14 -60 -14 14 -60 14 snow[layers=2]");
            track("night, low health", 24);
            star("night");
            command("fill -14 -60 -14 14 -60 14 air");
            command("time set noon");
            power();
        }
        sheet.save();
    }

    /** One fight: it lays its track, thumps, races, and trips at a gap. */
    private void track(String place, float health) {
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
            cow.snapTo(0.5, -60, 1.5, 30, 0);
            cow.setNoAi(true);
            // So that it survives the race. Nothing hunts what can't be hurt.
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            cow.setHealth(1000);
            level.addFreshEntity(cow);
            Rimehare hare = RimehareModule.TYPE.entity().create(level, EntitySpawnReason.COMMAND);
            hare.snapTo(0.5, -60, -4.5, 0, 0);
            hare.setPersistenceRequired();
            hare.setBeastLevel(3);
            hare.setHealth(health);
            hare.setTarget(cow);
            level.addFreshEntity(hare);
        });
        waitUntil(hare -> plates((ServerLevel) hare.level()).size() > 5);
        sheet.shoot(place + ": lays its track");
        waitUntil(hare -> attack(hare).equals("track"));
        context.waitTicks(12);
        sheet.shoot(place + ": second thump");
        context.waitTicks(9);
        sheet.shoot(place + ": third thump");
        context.waitTicks(8);
        sheet.shoot(place + ": races");
        world.getServer().runOnServer(server -> {
            // The end of the track where it started, which is still ahead of it.
            RimePlate plate = plates(server.overworld()).get(3);
            plate.hurtServer(server.overworld(), plate.damageSources().generic(), 1);
        });
        context.waitTicks(3);
        sheet.shoot(place + ": a gap");
        waitUntil(Rimehare::isOpen);
        context.waitTicks(6);
        sheet.shoot(place + ": trips");
        context.waitTicks(20);
        sheet.shoot(place + ": open");
        waitUntil(hare -> attack(hare).equals("bloom"));
        context.waitTicks(20);
        sheet.shoot(place + ": frost comes");
        context.waitTicks(6);
        sheet.shoot(place + ": frost bloom");
        command("kill @e[type=!player]");
        context.waitTicks(30);
    }

    /** The rare one's star of thorns, which it makes in every second rare attack. */
    private void star(String place) {
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
            cow.snapTo(0.5, -60, 3.5, 30, 0);
            cow.setNoAi(true);
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            cow.setHealth(1000);
            level.addFreshEntity(cow);
            Rimehare hare = RimehareModule.TYPE.entity().create(level, EntitySpawnReason.COMMAND);
            hare.snapTo(0.5, -60, -1.5, 0, 0);
            hare.setPersistenceRequired();
            hare.setBeastLevel(3);
            hare.setRare(true);
            hare.setTarget(cow);
            level.addFreshEntity(hare);
        });
        waitUntil(hare -> attack(hare).equals("thorns"));
        context.waitTicks(12);
        sheet.shoot(place + ", rare: ice spreads");
        context.waitTicks(11);
        sheet.shoot(place + ", rare: it lights up");
        context.waitTicks(6);
        sheet.shoot(place + ", rare: thorns");
        command("kill @e[type=!player]");
        context.waitTicks(30);
    }

    private void power() {
        world.getServer().runOnServer(server -> {
            ServerPlayer player = player(server);
            player.setItemSlot(EquipmentSlot.FEET, Fixtures.with(Items.IRON_BOOTS, RimehareModule.TYPE, 5));
            // The husk must not end the scene.
            player.setPermanentlyInvulnerable(true);
        });
        command("gamemode survival @a");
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
            Arrow arrow = new Arrow(player.level(), player, new ItemStack(Items.ARROW), Fixtures.with(Items.BOW, RimehareModule.TYPE, 5));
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
            PowerEvents.onGuard(player, Fixtures.with(Items.SHIELD, RimehareModule.TYPE, 5), husk);
        });
        // Level V: 1.5 seconds.
        context.waitTicks(5);
        sheet.shoot("a frozen husk");
        context.waitTicks(20);
        sheet.shoot("a frozen husk, a second later");
    }

    /** Waits until this is true of the one hare there is. Fails if that never happens. */
    private void waitUntil(Predicate<Rimehare> condition) {
        for (int i = 0; i < PATIENCE; i++) {
            if (world.getServer().computeOnServer(server -> condition.test(server.overworld()
                    .getEntities(RimehareModule.TYPE.entity(), LivingEntity::isAlive).getFirst()))) {
                return;
            }
            context.waitTick();
        }
        throw new AssertionError("The hare never did it");
    }

    private static String attack(Rimehare hare) {
        return hare.currentAttack() == null ? "" : hare.currentAttack().name();
    }

    /** All of its ice, in the order in which it was laid. */
    private static List<? extends RimePlate> plates(ServerLevel level) {
        return level.getEntities(RimehareModule.PLATE, plate -> !plate.isShattered()).stream()
                .sorted(Comparator.comparingInt(RimePlate::getId)).toList();
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }
}
