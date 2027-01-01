package dev.spellbeasts.item;

import dev.spellbeasts.beast.BeastTraits;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.bestiary.LorePageItem;
import java.util.List;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.world.item.Item;

/** The items that catch beasts and hold what is won from them. */
public final class ExtendedItems {
    public static final Item BEAST_ESSENCE = ModItems.register("beast_essence", Essence::new, new Item.Properties());
    public static final Item BEAST_BOOK = ModItems.register("beast_book", BeastBook::new, new Item.Properties().stacksTo(1));
    public static final Item CHAINED_BOOK = ModItems.register("chained_book", ChainedBook::new, new Item.Properties().stacksTo(16));

    /** The lore page about the shapeshifters. It lies in the chests below the ruins. */
    public static final Item RUIN_LORE_PAGE = ModItems.register("ruin_lore_page", LorePageItem::withNewPage, new Item.Properties().stacksTo(16));

    public static void register() {
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> {
            output.accept(CHAINED_BOOK);
            output.accept(RUIN_LORE_PAGE);
            List<BeastType<?>> caught = BeastTypes.all().stream().filter(type -> !BeastTraits.of(type).onlyInBookwild()).toList();
            caught.forEach(type -> output.accept(BeastBook.of(new BoundBeast(type, 3))));
            caught.forEach(type -> output.accept(Essence.of(type, 1)));
        });
    }

    private ExtendedItems() {
    }
}
