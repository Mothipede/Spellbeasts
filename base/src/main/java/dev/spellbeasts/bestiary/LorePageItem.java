package dev.spellbeasts.bestiary;

import dev.spellbeasts.item.ModItems;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * A page that an Archivist tore out, from the chests and barrels in their places. Whoever takes it has it in their {@link Bestiary},
 * and the page is used up. Which one it is shows only then: one that this player doesn't have, so nobody finds the same one twice.
 */
public final class LorePageItem extends Item {
    /** How many different ones there are. Their texts are {@code spellbeasts.lore.<number>}. */
    public static final int PAGES = 4;
    public static final Item ITEM = ModItems.register("lore_page", LorePageItem::new, new Item.Properties().stacksTo(16));

    private LorePageItem(Properties properties) {
        super(properties);
    }

    static void register() {
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> output.accept(ITEM));
    }

    /** Once it is in somebody's pocket, however it got there. Those who have all of them keep it, for a friend. */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (!(owner instanceof ServerPlayer player)) {
            return;
        }
        List<Integer> missing = IntStream.rangeClosed(1, PAGES).filter(page -> !Bestiary.of(player).knows(Bestiary.lorePage(page))).boxed().toList();
        if (!missing.isEmpty()) {
            int page = missing.get(player.getRandom().nextInt(missing.size()));
            Bestiary.note(player, Set.of(Bestiary.lorePage(page)));
            player.sendOverlayMessage(Component.translatable("spellbeasts.lore.found", PAGES + 1 - missing.size(), PAGES, Component.translatable("spellbeasts.lore." + page + ".title")));
            stack.shrink(1);
        }
    }
}
