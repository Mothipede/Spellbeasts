package dev.spellbeasts.test;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.Poses;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.golem.IronGolem;

/**
 * Films what hangs round a spell boss, with {@code -Pbeast=aura_<id>}: first the usual one, then the super rare one, each looked
 * at from all sides at dusk, and then each of its attacks on a golem that stands still.
 */
public final class AuraPictures implements FabricClientGameTest {
    private static final String AURA = "aura_";
    private static final int LOOKS = 60;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private int frame;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.startsWith(AURA)) {
            return;
        }
        this.context = context;
        BeastType<?> type = BeastTypes.get(Spellbeasts.id(only.substring(AURA.length())));
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            world.getConnection().waitForChunksRender();
            for (String command : new String[] {"gamerule spawn_mobs false", "gamerule advance_time false", "gamerule advance_weather false",
                    "gamerule mob_griefing false", "gamemode spectator @a", "time set 12700", "fill -20 -61 -20 20 -61 20 deepslate_tiles"}) {
                world.getServer().runCommand(command);
            }
            for (boolean isRare : new boolean[] {false, true}) {
                frame = 0;
                String name = type.id().getPath() + (isRare ? "_rare" : "");
                begin(type, isRare);
                for (int i = 0; i < LOOKS; i++) {
                    look(name, 20 + 6 * i, 5, 1.9);
                }
                for (Attack attack : type.attacks()) {
                    world.getServer().runOnServer(server -> server.overworld().getEntities(type.entity(), one -> true).forEach(one -> {
                        one.snapTo(0.5, -60, 0.5, 0, 0);
                        server.overworld().getEntities(EntityTypes.IRON_GOLEM, golem -> true).forEach(golem -> golem.setHealth(golem.getMaxHealth()));
                        one.setTarget(server.overworld().getEntities(EntityTypes.IRON_GOLEM, golem -> true).getFirst());
                        Poses.attack(one, attack);
                    }));
                    for (int i = 0; i < Math.min(attack.length(), 80) / 2; i++) {
                        look(name, 40, 9, 1.8);
                    }
                }
                world.getServer().runCommand("kill @e[type=!player]");
                context.waitTicks(30);
            }
        }
    }

    private void begin(BeastType<?> type, boolean isRare) {
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            BeastEntity beast = (BeastEntity) type.entity().create(level, EntitySpawnReason.COMMAND);
            beast.snapTo(0.5, -60, 0.5, 0, 0);
            beast.removeFreeWill();
            beast.setPersistenceRequired();
            beast.setBeastLevel(3);
            beast.setRare(isRare);
            level.addFreshEntity(beast);
            IronGolem golem = EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
            golem.snapTo(0.5, -60, 6.5, 180, 0);
            golem.setNoAi(true);
            level.addFreshEntity(golem);
        });
        context.waitTicks(20);
    }

    /** One picture for every second tick, from this far away. */
    private void look(String name, double around, double distance, double middle) {
        double yaw = Math.toRadians(around);
        world.getServer().runCommand(String.format(Locale.ROOT, "tp @p %.3f %.3f %.3f facing 0.5 %.3f 0.5",
                0.5 + Math.sin(yaw) * distance, -60 + 1.4, 0.5 + Math.cos(yaw) * distance, -60 + middle));
        context.waitTicks(2);
        context.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, AURA + "%s_%03d", name, frame++)).withSize(640, 360).disableCounterPrefix());
    }
}
