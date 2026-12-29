package dev.spellbeasts.vanillaboss;

import dev.spellbeasts.test.Sheet;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;

/**
 * Pictures of the new attacks of the Ender Dragon and the Wither, as the player sees them who is their target. Written to
 * {@code build/pictures/vanilla_bosses.png}, one row for each attack. Taken with {@code -Pbeast=vanilla_bosses}.
 */
public final class VanillaBossScenes implements FabricClientGameTest {
    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;

    @Override
    public void runTest(ClientGameTestContext testContext) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.equals("vanilla_bosses")) {
            return;
        }
        context = testContext;
        sheet = new Sheet(context, "vanilla_bosses", 480, 360);
        try (TestSingleplayerContext created = context.worldBuilder().create()) {
            world = created;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("gamerule minecraft:advance_time false");
            command("time set midnight");
            command("fill -24 -61 -24 24 -61 24 end_stone");
            dragon("rain", 0, 25, DragonAttacks.Kind.RAIN, 12, 24, 30, 42);
            dragon("gust", 0, 0, DragonAttacks.Kind.GUST, 15, 28, 36, 44);
            command("fill -24 -61 -24 24 -61 24 grass_block");
            command("time set noon");
            wither("dash", 400, WitherAttacks.Kind.DASH, 10, 22, 30, 38);
            wither("fan", 400, WitherAttacks.Kind.FAN, 12, 21, 24, 28);
            wither("graves and skeletons", 190, WitherAttacks.Kind.GRAVES, 6, 20, 28, 42);
        }
        sheet.save();
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }

    /** It hangs still in the air or sits, beyond the player's view of the ground in front of them. */
    private void dragon(String name, int x, int height, DragonAttacks.Kind kind, int... ticks) {
        scene(name, level -> {
            EnderDragon dragon = new EnderDragon(EntityTypes.ENDER_DRAGON, level);
            dragon.setNoAi(true);
            // Its head is at the other end of where it looks.
            dragon.snapTo(x, -60 + height, -4, 180, 0);
            level.addFreshEntity(dragon);
            VanillaBossModule.attacks(dragon).start(kind);
        }, ticks);
    }

    private void wither(String name, float health, WitherAttacks.Kind kind, int... ticks) {
        scene(name, level -> {
            WitherBoss wither = new WitherBoss(EntityTypes.WITHER, level);
            wither.removeFreeWill();
            wither.snapTo(0, -60, -4, 0, 0);
            level.addFreshEntity(wither);
            wither.setHealth(health);
            ServerPlayer player = level.players().getFirst();
            wither.setTarget(player);
            VanillaBossModule.attacks(wither).start(kind);
        }, ticks);
    }

    /** The player stands 14 blocks in front and looks a little down, in Survival, because they spare everyone else. */
    private void scene(String name, Consumer<ServerLevel> begin, int... ticks) {
        world.getServer().runOnServer(server -> server.overworld().getAllEntities().forEach(entity -> {
            if (entity instanceof Mob) {
                entity.discard();
            }
        }));
        command("effect clear @a");
        command("gamemode survival @a");
        command("effect give @a resistance infinite 4 true");
        command("tp @p 0 -60 10 facing 0 -60 0");
        context.waitTicks(60);
        world.getServer().runOnServer(server -> begin.accept(server.overworld()));
        int now = 0;
        for (int tick : ticks) {
            context.waitTicks(tick - now);
            now = tick;
            sheet.shoot(name + ", tick " + tick);
        }
    }
}
