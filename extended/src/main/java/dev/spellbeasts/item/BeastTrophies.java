package dev.spellbeasts.item;

import dev.spellbeasts.trophy.Trophies;
import dev.spellbeasts.trophy.TrophyBlock;
import dev.spellbeasts.trophy.TrophyItem;
import dev.spellbeasts.util.ModBlocks;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** The small trophies of ordinary and rare beasts. The golden ones of super rare spell bosses are in the base mod. */
public final class BeastTrophies {
    public static final Block BLOCK = ModBlocks.register("trophy", TrophyBlock::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.DEEPSLATE).strength(1.5F, 6).sound(BlockSoundSets.POLISHED_DEEPSLATE).noOcclusion());
    public static final BlockItem ITEM = (BlockItem) ModItems.register("trophy", properties -> new TrophyItem(BLOCK, properties),
            new Item.Properties().useBlockDescriptionPrefix().stacksTo(16).rarity(Rarity.UNCOMMON).fireResistant());

    public static void register() {
        Trophies.giveForAllBeasts(ITEM);
    }

    private BeastTrophies() {
    }
}
