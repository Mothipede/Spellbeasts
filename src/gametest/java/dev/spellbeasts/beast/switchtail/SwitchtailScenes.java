package dev.spellbeasts.beast.switchtail;

import dev.spellbeasts.beast.Attack;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.test.Sheet;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.Cow;

/** The Switchtail's rings and trades on the ground, with a cow as the target. Written to {@code build/pictures/switchtail_scenes.png}. */
public final class SwitchtailScenes implements FabricClientGameTest {
    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;
    private int beastId;
    private int cowId;

    @Override
    public void runTest(ClientGameTestContext context) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("switchtail")) {
            return;
        }
        this.context = context;
        sheet = new Sheet(context, "switchtail_scenes", 480, 270);
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            this.world = world;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("gamerule minecraft:advance_time false");
            command("gamemode spectator @a");
            command("tp @p 8 -55 1 facing 0.5 -60 1");
            command("time set noon");
            enter(false);
            shoot(Switchtail.SNARE, "a dull ring", 14);
            shoot(null, "it is lit", 10);
            shoot(null, "it has snapped", 3);
            shoot(Switchtail.SWAP, "the sign of a trade", 20);
            shoot(null, "traded, with a ring under the cow", 14);
            leave();
            command("time set midnight");
            enter(true);
            shoot(Switchtail.CAGE, "night, rare: cage", 30);
            shoot(null, "the last ring in the middle", 14);
            leave();
            enter(true);
            world.getServer().runOnServer(server -> beast(server.overworld()).remember(TailRing.lay(server.overworld(), beast(server.overworld()),
                    cow(server.overworld()).position().add(1.8, 0, 0), Switchtail.SNARE, 1, 1000)));
            shoot(Switchtail.LASH, "night, rare: lash", 24);
            shoot(Switchtail.JUGGLE, "about to trade beside a ring", 24);
            shoot(null, "caught in its own ring", 14);
            leave();
        }
        sheet.save();
    }

    private void enter(boolean isRare) {
        world.getServer().runOnServer(server -> {
            ServerLevel level = server.overworld();
            Cow cow = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
            cow.snapTo(0.5, -60, 4.5, 90, 0);
            cow.setNoAi(true);
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            cow.setHealth(1000);
            level.addFreshEntity(cow);
            cowId = cow.getId();
            Switchtail beast = SwitchtailModule.TYPE.entity().create(level, EntitySpawnReason.COMMAND);
            beast.snapTo(0.5, -60, -2.5, 0, 0);
            beast.setPersistenceRequired();
            beast.setBeastLevel(3);
            beast.setRare(isRare);
            beast.setTarget(cow);
            level.addFreshEntity(beast);
            beastId = beast.getId();
        });
        context.waitTicks(3);
    }

    private void leave() {
        command("kill @e[type=!player]");
        context.waitTicks(40);
    }

    /** Begins this attack, if there is one, and takes a picture so many ticks later. */
    private void shoot(Attack attack, String label, int ticks) {
        if (attack != null) {
            world.getServer().runOnServer(server -> Poses.attack(beast(server.overworld()), attack));
        }
        context.waitTicks(ticks);
        sheet.shoot(label);
    }

    private Switchtail beast(ServerLevel level) {
        return (Switchtail) level.getEntity(beastId);
    }

    private Cow cow(ServerLevel level) {
        return (Cow) level.getEntity(cowId);
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }
}
