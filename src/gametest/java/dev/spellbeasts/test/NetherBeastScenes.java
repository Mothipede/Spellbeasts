package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.emberwolf.Emberwolf;
import dev.spellbeasts.beast.emberwolf.EmberwolfModule;
import dev.spellbeasts.beast.lavalizard.LavaLizardModule;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Pictures of the Emberwolf and the Slagmaw. The shared pictures show them without AI, so nothing flies or burns there. Writes
 * {@code build/pictures/<id>_scenes.png}, with their attacks on a villager in a cave of the Nether, one row for each, and
 * {@code <id>_choose.png}, with both skins of the usual and the rare one side by side in daylight.
 */
public final class NetherBeastScenes implements FabricClientGameTest {
    private static final int Y = 60;
    /** On top of the flat Overworld of the tests. */
    private static final int DAY_Y = -60;

    /** An attack on a villager this far in front, and four moments of it. */
    private record Scene(String attack, double away, int... ticks) {
    }

    private static final List<Scene> WOLF = List.of(new Scene("lunge", 5, 12, 17, 20, 26), new Scene("snap", 2, 10, 14, 17, 22),
            new Scene("howl", 6, 12, 24, 30, 40), new Scene("encircle", 4, 16, 30, 46, 58), new Scene("harry", 4, 14, 19, 39, 78));
    private static final List<Scene> LIZARD = List.of(new Scene("bite", 2.5, 10, 14, 17, 22), new Scene("tail", -2.5, 12, 17, 20, 26),
            new Scene("spit", 6, 12, 20, 26, 50), new Scene("furnace", 4, 15, 28, 38, 55), new Scene("pounce", 6, 14, 20, 27, 40),
            new Scene("eruption", 5, 18, 27, 42, 60));

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        List<String> only = Arrays.stream(System.getProperty("spellbeasts.beast", "").split(",")).filter(name -> !name.isBlank()).toList();
        boolean wolf = only.isEmpty() || only.contains("emberwolf");
        boolean lizard = only.isEmpty() || only.contains("lava_lizard");
        if (!wolf && !lizard) {
            return;
        }
        this.context = context;
        try (TestSingleplayerContext made = context.worldBuilder().create()) {
            world = made;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("gamemode spectator @a");
            if (wolf) {
                choose(EmberwolfModule.TYPE, new Vec3(1.9, 1.5, 2.5), new Vec3(0.5, 0.65, 0.4), "lunge", 13, "harry", 14);
            }
            if (lizard) {
                choose(LavaLizardModule.TYPE, new Vec3(3, 1.9, 3.1), new Vec3(0.6, 0.45, 0.6), "furnace", 28, "eruption", 19);
            }
            command("tp @p 0 62 6 180 0");
            context.waitTicks(40);
            command("fill -14 60 -14 14 82 14 air");
            command("fill -14 58 -14 14 59 14 netherrack");
            for (String at : List.of("-5 64 2", "5 64 2", "0 64 9", "0 64 -5", "3 62 6", "5 61 0")) {
                command("setblock " + at + " light[level=14]");
            }
            world.getConnection().waitForChunksRender();
            if (wolf) {
                fight(EmberwolfModule.TYPE, WOLF);
            }
            if (lizard) {
                fight(LavaLizardModule.TYPE, LIZARD);
            }
        }
    }

    private void fight(BeastType<?> type, List<Scene> scenes) {
        Sheet sheet = new Sheet(context, type.id().getPath() + "_scenes", 480, 360);
        for (Scene scene : scenes) {
            Attack attack = Arena.attack(type, scene.attack());
            clear("the_nether", new Vec3(4.9, Y + 1.8, 2.8), new Vec3(0.5, Y + 0.5, 2.4));
            world.getServer().runOnServer(server -> {
                ServerLevel level = server.getLevel(Level.NETHER);
                Mob villager = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
                villager.removeFreeWill();
                villager.snapTo(0.5, Y, 0.5 + scene.away(), 180, 0);
                level.addFreshEntity(villager);
                BeastEntity beast = place(type, level, Y, type.rareAttacks().contains(attack), false);
                // Without goals it carries out what it is told, and nothing else.
                beast.removeAllGoals(goal -> true);
                beast.setTarget(villager);
                Poses.attack(beast, attack);
            });
            int now = 0;
            for (int tick : scene.ticks()) {
                context.waitTicks(tick - now);
                now = tick;
                sheet.shoot(attack.name() + ", tick " + tick);
            }
        }
        sheet.save();
    }

    /** One row standing, and one in the middle of an attack. */
    private void choose(BeastType<?> type, Vec3 camera, Vec3 middle, String attack, int tick, String rareAttack, int rareTick) {
        world.getServer().runCommand("time set 6000");
        world.getServer().runCommand("fill -9 -61 -9 9 -61 9 smooth_stone");
        Sheet sheet = new Sheet(context, type.id().getPath() + "_choose", 640, 480);
        for (boolean attacks : new boolean[] {false, true}) {
            for (boolean rare : new boolean[] {false, true}) {
                for (boolean second : new boolean[] {false, true}) {
                    clear("overworld", camera.add(0, DAY_Y, 0), middle.add(0, DAY_Y, 0));
                    world.getServer().runOnServer(server -> {
                        BeastEntity beast = place(type, server.overworld(), DAY_Y, rare, second);
                        beast.setNoAi(true);
                        beast.setOnGround(true);
                        if (attacks) {
                            Poses.attack(beast, Arena.attack(type, rare ? rareAttack : attack));
                        }
                    });
                    context.waitTicks(!attacks ? 10 : rare ? rareTick : tick);
                    sheet.shoot((second ? "B" : "A") + (rare ? ", rare" : ", ordinary"));
                }
            }
        }
        sheet.save();
    }

    /** Empties the stage and puts the camera here, looking at the middle. */
    private void clear(String dimension, Vec3 eye, Vec3 middle) {
        Vec3 way = middle.subtract(eye);
        world.getServer().runCommand("kill @e[type=!minecraft:player]");
        // The command places the feet; the eyes of a standing player are 1.62 higher.
        world.getServer().runCommand(String.format(Locale.ROOT, "execute in minecraft:%s run tp @p %.3f %.3f %.3f %.1f %.1f", dimension,
                eye.x, eye.y - 1.62, eye.z, Math.toDegrees(Math.atan2(-way.x, way.z)), -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()))));
        context.waitTicks(60);
        // What the last ones dropped.
        world.getServer().runCommand("kill @e[type=!minecraft:player]");
        context.waitTicks(3);
    }

    private static BeastEntity place(BeastType<?> type, ServerLevel level, int y, boolean rare, boolean second) {
        BeastEntity beast = type.entity().create(level, EntitySpawnReason.COMMAND);
        beast.setBeastLevel(3);
        beast.setRare(rare);
        beast.snapTo(0.5, y, 0.5, 0, 0);
        beast.setYHeadRot(0);
        beast.setYBodyRot(0);
        beast.setPersistenceRequired();
        if (second) {
            beast.setCustomName(Component.literal("B"));
        }
        if (beast instanceof Emberwolf wolf && !rare) {
            // Most wolves aren't the leader, whose fire is white in both skins.
            wolf.follow(UUID.randomUUID());
        }
        level.addFreshEntity(beast);
        return beast;
    }

    /** In the Nether. */
    private void command(String command) {
        world.getServer().runCommand("execute in minecraft:the_nether run " + command);
    }
}
