package dev.spellbeasts.bookwild;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.DifficultyScale;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * The toxic air in the caves of the Rune Wilds, which is why nobody stays there for long. It works like being under water and
 * like freezing at once: a meter of ten symbols runs out, the player gets slower and slower, and once it is empty they choke: a whole
 * heart every second, whatever they wear or drank, and no healing from a full stomach. Out of the caves the meter fills up again, and so it does beside anything that burns with an open flame.
 */
public final class CaveSpores {
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Spellbeasts.id("cave_spores"));

    private static final ResourceKey<Structure> ARCHIVIST_RUIN = ResourceKey.create(Registries.STRUCTURE, Spellbeasts.id("archivist_ruin"));
    private static final ResourceKey<Structure> CAVE_ARENA = ResourceKey.create(Registries.STRUCTURE, Spellbeasts.id("cave_arena"));

    /** Seconds until the meter is empty. */
    public static final int HARMLESS = 90;
    /** With an empty meter it hurts once in so many seconds, by so many half hearts on Hard. Only an easier difficulty makes it less, see the damage type's tags. */
    private static final int HURTS_EVERY = 1;
    private static final float HARM = 2;
    /** The part of their speed that someone with an empty meter has lost. */
    private static final double SLOWEST = 0.45;
    private static final int SPORES = 12;
    private static final Identifier SLOWED = Spellbeasts.id("toxic_air");
    /** Seconds after which the player gasps. */
    static final int WARNING = 60;
    /** What burns the toxins out of the air around it. If it can be lit, it has to be. */
    private static final TagKey<Block> CLEANS_AIR = TagKey.create(Registries.BLOCK, Spellbeasts.id("cleans_cave_air"));
    /** Blocks around a flame in which the air is clean. */
    static final int FLAME_REACH = 5;
    /** A second of clean air makes up for so many in the caves, so an empty meter takes half a minute to fill. */
    static final int RECOVERY = 3;
    /** The caves reach no higher, see {@link CaveFeature}. A tunnel that a player digs so deep is no better. */
    private static final int HIGHEST = 34;
    private static final int UNDER_THE_LAND = 6;

    /**
     * Seconds of toxic air that the player has breathed. Saved, so that leaving the game doesn't clear them, but gone after a
     * death. The player's own client draws the meter, so it is told.
     */
    private static final AttachmentType<Integer> BREATHED = AttachmentRegistry.create(Spellbeasts.id("cave_spores"),
        builder -> builder.persistent(Codec.INT).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

    /** Whether the air where the player is now is toxic. Never saved. The player's own client shows it as fog, in creative mode too. */
    private static final AttachmentType<Air> AIR = AttachmentRegistry.create(Spellbeasts.id("cave_air"),
        builder -> builder.syncWith(ByteBufCodecs.BOOL.map(beside -> beside ? Air.BESIDE_FLAME : Air.TOXIC, air -> air == Air.BESIDE_FLAME), AttachmentSyncPredicate.targetOnly()));

    /** {@code BESIDE_FLAME} is clean too, but with toxic air all around. */
    public enum Air { CLEAN, TOXIC, BESIDE_FLAME }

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
                level.players().forEach(player -> {
                    player.removeAttached(AIR);
                    breathe(player, -RECOVERY);
                });
            }
        });
    }

    /** Works on both sides. */
    public static Air air(Player player) {
        return player.getAttachedOrElse(AIR, Air.CLEAN);
    }

    public static int breathed(Player player) {
        return player.getAttachedOrElse(BREATHED, 0);
    }

    /** How empty the meter is: 0 for clean lungs, 1 for an empty one. Works on both sides. */
    public static float toxicity(Player player) {
        return Math.min(1, breathed(player) / (float) HARMLESS);
    }

    /** With an empty meter the player doesn't heal by eating, because that is quicker than the harm. */
    public static boolean isChoking(Player player) {
        return breathed(player) >= HARMLESS;
    }

    /** One second in the Bookwild. */
    public static void second(ServerLevel level, ServerPlayer player) {
        BlockPos head = BlockPos.containing(player.getEyePosition());
        Air air = !isInSpores(level, head) ? Air.CLEAN : isBesideFlame(level, head) ? Air.BESIDE_FLAME : Air.TOXIC;
        if (air != air(player)) {
            player.setAttached(AIR, air == Air.CLEAN ? null : air);
        }
        if (!player.isAlive() || player.isSpectator() || player.isCreative()) {
            setBreathed(player, 0);
            return;
        }
        if (air != Air.TOXIC) {
            breathe(player, -RECOVERY);
            return;
        }
        int breathed = breathe(player, 1);
        // Only a few, because the fog already shows what the air is like.
        level.sendParticles(player, ParticleTypes.CRIMSON_SPORE, false, false, head.getX() + 0.5, head.getY() + 0.5, head.getZ() + 0.5,
            SPORES, 5, 2.5, 5, 0);
        if (breathed == WARNING) {
            level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 0.8F, 0.7F);
        }
        if (breathed >= HARMLESS + HURTS_EVERY) {
            setBreathed(player, HARMLESS);
            player.hurtServer(level, level.damageSources().source(DAMAGE), HARM * DifficultyScale.ofLasting(level.getDifficulty()));
        }
    }

    private static int breathe(ServerPlayer player, int seconds) {
        // In clean air an empty meter starts to fill at once.
        int before = seconds < 0 ? Math.min(breathed(player), HARMLESS) : breathed(player);
        int now = Math.max(0, before + seconds);
        setBreathed(player, now);
        return now;
    }

    /** Sets the seconds of toxic air breathed, and with them how slow the player is. */
    public static void setBreathed(ServerPlayer player, int seconds) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (seconds > 0) {
            player.setAttached(BREATHED, seconds);
            speed.addOrUpdateTransientModifier(new AttributeModifier(SLOWED, -SLOWEST * toxicity(player), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        } else if (player.hasAttached(BREATHED)) {
            player.removeAttached(BREATHED);
            speed.removeModifier(SLOWED);
        }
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

    private static boolean isBesideFlame(ServerLevel level, BlockPos head) {
        for (BlockPos pos : BlockPos.withinManhattan(head, FLAME_REACH)) {
            BlockState state = level.getBlockState(pos);
            if (state.is(CLEANS_AIR) && state.getValueOrElse(BlockStateProperties.LIT, true)) {
                return true;
            }
        }
        return false;
    }
}
