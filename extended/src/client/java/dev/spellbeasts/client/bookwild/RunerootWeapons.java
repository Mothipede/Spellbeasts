package dev.spellbeasts.client.bookwild;

import dev.spellbeasts.bookwild.BookwildItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The game asks for its own bow and crossbow by name when it decides how a player holds them. This makes it mean those of runeroot too. */
public final class RunerootWeapons {
    private RunerootWeapons() {
    }

    /** Whether this is the runeroot kind of the bow or crossbow that the game asks for. */
    public static boolean isKindOf(ItemStack stack, Object asked) {
        return asked == Items.BOW && stack.is(BookwildItems.RUNEROOT_BOW) || asked == Items.CROSSBOW && stack.is(BookwildItems.RUNEROOT_CROSSBOW);
    }
}
