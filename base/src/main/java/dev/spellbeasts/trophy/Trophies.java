package dev.spellbeasts.trophy;

import com.mojang.serialization.Codec;
import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.beast.BeastEntity;
import dev.spellbeasts.beast.BeastType;
import dev.spellbeasts.beast.BeastTypes;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.item.ModItems;
import dev.spellbeasts.util.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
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
import org.jspecify.annotations.Nullable;

/**
 * Something for the shelf: the first win over each super rare spell boss leaves a living one on a golden plinth. With the
 * extended mod, which brings a small plinth, every other beast gives one too, and so does its rare version.
 */
public final class Trophies {
    static final DataComponentType<Trophy> COMPONENT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Spellbeasts.id("trophy"),
            DataComponentType.<Trophy>builder().persistent(Trophy.CODEC).networkSynchronized(Trophy.STREAM_CODEC).build());

    /** That of a super rare spell boss, of which hardly anyone will ever have one. */
    public static final Block GREAT_BLOCK = ModBlocks.register("boss_trophy", TrophyBlock.Great::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.GOLD).strength(1.5F, 6).sound(BlockSoundSets.POLISHED_DEEPSLATE).noOcclusion().lightLevel(state -> 7));
    public static final BlockEntityType<TrophyBlockEntity> BLOCK_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
            Spellbeasts.id("trophy"), new BlockEntityType<>(TrophyBlockEntity::new, Set.of(GREAT_BLOCK)));
    public static final Item GREAT_ITEM = ModItems.register("boss_trophy", properties -> new TrophyItem(GREAT_BLOCK, properties),
            new Item.Properties().useBlockDescriptionPrefix().stacksTo(1).rarity(Rarity.EPIC).fireResistant());

    /** Ticks. */
    private static final int DAY = 24000;
    /** The trophies a player has had, so that there is one of each. */
    private static final AttachmentType<List<Trophy>> WON = AttachmentRegistry.create(Spellbeasts.id("trophies"),
            builder -> builder.persistent((Codec<List<Trophy>>) Trophy.CODEC.listOf()).copyOnDeath());

    /** The small plinth for all other beasts, or null if nothing brought one. */
    private static @Nullable Item small;

    /** From now on all beasts give a trophy. @param plinth the item of a {@link TrophyBlock} */
    public static void giveForAllBeasts(BlockItem plinth) {
        small = plinth;
        BLOCK_ENTITY.addValidBlock(plinth.getBlock());
    }

    private static boolean exists(Trophy trophy) {
        return small != null || trophy.isGreat();
    }

    public static void register() {
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> {
            for (boolean isRare : new boolean[] {false, true}) {
                BeastTypes.all().stream().filter(BeastType::hasLairs).map(type -> new Trophy(type.id(), isRare)).filter(Trophies::exists).forEach(trophy -> output.accept(of(trophy)));
            }
        });
    }

    public static ItemStack of(Trophy trophy) {
        ItemStack stack = new ItemStack(trophy.isGreat() ? GREAT_ITEM : small);
        stack.set(COMPONENT, trophy);
        if (trophy.isRare() && !trophy.isGreat()) {
            stack.set(DataComponents.ITEM_MODEL, Spellbeasts.id("trophy_rare"));
        }
        return stack;
    }

    /** The plinth for this one. @param rotation 0 to 15, from south over west */
    public static BlockState state(Trophy trophy, int rotation) {
        return Block.byItem(trophy.isGreat() ? GREAT_ITEM : small).defaultBlockState().setValue(TrophyBlock.RARE, trophy.isRare()).setValue(TrophyBlock.ROTATION, rotation);
    }

    /** What the item in this stack shows, or null. */
    public static @Nullable Trophy in(ItemStack stack) {
        return stack.get(COMPONENT);
    }

    /** The player has a part in this win. */
    public static void award(ServerPlayer player, BeastEntity beast) {
        if (!SpellbeastsConfig.get().trophies) {
            return;
        }
        Trophy trophy = new Trophy(beast.beastType().id(), beast.countsAsRare());
        List<Trophy> won = player.getAttachedOrElse(WON, List.of());
        if (!exists(trophy) || won.contains(trophy)) {
            return;
        }
        List<Trophy> all = new ArrayList<>(won);
        all.add(trophy);
        player.setAttached(WON, List.copyOf(all));
        if (trophy.isGreat()) {
            int day = (int) (player.level().getDefaultClockTime() / DAY);
            trophy = new Trophy(trophy.beast(), true, Optional.of(new Trophy.Win(player.getScoreboardName(), day)));
        }
        player.sendSystemMessage(Component.translatable("spellbeasts.trophy.won", trophy.name()));
        player.handleExtraItemsCreatedOnUse(of(trophy));
    }

    private Trophies() {
    }
}
