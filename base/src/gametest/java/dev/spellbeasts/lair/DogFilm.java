package dev.spellbeasts.lair;

import com.mojang.authlib.GameProfile;
import dev.spellbeasts.beast.BeastGroup;
import dev.spellbeasts.test.Fixtures;
import dev.spellbeasts.test.Gallery;
import dev.spellbeasts.test.Legs;
import dev.spellbeasts.test.SoundLog;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;

/**
 * Films somebody who walks into a lair in the grasslands with six dogs, which stay at the way in: {@code -Pbeast=dogs_at_lair}. Ten
 * pictures for each second, in {@code base/build/run/clientGameTest/screenshots}, and the sounds in {@code base/build/pictures}.
 */
public final class DogFilm implements FabricClientGameTest {
    private static final String NAME = "dogs_at_lair";
    private static final int DOGS = 6;
    private static final int TICKS = 640;
    /** The middle of the lair, and the row of its door, in the coordinates of the piece. */
    private static final int C = 26;
    private static final int D = 20;
    /** Where the owner walks, as far as one sees them. */
    private static final List<BlockPos> WAY = List.of(new BlockPos(C - 4, 0, 11), new BlockPos(C, 0, 15), new BlockPos(C, 0, D + 7));

    private ServerPlayer owner;
    private Legs legs;
    private int next;

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!Gallery.isAskedFor(NAME)) {
            return;
        }
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> settings.setSeed("lairs")).create()) {
            for (String command : List.of("gamerule send_command_feedback false", "gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false",
                    "gamemode spectator @a", "time set 3000")) {
                world.getServer().runCommand(command);
            }
            context.runOnClient(client -> {
                client.gui.hud.toggle();
                client.options.chatVisibility().set(ChatVisiblity.HIDDEN);
                client.options.renderDistance().set(6);
                client.options.fov().set(48);
                client.options.broadcastOptions();
            });
            LairPiece lair = world.getServer().computeOnServer(server -> {
                StructureStart start = LairPictures.find(server, BeastGroup.PLAINS, "plains", BlockPos.ZERO, any -> true);
                return (LairPiece) start.getPieces().getFirst();
            });
            watch(world, lair);
            context.waitTicks(40);
            world.getConnection().waitForChunksRender(true, 20 * 90);
            world.getServer().runOnServer(server -> begin(server.overworld(), lair));
            context.waitTicks(4);
            SoundLog sounds = new SoundLog(context);
            for (int tick = 0; tick < TICKS; tick++) {
                sounds.tick(tick);
                world.getServer().runOnServer(server -> walk(lair));
                context.waitTick();
                if (tick % 2 == 0) {
                    context.takeScreenshot(TestScreenshotOptions.of(String.format(Locale.ROOT, "%s_%03d", NAME, tick / 2)).withSize(1280, 720).disableCounterPrefix());
                }
            }
            sounds.save(context, NAME);
            world.getServer().runOnServer(server -> Fixtures.leave(owner));
        }
    }

    /** From beside the way in. */
    private static void watch(TestSingleplayerContext world, LairPiece lair) {
        Vec3 from = Vec3.atCenterOf(lair.inWorld(new BlockPos(C + 9, 4, 4)));
        Vec3 to = Vec3.atCenterOf(lair.inWorld(new BlockPos(C - 3, 1, D - 7)));
        world.getServer().runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f facing %.2f %.2f %.2f", from.x, from.y, from.z, to.x, to.y, to.z));
    }

    private void begin(ServerLevel level, LairPiece lair) {
        owner = Fixtures.player(level, Vec3.atBottomCenterOf(ground(level, lair, WAY.getFirst().offset(-2, 0, -5))), new GameProfile(UUID.randomUUID(), "owner"));
        owner.setPermanentlyInvulnerable(true);
        owner.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        owner.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        owner.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        owner.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        owner.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
        legs = new Legs(owner);
        for (int i = 0; i < DOGS; i++) {
            Wolf dog = EntityTypes.WOLF.create(level, EntitySpawnReason.COMMAND);
            dog.snapTo(Vec3.atBottomCenterOf(ground(level, lair, WAY.getFirst().offset(i % 3 - 3, 0, -6 - i / 3))));
            dog.tame(owner);
            level.addFreshEntity(dog);
        }
    }

    private static BlockPos ground(ServerLevel level, LairPiece lair, BlockPos at) {
        BlockPos pos = lair.inWorld(at).above(6);
        while (level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()) {
            pos = pos.below();
        }
        return pos;
    }

    private void walk(LairPiece lair) {
        owner.doTick();
        if (next == WAY.size()) {
            // Out of sight, and in the beast's room.
            owner.snapTo(Vec3.atBottomCenterOf(lair.inWorld(lair.home()).above()));
            return;
        }
        Vec3 goal = Vec3.atBottomCenterOf(lair.inWorld(WAY.get(next)));
        legs.drift();
        legs.walkTo(goal, 0.3, false);
        owner.lookAt(EntityAnchorArgument.Anchor.EYES, goal.add(0, 1.6, 0));
        if (owner.position().subtract(goal).horizontalDistance() < 1) {
            next++;
        }
    }
}
