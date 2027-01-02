package dev.spellbeasts.test;

import com.mojang.authlib.GameProfile;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.beast.Poses;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Films single attacks on an iron golem that stands still, seen from the side, ten pictures a second. {@code -Pbeast=attack_cinder}
 * shows all attacks of the beast, {@code attack_cinder+lunge+chain} only these, and {@code attack_cinder+rare} those of the rare one.
 * With {@code +player} the target is a player who stands still but can be thrown, and the beast goes on with whatever it wants next.
 */
public final class AttackFilms implements FabricClientGameTest {
    private static final String ATTACK = "attack_";
    private static final String RARE = "rare";
    private static final String PLAYER = "player";
    /** Where the golem stands, in blocks in front of the beast. */
    private static final double CLOSE = 3.5;
    private static final double FAR = 9;
    /** An attack that reaches less far than this is for whoever stands close. 0 means that it hits by marks, wherever they are. */
    private static final double SHORT = 6;
    /** And so long in the making that it goes somewhere first. */
    private static final int LONG = 40;
    private static final int GOES_ON = 40;
    private static final int FIGHTS_ON = 90;

    private @Nullable ServerPlayer player;
    private Legs legs;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.startsWith(ATTACK)) {
            return;
        }
        List<String> asked = new ArrayList<>(List.of(only.substring(ATTACK.length()).split("\\+")));
        boolean isPlayer = asked.remove(PLAYER);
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
                BeastEntity beast = world.getServer().computeOnServer(server -> begin(server.overworld(), type, isRare, away, isPlayer));
                context.waitTicks(20);
                world.getServer().runOnServer(server -> Poses.attack(beast, attack));
                for (int i = 0; i < (attack.length() + (isPlayer ? FIGHTS_ON : GOES_ON)) / 2; i++) {
                    for (int tick = 0; tick < 2; tick++) {
                        world.getServer().runOnServer(server -> stand());
                        context.waitTick();
                    }
                    context.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, "%s%s_%s_%03d", ATTACK, type.id().getPath(), attack.name(), i))
                            .withSize(960, 540).disableCounterPrefix());
                }
                if (isPlayer) {
                    world.getServer().runOnServer(server -> Fixtures.leave(player));
                    player = null;
                }
                world.getServer().runCommand("kill @e[type=!player]");
                context.waitTicks(30);
                world.getServer().runCommand("kill @e[type=!player]");
            }
        }
    }

    /** One tick of the player, if there is one. */
    private void stand() {
        if (player != null) {
            player.setHealth(player.getMaxHealth());
            player.doTick();
            legs.drift();
            legs.walkTo(player.position(), 0, false);
        }
    }

    private BeastEntity begin(ServerLevel level, BeastType<?> type, boolean isRare, double away, boolean isPlayer) {
        BeastEntity beast = (BeastEntity) type.entity().create(level, EntitySpawnReason.COMMAND);
        beast.snapTo(0.5, -60, 0.5, 0, 0);
        if (!isPlayer) {
            beast.removeFreeWill();
        }
        beast.setPersistenceRequired();
        beast.setBeastLevel(3);
        beast.setRare(isRare);
        level.addFreshEntity(beast);
        if (isPlayer) {
            player = Fixtures.player(level, new Vec3(0.5, -60, 0.5 + away), new GameProfile(UUID.randomUUID(), "hunter"));
            player.setYRot(180);
            player.setYHeadRot(180);
            legs = new Legs(player);
            beast.setTarget(player);
            return beast;
        }
        IronGolem golem = EntityTypes.IRON_GOLEM.create(level, EntitySpawnReason.COMMAND);
        golem.snapTo(0.5, -60, 0.5 + away, 180, 0);
        golem.setNoAi(true);
        level.addFreshEntity(golem);
        beast.setTarget(golem);
        return beast;
    }
}
