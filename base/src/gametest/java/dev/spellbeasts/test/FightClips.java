package dev.spellbeasts.test;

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
 * over it is what it is doing. Only with {@code -Pbeast=clip_newt}, and it takes single pictures, ten for each second.
 */
public final class FightClips implements FabricClientGameTest {
    private static final String CLIP = "clip_";
    private static final Vec3 MIDDLE = new Vec3(0.5, -60, 0.5);
    /** It is hugged until the first, left alone until the second, and hugged again until the last. */
    private static final int LEAVES = 130;
    private static final int COMES_BACK = 230;
    private static final int TICKS = 320;
    private static final double FAR = 11;
    /** Those at home in the water are filmed in a pool with walls of glass. */
    private static final List<String> SWIMMERS = List.of("squid", "riptail");
    private static final double SWIM = 0.2;
    /** Above the floor. */
    private static final double SWIMS_AT = 3;
    private static final double ARM = 3;

    private ServerPlayer player;
    private Legs legs;
    private Fighter foe;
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
        context.runOnClient(client -> client.options.chatVisibility().set(ChatVisiblity.HIDDEN));
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getConnection().waitForChunksRender();
            for (String rule : List.of("spawn_mobs false", "advance_time false", "advance_weather false", "mob_griefing false")) {
                world.getServer().runCommand("gamerule minecraft:" + rule);
            }
            world.getServer().runCommand("gamemode spectator @a");
            world.getServer().runCommand("time set 6000");
            for (String name : only) {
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
                film(context, world, type, name, false);
                if (world.getServer().computeOnServer(server -> type.create(server.overworld(), EntitySpawnReason.COMMAND) instanceof BeastEntity)) {
                    film(context, world, type, name + "_rare", true);
                }
            }
        }
    }

    private void film(ClientGameTestContext context, TestSingleplayerContext world, EntityType<?> type, String name, boolean isRare) {
        world.getServer().runOnServer(server -> begin(server.overworld(), type, isRare));
        for (int tick = 0; tick < TICKS; tick++) {
            int now = tick;
            world.getServer().runOnServer(server -> fight(now));
            // Along with them, and further off the further they are from each other.
            world.getServer().runCommand(String.format(Locale.ROOT, "tp @p[gamemode=spectator] %.3f %.3f %.3f facing %.3f %.3f %.3f",
                    seen.x, seen.y + 1 + 0.45 * width, seen.z + 1 + width, seen.x, seen.y, seen.z));
            context.waitTick();
            if (tick % 2 == 0) {
                context.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, CLIP + "%s_%03d", name, tick / 2)).withSize(480, 270).disableCounterPrefix());
            }
        }
        world.getServer().runOnServer(server -> Fixtures.leave(player));
        world.getServer().runCommand("kill @e[type=!player]");
        context.waitTicks(30);
        world.getServer().runCommand("kill @e[type=!player]");
    }

    private void begin(ServerLevel level, EntityType<?> type, boolean isRare) {
        player = Fixtures.player(level, MIDDLE.add(4, 0, 0), new GameProfile(UUID.randomUUID(), "hunter"));
        legs = new Legs(player);
        equip(EquipmentSlot.HEAD, Items.DIAMOND_HELMET);
        equip(EquipmentSlot.CHEST, Items.DIAMOND_CHESTPLATE);
        equip(EquipmentSlot.LEGS, Items.DIAMOND_LEGGINGS);
        equip(EquipmentSlot.FEET, Items.DIAMOND_BOOTS);
        equip(EquipmentSlot.MAINHAND, Items.DIAMOND_SWORD);
        foe = (Fighter) type.create(level, EntitySpawnReason.COMMAND);
        foe.snapTo(MIDDLE.x - 4, MIDDLE.y, MIDDLE.z, -90, 0);
        foe.setBeastLevel(3);
        foe.finalizeSpawn(level, level.getCurrentDifficultyAt(foe.blockPosition()), EntitySpawnReason.COMMAND, null);
        foe.setPersistenceRequired();
        if (isRare && foe instanceof BeastEntity beast) {
            beast.setRare(true);
        }
        foe.setCustomNameVisible(true);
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
        Vec3 fromMiddle = goal.subtract(MIDDLE).multiply(1, 0, 1);
        legs.drift();
        goal = fromMiddle.length() > FAR ? MIDDLE.add(fromMiddle.normalize().scale(FAR)) : goal;
        if (player.isInWater()) {
            Vec3 stroke = goal.with(Direction.Axis.Y, MIDDLE.y + SWIMS_AT).subtract(player.position());
            player.setSprinting(isAway);
            player.move(MoverType.SELF, stroke.length() < SWIM ? stroke : stroke.normalize().scale(SWIM));
            player.setAirSupply(player.getMaxAirSupply());
        } else {
            legs.walkTo(goal, 0, false);
        }
        player.lookAt(EntityAnchorArgument.Anchor.EYES, foe.getBoundingBox().getCenter());
        if (foe.getBoundingBox().distanceToSqr(player.getEyePosition()) < ARM * ARM && player.getAttackStrengthScale(0) >= 1) {
            player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
            player.attack(foe);
            player.resetAttackStrengthTicker();
        }
    }
}
