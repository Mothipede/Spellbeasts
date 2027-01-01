package dev.spellbeasts.gate;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.bookwild.BookwildModule;
import dev.spellbeasts.bookwild.BookwildSounds;
import dev.spellbeasts.colosseum.ColosseumModule;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The way from the altar to the colosseum, and from there back into the Rune Wilds. In the colosseum it opens only once the boss of the bosses has been beaten, so
 * whoever goes in has to win or die. The tablets stay on the altar until somebody wins, and what a dead player had waits at the entrance of
 * the arena.
 */
public final class ColosseumWay {
    /** The altar a player went in by. */
    private static final AttachmentType<GlobalPos> ALTAR = AttachmentRegistry.create(Spellbeasts.id("altar"),
        builder -> builder.persistent(GlobalPos.CODEC).copyOnDeath());
    private static final BlockPos ARENA = BlockPos.containing(ColosseumModule.MIDDLE).below();
    /** Half the width of the hole, without its middle. */
    private static final int HALF = 1;
    /** How far from the altar one may stand and still be taken along. As far as the top of the temple reaches. */
    private static final int BESIDE = 13;

    static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> {
            if (dead instanceof ServerPlayer player && player.level().dimension() == ColosseumModule.DIMENSION) {
                bringToEntrance(player);
            }
        });
    }

    // At the altar

    /**
     * Takes everyone beside this altar to the colosseum.
     *
     * @return false if the land there is still being made, and nobody went
     */
    static boolean enter(ServerLevel level, BlockPos altar) {
        List<ServerPlayer> players = level.getPlayers(player -> player.isAlive() && !player.isSpectator() && player.blockPosition().closerThan(altar, BESIDE));
        if (!players.stream().allMatch(player -> prepare(level, player))) {
            return false;
        }
        for (ServerPlayer player : players) {
            TeleportTransition trip = travel(level, player, altar);
            if (trip != null) {
                player.teleport(trip);
            }
        }
        return true;
    }

    // In the colosseum

    /** Opens the way back in the middle of the arena. Call it when the boss of the bosses has been beaten. */
    public static void openWayBack(ServerLevel colosseum) {
        if (!isWayBackOpen(colosseum)) {
            PortalBlock.fill(ARENA, true, true, colosseum::setBlockAndUpdate);
            colosseum.playSound(null, ARENA, GateModule.WAY_OPENS, SoundSource.BLOCKS, 2, 1);
        }
    }

    /** The tablets on the altars by which these players came in are gone. Call it when the boss of the bosses has been beaten. */
    public static void useUpTablets(ServerLevel colosseum) {
        colosseum.players().stream().map(player -> player.getAttached(ALTAR)).filter(Objects::nonNull).distinct().forEach(altar -> {
            ServerLevel level = colosseum.getServer().getLevel(altar.dimension());
            if (level != null && level.getBlockEntity(altar.pos()) instanceof AltarBlockEntity used) {
                used.useUp(level);
            }
        });
    }

    /** Closes it again, before the next fight. */
    public static void closeWayBack(ServerLevel colosseum) {
        if (isWayBackOpen(colosseum)) {
            hole().forEach(pos -> colosseum.setBlock(pos, ColosseumModule.floorAt(pos.getX(), pos.getZ()), Block.UPDATE_ALL));
        }
    }

    static boolean isWayBackOpen(ServerLevel colosseum) {
        return colosseum.getBlockState(ARENA).is(GateModule.PORTAL);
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
        ServerLevel wild = from.getServer().getLevel(BookwildModule.DIMENSION);
        BlockPos bed = bedIn(wild, player);
        if (bed != null) {
            if (!Arrivals.isReady(wild, bed)) {
                return false;
            }
            if (wakeUp(wild, player) != null) {
                return true;
            }
        }
        BlockPos first = WayHome.firstArrival(player);
        if (wild != null && first != null) {
            return Arrivals.isReady(wild, first);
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
        // It stays in the Rune Wilds: to the bed one has there, or else to where one arrived the very first time.
        ServerLevel wild = from.getServer().getLevel(BookwildModule.DIMENSION);
        TeleportTransition toBed = bedIn(wild, player) == null ? null : wakeUp(wild, player);
        if (toBed != null) {
            return toBed;
        }
        BlockPos first = WayHome.firstArrival(player);
        if (wild != null && first != null) {
            return arrive(wild, GateTravel.spotBeside(wild, player, first), player.getYRot());
        }
        // Whoever never took a portal comes back to the altar, and whoever came by a command doesn't even have that.
        GlobalPos altar = player.getAttached(ALTAR);
        ServerLevel level = altar == null ? null : from.getServer().getLevel(altar.dimension());
        Vec3 spot = level == null ? null : spotBeside(level, altar.pos());
        return spot != null ? arrive(level, spot, player.getYRot()) : player.findRespawnPositionAndUseSpawnBlock(false, ColosseumWay::playSound);
    }

    /** Where this player set their spawn, if that is in the Rune Wilds. The bed may be gone. */
    private static @Nullable BlockPos bedIn(@Nullable ServerLevel wild, ServerPlayer player) {
        ServerPlayer.RespawnConfig respawn = player.getRespawnConfig();
        return wild != null && respawn != null && respawn.respawnData().dimension() == wild.dimension() ? respawn.respawnData().pos() : null;
    }

    /** Beside their bed, or null if it is gone or blocked. */
    private static @Nullable TeleportTransition wakeUp(ServerLevel wild, ServerPlayer player) {
        TeleportTransition trip = player.findRespawnPositionAndUseSpawnBlock(false, ColosseumWay::playSound);
        return trip.missingRespawnBlock() || trip.newLevel() != wild ? null : trip;
    }

    private static @Nullable Vec3 spotBeside(ServerLevel level, BlockPos altar) {
        for (BlockPos pos : BlockPos.withinManhattan(altar.above(), 5)) {
            boolean isInTheWay = BlockPos.betweenClosedStream(pos.offset(-1, -2, -1), pos.offset(1, 0, 1)).anyMatch(near -> level.getBlockState(near).is(GateModule.ALTAR));
            Vec3 spot = isInTheWay ? null : DismountHelper.findSafeDismountLocation(EntityTypes.PLAYER, level, pos, true);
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
        entity.level().playSound(null, entity.blockPosition(), BookwildSounds.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.8F, 0.7F);
    }

    private ColosseumWay() {
    }
}
