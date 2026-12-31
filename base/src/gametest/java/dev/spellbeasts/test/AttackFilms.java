package dev.spellbeasts.test;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.Poses;
import java.util.List;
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
 * Films single attacks on an iron golem that stands still, seen from the side, ten pictures a second. {@code -Pbeast=attack_cinder}
 * shows all attacks of the beast, {@code attack_cinder+lunge+chain} only these, and {@code attack_cinder+rare} those of the rare one.
 */
public final class AttackFilms implements FabricClientGameTest {
    private static final String ATTACK = "attack_";
    private static final String RARE = "rare";
    /** Where the golem stands, in blocks in front of the beast. */
    private static final double CLOSE = 3.5;
    private static final double FAR = 9;
    /** An attack that reaches less far than this is for whoever stands close. 0 means that it hits by marks, wherever they are. */
    private static final double SHORT = 6;
    /** And so long in the making that it goes somewhere first. */
    private static final int LONG = 40;
    private static final int GOES_ON = 40;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.startsWith(ATTACK)) {
            return;
        }
        List<String> asked = List.of(only.substring(ATTACK.length()).split("\\+"));
        BeastType<?> type = BeastTypes.get(Spellbeasts.id(asked.getFirst()));
        boolean isRare = asked.contains(RARE);
        List<Attack> attacks = type.attacks().stream().filter(attack -> asked.size() == (isRare ? 2 : 1) || asked.contains(attack.name())).toList();
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            for (String command : List.of("gamerule spawn_mobs false", "gamerule advance_time false", "gamerule advance_weather false",
                    "gamerule mob_griefing false", "gamemode spectator @a", "time set 6000", "fill -24 -61 -24 24 -61 24 stone")) {
                world.getServer().runCommand(command);
            }
            for (Attack attack : attacks) {
                boolean isClose = attack.reach() > 0 && attack.reach() < SHORT && attack.windUp() < LONG;
                double away = isClose ? CLOSE : FAR;
                double far = isClose ? 8 : 11;
                world.getServer().runCommand(String.format(Locale.ROOT, "tp @p %.2f %.2f %.2f facing 0.5 -58.6 %.2f", 0.5 + far, -60 + far * 0.3, 0.5 + away / 2, 0.5 + away / 2));
                BeastEntity beast = world.getServer().computeOnServer(server -> begin(server.overworld(), type, isRare, away));
                context.waitTicks(20);
                world.getServer().runOnServer(server -> Poses.attack(beast, attack));
                for (int i = 0; i < (attack.length() + GOES_ON) / 2; i++) {
                    context.waitTicks(2);
                    context.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, "%s%s_%s_%03d", ATTACK, type.id().getPath(), attack.name(), i))
                            .withSize(960, 540).disableCounterPrefix());
                }
                world.getServer().runCommand("kill @e[type=!player]");
                context.waitTicks(30);
                world.getServer().runCommand("kill @e[type=!player]");
            }
        }
    }

    private static BeastEntity begin(ServerLevel level, BeastType<?> type, boolean isRare, double away) {
        BeastEntity beast = (BeastEntity) type.entity().create(level, EntitySpawnReason.COMMAND);
        beast.snapTo(0.5, -60, 0.5, 0, 0);
        beast.removeFreeWill();
        beast.setPersistenceRequired();
        beast.setBeastLevel(3);
        beast.setRare(isRare);
        level.addFreshEntity(beast);
        IronGolem golem = EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
        golem.snapTo(0.5, -60, 0.5 + away, 180, 0);
        golem.setNoAi(true);
        level.addFreshEntity(golem);
        beast.setTarget(golem);
        return beast;
    }
}
