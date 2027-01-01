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
    /** How many different ones there are in this mod. Their texts are {@code spellbeasts.lore.<number>}. */
    public static final int PAGES = 4;
    private static int all = PAGES;
    public static final Item ITEM = ModItems.register("lore_page", LorePageItem::new, new Item.Properties().stacksTo(16));

    /** The page that only this item brings, or 0. */
    private final int own;

    private LorePageItem(Properties properties) {
        this(properties, 0);
    }

    private LorePageItem(Properties properties, int own) {
        super(properties);
        this.own = own;
    }

    /**
     * One more page for a mod that adds to this one, and the item that brings it. Whoever has it already gets one of the other
     * pages from that item. It needs the texts {@code spellbeasts.lore.<number>} and the drawing
     * {@code textures/gui/bestiary/lore/<number>.png}.
     */
    public static LorePageItem withNewPage(Properties properties) {
        return new LorePageItem(properties, ++all);
    }

    /** With those that other mods have added. */
    public static int all() {
        return all;
    }

    /** What comes out of this item for somebody who knows all that, or nothing if there is nothing left. */
    private List<Integer> missing(Bestiary known) {
        if (own > 0 && !known.knows(Bestiary.lorePage(own))) {
            return List.of(own);
        }
        return IntStream.rangeClosed(1, PAGES).filter(page -> !known.knows(Bestiary.lorePage(page))).boxed().toList();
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
        List<Integer> missing = missing(Bestiary.of(player));
        if (!missing.isEmpty()) {
            int page = missing.get(player.getRandom().nextInt(missing.size()));
            Bestiary.note(player, Set.of(Bestiary.lorePage(page)));
            long found = IntStream.rangeClosed(1, all).filter(one -> Bestiary.of(player).knows(Bestiary.lorePage(one))).count();
            player.sendOverlayMessage(Component.translatable("spellbeasts.lore.found", found, all, Component.translatable("spellbeasts.lore." + page + ".title")));
            stack.shrink(1);
        }
    }
}
