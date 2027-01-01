package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.beast.Poses;
import dev.spellbeasts.lair.LairPictures;
import org.jspecify.annotations.Nullable;
import com.mojang.authlib.GameProfile;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.Fighter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;

/**
 * Films a fight against each creature: somebody in diamond sticks to it and hits it, then keeps away, then comes back. The name
 * over it is what it is doing. Only with {@code -Pbeast=clip_newt}, or {@code clip_newt@swamp} for a fight in the lair of that land,
 * and it takes single pictures, ten for each second.
 */
public final class FightClips implements FabricClientGameTest {
    private static final String CLIP = "clip_";
    private static final Vec3 MIDDLE = new Vec3(0.5, -60, 0.5);
    /** It is hugged until the first, left alone until the second, and hugged again until the last. */
    private static final int LEAVES = 130;
    private static final int COMES_BACK = 230;
    private static final int TICKS = 320;
    /** With {@code clip_newt+open} it loses its footing at this moment, however the fight goes, so that one can hear it. */
    private static final String OPENS = "+open";
    private static final int OPENS_AT = 100;
    private static final int OPEN_FOR = 60;
    private static final double FAR = 11;
    /** Those at home in the water are filmed in a pool with walls of glass. */
    private static final List<String> SWIMMERS = List.of("squid", "riptail");
    private static final double SWIM = 0.2;
    /** Above the floor. */
    private static final double SWIMS_AT = 3;
    private static final double ARM = 3;

    /** Where they fight. */
    private Vec3 middle = MIDDLE;
    /** Where the camera stands in a lair, or null if it follows them. */
    private @Nullable Vec3 corner;
    private ServerPlayer player;
    private Legs legs;
    /** Null while none is filmed. */
    private volatile @Nullable Fighter foe;
    /** Ticks of the server since the fight began. */
    private volatile int fought;
    private boolean isOpening;
    /** What the camera looks at, and how wide it has to see. Both follow slowly. */
    private Vec3 seen;
    private double width;

    @Override
    public void runTest(ClientGameTestContext context) {
        List<String> only = Arrays.stream(System.getProperty("spellbeasts.beast", "").split(",")).filter(name -> name.startsWith(CLIP))
                .map(name -> name.substring(CLIP.length())).toList();
        if (only.isEmpty()) {
            return;
        }
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (foe != null && fought < TICKS) {
                fight(fought);
                if (isOpening && fought == OPENS_AT) {
                    Poses.open(foe, OPEN_FOR);
                }
                fought++;
            }
        });
        context.runOnClient(client -> client.options.chatVisibility().set(ChatVisiblity.HIDDEN));
        List<String> inLairs = only.stream().filter(name -> name.contains("@")).toList();
        if (!inLairs.isEmpty()) {
            filmInLairs(context, inLairs);
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            for (String rule : List.of("spawn_mobs false", "advance_time false", "advance_weather false", "mob_griefing false")) {
                world.getServer().runCommand("gamerule minecraft:" + rule);
            }
            world.getServer().runCommand("gamemode spectator @a");
            world.getServer().runCommand("time set 6000");
            for (String asked : only) {
                boolean opens = asked.endsWith(OPENS);
                String name = asked.replace(OPENS, "");
                boolean isPool = SWIMMERS.contains(name);
                world.getServer().runCommand("fill -17 -60 -17 17 -46 17 " + (isPool ? "glass" : "air"));
                if (isPool) {
                    world.getServer().runCommand("fill -16 -60 -16 16 -46 16 water");
                    world.getServer().runCommand("effect give @p[gamemode=spectator] conduit_power infinite 0 true");
                } else {
                    // Water and glass have turned the grass to earth.
                    world.getServer().runCommand("fill -17 -61 -17 17 -61 17 grass_block");
                }
                context.waitTicks(20);
                EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(Spellbeasts.id(name));
                film(context, world, type, name, false, opens);
                if (world.getServer().computeOnServer(server -> type.create(server.overworld(), EntitySpawnReason.COMMAND) instanceof BeastEntity)) {
                    film(context, world, type, name + "_rare", true, opens);
                }
            }
        }
    }

    /** In a normal world, each in the first lair of its land that is found. */
    private void filmInLairs(ClientGameTestContext context, List<String> names) {
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> settings.setSeed("lairs")).create()) {
            for (String rule : List.of("spawn_mobs false", "advance_time false", "advance_weather false")) {
                world.getServer().runCommand("gamerule minecraft:" + rule);
            }
            world.getServer().runCommand("gamemode spectator @a");
            world.getServer().runCommand("effect give @a night_vision infinite 0 true");
            world.getServer().runCommand("time set 6000");
            context.runOnClient(client -> {
                client.options.renderDistance().set(6);
                client.options.broadcastOptions();
            });
            for (String name : names) {
                String[] parts = name.split("@");
                Vec3[] room = world.getServer().computeOnServer(server -> LairPictures.room(server, BeastGroup.valueOf(parts[1].toUpperCase(Locale.ROOT))));
                middle = room[0];
                corner = room[1];
                world.getServer().runCommand(String.format(Locale.ROOT, "tp @p[gamemode=spectator] %.3f %.3f %.3f", corner.x, corner.y, corner.z));
                context.waitTicks(20);
                world.getConnection().waitForChunksRender(true, 20 * 60);
                film(context, world, BuiltInRegistries.ENTITY_TYPE.getValue(Spellbeasts.id(parts[0])), parts[0] + "_" + parts[1], false, false);
            }
        }
    }

    private void film(ClientGameTestContext context, TestSingleplayerContext world, EntityType<?> type, String name, boolean isRare, boolean opens) {
        // The server often goes on for more than one tick between two ticks here, so the fight goes by the server's.
        isOpening = opens;
        fought = 0;
        world.getServer().runOnServer(server -> begin(server.overworld(), type, isRare));
        context.waitTick();
        SoundLog sounds = new SoundLog(context);
        for (int picture = 0; fought < TICKS;) {
            sounds.tick(fought);
            // Along with them, and further off the further they are from each other.
            world.getServer().runCommand(String.format(Locale.ROOT, "tp @p[gamemode=spectator] %.3f %.3f %.3f facing %.3f %.3f %.3f",
                    camera().x, camera().y, camera().z, seen.x, seen.y, seen.z));
            // Time goes on while it takes a picture, so never two without looking at the clock.
            if (picture * 2 <= fought) {
                context.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, CLIP + "%s_%03d", name, picture++)).withSize(480, 270).disableCounterPrefix());
            } else {
                context.waitTick();
            }
        }
        sounds.save(context, CLIP + name);
        world.getServer().runOnServer(server -> {
            Fixtures.leave(player);
            foe = null;
        });
        world.getServer().runCommand("kill @e[type=!player]");
        context.waitTicks(30);
        world.getServer().runCommand("kill @e[type=!player]");
    }

    private Vec3 camera() {
        return corner != null ? corner : seen.add(0, 1 + 0.45 * width, 1 + width);
    }

    private void begin(ServerLevel level, EntityType<?> type, boolean isRare) {
        player = Fixtures.player(level, middle.add(4, 0, 0), new GameProfile(UUID.randomUUID(), "hunter"));
        legs = new Legs(player);
        equip(EquipmentSlot.HEAD, Items.DIAMOND_HELMET);
        equip(EquipmentSlot.CHEST, Items.DIAMOND_CHESTPLATE);
        equip(EquipmentSlot.LEGS, Items.DIAMOND_LEGGINGS);
        equip(EquipmentSlot.FEET, Items.DIAMOND_BOOTS);
        equip(EquipmentSlot.MAINHAND, Items.DIAMOND_SWORD);
        foe = (Fighter) type.create(level, EntitySpawnReason.COMMAND);
        foe.snapTo(middle.x - 4, middle.y, middle.z, -90, 0);
        foe.setBeastLevel(3);
        foe.finalizeSpawn(level, level.getCurrentDifficultyAt(foe.blockPosition()), EntitySpawnReason.COMMAND, null);
        foe.setPersistenceRequired();
        if (isRare && foe instanceof BeastEntity beast) {
            beast.setRare(true);
        }
        foe.setCustomNameVisible(true);
        if (corner != null) {
            LairPictures.settle(level, (BeastEntity) foe);
        }
        level.addFreshEntity(foe);
        foe.setTarget(player);
    }

    private void equip(EquipmentSlot slot, Item item) {
        player.setItemSlot(slot, new ItemStack(item));
    }

    private void fight(int tick) {
        Vec3 between = player.position().lerp(foe.position(), 0.5).add(0, 0.8, 0);
        double apart = Math.max(4.5, player.distanceTo(foe) * 0.8);
        seen = tick == 0 ? between : seen.lerp(between, 0.15);
        width = tick == 0 ? apart : Mth.lerp(0.15, width, apart);
        player.setHealth(player.getMaxHealth());
        // It should last for the whole clip.
        foe.setHealth(Math.max(foe.getHealth(), foe.getMaxHealth() * 0.5F));
        foe.setTarget(player);
        foe.setCustomName(Component.literal(foe.isOpen() ? "OPEN" : foe.currentAttack() == null ? "..." : foe.currentAttack().name().replace('_', ' ')));
        player.doTick();
        boolean isAway = tick >= LEAVES && tick < COMES_BACK;
        Vec3 out = player.position().subtract(foe.position()).multiply(1, 0, 1);
        Vec3 way = out.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : out.normalize();
        Vec3 goal = foe.position().add(isAway ? way.yRot(0.4F).scale(FAR) : way.scale(foe.getBbWidth() / 2 + 1.5));
        Vec3 fromMiddle = goal.subtract(middle).multiply(1, 0, 1);
        legs.drift();
        goal = fromMiddle.length() > FAR ? middle.add(fromMiddle.normalize().scale(FAR)) : goal;
        if (player.isInWater()) {
            Vec3 stroke = goal.with(Direction.Axis.Y, middle.y + SWIMS_AT).subtract(player.position());
            player.setSprinting(isAway);
            player.move(MoverType.SELF, stroke.length() < SWIM ? stroke : stroke.normalize().scale(SWIM));
            player.setAirSupply(player.getMaxAirSupply());
        } else {
            legs.walkTo(goal, 0, false);
        }
        player.lookAt(EntityAnchorArgument.Anchor.EYES, foe.getBoundingBox().getCenter());
        if (tick % 12 == 0 && player.distanceTo(foe) < ARM) {
            // Somebody who knows its trick.
            player.interactOn(foe, InteractionHand.MAIN_HAND, Vec3.ZERO);
        }
        if (foe.getBoundingBox().distanceToSqr(player.getEyePosition()) < ARM * ARM && player.getAttackStrengthScale(0) >= 1) {
            player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
            player.attack(foe);
            player.resetAttackStrengthTicker();
        }
    }
}
