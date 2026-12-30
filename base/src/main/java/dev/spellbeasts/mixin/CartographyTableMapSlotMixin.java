package dev.spellbeasts.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.spellbeasts.map.LairMapItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The slot for the finished map. */
@Mixin(targets = "net.minecraft.world.inventory.CartographyTableMenu$3")
abstract class CartographyTableMapSlotMixin {
    /** A copy of a lair map would lead to a second lair for a sheet of paper. */
    @ModifyReturnValue(method = "mayPlace", at = @At("RETURN"))
    private boolean spellbeasts$noLairMaps(boolean mayPlace, ItemStack stack) {
        return mayPlace && LairMapItem.groupOf(stack) == null;
    }
}
