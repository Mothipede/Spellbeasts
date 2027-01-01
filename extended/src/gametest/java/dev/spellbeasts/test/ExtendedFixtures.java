package dev.spellbeasts.test;

import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.ExtendedBeast;
import dev.spellbeasts.item.BeastItems;
import dev.spellbeasts.item.BoundBeast;
import dev.spellbeasts.shapeshifter.Lands;
import dev.spellbeasts.shapeshifter.Shapeshifter;
import dev.spellbeasts.shapeshifter.ShapeshifterModule;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** What the tests of Extended need besides {@link Fixtures}. */
public final class ExtendedFixtures {
    /** Gives the player this item, hot or cold. */
    public static ItemStack hold(ServerPlayer player, Item item, boolean hot) {
        ItemStack stack = Fixtures.hold(player, item);
        if (hot) {
            BeastItems.heat(stack, player.level());
        }
        return stack;
    }

    /** An item that holds this beast. */
    public static ItemStack with(Item item, BeastType<?> type, int level) {
        ItemStack stack = new ItemStack(item);
        BeastItems.put(stack, new BoundBeast(type, level));
        return stack;
    }

    /** Makes this one of the shapes of a shapeshifter, so it is only here for that fight. */
    public static void borrow(BeastEntity beast) {
        Shapeshifter shapeshifter = ShapeshifterModule.SHAPESHIFTER.entity().create(beast.level(), EntitySpawnReason.COMMAND);
        shapeshifter.setLands(Lands.BLACK_LAKES);
        ExtendedBeast.of(beast).standFor(shapeshifter);
    }

    private ExtendedFixtures() {
    }
}
