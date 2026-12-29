package dev.spellbeasts.rune;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.item.ModItems;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.item.v1.ItemComponentTooltipProviderRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** The rune, the pieces it is made of, and the mark it leaves on an item. */
public final class RuneItems {
    /** Nine or so wins over Binders make a few of these. */
    public static final Item FRAGMENT = ModItems.register("rune_fragment", Item::new, new Item.Properties());
    public static final Item RUNE = ModItems.register("rune", Item::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));

    /** On an item with a rune: how many wins it still lasts, never 0. */
    static final DataComponentType<Integer> USES = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Spellbeasts.id("rune"),
            DataComponentType.<Integer>builder().persistent((Codec<Integer>) ExtraCodecs.POSITIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    public static void register() {
        ItemComponentTooltipProviderRegistry.addFirst(USES, uses -> (context, lines, flag, item) ->
                lines.accept(Component.translatable(uses == 1 ? "spellbeasts.rune.last" : "spellbeasts.rune.uses", uses).withStyle(ChatFormatting.AQUA)));
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> {
            output.accept(FRAGMENT);
            output.accept(RUNE);
        });
    }

    private RuneItems() {
    }
}
