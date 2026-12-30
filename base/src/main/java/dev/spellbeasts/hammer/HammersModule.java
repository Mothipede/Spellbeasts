package dev.spellbeasts.hammer;

import dev.spellbeasts.Spellbeasts;
import dev.spellbeasts.config.SpellbeastsConfig;
import dev.spellbeasts.item.ModItems;
import java.util.List;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.item.v1.ItemComponentTooltipProviderRegistry;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

/** The bosses' hammers and what they do to anvils, smithing tables, enchanting tables and grindstones. */
public final class HammersModule {
    public static final Item OLD_CINDER = hammer("old_cinder", false);
    public static final Item GRANDMOTHER_SHELL = hammer("grandmother_shell", false);
    public static final Item THE_QUIET_ONE = hammer("the_quiet_one", false);
    public static final Item LONG_THUNDER = hammer("long_thunder", false);
    public static final Item FATHER_FATHOM = hammer("father_fathom", false);
    /** Not in the creative tab as long as its boss isn't in the game. */
    public static final Item HUNDREDHIDE = hammer("hundredhide", true);

    /** Fire can't destroy a hammer, because it may drop beside lava and a boss is hard to beat twice. */
    private static Item hammer(String boss, boolean raisesAll) {
        return ModItems.register(boss + "_hammer", properties -> new HammerItem(properties, raisesAll),
                new Item.Properties().stacksTo(1).fireResistant().rarity(raisesAll ? Rarity.EPIC : Rarity.RARE));
    }

    public static void register() {
        BlockTiers.register();
        PayloadTypeRegistry.clientboundPlay().register(EnchantingOffers.TYPE, EnchantingOffers.STREAM_CODEC);
        Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Spellbeasts.id("tempered"), Tempering.TEMPERED);
        ItemComponentTooltipProviderRegistry.addFirst(Tempering.TEMPERED,
                mark -> (context, lines, flag, item) -> Tempering.describe(item, lines));
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, Spellbeasts.id("temper"), TemperRecipe.SERIALIZER);
        UseBlockCallback.EVENT.register(HammerItem::strike);
        CreativeModeTabEvents.modifyOutputEvent(ModItems.TAB).register(output -> {
            if (SpellbeastsConfig.isExtended()) {
                List.of(OLD_CINDER, GRANDMOTHER_SHELL, THE_QUIET_ONE, LONG_THUNDER, FATHER_FATHOM).forEach(output::accept);
            }
        });
    }

    private HammersModule() {
    }
}
