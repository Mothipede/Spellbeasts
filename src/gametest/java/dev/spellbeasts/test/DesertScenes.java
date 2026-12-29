package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.anvilback.AnvilbackModule;
import dev.spellbeasts.beast.scorpion.ScorpionModule;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Pictures from near by of the two beasts of the desert on their own sand: whether the part that seems to strike really gets to
 * somebody who stands there, what glows and moves while it does, and both skins side by side. Writes
 * {@code build/pictures/<id>_near.png} and {@code <id>_skins.png}.
 */
public final class DesertScenes implements FabricClientGameTest {
    private static final Vec3 STAGE = new Vec3(0.5, -60, 0.5);

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;

    @Override
    public void runTest(ClientGameTestContext testContext) {
        List<String> only = List.of(System.getProperty("spellbeasts.beast", "").split(","));
        for (BeastType<?> type : List.of(AnvilbackModule.TYPE, ScorpionModule.TYPE)) {
            String name = type.id().getPath();
            if (!only.contains("") && !only.contains(name)) {
                continue;
            }
            context = testContext;
            try (TestSingleplayerContext created = context.worldBuilder().create()) {
                world = created;
                world.getConnection().waitForChunksRender();
                run("gamerule minecraft:spawn_mobs false", "gamemode spectator @a", "time set 6000", "fill -24 -61 -24 24 -61 24 minecraft:sand");
                skins(type, name);
                sheet = new Sheet(context, name + "_near", 640, 480);
                for (Attack attack : type.attacks()) {
                    scene(type, attack);
                }
                sheet.save();
            }
        }
    }

    private void run(String... commands) {
        for (String command : commands) {
            world.getServer().runCommand(command);
        }
    }

    /** The two skins from the side one meets it on, ordinary and rare, and by night. */
    private void skins(BeastType<?> type, String name) {
        sheet = new Sheet(context, name + "_skins", 640, 480);
        for (boolean rare : new boolean[] {false, true}) {
            for (int time : new int[] {6000, 18000}) {
                run("time set " + time);
                for (boolean second : new boolean[] {false, true}) {
                    clear("2.6 -59.6 4 146 16");
                    spawn(type, rare, second, null);
                    context.waitTicks(10);
                    sheet.shoot((second ? "B" : "A") + (rare ? ", rare" : "") + (time > 12000 ? ", night" : ""));
                }
            }
        }
        run("time set 6000");
        sheet.save();
    }

    /** Four moments of one attack: before it lands, just when it does, a little later, and when it is over. Somebody stands in its way. */
    private void scene(BeastType<?> type, Attack attack) {
        clear("5 -59.4 2.6 105 14");
        spawn(type, type.rareAttacks().contains(attack), false, attack);
        int now = 0;
        for (int tick : new int[] {attack.windUp() - 2, attack.windUp() + 2, attack.windUp() + Math.max(8, attack.active() / 2), attack.windUp() + attack.active() + 6}) {
            context.waitTicks(tick - now);
            now = tick;
            sheet.shoot(attack.name() + ", tick " + tick);
        }
    }

    /** @param camera where its feet are and where it looks, as in the command {@code tp} */
    private void clear(String camera) {
        run("kill @e[type=!minecraft:player]", "tp @p " + camera);
        // Until the old ones have fallen over, and their smoke is gone.
        context.waitTicks(45);
    }

    private void spawn(BeastType<?> type, boolean rare, boolean second, Attack attack) {
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            BeastEntity beast = type.entity().create(level, EntitySpawnReason.COMMAND);
            // Without goals it carries out what it is told, and nothing else.
            beast.removeAllGoals(goal -> true);
            beast.setBeastLevel(3);
            beast.setRare(rare);
            if (second) {
                beast.setCustomName(Component.literal("B"));
            }
            beast.snapTo(STAGE, 0, 0);
            beast.setYHeadRot(0);
            beast.setYBodyRot(0);
            beast.setPersistenceRequired();
            level.addFreshEntity(beast);
            if (attack != null) {
                Mob victim = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
                victim.removeAllGoals(goal -> true);
                victim.snapTo(STAGE.add(0, 0, attack.reach() > 8 ? 6 : 2.7), 180, 0);
                victim.setYHeadRot(180);
                victim.setYBodyRot(180);
                victim.setPersistenceRequired();
                level.addFreshEntity(victim);
                beast.setTarget(victim);
                Poses.attack(beast, attack);
            }
        });
    }
}
