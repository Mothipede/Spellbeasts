package dev.spellbeasts.rune;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.util.ModBlocks;
import java.util.Set;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.item.v1.ItemComponentTooltipProviderRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** The rune, the pieces it is made of, and the mark it leaves on an item. */
public final class RuneItems {
    /** Four of them make a rune, on a {@link RuneStoneBlock}. */
    public static final Item FRAGMENT = ModItems.register("rune_fragment", Item::new, new Item.Properties());
    public static final Item RUNE = ModItems.register("rune", Item::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));

    public static final RuneStoneBlock STONE = ModBlocks.register("rune_stone", RuneStoneBlock::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE).requiresCorrectToolForDrops().strength(2, 6).noOcclusion().lightLevel(state -> state.getValue(RuneStoneBlock.LIT) ? 9 : 0));
    public static final BlockEntityType<RuneStoneBlockEntity> STONE_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            Spellbeasts.id("rune_stone"), new BlockEntityType<>(RuneStoneBlockEntity::new, Set.of(STONE)));
    public static final Item STONE_ITEM = ModItems.register("rune_stone", properties -> new BlockItem(STONE, properties),
            new Item.Properties().useBlockDescriptionPrefix());

    /** On an item with a rune: how many wins it still lasts, never 0. */
    static final DataComponentType<Integer> USES = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Spellbeasts.id("rune"),
            DataComponentType.<Integer>builder().persistent((Codec<Integer>) ExtraCodecs.POSITIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    public static void register() {
        RuneStoneBlock.addRecipe(FRAGMENT, RUNE);
        // Of all that takes a rune only books can't wear out, and on them it lasts a single win.
        ItemComponentTooltipProviderRegistry.addFirst(USES, uses -> (context, lines, flag, item) ->
                lines.accept(Component.translatable("spellbeasts.rune.uses", uses, item.get(DataComponents.MAX_DAMAGE) == null ? uses : Runes.USES)
                        .withStyle(ChatFormatting.GRAY)));
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> {
            output.accept(FRAGMENT);
            output.accept(RUNE);
            output.accept(STONE_ITEM);
        });
    }

    private RuneItems() {
    }
}
