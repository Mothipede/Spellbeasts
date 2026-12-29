package dev.spellbeasts.trophy;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.item.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/** Something for the shelf: the first win over each kind of beast, and over each rare one, leaves a small one on a plinth. */
public final class Trophies {
    static final DataComponentType<Trophy> COMPONENT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Spellbeasts.id("trophy"),
            DataComponentType.<Trophy>builder().persistent(Trophy.CODEC).networkSynchronized(Trophy.STREAM_CODEC).build());

    private static final ResourceKey<Block> KEY = ResourceKey.create(Registries.BLOCK, Spellbeasts.id("trophy"));
    public static final Block BLOCK = Registry.register(BuiltInRegistries.BLOCK, KEY, new TrophyBlock(BlockBehaviour.Properties.of()
            .setId(KEY).mapColor(MapColor.DEEPSLATE).strength(1.5F, 6).sound(BlockSoundSets.POLISHED_DEEPSLATE).noOcclusion()));
    public static final BlockEntityType<TrophyBlockEntity> BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            Spellbeasts.id("trophy"), new BlockEntityType<>(TrophyBlockEntity::new, Set.of(BLOCK)));
    public static final Item ITEM = ModItems.register("trophy", properties -> new BlockItem(BLOCK, properties) {
        @Override
        public Component getName(ItemStack stack) {
            Trophy trophy = stack.get(COMPONENT);
            return trophy == null ? super.getName(stack) : trophy.name();
        }
    }, new Item.Properties().useBlockDescriptionPrefix().stacksTo(16).rarity(Rarity.UNCOMMON).fireResistant());

    /** The trophies a player has had, so that there is one of each. */
    private static final AttachmentType<List<Trophy>> WON = AttachmentRegistry.create(Spellbeasts.id("trophies"),
            builder -> builder.persistent((Codec<List<Trophy>>) Trophy.CODEC.listOf()).copyOnDeath());

    public static void register() {
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> {
            for (boolean isRare : new boolean[] {false, true}) {
                BeastTypes.all().stream().filter(type -> type.group() != null).forEach(type -> output.accept(of(new Trophy(type.id(), isRare))));
            }
        });
    }

    public static ItemStack of(Trophy trophy) {
        ItemStack stack = new ItemStack(ITEM);
        stack.set(COMPONENT, trophy);
        if (trophy.isRare()) {
            stack.set(DataComponents.ITEM_MODEL, Spellbeasts.id("trophy_rare"));
        }
        return stack;
    }

    /** The plinth for this one. @param rotation 0 to 15, from south over west */
    public static BlockState state(Trophy trophy, int rotation) {
        return BLOCK.defaultBlockState().setValue(TrophyBlock.RARE, trophy.isRare()).setValue(TrophyBlock.ROTATION, rotation);
    }

    /** What the item in this stack shows, or null. */
    public static Trophy in(ItemStack stack) {
        return stack.get(COMPONENT);
    }

    /** The player has a part in this win. */
    public static void award(ServerPlayer player, BeastEntity beast) {
        if (!SpellbeastsConfig.get().trophies) {
            return;
        }
        Trophy trophy = new Trophy(beast.beastType().id(), beast.worth() > 1);
        List<Trophy> won = player.getAttachedOrElse(WON, List.of());
        if (won.contains(trophy)) {
            return;
        }
        List<Trophy> all = new ArrayList<>(won);
        all.add(trophy);
        player.setAttached(WON, List.copyOf(all));
        player.sendSystemMessage(Component.translatable("spellbeasts.trophy.won", trophy.name()));
        player.handleExtraItemsCreatedOnUse(of(trophy));
    }

    private Trophies() {
    }
}
