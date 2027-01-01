package dev.spellbeasts.bookwild;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jspecify.annotations.Nullable;

/**
 * The spores in the caves of the Bookwild, which are why nobody stays there for long. A player breathes them for a while without
 * harm, and then they choke, faster and faster. Armor doesn't help. Fresh air does, and so does a burning candle close by, but
 * the spores put candles out one after another.
 */
public final class CaveSpores {
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Spellbeasts.id("cave_spores"));

    private static final ResourceKey<Structure> ARCHIVIST_RUIN = ResourceKey.create(Registries.STRUCTURE, Spellbeasts.id("archivist_ruin"));
    private static final ResourceKey<Structure> CAVE_ARENA = ResourceKey.create(Registries.STRUCTURE, Spellbeasts.id("cave_arena"));

    /** Seconds in the spores until the first damage. */
    public static final int HARMLESS = 90;
    /** Seconds after which there is a warning. */
    static final int WARNING = 60;
    /** Blocks around a burning candle that are free of spores. */
    static final int CANDLE_REACH = 5;
    /** So many seconds of spores are gone after each second of clean air. */
    private static final int RECOVERY = 4;
    /** A candle that someone breathes at lasts about this many seconds. */
    private static final int CANDLE_LASTS = 25;
    /** The caves reach no higher, see {@link CaveFeature}. A tunnel that a player digs so deep is no better. */
    private static final int HIGHEST = 34;
    private static final int UNDER_THE_LAND = 6;

    /** Seconds of spores in the lungs. Saved, so that leaving the game doesn't clear them, but gone after a death. */
    private static final AttachmentType<Integer> BREATHED = AttachmentRegistry.createPersistent(Spellbeasts.id("cave_spores"), Codec.INT);

    private CaveSpores() {
    }

    static void register() {
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            if (level.dimension() == BookwildModule.DIMENSION && level.getGameTime() % 20 == 0) {
                for (ServerPlayer player : List.copyOf(level.players())) {
                    second(level, player);
                }
            } else if (level.getGameTime() % 20 == 0) {
                // Home again, the air is clean.
                level.players().forEach(player -> breathe(player, -RECOVERY));
            }
        });
    }

    public static int breathed(ServerPlayer player) {
        return player.getAttachedOrElse(BREATHED, 0);
    }

    /** One second in the Bookwild. */
    public static void second(ServerLevel level, ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player.isCreative()) {
            player.removeAttached(BREATHED);
            return;
        }
        BlockPos head = BlockPos.containing(player.getEyePosition());
        if (!isInSpores(level, head)) {
            breathe(player, -RECOVERY);
            return;
        }
        BlockPos candle = burningCandle(level, head);
        if (candle != null) {
            breathe(player, -RECOVERY);
            if (level.getRandom().nextInt(CANDLE_LASTS) == 0) {
                AbstractCandleBlock.extinguish(null, level.getBlockState(candle), level, candle);
            }
            return;
        }
        int breathed = breathe(player, 1);
        // They were always there, but the more someone has breathed, the thicker they look.
        level.sendParticles(player, ParticleTypes.CRIMSON_SPORE, false, false, head.getX() + 0.5, head.getY() + 0.5, head.getZ() + 0.5,
            Math.min(12 + breathed, 130), 5, 2.5, 5, 0);
        if (breathed == WARNING) {
            player.sendOverlayMessage(Component.translatable("message.spellbeasts.cave_spores"));
            level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 0.8F, 0.7F);
        }
        if (breathed > HARMLESS && breathed % 3 == 0) {
            player.hurtServer(level, level.damageSources().source(DAMAGE), harm(breathed));
        }
    }

    /** Half hearts every three seconds: 1 at first, and one more for every 15 seconds. */
    public static float harm(int breathed) {
        return 1 + (breathed - HARMLESS) / 15;
    }

    private static int breathe(ServerPlayer player, int seconds) {
        int before = breathed(player), now = Math.max(0, before + seconds);
        if (now == 0) {
            if (before > 0) {
                player.removeAttached(BREATHED);
            }
        } else {
            player.setAttached(BREATHED, now);
        }
        return now;
    }

    private static boolean isInSpores(ServerLevel level, BlockPos head) {
        return isInCaves(level, head) && !isKeptOut(level, head);
    }

    /** So deep under the land of the Rune Wilds that it counts as the caves. */
    public static boolean isInCaves(ServerLevel level, BlockPos head) {
        return head.getY() <= HIGHEST && head.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, head.getX(), head.getZ()) - UNDER_THE_LAND;
    }

    /** The Archivists keep the spores out of their dungeons, and the old runes keep them out of the arenas. A cave right beside one is as bad as any other. */
    private static boolean isKeptOut(ServerLevel level, BlockPos head) {
        return !level.getBlockState(head).is(Blocks.CAVE_AIR)
            && level.structureManager().getStructureWithPieceAt(head, structure -> structure.is(ARCHIVIST_RUIN) || structure.is(CAVE_ARENA)) != null;
    }

    private static @Nullable BlockPos burningCandle(ServerLevel level, BlockPos head) {
        for (BlockPos pos : BlockPos.withinManhattan(head, CANDLE_REACH)) {
            BlockState state = level.getBlockState(pos);
            if (AbstractCandleBlock.isLit(state)) {
                return pos.immutable();
            }
        }
        return null;
    }
}
