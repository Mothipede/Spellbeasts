package dev.spellbeasts.beast.riptail;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.test.Sheet;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;

/**
 * Pictures of the Riptail in the water and on its bank, with a cow as the target: swimming, in each attack, its
 * stone, and stranded. Written to {@code build/pictures/riptail_scenes.png}.
 */
public final class RiptailScenes implements FabricClientGameTest {
    /** The longest wait for anything in a scene, in ticks. Without a limit a mistake would hang the whole run. */
    private static final int PATIENCE = 400;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("riptail")) {
            return;
        }
        this.context = context;
        sheet = new Sheet(context, "riptail_scenes", 480, 270);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("gamerule minecraft:advance_time false");
            command("gamerule minecraft:advance_weather false");
            command("gamemode spectator @a");
            command("time set 1000");
            command("fill -14 -61 -14 14 -61 14 sand");
            command("fill -12 -62 -12 12 -61 1 water");
            swim();
            fight();
        }
        sheet.save();
    }

    private void swim() {
        command("tp @p 3 -59.5 -1.5 facing 0.5 -60.5 -4.5");
        world.getServer().runOnServer(server -> add(server.overworld()));
        context.waitTicks(20);
        sheet.shoot("afloat");
        command("time set midnight");
        context.waitTicks(5);
        sheet.shoot("afloat, night");
        command("time set 1000");
        command("tp @p 6 -58.5 3 facing 0.5 -60.5 0");
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
            cow.snapTo(0.5, -60, 5.5, 30, 0);
            cow.setNoAi(true);
            // So that it survives. Nothing hunts what can't be hurt.
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            cow.setHealth(1000);
            level.addFreshEntity(cow);
            riptail(level).setTarget(cow);
        });
        context.waitTicks(8);
        sheet.shoot("swims");
    }

    private void fight() {
        begin(Riptail.SKIP);
        context.waitTicks(10);
        sheet.shoot("taps its stone");
        waitUntil(riptail -> !riptail.hasStone());
        context.waitTicks(4);
        sheet.shoot("the stone skips");
        waitUntil(riptail -> !stone(riptail).isFlying());
        context.waitTicks(10);
        sheet.shoot("the stone lies there");
        waitUntil(Riptail::hasStone);
        begin(Riptail.SPIN);
        context.waitTicks(12);
        sheet.shoot("swims a ring");
        context.waitTicks(10);
        sheet.shoot("spins");
        waitUntil(riptail -> riptail.currentAttack() == null);
        begin(Riptail.SLAP);
        context.waitTicks(10);
        sheet.shoot("lifts its tail");
        context.waitTicks(10);
        sheet.shoot("the wave");
        begin(Riptail.BITE);
        context.waitTicks(10);
        sheet.shoot("bites");
        world.getServer().runOnServer(server -> riptail(server.overworld()).setRare(true));
        begin(Riptail.FRENZY);
        context.waitTicks(25);
        sheet.shoot("rare: frenzy");
        waitUntil(riptail -> riptail.currentAttack() == null);
        begin(Riptail.MAELSTROM);
        context.waitTicks(16);
        sheet.shoot("rare: lifts its tail");
        context.waitTicks(22);
        sheet.shoot("rare: two rings");
        world.getServer().runOnServer(server -> {
            Riptail riptail = riptail(server.overworld());
            Poses.idle(riptail);
            riptail.setTarget(null);
            riptail.snapTo(2.5, -60, 3.5, -40, 0);
            riptail.setNoAi(true);
        });
        context.waitTicks(5);
        world.getServer().runOnServer(server -> riptail(server.overworld()).open(200));
        command("tp @p 4 -60 5.5 facing 2.5 -59.6 3.5");
        context.waitTicks(20);
        sheet.shoot("stranded");
    }

    /** One that floats in the water and hasn't noticed anyone. */
    private static void add(ServerLevel level) {
        Riptail riptail = RiptailModule.TYPE.entity().create(level, EntitySpawnReason.COMMAND);
        riptail.snapTo(0.5, -61, -4.5, 0, 0);
        riptail.setPersistenceRequired();
        riptail.setBeastLevel(3);
        level.addFreshEntity(riptail);
    }

    /** Makes it do this now, whatever it was about to do, in the water near the bank and in front of the camera. */
    private void begin(Attack attack) {
        world.getServer().runOnServer(server -> {
            Riptail riptail = riptail(server.overworld());
            Poses.idle(riptail);
            riptail.snapTo(0.5, -61, -1.5, 0, 0);
            Poses.attack(riptail, attack);
        });
    }

    /** Waits until this is true of the one otter there is. Fails if that never happens. */
    private void waitUntil(Predicate<Riptail> condition) {
        for (int i = 0; i < PATIENCE; i++) {
            if (world.getServer().computeOnServer(server -> condition.test(riptail(server.overworld())))) {
                return;
            }
            context.waitTick();
        }
        throw new AssertionError("The otter never did it");
    }

    private static Riptail riptail(ServerLevel level) {
        return level.getEntities(RiptailModule.TYPE.entity(), LivingEntity::isAlive).getFirst();
    }

    private static RiptailStone stone(Riptail riptail) {
        return ((ServerLevel) riptail.level()).getEntities(RiptailModule.STONE, stone -> true).getFirst();
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }
}
