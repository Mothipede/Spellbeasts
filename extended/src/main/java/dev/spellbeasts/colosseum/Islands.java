package dev.spellbeasts.colosseum;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.Spellbeasts;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * How much is left of every island. For the fight: call {@link #setHealth} whenever a shape is hurt, with what is left of it, and
 * {@link #restore} when he is woken again. Everything one sees and hears follows from that number, on each player's own computer.
 *
 * @param health from 0 to 1, in the order of {@link Island}. At 0 the island is gone
 * @param isLikeTnt whether islands go up in a larger explosion of TNT instead of in our own, until moth has chosen
 */
public record Islands(List<Float> health, boolean isLikeTnt) {
    /** From here on light breaks out of an island. */
    public static final float BREAKING = 0.1F;

    private static final Codec<Islands> CODEC = RecordCodecBuilder.create(fields -> fields.group(
        Codec.floatRange(0, 1).listOf().fieldOf("health").forGetter(Islands::health),
        Codec.BOOL.optionalFieldOf("like_tnt", false).forGetter(Islands::isLikeTnt)).apply(fields, Islands::new));
    private static final AttachmentType<Islands> TYPE = AttachmentRegistry.create(Spellbeasts.id("islands"),
        builder -> builder.persistent(CODEC).syncWith(ByteBufCodecs.fromCodecWithRegistries(CODEC), AttachmentSyncPredicate.all()));
    private static final Islands WHOLE = new Islands(List.of(), false);
    /** Neither drops nor neighbours that react: thousands of blocks change in one tick. */
    private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    /** Loads this class, which registers the attachment. */
    static void register() {
    }

    public static Islands of(Level level) {
        return level.getAttachedOrElse(TYPE, WHOLE);
    }

    public float health(Island island) {
        // Whole, if the world is older than the island.
        return island.ordinal() < health.size() ? health.get(island.ordinal()) : 1;
    }

    /** @param left what is left of the shape that belongs to this island, from 0 to 1. At 0 it explodes */
    public static void setHealth(ServerLevel level, Island island, float left) {
        Islands now = of(level);
        float before = now.health(island);
        if (left == before) {
            return;
        }
        List<Float> health = new ArrayList<>(Arrays.stream(Island.values()).map(now::health).toList());
        health.set(island.ordinal(), Math.clamp(left, 0, 1));
        level.setAttached(TYPE, new Islands(List.copyOf(health), now.isLikeTnt));
        if (left <= 0) {
            fill(level, island, false);
        } else if (before <= 0) {
            fill(level, island, true);
        }
    }

    /** Brings back every island that is gone, and heals the others. */
    public static void restore(ServerLevel level) {
        for (Island island : Island.values()) {
            setHealth(level, island, 1);
        }
    }

    static void explodeLikeTnt(ServerLevel level, boolean isLikeTnt) {
        level.setAttached(TYPE, new Islands(of(level).health, isLikeTnt));
    }

    private static void fill(ServerLevel level, Island island, boolean isThere) {
        BlockState air = Blocks.AIR.defaultBlockState();
        for (Map.Entry<BlockPos, BlockState> block : island.blocks().entrySet()) {
            level.setBlock(block.getKey(), isThere ? block.getValue() : air, QUIETLY);
        }
    }
}
