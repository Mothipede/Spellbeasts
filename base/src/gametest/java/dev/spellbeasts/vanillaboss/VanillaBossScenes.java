package dev.spellbeasts.vanillaboss;

import com.mojang.authlib.GameProfile;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.test.Legs;
import dev.spellbeasts.test.Sheet;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Pictures of the new attacks of the Ender Dragon and the Wither, as the player sees them who is their target. Written to
 * {@code build/pictures/vanilla_bosses.png}, one row for each attack. Taken with {@code -Pbeast=vanilla_bosses}.
 * {@code -Pbeast=vanilla_bosses_film} takes a picture of every tick instead, from the side, with the dragon in the End. They fight a player
 * who only stands there.
 */
public final class VanillaBossScenes implements FabricClientGameTest {
    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Sheet sheet;

    @Override
    public void runTest(ClientGameTestContext testContext) {
        String only = System.getProperty("spellbeasts.beast", "");
        if (!only.isEmpty() && !only.startsWith("vanilla_bosses")) {
            return;
        }
        context = testContext;
        if (only.endsWith("_film")) {
            film();
            return;
        }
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

    private void film() {
        try (TestSingleplayerContext created = context.worldBuilder().create()) {
            world = created;
            world.getConnection().waitForChunksRender();
            command("gamerule minecraft:spawn_mobs false");
            command("gamerule minecraft:advance_time false");
            command("time set noon");
            command("gamemode spectator @a");
            context.runOnClient(client -> {
                if (!client.gui.hud.isHidden()) {
                    client.gui.hud.toggle();
                }
            });
            filmWither("dash", 400, WitherAttacks.Kind.DASH, 60);
            filmWither("fan", 400, WitherAttacks.Kind.FAN, 50);
            filmWither("graves", 190, WitherAttacks.Kind.GRAVES, 110);
            command("kill @e[type=!player]");
            command("execute in minecraft:the_end run tp @p 0 80 24");
            context.waitTicks(200);
            filmDragon("rain", DragonAttacks.Kind.RAIN, 62);
            filmDragon("gust", DragonAttacks.Kind.GUST, 110);
            filmDragon("dive", DragonAttacks.Kind.DIVE, 120);
        }
    }

    private void filmWither(String name, float health, WitherAttacks.Kind kind, int ticks) {
        command("kill @e[type=!player]");
        command("fill -24 -64 -24 24 -61 24 grass_block");
        look("overworld", 10, -57, 15, 0, -58, 4);
        context.waitTicks(40);
        shoot(name, ticks, server -> {
            ServerLevel level = server.overworld();
            ServerPlayer prey = prey(level, new Vec3(0.5, -60, 10.5));
            WitherBoss wither = new WitherBoss(EntityTypes.WITHER, level);
            wither.removeFreeWill();
            wither.snapTo(0.5, -60, -5.5, 0, 0);
            level.addFreshEntity(wither);
            wither.setHealth(health);
            wither.setTarget(prey);
            VanillaBossModule.attacks(wither).start(kind);
            return prey;
        });
    }

    /** The dragon of the End itself. It hangs in the air for the rain, sits for the gust, and flies by itself for the dive. */
    private void filmDragon(String name, DragonAttacks.Kind kind, int ticks) {
        int z = kind == DragonAttacks.Kind.GUST ? 14 : 24;
        int ground = world.getServer().computeOnServer(server -> server.getLevel(Level.END).getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, 0, z));
        switch (kind) {
            case RAIN -> look("the_end", 8, ground + 2, z + 8, 0, ground + 4, z - 6);
            case GUST -> look("the_end", 14, ground + 6, z + 5, 0, ground + 7.5, z - 4);
            case DIVE -> look("the_end", 7, ground + 2, z + 9, 0, ground + 5, z - 8);
        }
        context.waitTicks(60);
        shoot(name, ticks, server -> {
            ServerLevel end = server.getLevel(Level.END);
            ServerPlayer prey = prey(end, new Vec3(0.5, ground, z + 0.5));
            EnderDragon dragon = end.getDragons().getFirst();
            dragon.setNoAi(kind != DragonAttacks.Kind.DIVE);
            dragon.getPhaseManager().setPhase(kind == DragonAttacks.Kind.GUST ? EnderDragonPhase.SITTING_SCANNING : EnderDragonPhase.HOLDING_PATTERN);
            switch (kind) {
                case RAIN -> dragon.snapTo(0.5, ground + 14, z - 20, 180, 0);
                case GUST -> dragon.snapTo(0.5, ground, 0.5, 180, 0);
                case DIVE -> dragon.snapTo(0.5, ground + 30, z - 75, 180, 0);
            }
            if (kind == DragonAttacks.Kind.GUST) {
                // The fall is meant to be seen and heard.
                prey.removeAllEffects();
            }
            VanillaBossModule.attacks(dragon).start(kind);
            return prey;
        });
    }

    private static ServerPlayer prey(ServerLevel level, Vec3 at) {
        ServerPlayer prey = Fixtures.player(level, at, new GameProfile(UUID.randomUUID(), "prey"));
        prey.snapTo(at.x, at.y, at.z, 180, 0);
        prey.setYHeadRot(180);
        prey.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        prey.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        prey.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        prey.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        prey.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        prey.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, -1, 4, false, false));
        return prey;
    }

    private void look(String dimension, double x, double y, double z, double atX, double atY, double atZ) {
        command(String.format(Locale.ROOT, "execute in minecraft:%s run tp @a %.1f %.1f %.1f facing %.1f %.1f %.1f", dimension, x, y, z, atX, atY, atZ));
    }

    /** @param begin starts the attack and says whom it is for */
    private void shoot(String name, int ticks, Function<MinecraftServer, ServerPlayer> begin) {
        ServerPlayer prey = world.getServer().computeOnServer(begin::apply);
        Legs legs = new Legs(prey);
        for (int tick = 0; tick < ticks; tick++) {
            world.getServer().runOnServer(server -> {
                legs.drift();
                legs.walkTo(prey.position(), 0, false);
            });
            context.waitTicks(1);
            context.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, "vanilla_%s_%03d", name, tick)).withSize(854, 480).disableCounterPrefix());
        }
        world.getServer().runOnServer(server -> Fixtures.leave(prey));
    }
}
