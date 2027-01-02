package dev.spellbeasts.beast.gravemare;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.test.Sheet;
import dev.spellbeasts.test.SkinChoice;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.phys.Vec3;

/**
 * Pictures of the Gravemare's fight as it really goes, with a cow as the target, and of a ride as the rider sees it, with the
 * real keys of a player. Written to {@code build/pictures/gravemare_scenes.png}.
 */
public final class GravemareScenes implements FabricClientGameTest {
    /** The longest wait for anything in a scene, in ticks. Without a limit a mistake would hang the whole run. */
    private static final int PATIENCE = 400;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("gravemare")) {
            return;
        }
        this.context = context;
        sheet = new Sheet(context, "gravemare_scenes", 480, 270);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("gamerule minecraft:advance_time false");
            command("time set midnight");
            command("gamemode spectator @a");
            command("tp @p 9 -56 2 facing 0 -59.5 2");
            fight();
            ride();
        }
        sheet.save();
        SkinChoice.take(context, GravemareModule.TYPE, 3.9, 1.15, List.of(new SkinChoice.Moment("at rest", null, 8),
                new SkinChoice.Moment("about to gallop", Gravemare.PASS, 18), new SkinChoice.Moment("about to stamp", Gravemare.REAR, 23),
                new SkinChoice.Moment("kicks", Gravemare.KICK, 14)));
    }

    private void fight() {
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
            cow.snapTo(0.5, -60, 4.5, 90, 0);
            cow.setNoAi(true);
            // So that it survives. Nothing hunts what can't be hurt.
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            cow.setHealth(1000);
            level.addFreshEntity(cow);
            spawn(level, new Vec3(0.5, -60, -4.5), cow);
        });
        waitUntil(mare -> mare.currentAttack() == Gravemare.PASS);
        context.waitTicks(14);
        sheet.shoot("paws the ground");
        context.waitTicks(12);
        sheet.shoot("gallops");
        // It only rears at somebody who is close, and rides past a cow that stands still. So a second one begins close to it.
        command("kill @e[type=spellbeasts:gravemare]");
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            spawn(level, new Vec3(0.5, -60, 0.5), level.getEntities(EntityTypes.COW, LivingEntity::isAlive).getFirst());
        });
        waitUntil(mare -> mare.currentAttack() == Gravemare.REAR);
        context.waitTicks(20);
        sheet.shoot("rears up");
        context.waitTicks(10);
        sheet.shoot("the ring");
        context.waitTicks(20);
        sheet.shoot("rests, now one can get on");
        command("kill @e[type=spellbeasts:gravemare]");
        command("tp @p 6 -58.5 2 facing 0 -59.5 2.5");
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            Cow cow = level.getEntities(EntityTypes.COW, LivingEntity::isAlive).getFirst();
            // Without a will it keeps the speed of a blow for ever, and would count as running.
            cow.setDeltaMovement(Vec3.ZERO);
            cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            spawn(level, new Vec3(0.5, -60, 2.1), cow);
        });
        waitUntil(mare -> mare.currentAttack() == Gravemare.KICK);
        context.waitTicks(9);
        sheet.shoot("whirls round");
        context.waitTicks(4);
        sheet.shoot("kicks");
        command("kill @e[type=spellbeasts:gravemare]");
        command("tp @p 9 -56 2 facing 0 -59.5 1");
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            spawn(level, new Vec3(0.5, -60, -4.5), level.getEntities(EntityTypes.COW, LivingEntity::isAlive).getFirst());
            Gravemare mare = mare(level);
            mare.setRare(true);
            Poses.attack(mare, Gravemare.GRAVE_FIRE);
        });
        context.waitTicks(25);
        sheet.shoot("rare: fire runs from its hoof");
        context.waitTicks(13);
        sheet.shoot("rare: and breaks out");
        command("kill @e[type=!player]");
        context.waitTicks(30);
    }

    /** With the camera in the rider's eyes: can they tell to which side its head has turned? */
    private void ride() {
        command("gamemode survival @a");
        // Neither the ring nor a fall must end the scene. An invulnerable player wouldn't do, because nothing hunts them.
        command("effect give @a minecraft:resistance infinite 4 true");
        command("tp @p 0.5 -60 0.5 0 15");
        world.getServer().runOnServer(server -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            spawn(server.overworld(), new Vec3(0.5, -60, 3.5), player);
        });
        waitUntil(mare -> {
            ServerPlayer player = mare.level().getServer().getPlayerList().getPlayers().getFirst();
            player.interactOn(mare, InteractionHand.MAIN_HAND, Vec3.ZERO);
            return player.isPassenger();
        });
        for (int i = 1; i <= Gravemare.BUCKS; i++) {
            waitUntil(mare -> isBuck(mare.currentAttack()));
            Attack buck = world.getServer().computeOnServer(server -> mare(server.overworld()).currentAttack());
            Function<Options, KeyMapping> key = options -> buck == Gravemare.BUCK_LEFT ? options.keyLeft : options.keyRight;
            context.getInput().holdKey(key);
            context.waitTicks(12);
            sheet.shoot("buck " + i + ": " + buck.name());
            waitUntil(mare -> !isBuck(mare.currentAttack()));
            context.getInput().releaseKey(key);
        }
        waitUntil(Gravemare::isOpen);
        context.waitTicks(10);
        sheet.shoot("it kneels");
    }

    private static boolean isBuck(Attack attack) {
        return attack == Gravemare.BUCK_LEFT || attack == Gravemare.BUCK_RIGHT;
    }

    private static void spawn(ServerLevel level, Vec3 at, LivingEntity target) {
        Gravemare mare = GravemareModule.TYPE.entity().create(level, EntitySpawnReason.COMMAND);
        mare.snapTo(at.x, at.y, at.z, 0, 0);
        mare.setPersistenceRequired();
        mare.setBeastLevel(3);
        mare.setTarget(target);
        level.addFreshEntity(mare);
    }

    private static Gravemare mare(ServerLevel level) {
        return level.getEntities(GravemareModule.TYPE.entity(), LivingEntity::isAlive).getFirst();
    }

    /** Waits until this is true of the one horse there is. Fails if that never happens. */
    private void waitUntil(Predicate<Gravemare> condition) {
        for (int i = 0; i < PATIENCE; i++) {
            if (world.getServer().computeOnServer(server -> condition.test(mare(server.overworld())))) {
                return;
            }
            context.waitTick();
        }
        throw new AssertionError("The horse never did it");
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }
}
