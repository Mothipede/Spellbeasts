package dev.spellbeasts.beast.squid;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.test.Sheet;
import java.util.List;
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
 * Pictures of the Inkhook in a real fight with a cow, from further away than the usual ones: the whole length of its tentacle, its
 * ink, the rare one, and how it swims. Written to {@code build/pictures/squid_scenes.png}.
 */
public final class SquidScenes implements FabricClientGameTest {
    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("squid")) {
            return;
        }
        this.context = context;
        sheet = new Sheet(context, "squid_scenes", 480, 300);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            world.getConnection().waitForChunksRender();
            for (String command : List.of("gamerule minecraft:spawn_mobs false", "gamerule minecraft:advance_time false",
                    "gamemode spectator @a", "time set 1000", "fill -14 -61 -14 14 -61 14 stone")) {
                command(command);
            }
            world.getServer().runOnServer(server -> add(server.overworld()));
            command("tp @p 7 -58.6 3 facing 0 -59.6 3");
            for (Attack attack : List.of(Squid.LASH, Squid.JET, Squid.DART, Squid.WHIRL)) {
                shoot(attack, attack.windUp() - 3, "wind-up");
                shoot(attack, attack.windUp() + 4, "strike");
            }
            // The cow can't be pulled, so it is put where the pull would have ended.
            shoot(Squid.BITE, 5, "reels in", 0, 2.2);
            shoot(Squid.BITE, 11, "wind-up", 0, 2.2);
            shoot(Squid.BITE, 14, "strike", 0, 2.2);
            command("tp @p -2 -59.6 7.6 facing 0 -60 4");
            // A side step by the cow, as a player should do it.
            shoot(Squid.LASH, 30, "the end is stuck", 2.4, 5.2);
            command("tp @p 7 -58.6 3 facing 0 -59.6 3");
            world.getServer().runOnServer(server -> squid(server.overworld()).setRare(true));
            shoot(Squid.WHIRL, 18, "the anchor swings");
            shoot(Squid.INK_RAIN, 45, "strike");
            shoot(Squid.GRASP, 23, "wind-up");
            shoot(Squid.GRASP, 36, "strike");
            shoot(Squid.CRUSH, 13, "wind-up");
            shoot(Squid.CRUSH, 18, "strike");
            swim();
        }
        sheet.save();
    }

    /** Puts everyone back into place, and takes the picture this many ticks into the attack. */
    private void shoot(Attack attack, int tick, String when) {
        shoot(attack, tick, when, 0, 5.2);
    }

    /**
     * @param aside how far the cow steps aside when the aim is fixed, in blocks
     * @param away how far away it stands
     */
    private void shoot(Attack attack, int tick, String when, double aside, double away) {
        world.getServer().runOnServer(server -> {
            Squid squid = squid(server.overworld());
            Poses.idle(squid);
            squid.snapTo(0, -60, 0, 0, 0);
            squid.setYBodyRot(0);
            LivingEntity cow = server.overworld().getEntities(EntityTypes.COW, LivingEntity::isAlive).getFirst();
            cow.snapTo(0, -60, away, 90, 0);
            squid.setTarget(cow);
            Poses.attack(squid, attack);
        });
        if (aside > 0) {
            context.waitTicks(attack.windUp() - 4);
            command("tp @e[type=cow] " + aside + " -60 5.2");
            tick -= attack.windUp() - 4;
        }
        context.waitTicks(tick);
        sheet.shoot(attack.name() + ": " + when);
    }

    private void swim() {
        command("fill -14 -60 -14 14 -54 14 glass outline");
        command("fill -13 -60 -13 13 -55 13 water");
        command("tp @p 5 -57 5 facing 0 -57.5 0");
        world.getServer().runOnServer(server -> {
            server.overworld().getEntities(EntityTypes.COW, LivingEntity::isAlive).forEach(Cow::discard);
            Squid squid = squid(server.overworld());
            Poses.idle(squid);
            squid.setRare(false);
            squid.setTarget(null);
            squid.setNoAi(true);
            squid.snapTo(0, -58, 0, 0, 0);
        });
        context.waitTicks(25);
        sheet.shoot("swims");
    }

    private static void add(ServerLevel level) {
        Squid squid = SquidModule.TYPE.entity().create(level, EntitySpawnReason.COMMAND);
        squid.setPersistenceRequired();
        squid.setBeastLevel(3);
        squid.snapTo(0, -60, 0, 0, 0);
        level.addFreshEntity(squid);
        Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
        cow.setNoAi(true);
        // So that it survives. Nothing hunts what can't be hurt.
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        cow.setHealth(1000);
        cow.snapTo(0, -60, 5.2, 90, 0);
        level.addFreshEntity(cow);
    }

    private static Squid squid(ServerLevel level) {
        return level.getEntities(SquidModule.TYPE.entity(), LivingEntity::isAlive).getFirst();
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }
}
