package dev.spellbeasts.map;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EnchantingTableBlock;

/**
 * The level of a map, which is how much land it shows, and how far it finds lairs. An enchanting table can enchant maps up to its own
 * level. That one the bookshelves around it decide, as they do for enchanting in the game itself.
 */
public enum MapStrength implements StringRepresentable {
    WEAK("weak", 0, 1000),
    MEDIUM("medium", 5, 3000),
    STRONG("strong", 10, LairSearch.FARTHEST);

    /** As many as the game counts. A table with all of them makes strong maps too, but for less. */
    public static final int ALL_SHELVES = 15;

    static final Codec<MapStrength> CODEC = StringRepresentable.fromEnum(MapStrength::values);

    private final String name;
    private final int shelves;
    private final int range;

    MapStrength(String name, int shelves, int range) {
        this.name = name;
        this.shelves = shelves;
        this.range = range;
    }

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

    /** Of the maps from a table with so many bookshelves. */
    public static MapStrength of(int shelves) {
        return shelves >= STRONG.shelves ? STRONG : shelves >= MEDIUM.shelves ? MEDIUM : WEAK;
    }

    /** Of a map that shows so much land, in the steps in which the game enlarges maps. Its smallest and its largest have no level of their own. */
    static MapStrength ofScale(int scale) {
        return values()[Math.clamp(scale - 1, 0, values().length - 1)];
    }

    /** What the table itself is called, which is one step more than its maps have. */
    public static Component tableName(int shelves) {
        return shelves >= ALL_SHELVES ? Component.translatable("map_strength.spellbeasts.max") : of(shelves).displayName();
    }

    /** How far away a lair may be for the map to find it, in blocks. */
    public int range() {
        return range;
    }

    /** How much land it shows, as the game counts it: 256, 512 or 1024 blocks across. */
    byte mapScale() {
        return (byte) (ordinal() + 1);
    }

    /** {@code map_strength.spellbeasts.<name>} */
    public Component displayName() {
        return Component.translatable("map_strength.spellbeasts." + name);
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
