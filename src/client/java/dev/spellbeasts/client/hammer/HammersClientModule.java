package dev.spellbeasts.client.hammer;

import dev.spellbeasts.hammer.AnvilRules;
import dev.spellbeasts.hammer.BlockTiers;
import dev.spellbeasts.hammer.EnchantingOffers;
import dev.spellbeasts.hammer.Tempering;
import dev.spellbeasts.hammer.TieredBlock;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.client.gui.screens.inventory.GrindstoneScreen;
import net.minecraft.client.gui.screens.inventory.SmithingScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import org.jspecify.annotations.Nullable;

/** Shows in the four vanilla screens what the hammers have changed. */
public final class HammersClientModule {
    /** The size of all four screens. */
    static final int SCREEN_WIDTH = 176;
    static final int SCREEN_HEIGHT = 166;
    private static final int REFUSAL_COLOUR = 0xFFFF6060;
    private static final int REFUSAL_BACKGROUND = 0x4F000000;

    /** What the open enchanting table offers, as far as the server has told. */
    private static @Nullable EnchantingOffers offers;

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(BlockTiers.Sync.TYPE, (tiers, context) -> {
            if (!context.client().hasSingleplayerServer()) {
                tiers.receive();
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((connection, minecraft) -> {
            if (!minecraft.hasSingleplayerServer()) {
                BlockTiers.forget();
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(EnchantingOffers.TYPE, (received, context) -> offers = received);
        ScreenEvents.AFTER_INIT.register(HammersClientModule::addTo);
    }

    private static void addTo(Minecraft minecraft, Screen screen, int width, int height) {
        TieredBlock kind = switch (screen) {
            case AnvilScreen anvil -> TieredBlock.ANVIL;
            case SmithingScreen table -> TieredBlock.SMITHING_TABLE;
            case EnchantmentScreen table -> TieredBlock.ENCHANTING_TABLE;
            case GrindstoneScreen grindstone -> TieredBlock.GRINDSTONE;
            default -> null;
        };
        if (kind == null) {
            return;
        }
        int left = (width - SCREEN_WIDTH) / 2;
        int top = (height - SCREEN_HEIGHT) / 2;
        Screens.getWidgets(screen).add(new TierMarker(kind, left, top));
        if (screen instanceof GrindstoneScreen grindstone) {
            Screens.getWidgets(screen).add(new NextMoveButton(minecraft, grindstone.getMenu(), left, top));
        }
        AbstractContainerMenu menu = ((AbstractContainerScreen<?>) screen).getMenu();
        ScreenEvents.afterForeground(screen).register((drawn, graphics) -> {
            Component refusal = refusal(kind, menu, minecraft.player.hasInfiniteMaterials());
            if (refusal != null) {
                drawRefusal(graphics, minecraft.font, refusal, left, top);
            }
        });
    }

    /** Why the block makes nothing of what lies in its slots, or null if it is no rule of this mod. */
    private static @Nullable Component refusal(TieredBlock kind, AbstractContainerMenu menu, boolean creative) {
        ItemStack first = menu.getSlot(0).getItem();
        ItemStack second = menu.getSlot(1).getItem();
        return switch (kind) {
            case ANVIL -> AnvilRules.refusal(first, second, creative);
            case SMITHING_TABLE -> Tempering.refusal(first, second, menu.getSlot(2).getItem());
            case ENCHANTING_TABLE -> null;
            case GRINDSTONE -> AnvilRules.loss(first, second);
        };
    }

    /** Where an anvil writes its price, and in the same style. */
    private static void drawRefusal(GuiGraphicsExtractor graphics, Font font, Component text, int left, int top) {
        int right = left + SCREEN_WIDTH - 8;
        int start = right - font.width(text) - 2;
        graphics.fill(start - 2, top + 67, right, top + 79, REFUSAL_BACKGROUND);
        graphics.text(font, text, start, top + 69, REFUSAL_COLOUR);
    }

    /** All enchantments of one offer, or the vanilla hint if the server hasn't sent them. */
    public static Component wholeOffer(int containerId, int index, Component hint) {
        List<EnchantmentInstance> offer = offers == null || offers.containerId() != containerId || TieredBlock.ENCHANTING_TABLE.tier() < 2
                ? List.of() : offers.offers().get(index);
        if (offer.isEmpty()) {
            return hint;
        }
        return CommonComponents.joinLines(offer.stream()
                .map(one -> Enchantment.getFullname(one.enchantment(), one.level()).copy().withStyle(ChatFormatting.WHITE)).toList());
    }

    private HammersClientModule() {
    }
}
