package dev.spellbeasts.test;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.beast.hushmoth.Hushmoth;
import dev.spellbeasts.beast.hushmoth.HushmothModule;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;

/**
 * Pictures of the Hushmoth's attacks as they really go, in a cave with little light: seen from the side with a cow as the
 * target, and the mirage once more through the eyes of its prey. Written to {@code build/pictures/hushmoth_scenes.png}.
 */
public final class HushmothScenes implements FabricClientGameTest {
    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!List.of("", "hushmoth").contains(System.getProperty("spellbeasts.beast", ""))) {
            return;
        }
        this.context = context;
        sheet = new Sheet(context, "hushmoth_scenes", 480, 300);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            command("gamerule minecraft:spawn_mobs false");
            command("fill -12 -45 -12 12 -30 12 minecraft:stone");
            command("fill -9 -40 -9 9 -34 9 minecraft:air");
            command("setblock 6 -40 5 minecraft:lantern");
            command("setblock -6 -40 5 minecraft:lantern");
            command("setblock 0 -40 -7 minecraft:lantern");
            command("gamemode spectator @a");
            world.getConnection().waitForChunksRender();
            for (String name : new String[] {null, "B"}) {
                fromTheSide("dust_kiss", false, name, 10, 9, 3, 8);
                fromTheSide("scale_cloud", false, name, 10, 8, 10, 12);
                fromTheSide("needle", false, name, 10, 5, 3, 8);
                fromTheSide("mirage", false, name, 12, 14, 20, 24);
                fromTheSide("gale", true, name, 9, 7, 4, 4);
                fromTheSide("scale_cloud", true, name, 10, 8, 10, 12);
                fromTheSide("mirage", true, name, 12, 14, 20, 24);
            }
            throughItsPreysEyes(false);
            throughItsPreysEyes(true);
        }
        sheet.save();
    }

    private void fromTheSide(String attack, boolean rare, String name, int... waits) {
        command("tp @p 4.6 -39.9 2.2 facing -0.6 -39.4 -0.9");
        begin(attack, rare, name, level -> {
            Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
            cow.snapTo(0.5, -40, 1.5, 0, 0);
            cow.setNoAi(true);
            level.addFreshEntity(cow);
            return cow;
        }, attack.equals("dust_kiss") ? 1.6 : 4);
        shoot((rare ? "rare " : "") + attack + (name == null ? "" : ", skin " + name), waits);
    }

    /** It stands in front of the player here. In a fight it would be frozen before that. */
    private void throughItsPreysEyes(boolean rare) {
        command("gamemode survival @p");
        command("tp @p 0.5 -40 0.5 180 0");
        begin("mirage", rare, null, level -> level.players().getFirst(), 4);
        shoot((rare ? "rare " : "") + "mirage, as its prey sees it", 12, 8, 6, 8, 10, 10, 8, 6);
        command("gamemode spectator @p");
    }

    private interface Prey {
        LivingEntity in(ServerLevel level);
    }

    private void begin(String attack, boolean rare, String name, Prey prey, double behind) {
        world.getServer().runOnServer(server -> List.of(HushmothModule.TYPE.entity(), EntityTypes.COW).forEach(
                type -> server.overworld().getEntities(type, one -> true).forEach(Entity::discard)));
        command("effect clear @a");
        context.waitTicks(25);
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            LivingEntity target = prey.in(level);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            target.setHealth(1000);
            Hushmoth moth = HushmothModule.TYPE.entity().create(level, EntitySpawnReason.COMMAND);
            moth.snapTo(target.getX(), -39.6, target.getZ() - behind, 0, 0);
            moth.setYBodyRot(0);
            moth.setYHeadRot(0);
            moth.setBeastLevel(3);
            moth.setRare(rare);
            moth.setPersistenceRequired();
            if (name != null) {
                moth.setCustomName(Component.literal(name));
            }
            moth.setTarget(target);
            level.addFreshEntity(moth);
            Poses.attack(moth, HushmothModule.TYPE.attacks().stream().map(Attack.class::cast)
                    .filter(one -> one.name().equals(attack)).findFirst().orElseThrow());
        });
    }

    private void shoot(String label, int... waits) {
        int tick = 0;
        for (int wait : waits) {
            context.waitTicks(wait);
            tick += wait;
            sheet.shoot(label + ": " + tick);
        }
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }
}
