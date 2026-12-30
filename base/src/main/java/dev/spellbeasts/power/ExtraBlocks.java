package dev.spellbeasts.power;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.util.Later;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Breaks more blocks than the one the player mined: a tree, a vein, 3x3. Every block breaks as if the player had mined it,
 * so it costs durability, drops what the tool would get, and other mods can protect it.
 */
public final class ExtraBlocks {
    /** Few enough that nobody notices, and that the drops don't all appear in one tick. */
    private static final int PER_TICK = 4;
    /** Blocks that drop nothing even with Silk Touch. The player can still break them on purpose. */
    private static final TagKey<Block> IRREPLACEABLE = TagKey.create(Registries.BLOCK, Spellbeasts.id("irreplaceable"));

    /**
     * Mines these blocks in this order, 4 a tick, the first ones at once. In the first tick it can be 8, because the next 4 may
     * come at its end. Call it from {@code onBlockMined}. Does nothing while the player sneaks or when {@code mobGriefing} is
     * off. Blocks the tool can't harvest are left out, and those that nobody could get back, such as budding amethyst.
     */
    public static void mine(PowerUse use, List<BlockPos> positions) {
        start(use, positions, true);
    }

    /** The same for a power that the player starts by sneaking, so that this doesn't stop it. Call it from {@code onSneakUse}. */
    public static void mineSneaking(PowerUse use, List<BlockPos> positions) {
        start(use, positions, false);
    }

    private static void start(PowerUse use, List<BlockPos> positions, boolean sneakingStops) {
        if (use.world().getGameRules().get(GameRules.MOB_GRIEFING)) {
            mineSome(use, use.world(), positions.iterator(), sneakingStops);
        }
    }

    /** @param level where it began, because the player may go through a portal before it is done */
    private static void mineSome(PowerUse use, ServerLevel level, Iterator<BlockPos> left, boolean sneakingStops) {
        int mined = 0;
        while (left.hasNext()) {
            if (!canGoOn(use, level) || sneakingStops && use.player().isShiftKeyDown()) {
                return;
            }
            if (mined == PER_TICK) {
                // Guarded again, because the hook that started this is over by then.
                Later.run(1, () -> PowerEvents.guarded(() -> mineSome(use, level, left, sneakingStops)));
                return;
            }
            BlockPos pos = left.next();
            if (canMine(use.player(), level, pos) && use.player().gameMode.destroyBlock(pos)) {
                mined++;
            }
        }
    }

    /**
     * Stops when the tool is out of the hand or nearly broken: a power never costs anyone their tool. It leaves two uses,
     * because the block that the player mined takes its own only after this.
     */
    private static boolean canGoOn(PowerUse use, ServerLevel level) {
        ServerPlayer player = use.player();
        return player.isAlive() && player.level() == level
                && player.getMainHandItem() == use.stack()
                && !(use.stack().isDamageableItem() && use.stack().getMaxDamage() - use.stack().getDamageValue() <= 2);
    }

    /** Whether the player's tool may mine this block for a power at all. */
    public static boolean canMine(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos) || !level.mayInteract(player, pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        // Unbreakable blocks have a negative speed.
        return !state.isAir() && !state.is(IRREPLACEABLE) && state.getDestroySpeed(level, pos) >= 0 && player.hasCorrectToolForDrops(state);
    }

    private ExtraBlocks() {
    }
}
