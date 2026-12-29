package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.rattlequill.RattlequillModule;
import dev.spellbeasts.beast.razorback.RazorbackModule;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;

/**
 * Pictures of the Razorback and the Rattlequill that the shared ones can't take, because there the beast doesn't act: how the ridge,
 * the swords and the quills move with each attack, and what flies. Writes {@code build/pictures/<id>_scenes.png}, one row for each
 * attack, and {@code <id>_choose.png}, both skins side by side.
 */
public final class PlainsScenes implements FabricClientGameTest {
    /** The height of the ground. */
    private static final int Y = -60;
    private static final String FROM_ITS_LEFT = "4.6 -59.4 2.6 facing 0.5 -59.6 0.9";

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;
    private BeastType<?> type;

    @Override
    public void runTest(ClientGameTestContext testContext) {
        List<String> only = Arrays.stream(System.getProperty("spellbeasts.beast", "").split(",")).filter(name -> !name.isBlank()).toList();
        boolean boar = only.isEmpty() || only.contains("razorback");
        boolean porcupine = only.isEmpty() || only.contains("rattlequill");
        if (!boar && !porcupine) {
            return;
        }
        context = testContext;
        context.runOnClient(client -> client.gui.hud.toggle());
        try (TestSingleplayerContext created = context.worldBuilder().create()) {
            world = created;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("gamemode spectator @a");
            command("time set 6000");
            if (boar) {
                razorback();
            }
            if (porcupine) {
                rattlequill();
            }
        }
    }

    private void razorback() {
        type = RazorbackModule.TYPE;
        sheet = new Sheet(context, "razorback_scenes", 480, 360);
        scene("charge", false, 0, 9, "7 -59 5 facing 0.5 -59.4 3", 0, 12, 26, 38);
        scene("sweep", false, 0, 2.2, FROM_ITS_LEFT, 0, 9, 14, 20);
        scene("wallow_left", false, 2.4, 0, "3.4 -58.8 4.6 facing 1 -59.6 0.5", 6, 13, 18, 30);
        scene("wallow_right", false, -2.4, 0, "-2.4 -58.8 4.6 facing 0 -59.6 0.5", 6, 13, 18, 30);
        scene("rampage", true, 0, 9, "7 -59 5 facing 0.5 -59.4 3", 6, 14, 22, 30);
        scene("sword_spin", true, 0, 2.2, "3.4 -58 3.4 facing 0.5 -59.6 0.5", 12, 17, 20, 24);
        scene("quake", true, 0, 5, FROM_ITS_LEFT, 0, 12, 17, 20, 24, 30, 44, 62);
        sheet.save();
        choose("razorback_choose", 3.6);
    }

    private void rattlequill() {
        type = RattlequillModule.TYPE;
        sheet = new Sheet(context, "rattlequill_scenes", 480, 360);
        // It turns its back to its target.
        scene("volley", false, 0, 7, "6 -58.8 3 facing 0.5 -59.6 2", 12, 21, 25, 36);
        scene("rain", false, 0, 7, "7 -58.5 4 facing 0.5 -59 3", 18, 23, 34, 46);
        scene("rush", false, 0, 4, "5 -59 3 facing 0.5 -59.6 2", 4, 12, 17, 23);
        scene("recall", false, 0, 7, "5 -59 3 facing 0.5 -59.6 1", 10, 26, 32, 50);
        scene("volley", true, 0, 7, "6 -58.8 3 facing 0.5 -59.6 2", 12, 21, 25, 36);
        scene("burst", true, 0, 6, "6 -57.8 5 facing 0.5 -59.6 0.5", 14, 23, 28, 36);
        scene("lances", true, 0, 9, "7 -59 5 facing 0.5 -59.4 3", 10, 19, 26, 34);
        sheet.save();
        choose("rattlequill_choose", 3.2);
    }

    /** Both skins, ordinary and rare: from the front, and then from the side. */
    private void choose(String name, double away) {
        sheet = new Sheet(context, name, 800, 600);
        for (boolean fromTheSide : new boolean[] {false, true}) {
            for (int i = 0; i < 4; i++) {
                boolean rare = i >= 2;
                boolean second = i % 2 == 1;
                clear();
                command("tp @p " + (fromTheSide ? (0.5 + away) + " -60.2 0.7 facing 0.5 -59.4 0.7"
                        : (0.5 + away * 0.65) + " -59.9 " + (0.5 + away * 0.85) + " facing 0.5 -59.4 0.5"));
                world.getServer().runOnServer(server -> {
                    BeastEntity beast = spawn(server.overworld(), rare);
                    beast.setNoAi(true);
                    beast.setOnGround(true);
                    if (second) {
                        beast.setCustomName(Component.literal("B"));
                    }
                });
                context.waitTicks(10);
                sheet.shoot((second ? "B" : "A") + (rare ? ", rare" : ""));
            }
        }
        sheet.save();
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }

    private void clear() {
        command("kill @e[type=!minecraft:player]");
        // Until the old ones have fallen over, and their smoke is gone.
        context.waitTicks(50);
        command("kill @e[type=!minecraft:player]");
    }

    /** A new one in the middle that looks to the south. */
    private BeastEntity spawn(ServerLevel level, boolean rare) {
        BeastEntity beast = type.entity().create(level, EntitySpawnReason.COMMAND);
        beast.removeFreeWill();
        beast.setBeastLevel(3);
        beast.setRare(rare);
        beast.snapTo(0.5, Y, 0.5, 0, 0);
        beast.setYHeadRot(0);
        beast.setYBodyRot(0);
        beast.setPersistenceRequired();
        level.addFreshEntity(beast);
        return beast;
    }

    /**
     * Puts a new beast and a villager on the stage and lets it begin.
     *
     * @param x      where the villager stands, seen from the beast, which looks along z
     * @param camera where the feet of the camera are and where it looks, as in the command {@code tp}
     * @param ticks  when to take the pictures, counted from the beginning
     */
    private void scene(String name, boolean rare, double x, double z, String camera, int... ticks) {
        clear();
        command("tp @p " + camera);
        context.waitTicks(5);
        Attack attack = type.attacks().stream().filter(one -> one.name().equals(name)).findFirst().orElseThrow();
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            Mob villager = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
            villager.removeFreeWill();
            villager.snapTo(0.5 + x, Y, 0.5 + z, 180, 0);
            level.addFreshEntity(villager);
            BeastEntity beast = spawn(level, rare);
            beast.setTarget(villager);
            Poses.attack(beast, attack);
        });
        int now = 0;
        for (int tick : ticks) {
            context.waitTicks(tick - now);
            now = tick;
            sheet.shoot((rare ? "rare: " : "") + name + ", tick " + tick);
        }
    }
}
