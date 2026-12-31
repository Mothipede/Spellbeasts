package dev.spellbeasts.gate;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.BookwildSounds;
import dev.spellbeasts.colosseum.ColosseumModule;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The way from the altar to the colosseum and back. In the colosseum it opens only once the boss of the bosses has been beaten, so
 * whoever goes in has to win or die. The altar stays open, and what a dead player had waits at the entrance of the arena.
 */
public final class ColosseumWay {
    /** The altar a player went in by. */
    private static final AttachmentType<GlobalPos> ALTAR = AttachmentRegistry.create(Spellbeasts.id("altar"),
        builder -> builder.persistent(GlobalPos.CODEC).copyOnDeath());
    private static final BlockPos ARENA = BlockPos.containing(ColosseumModule.MIDDLE).below();
    /** Half the width of the hole, without its middle. */
    private static final int HALF = 1;

    static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> {
            if (dead instanceof ServerPlayer player && player.level().dimension() == ColosseumModule.DIMENSION) {
                bringToEntrance(player);
            }
        });
    }

    // At the altar

    /** All pieces are there: the seal in the middle gives way. */
    static void openAltar(ServerLevel level, BlockPos stand) {
        List<BlockPos> seal = BlockPos.betweenClosedStream(stand.offset(-AltarStandBlock.REACH, -2, -AltarStandBlock.REACH), stand.offset(AltarStandBlock.REACH, 0, AltarStandBlock.REACH))
            .filter(pos -> level.getBlockState(pos).is(GateModule.ALTAR_SEAL)).map(BlockPos::immutable).toList();
        for (BlockPos pos : seal) {
            level.setBlockAndUpdate(pos, GateModule.COLOSSEUM_WAY.defaultBlockState());
            level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 12, 0.3, 0.6, 0.3, 0.08);
        }
        level.playSound(null, stand, GateModule.ALTAR_OPENS, SoundSource.BLOCKS, 2, 1);
        level.getPlayers(player -> player.blockPosition().closerThan(stand, 48))
            .forEach(player -> player.sendSystemMessage(Component.translatable("message.spellbeasts.altar.open").withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY)));
    }

    // In the colosseum

    /** Opens the way back in the middle of the arena. Call it when the boss of the bosses has been beaten. */
    public static void openWayBack(ServerLevel colosseum) {
        if (!isWayBackOpen(colosseum)) {
            hole().forEach(pos -> colosseum.setBlockAndUpdate(pos, GateModule.COLOSSEUM_WAY.defaultBlockState()));
            colosseum.playSound(null, ARENA, GateModule.ALTAR_OPENS, SoundSource.BLOCKS, 2, 1);
        }
    }

    /** Closes it again, before the next fight. */
    public static void closeWayBack(ServerLevel colosseum) {
        if (isWayBackOpen(colosseum)) {
            hole().forEach(pos -> colosseum.setBlock(pos, ColosseumModule.floorAt(pos.getX(), pos.getZ()), Block.UPDATE_ALL));
        }
    }

    static boolean isWayBackOpen(ServerLevel colosseum) {
        return colosseum.getBlockState(ARENA).is(GateModule.COLOSSEUM_WAY);
    }

    private static Stream<BlockPos> hole() {
        return BlockPos.betweenClosedStream(ARENA.offset(-HALF, 0, -HALF), ARENA.offset(HALF, 0, HALF));
    }

    /** Called right after the player's things have dropped where they died. They also have to survive a fall into the void. */
    private static void bringToEntrance(ServerPlayer player) {
        for (ItemEntity item : player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(3), item -> item.getAge() == 0)) {
            item.setPos(ColosseumModule.ENTRANCE.add(player.getRandom().nextDouble() * 2 - 1, 0.2, player.getRandom().nextDouble() * 2 - 1));
            item.setDeltaMovement(Vec3.ZERO);
            item.setUnlimitedLifetime();
        }
    }

    // Going through

    /** @return whether the land on the other side is there. If not, it is being made */
    static boolean prepare(ServerLevel from, ServerPlayer player) {
        if (from.dimension() != ColosseumModule.DIMENSION) {
            ServerLevel colosseum = from.getServer().getLevel(ColosseumModule.DIMENSION);
            return colosseum != null && Arrivals.isReady(colosseum, BlockPos.containing(ColosseumModule.ENTRANCE));
        }
        GlobalPos altar = player.getAttached(ALTAR);
        ServerLevel level = altar == null ? null : from.getServer().getLevel(altar.dimension());
        return level == null || Arrivals.isReady(level, altar.pos());
    }

    static @Nullable TeleportTransition travel(ServerLevel from, ServerPlayer player, BlockPos pos) {
        if (from.dimension() != ColosseumModule.DIMENSION) {
            ServerLevel colosseum = from.getServer().getLevel(ColosseumModule.DIMENSION);
            player.setAttached(ALTAR, GlobalPos.of(from.dimension(), pos.immutable()));
            return colosseum == null ? null : arrive(colosseum, ColosseumModule.ENTRANCE, 180);
        }
        GlobalPos altar = player.getAttached(ALTAR);
        ServerLevel level = altar == null ? null : from.getServer().getLevel(altar.dimension());
        Vec3 spot = level == null ? null : spotBeside(level, altar.pos());
        // Whoever came by a command has no altar.
        return spot != null ? arrive(level, spot, player.getYRot()) : player.findRespawnPositionAndUseSpawnBlock(false, ColosseumWay::playSound);
    }

    private static @Nullable Vec3 spotBeside(ServerLevel level, BlockPos altar) {
        for (BlockPos pos : BlockPos.withinManhattan(altar.above(), 5)) {
            boolean isOverHole = BlockPos.betweenClosedStream(pos.offset(-1, -2, -1), pos.offset(1, 0, 1)).anyMatch(near -> level.getBlockState(near).is(GateModule.COLOSSEUM_WAY));
            Vec3 spot = isOverHole ? null : DismountHelper.findSafeDismountLocation(EntityTypes.PLAYER, level, pos, true);
            if (spot != null && level.getWorldBorder().isWithinBounds(spot)) {
                return spot;
            }
        }
        return null;
    }

    private static TeleportTransition arrive(ServerLevel level, Vec3 spot, float yaw) {
        return new TeleportTransition(level, spot, Vec3.ZERO, yaw, 0, TeleportTransition.PLACE_PORTAL_TICKET.then(ColosseumWay::playSound));
    }

    private static void playSound(Entity entity) {
        entity.level().playSound(null, entity.blockPosition(), BookwildSounds.DOORWAY_TRAVEL, SoundSource.PLAYERS, 0.8F, 0.7F);
    }

    private ColosseumWay() {
    }
}
