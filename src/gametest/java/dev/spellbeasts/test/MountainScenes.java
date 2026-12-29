package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.goldwing.GoldwingModule;
import dev.spellbeasts.beast.kitefox.KitefoxModule;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Every attack of the two beasts of the mountains as it really goes, on a villager: eight pictures of each, so that you can see
 * whether what hits is what moves. {@code -Pbeast=mountain} writes {@code build/pictures/kitefox_attacks.png} and
 * {@code goldwing_attacks.png}. {@code -Pbeast=mountain_skins} writes {@code kitefox_skins.png} and {@code goldwing_skins.png} instead:
 * the ordinary and the rare one in both of their skins, standing and just before an attack.
 */
public final class MountainScenes implements FabricClientGameTest {
    private static final int FLOOR = -60;
    /** Attacks that need the victim next to the beast. The others get some room. */
    private static final Set<String> CLOSE = Set.of("peck", "whirl");
    /** Attacks that begin on the ground. The others begin in the air. */
    private static final Set<String> GROUNDED = Set.of("peck", "feathers", "storm");

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.startsWith("mountain")) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            for (String command : List.of("gamerule minecraft:spawn_mobs false", "gamerule minecraft:advance_time false", "time set noon",
                    "gamemode spectator @a")) {
                world.getServer().runCommand(command);
            }
            for (BeastType<?> type : List.of(KitefoxModule.TYPE, GoldwingModule.TYPE)) {
                if (only.equals("mountain_skins")) {
                    skins(context, world, type);
                    continue;
                }
                Sheet sheet = new Sheet(context, type.id().getPath() + "_attacks", 480, 330);
                for (Attack attack : type.attacks()) {
                    film(context, world, sheet, type, attack);
                }
                sheet.save();
            }
        }
    }

    /** Four standing, and the same four as they get ready for an attack that shows what they have. */
    private static void skins(ClientGameTestContext context, TestSingleplayerContext world, BeastType<?> type) {
        Sheet sheet = new Sheet(context, type.id().getPath() + "_skins", 720, 560);
        for (boolean attacks : new boolean[] {false, true}) {
            for (int i = 0; i < 4; i++) {
                boolean isRare = i >= 2;
                String skin = i % 2 == 0 ? "A" : "B";
                String name = type == KitefoxModule.TYPE ? isRare ? "razor" : "gust" : isRare ? "storm" : "feathers";
                Attack attack = type.attacks().stream().filter(one -> one.name().equals(name)).findFirst().orElseThrow();
                // Gone at once, without smoke.
                world.getServer().runOnServer(server -> List.of(KitefoxModule.TYPE, GoldwingModule.TYPE).forEach(
                        old -> server.overworld().getEntities(old.entity(), one -> true).forEach(Entity::discard)));
                world.getServer().runCommand(String.format(Locale.ROOT, "tp @p 2.5 %.1f 2.5 facing 0.3 %.1f 0.2", FLOOR + 0.2, FLOOR - (attacks ? 0.35 : 0.7)));
                world.getServer().runOnServer(server -> {
                    BeastEntity beast = type.entity().create(server.overworld(), EntitySpawnReason.COMMAND);
                    beast.setNoAi(true);
                    beast.setOnGround(true);
                    beast.setRare(isRare);
                    beast.setCustomName(Component.literal(skin));
                    beast.snapTo(0.5, FLOOR, 0.5, 0, 0);
                    beast.setYHeadRot(0);
                    beast.setYBodyRot(0);
                    beast.setPersistenceRequired();
                    server.overworld().addFreshEntity(beast);
                    if (attacks) {
                        Poses.attack(beast, attack);
                    }
                });
                context.waitTicks(attacks ? attack.windUp() - 3 : 10);
                sheet.shoot(skin + (isRare ? ", rare" : ""));
            }
        }
        sheet.save();
    }

    /** Lets it carry out one attack, seen from the side: twice while it winds up, just before the blow, and five times from there on. */
    private static void film(ClientGameTestContext context, TestSingleplayerContext world, Sheet sheet, BeastType<?> type, Attack attack) {
        // The fox does its whirl in the air.
        boolean isGrounded = GROUNDED.contains(attack.name()) || type == GoldwingModule.TYPE && attack.name().equals("whirl");
        double away = CLOSE.contains(attack.name()) ? 2.2 : 6;
        world.getServer().runCommand("kill @e[type=!minecraft:player]");
        // The fox flies on while it whirls.
        boolean isFar = away > 3 || !isGrounded;
        world.getServer().runCommand(String.format(Locale.ROOT, "tp @p %.1f %d %.1f facing 0.5 %.1f %.1f",
                isFar ? 7.5 : 4.5, FLOOR + 1, away / 2 - 0.5, FLOOR + (isFar ? 2.4 : 1.2), away / 2 + 0.5));
        // Until the last ones have fallen over, and their smoke is gone.
        context.waitTicks(50);
        world.getServer().runCommand("kill @e[type=minecraft:item]");
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            Mob villager = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
            villager.removeFreeWill();
            villager.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            villager.setHealth(1000);
            villager.snapTo(0.5, FLOOR, 0.5 + away, 180, 0);
            BeastEntity beast = type.entity().create(level, EntitySpawnReason.COMMAND);
            // Without goals it carries out what it is told, and nothing else.
            beast.removeFreeWill();
            beast.setBeastLevel(3);
            beast.setRare(type.rareAttacks().contains(attack));
            beast.snapTo(0.5, FLOOR + (isGrounded ? 0 : attack.name().equals("whirl") ? 0.5 : 3), 0.5, 0, 0);
            beast.setYHeadRot(0);
            beast.setYBodyRot(0);
            beast.setPersistenceRequired();
            level.addFreshEntity(beast);
            level.addFreshEntity(villager);
            beast.setTarget(villager);
            Poses.attack(beast, attack);
        });
        int blow = attack.windUp();
        int[] ticks = {blow / 3, blow * 2 / 3, blow - 1, blow + attack.active() / 6 + 1, blow + attack.active() * 2 / 5 + 1,
                blow + attack.active() * 7 / 10 + 1, blow + attack.active() + 2, blow + attack.active() + attack.recovery() / 2 + 1};
        int now = 0;
        for (int tick : ticks) {
            context.waitTicks(tick - now);
            now = tick;
            sheet.shoot(attack.name() + ", tick " + tick + (tick < blow ? ", winds up" : tick <= blow + attack.active() ? ", STRIKES" : ", recovers"));
        }
    }
}
