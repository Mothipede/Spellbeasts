package dev.spellbeasts.bestiary;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.item.ModItems;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * A torn-out page of the {@link Bestiary}, with its title for a name. Whoever takes it and doesn't know it yet has it in their book
 * at once, and it is used up. For everybody else it stays an item, which they can give to a friend.
 *
 * <p>A page has a short name. Its texts are {@code spellbeasts.lore.<name>} and {@code spellbeasts.lore.<name>.title}.
 */
public final class LorePageItem extends Item {
    /** The pages of this mod, which the Archivists wrote. Their drawings are {@code textures/gui/bestiary/lore/<name>.png}. */
    public static final List<String> PAGES = List.of("1", "2", "3", "4");
    private static final List<String> ARCHIVISTS = new ArrayList<>(PAGES);
    private static final List<String> ALL = new ArrayList<>(PAGES);

    /** Which page it is. */
    public static final DataComponentType<String> PAGE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Spellbeasts.id("lore_page"),
            DataComponentType.<String>builder().persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8).build());
    public static final Item ITEM = ModItems.register("lore_page", LorePageItem::new, new Item.Properties().stacksTo(16));

    private LorePageItem(Properties properties) {
        super(properties);
    }

    static void register() {
        LorePageLoot.register();
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> ALL.forEach(page -> output.accept(of(page))));
    }

    // For mods that add to this one

    /** One more page in the chapter of the Archivists, which needs a drawing too. */
    public static void addToArchivists(String page) {
        ARCHIVISTS.add(page);
        ALL.add(page);
    }

    /** A page that belongs somewhere else in the book. */
    public static void add(String page) {
        ALL.add(page);
    }

    // The pages

    public static List<String> all() {
        return Collections.unmodifiableList(ALL);
    }

    /** Those in the chapter of the Archivists. */
    public static List<String> archivists() {
        return Collections.unmodifiableList(ARCHIVISTS);
    }

    public static Component title(String page) {
        return Component.translatable("spellbeasts.lore." + page + ".title");
    }

    public static ItemStack of(String page) {
        ItemStack stack = new ItemStack(ITEM);
        stack.set(PAGE, page);
        return stack;
    }

    /** One of these that somebody doesn't know yet, or any of them if they know them all. */
    public static String oneFor(List<? extends Player> players, List<String> pages, RandomSource random) {
        List<String> missing = pages.stream().filter(page -> players.stream().anyMatch(player -> !Bestiary.of(player).knows(Bestiary.lorePage(page)))).toList();
        List<String> some = missing.isEmpty() ? pages : missing;
        return some.get(random.nextInt(some.size()));
    }

    @Override
    public Component getName(ItemStack stack) {
        String page = stack.get(PAGE);
        return page == null ? super.getName(stack) : Component.translatable("item.spellbeasts.lore_page.titled", title(page));
    }

    /** Once it is in somebody's pocket, however it got there. */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (!(owner instanceof ServerPlayer player)) {
            return;
        }
        // From a command, or from before the pages had names.
        if (!stack.has(PAGE)) {
            stack.set(PAGE, oneFor(List.of(player), PAGES, player.getRandom()));
        }
        String page = stack.get(PAGE);
        if (Bestiary.note(player, Set.of(Bestiary.lorePage(page))) > 0) {
            long found = ALL.stream().filter(one -> Bestiary.of(player).knows(Bestiary.lorePage(one))).count();
            player.sendOverlayMessage(Component.translatable("spellbeasts.lore.found", found, ALL.size(), title(page)));
            stack.shrink(1);
        }
    }
}
