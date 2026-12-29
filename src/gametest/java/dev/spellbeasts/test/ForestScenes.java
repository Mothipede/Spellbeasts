package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.mendingstag.MendingStagModule;
import dev.spellbeasts.beast.owl.OwlModule;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * The Stag and the Dreadowl at work on a husk, which is as tall as a player: whether what strikes is what one sees. Then both
 * skins of each, ordinary and rare. Written to {@code build/pictures/<id>_scenes.png} and {@code <id>_choose.png}.
 */
public final class ForestScenes implements FabricClientGameTest {
    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        this.context = context;
        if (only.isEmpty() || only.contains("mending_stag")) {
            take(MendingStagModule.TYPE, this::stag);
        }
        if (only.isEmpty() || only.contains("owl")) {
            take(OwlModule.TYPE, this::owl);
        }
    }

    private void take(BeastType<?> type, Runnable scenes) {
        String id = type.id().getPath();
        context.runOnClient(client -> client.gui.hud.toggle());
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("gamerule minecraft:advance_time false");
            command("gamemode spectator @a");
            command("time set noon");
            sheet = new Sheet(context, id + "_scenes", 480, 360);
            scenes.run();
            sheet.save();
            sheet = new Sheet(context, id + "_choose", 1600, 1200);
            choose(type);
            sheet.save();
        }
        context.runOnClient(client -> client.gui.hud.toggle());
    }

    private void stag() {
        camera("5 -58.6 -3 facing 0.5 -60.3 1.5");
        begin(MendingStagModule.TYPE, false, "tilt", -60, 8);
        shoot("tilt: scrapes the ground", 10);
        shoot("tilt: about to run", 9);
        shoot("tilt: runs", 6);
        leave();
        begin(MendingStagModule.TYPE, false, "antler_toss", -60, 2);
        shoot("toss: antlers in the ground", 15);
        shoot("toss: rips up", 4);
        shoot("toss: after it", 4);
        leave();
        begin(MendingStagModule.TYPE, false, "vault_kick", -60, 3);
        shoot("vault: gathers itself", 12);
        shoot("vault: over it", 9);
        shoot("vault: kick", 6);
        leave();
        begin(MendingStagModule.TYPE, true, "roar", -60, 5);
        shoot("rare, roar: fills itself with air", 20);
        shoot("rare, roar", 7);
        leave();
        begin(MendingStagModule.TYPE, true, "whirl", -60, 3.4);
        shoot("rare, whirl: winds up", 15);
        for (int i = 0; i < 4; i++) {
            shoot("rare, whirl " + i, 3);
        }
        shoot("rare, whirl: has caught it", 8);
        shoot("rare: the toss that follows", 16);
        shoot("rare: tossed", 6);
        leave();
        begin(MendingStagModule.TYPE, true, "antler_toss", -60, 2);
        shoot("rare, toss: antlers in the ground", 15);
        shoot("rare, toss: rips up", 5);
        leave();
        begin(MendingStagModule.TYPE, true, "tilt", -60, 8);
        shoot("rare, tilt: about to run", 19);
        shoot("rare, tilt: runs", 6);
        leave();
    }

    private void owl() {
        camera("4.5 -58.4 5.5 facing 0.5 -59 0.5");
        begin(OwlModule.TYPE, false, "swoop", -56, 6);
        shoot("swoop: hangs in the air", 12);
        shoot("swoop: its aim is fixed", 7);
        shoot("swoop: feet first", 7);
        leave();
        begin(OwlModule.TYPE, false, "talons", -60, 2);
        shoot("talons: one foot", 14);
        shoot("talons: the other", 4);
        leave();
        begin(OwlModule.TYPE, false, "gust", -60, 3);
        shoot("gust: wings back", 17);
        shoot("gust", 4);
        leave();
        begin(OwlModule.TYPE, true, "stare", -60, 7);
        camera("1.2 -58.6 4 facing 0.5 -59 -2.5");
        shoot("rare, stare: spreads its wings", 6);
        shoot("rare, stare: they light up", 10);
        shoot("rare, stare: about to flare", 10);
        shoot("rare, stare", 6);
        leave();
        command("time set midnight");
        begin(OwlModule.TYPE, true, "stare", -60, 7);
        shoot("night: they light up", 18);
        shoot("night: stare", 13);
        leave();
        command("time set noon");
        camera("6 -57.4 7 facing 0.5 -57.4 2.5");
        begin(OwlModule.TYPE, true, "snatch", -56, 6);
        shoot("rare, snatch: opens its claws", 17);
        shoot("rare, snatch: comes", 14);
        for (int i = 0; i < 5; i++) {
            shoot("rare, carry " + i, 6);
        }
        leave();
    }

    /** Both skins of the ordinary one and of the rare one, from so far away that the name tag stays hidden. */
    private void choose(BeastType<?> type) {
        boolean isOwl = type == OwlModule.TYPE;
        camera(isOwl ? "4.7 -59.7 8.3 facing 0.5 -60.7 0.5" : "5.9 -59.2 8.6 facing 0.6 -60.1 0.9");
        for (int i = 0; i < 4; i++) {
            boolean isRare = i >= 2;
            boolean isSecond = i % 2 == 1;
            world.getServer().runOnServer(server -> {
                BeastEntity beast = summon(server.overworld(), type, isRare, -60, 0.5);
                beast.setNoAi(true);
                beast.setOnGround(true);
                if (isSecond) {
                    beast.setCustomName(Component.literal("B"));
                }
            });
            context.waitTicks(8);
            sheet.shoot((isRare ? "rare " : "") + (isSecond ? "B" : "A"));
            leave();
        }
        if (isOwl) {
            // The wings are the other half of it.
            camera("1.3 -59.5 8.6 facing 0.5 -60.7 0.5");
            for (int i = 0; i < 2; i++) {
                boolean isSecond = i == 1;
                world.getServer().runOnServer(server -> {
                    BeastEntity beast = summon(server.overworld(), type, true, -60, 0.5);
                    beast.setNoAi(true);
                    beast.setOnGround(true);
                    if (isSecond) {
                        beast.setCustomName(Component.literal("B"));
                    }
                    Poses.attack(beast, named(type, "stare"));
                });
                shoot("stare " + (isSecond ? "B" : "A"), 20);
                leave();
            }
        }
    }

    private static Attack named(BeastType<?> type, String name) {
        return type.attacks().stream().filter(attack -> attack.name().equals(name)).findFirst().orElseThrow();
    }

    private static BeastEntity summon(ServerLevel level, BeastType<?> type, boolean isRare, double y, double z) {
        BeastEntity beast = type.entity().create(level, EntitySpawnReason.COMMAND);
        beast.snapTo(0.5, y, z, 0, 0);
        beast.setYBodyRot(0);
        beast.setYHeadRot(0);
        beast.setPersistenceRequired();
        beast.setBeastLevel(3);
        beast.setRare(isRare);
        level.addFreshEntity(beast);
        return beast;
    }

    /** One that begins this attack on a husk so far in front of it. */
    private void begin(BeastType<?> type, boolean isRare, String attack, double y, double distance) {
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            Husk husk = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
            husk.snapTo(0.5, -60, -2 + distance, 180, 0);
            husk.removeFreeWill();
            husk.setPersistenceRequired();
            husk.setYBodyRot(180);
            husk.setYHeadRot(180);
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            husk.setHealth(1000);
            level.addFreshEntity(husk);
            BeastEntity beast = summon(level, type, isRare, y, -2);
            beast.setNoGravity(y > -60);
            beast.setTarget(husk);
            Poses.attack(beast, named(type, attack));
        });
    }

    /** Takes everybody away without a puff of smoke, and waits for what the attack has thrown up. */
    private void leave() {
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            level.getEntitiesOfClass(Mob.class, new AABB(-100, -64, -100, 100, 100, 100)).forEach(Entity::discard);
        });
        context.waitTicks(30);
    }

    private void shoot(String label, int ticks) {
        context.waitTicks(ticks);
        sheet.shoot(label);
    }

    /** Where the player stands and looks, as the end of a {@code tp} command. */
    private void camera(String place) {
        command("tp @p " + place);
        context.waitTicks(5);
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }
}
