package dev.spellbeasts.journal;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.item.ModItems;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** The book that shows the {@link Journal} of whoever reads it. The client opens the screen by itself. */
public final class JournalItem extends Item {
    public static final Item JOURNAL = ModItems.register("journal", JournalItem::new, new Item.Properties().stacksTo(1));

    private JournalItem(Properties properties) {
        super(properties);
    }

    static void register() {
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> {
            if (SpellbeastsConfig.isExtended()) {
                output.prepend(JOURNAL);
            }
        });
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer) {
            // Its edge is gold in the hands of someone who has done it all.
            player.getItemInHand(hand).set(DataComponents.ITEM_MODEL,
                    Spellbeasts.id(Journal.of(player).isComplete() ? "journal_gold" : "journal"));
        }
        return InteractionResult.SUCCESS;
    }
}
