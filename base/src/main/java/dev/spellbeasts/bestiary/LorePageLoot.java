package dev.spellbeasts.bestiary;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.spellbeasts.Spellbeasts;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.ValidationContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * For loot tables: makes a lore page one of these {@code pages}, and one that is new to whoever opens the chest, as long as there is
 * one.
 */
final class LorePageLoot extends LootItemConditionalFunction {
    private static final MapCodec<LorePageLoot> CODEC = RecordCodecBuilder.mapCodec(instance -> commonFields(instance)
            .and(Codec.STRING.listOf(1, 64).fieldOf("pages").forGetter(loot -> loot.pages)).apply(instance, LorePageLoot::new));

    private final List<String> pages;

    private LorePageLoot(Optional<Holder<LootItemCondition>> condition, List<String> pages) {
        super(condition);
        this.pages = pages;
    }

    static void register() {
        Registry.register(BuiltInRegistries.LOOT_FUNCTION_TYPE, Spellbeasts.id("lore_page"), CODEC);
    }

    @Override
    public MapCodec<LorePageLoot> codec() {
        return CODEC;
    }

    @Override
    protected void validateCustom(ValidationContext context) {
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        List<Player> opener = context.getOptional(LootContextParams.THIS_ENTITY) instanceof Player player ? List.of(player) : List.of();
        stack.set(LorePageItem.PAGE, LorePageItem.oneFor(opener, pages, context.getRandom()));
        return stack;
    }
}
