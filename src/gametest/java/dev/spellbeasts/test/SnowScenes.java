package dev.spellbeasts.test;

import com.google.common.collect.Lists;
import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.icebear.IceBearModule;
import dev.spellbeasts.beast.penguin.PenguinModule;
import dev.spellbeasts.beast.rimehare.RimehareModule;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.player.Player;

/**
 * The beasts of the snow, on snow. {@code build/pictures/<id>_skins.png} shows both skins from near by, to choose from, and
 * {@code <id>_fight.png} each attack as it really goes, against a cow that doesn't move, four moments of each.
 */
public final class SnowScenes implements FabricClientGameTest {
    private static final List<BeastType<?>> BEASTS = List.of(RimehareModule.TYPE, IceBearModule.TYPE, PenguinModule.TYPE);
    private static final String NOT_WITHOUT_ITS_TRACK = "track, bloom";
    /** How high the eyes of a player are. The command turns the player as if they looked with their feet. */
    private static final double EYES = 1.62;

    private ClientGameTestContext context;
    private TestSingleplayerContext world;

    @Override
    public void runTest(ClientGameTestContext context) {
        List<String> only = List.of(System.getProperty("spellbeasts.beast", "").split(","));
        List<BeastType<?>> wanted = BEASTS.stream().filter(type -> only.equals(List.of("")) || only.contains(type.id().getPath())).toList();
        if (wanted.isEmpty()) {
            return;
        }
        this.context = context;
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("gamerule minecraft:advance_time false");
            command("gamerule minecraft:advance_weather false");
            command("gamemode spectator @a");
            command("time set 4000");
            command("fill -20 -61 -20 20 -61 20 snow_block");
            for (BeastType<?> type : wanted) {
                skins(type);
                fight(type);
            }
        }
    }

    private void skins(BeastType<?> type) {
        Sheet sheet = new Sheet(context, type.id().getPath() + "_skins", 480, 400);
        double size = Math.max(type.entity().getWidth() * 1.35, type.entity().getHeight());
        for (double[] eye : new double[][] {{0.75, 0.65, 0.95}, {1.25, 0.35, 0.1}}) {
            for (int i = 0; i < 4; i++) {
                boolean rare = i >= 2;
                boolean second = i % 2 == 1;
                spawn(type, rare, second);
                double away = size * 1.25;
                double feet = -60 + type.entity().getHeight() * 0.5 - EYES;
                command("tp @p %.2f %.2f %.2f facing 0.5 %.2f 0.5".formatted(0.5 + eye[0] * away, feet + eye[1] * away, 0.5 + eye[2] * away, feet));
                context.waitTicks(12);
                sheet.shoot((second ? "B" : "A") + (rare ? ", rare" : ", ordinary"));
                clear();
            }
        }
        sheet.save();
    }

    private void fight(BeastType<?> type) {
        Sheet sheet = new Sheet(context, type.id().getPath() + "_fight", 480, 300);
        command("tp @p 5.2 -58.9 3.6 facing 0.5 -60.5 2.8");
        for (Attack attack : type.attacks()) {
            if (NOT_WITHOUT_ITS_TRACK.contains(attack.name())) {
                continue;
            }
            boolean rare = type.rareAttacks().contains(attack);
            int id = spawn(type, rare, false);
            world.getServer().runOnServer(server -> {
                ServerLevel level = server.overworld();
                Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
                cow.snapTo(0.5, -60, attack.reach() > 4 ? 5.5 : 2.8, 90, 0);
                cow.setNoAi(true);
                cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
                cow.setHealth(1000);
                level.addFreshEntity(cow);
                BeastEntity beast = (BeastEntity) level.getEntity(id);
                beast.setNoAi(false);
                beast.setTarget(cow);
                Poses.attack(beast, attack);
            });
            int before = 0;
            for (int at : new int[] {attack.windUp() - 3, attack.windUp() + 2, attack.windUp() + attack.active() - 2, attack.length() - 6}) {
                context.waitTicks(Math.max(1, at - before));
                before = at;
                sheet.shoot(attack.name() + " " + at);
            }
            clear();
        }
        sheet.save();
    }

    /** One that stands still and looks to the south. */
    private int spawn(BeastType<?> type, boolean rare, boolean second) {
        return world.getServer().computeOnServer(server -> {
            BeastEntity beast = type.entity().create(server.overworld(), EntitySpawnReason.COMMAND);
            beast.snapTo(0.5, -60, 0.5, 0, 0);
            beast.setYHeadRot(0);
            beast.setYBodyRot(0);
            beast.setNoAi(true);
            beast.setOnGround(true);
            beast.setPersistenceRequired();
            beast.setBeastLevel(3);
            beast.setRare(rare);
            if (second) {
                beast.setCustomName(Component.literal("B"));
            }
            server.overworld().addFreshEntity(beast);
            return beast.getId();
        });
    }

    private void clear() {
        world.getServer().runOnServer(server -> Lists.newArrayList(server.overworld().getAllEntities()).forEach(entity -> {
            if (entity != null && !(entity instanceof Player)) {
                entity.remove(Entity.RemovalReason.DISCARDED);
            }
        }));
        context.waitTicks(4);
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }
}
