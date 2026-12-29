package dev.spellbeasts.map;

import dev.spellbeasts.rune.RuneItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

/** Librarians sell pieces of runes, and no enchanted books. */
public final class LibrarianTrades {
    /** Until the librarian has worked again. As many as one rune takes; of books there would be three times as many. */
    private static final int MAX_USES = 4;

    /** Puts a rune fragment in the place of every enchanted book, at the price of that book. */
    public static void replaceBooks(MerchantOffers offers) {
        offers.replaceAll(offer -> offer.getResult().is(Items.ENCHANTED_BOOK)
                ? new MerchantOffer(offer.getItemCostA(), offer.getItemCostB(), new ItemStack(RuneItems.FRAGMENT), MAX_USES, offer.getXp(), offer.getPriceMultiplier())
                : offer);
    }

    private LibrarianTrades() {
    }
}
