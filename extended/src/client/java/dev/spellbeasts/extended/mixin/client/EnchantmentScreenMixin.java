package dev.spellbeasts.extended.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.client.hammer.HammersClientModule;
import net.minecraft.client.gui.screens.inventory.EnchantmentScreen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnchantmentScreen.class)
abstract class EnchantmentScreenMixin {
    /** Tier 2: the whole offer instead of vanilla's single hint. */
    @ModifyReturnValue(method = "getClue", at = @At("RETURN"))
    private @Nullable Component spellbeasts$showAll(@Nullable Component clue, int index) {
        return clue == null ? null : HammersClientModule.wholeOffer(((EnchantmentScreen) (Object) this).getMenu().containerId, index, clue);
    }
}
