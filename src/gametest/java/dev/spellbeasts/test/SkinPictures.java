package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.bat.BatModule;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import dev.spellbeasts.beast.quarrymole.QuarrymoleModule;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/**
 * The two skins of the beasts of the upper caves, large, to choose from. Only with
 * {@code -Pbeast=choose}. Written to {@code build/pictures/choose_<id>.png}: a row for each look, bright from
 * the front and from behind, and twice at night as it strikes.
 */
public final class SkinPictures implements FabricClientGameTest {
    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!System.getProperty("spellbeasts.beast", "").equals("choose")) {
            return;
        }
        this.context = context;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            command("gamerule minecraft:spawn_mobs false");
            command("gamerule minecraft:advance_time false");
            command("gamerule minecraft:advance_weather false");
            command("fill -9 -61 -9 9 -61 9 minecraft:stone");
            command("fill -9 -60 -9 9 -52 9 minecraft:stone hollow");
            command("fill -8 -60 -8 8 -52 8 minecraft:air");
            command("gamemode spectator @a");
            world.getConnection().waitForChunksRender();
            take(BatModule.TYPE, "shriek", "echo", 3.2, 0.8);
            take(HushmothModule.TYPE, "dust_kiss", "gale", 2.5, 0.75);
            take(QuarrymoleModule.TYPE, "rake", "fissure", 3.1, 0.5);
        }
    }

    private void take(BeastType<?> type, String strike, String rareStrike, double distance, double middle) {
        Sheet sheet = new Sheet(context, "choose_" + type.id().getPath(), 640, 480);
        for (boolean rare : new boolean[] {false, true}) {
            for (String skin : new String[] {"A", "B"}) {
                String attack = rare ? rareStrike : strike;
                shoot(sheet, type, rare, skin, null, 35, 8, distance * 0.7, middle);
                shoot(sheet, type, rare, skin, null, 205, 25, distance * 0.7, middle);
                shoot(sheet, type, rare, skin, attack, 50, 5, distance * 0.85, middle + 0.2);
                shoot(sheet, type, rare, skin, attack, -20, 0, distance * 0.85, middle + 0.2);
            }
        }
        sheet.save();
    }

    private void shoot(Sheet sheet, BeastType<?> type, boolean rare, String skin, String attack, double around, double up, double distance,
                       double middle) {
        // Killed, it would leave smoke and loot in the next picture.
        world.getServer().runOnServer(server -> server.overworld()
                .getEntities(EntityTypeTest.forClass(BeastEntity.class), one -> true).forEach(Entity::discard));
        // By day they would go away. Only the last picture is dark, to see what glows.
        boolean dark = attack != null && around < 0;
        command("time set midnight");
        command(dark ? "effect clear @p" : "effect give @p minecraft:night_vision infinite 0 true");
        // Until the dust of the last one has settled.
        context.waitTicks(attack == null ? 40 : 20);
        double yaw = Math.toRadians(around);
        double pitch = Math.toRadians(up);
        Vec3 eye = new Vec3(0.5, -60 + middle, 0.5).add(new Vec3(Math.sin(yaw) * Math.cos(pitch), Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch))
                .scale(distance));
        command(String.format(Locale.ROOT, "tp @p %.3f %.3f %.3f %.1f %.1f", eye.x, eye.y - 1.62, eye.z, 180 - around, up));
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            BeastEntity beast = (BeastEntity) type.entity().create(level, EntitySpawnReason.COMMAND);
            beast.snapTo(0.5, -60, 0.5, 0, 0);
            beast.setYBodyRot(0);
            beast.setYHeadRot(0);
            beast.setNoAi(true);
            beast.setOnGround(true);
            beast.setBeastLevel(3);
            beast.setRare(rare);
            if (skin.equals("B")) {
                beast.setCustomName(Component.literal(skin));
            }
            level.addFreshEntity(beast);
        });
        context.waitTicks(attack == null ? 8 : 5);
        if (attack != null) {
            var shown = type.attacks().stream().filter(one -> one.name().equals(attack)).findFirst().orElseThrow();
            world.getServer().runOnServer(server -> server.overworld().getEntities(type.entity(), one -> true)
                    .forEach(one -> Poses.attack((BeastEntity) one, shown)));
            context.waitTicks(shown.windUp());
        }
        sheet.shoot((rare ? "rare " : "") + skin + (attack == null ? "" : ", " + attack));
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }
}
