package dev.spellbeasts.beast.quarrymole;

import dev.spellbeasts.Spellbeasts;
import java.util.Arrays;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;

/**
 * Knows whether a player has been mining: 24 blocks of stone in the last 3 minutes bring the Quarrymole. It only keeps
 * when each of the last 24 was broken, in a ring, so nothing has to be counted or thrown away. Not saved.
 */
public final class MinedStone {
    static final int ENOUGH = 24;
    private static final int WITHIN = 3 * 60 * 20;
    private static final AttachmentType<MinedStone> TYPE =
            AttachmentRegistry.createDefaulted(Spellbeasts.id("mined_stone"), MinedStone::new);

    private final long[] times = new long[ENOUGH];
    /** The place of the oldest time, which the next one replaces. */
    private int oldest;

    private MinedStone() {
        Arrays.fill(times, -WITHIN - 1);
    }

    /** Starts counting. */
    public static void register() {
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (player instanceof ServerPlayer && (state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER))) {
                player.getAttachedOrCreate(TYPE).add(level.getGameTime());
            }
        });
    }

    /** Whether the 24th last block was broken within the time. */
    public static boolean hasMinedEnough(ServerPlayer player) {
        MinedStone mined = player.getAttached(TYPE);
        return mined != null && player.level().getGameTime() - mined.times[mined.oldest] <= WITHIN;
    }

    /** Writes down one more block. */
    private void add(long time) {
        times[oldest] = time;
        oldest = (oldest + 1) % ENOUGH;
    }
}
