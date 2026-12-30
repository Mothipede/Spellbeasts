package dev.spellbeasts.bookwild;

import dev.spellbeasts.Spellbeasts;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.network.Filterable;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

/** Bits shared by the bookcases, the small sights and the places outside: loot containers, lecterns with something to read, lights. */
public final class Finds {
    /** Barrels out in the open. */
    static final ResourceKey<LootTable> SMALL_LOOT = loot("small");
    /** Chests in the rooms behind the books. */
    static final ResourceKey<LootTable> ROOM_LOOT = loot("room");
    /** Chests on the bed of an ink lake: the best, because you have to feel for them. */
    static final ResourceKey<LootTable> INK_LOOT = loot("ink");

    static final BlockState HANGING_LANTERN = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);

    /** How many texts the lang file has, as {@code book.spellbeasts.bookwild.<n>.title} and {@code .text}. */
    private static final int TEXTS = 10;

    private Finds() {
    }

    /** Places a container that rolls its loot when first opened. */
    static void container(WorldGenLevel level, BlockPos pos, BlockState state, ResourceKey<LootTable> loot, RandomSource random) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        RandomizableContainer.setBlockEntityLootTable(level, random, pos, loot);
    }

    /** Places a lectern with one of the short texts on it. They hint at how the Bookwild works. */
    static void lectern(WorldGenLevel level, BlockPos pos, Direction facing, RandomSource random) {
        String key = "book.spellbeasts.bookwild." + (1 + random.nextInt(TEXTS));
        lectern(level, pos, facing, Component.translatable(key + ".title"), Component.translatable(key + ".text"));
    }

    /** Places a lectern with a book of one page on it. */
    public static void lectern(WorldGenLevel level, BlockPos pos, Direction facing, Component title, Component text) {
        level.setBlock(pos, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, facing).setValue(LecternBlock.HAS_BOOK, true), Block.UPDATE_CLIENTS);
        if (level.getBlockEntity(pos) instanceof LecternBlockEntity lectern) {
            ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
            book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(""), "", 0,
                List.of(Filterable.passThrough(text)), true));
            // A book's own title can't be translated, so the item name carries it.
            book.set(DataComponents.ITEM_NAME, title);
            lectern.setBook(book);
        }
    }

    public static BlockState candles(int count) {
        return Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, count).setValue(CandleBlock.LIT, true);
    }

    static BlockState shelf(Direction facing) {
        return Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(ChiseledBookShelfBlock.FACING, facing);
    }

    private static ResourceKey<LootTable> loot(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE, Spellbeasts.id("chests/bookwild_" + name));
    }
}
