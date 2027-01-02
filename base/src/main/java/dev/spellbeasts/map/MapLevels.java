package dev.spellbeasts.map;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EnchantingTableBlock;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * The level of a map is the game's own: how often it was enlarged, from 0 (128 blocks across) to 4 (2048). An enchanting table can enchant
 * maps up to its own level, from 1 to 4. That one the bookshelves around it decide, as they do for enchanting in the game itself.
 */
public final class MapLevels {
    /** As many as the game counts. A table with all of them makes the largest maps, and for less. */
    public static final int ALL_SHELVES = 15;
    private static final int SHELVES_PER_LEVEL = 5;
    /** Of a map from a chest. */
    static final int FROM_CHESTS = 3;

    /** The bookshelves that count for the table here, with nothing between it and them. */
    public static int shelvesAround(Level level, BlockPos table) {
        int shelves = 0;
        for (BlockPos offset : EnchantingTableBlock.BOOKSHELF_OFFSETS) {
            if (EnchantingTableBlock.isValidBookShelf(level, table, offset)) {
                shelves++;
            }
        }
        return Math.min(shelves, ALL_SHELVES);
    }

    /** Of a table with so many bookshelves. */
    public static int ofTable(int shelves) {
        return Math.min(1 + shelves / SHELVES_PER_LEVEL, MapItemSavedData.MAX_SCALE);
    }

    /** How far the land on such a map reaches from its middle to each side, in blocks. */
    static int reach(int level) {
        return 64 << level;
    }

    public static Component name(int level) {
        return Component.translatable("map_level.spellbeasts", level);
    }

    private MapLevels() {
    }
}
